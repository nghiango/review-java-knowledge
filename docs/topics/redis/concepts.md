# Redis Concepts

Redis beyond caching: data structures, atomicity and check-then-act, real-world use cases,
eviction policies, and internals (event loop, drivers, cluster, distributed locks).
Caching architecture patterns live in the sibling
[Caching concepts](../caching/concepts.md) page.

## Lua Basics

Redis scripts are covered on their own page — the `execute` → `EVAL` wiring, the `KEYS`/`ARGV`
contract, return types, atomicity boundaries, and cluster rules:
**[Redis Lua Scripting](lua-scripts.md)**.

## 4. Redis Data Structures & Usage Matrix

Redis is not merely a string key-value store. It provides memory-optimized data structures:

| Data Structure | Primary Commands | Common Production Use Cases |
|---|---|---|
| **String** | `SET`, `GET`, `INCR`, `SETNX` | Object caching (JSON), session tokens, distributed rate limits, atomic sequence counters |
| **Hash** | `HSET`, `HGET`, `HGETALL`, `HINCRBY` | User profiles, cart contents, entity records; small hashes can save memory via compact listpack encoding, subject to configured thresholds |
| **List** | `LPUSH`, `RPOP`, `BRPOP` | Message queues, FIFO task processing, recent event timelines |
| **Set** | `SADD`, `SREM`, `SISMEMBER`, `SINTER` | Tagging systems, mutual followers, IP blacklists, unique visitor sets |
| **Sorted Set (ZSet)** | `ZADD`, `ZRANGE`, `ZREVRANK`, `ZREMRANGEBYSCORE` | Gaming leaderboards, sliding-window rate limiters (score = timestamp epoch ms) |
| **Bitmap** | `SETBIT`, `GETBIT`, `BITCOUNT` | Daily user activity/retention tracking (1 bit per active user per day) |
| **HyperLogLog** | `PFADD`, `PFCOUNT`, `PFMERGE` | Massive unique visitor cardinality estimation with fixed 12KB memory consumption |
| **Streams** | `XADD`, `XREADGROUP`, `XACK` | Append-only distributed event log with consumer group acknowledgments |

---

## Redis Check-Then-Act: Atomic Commands Do Not Make a Workflow Atomic

**Check-then-act** means reading state, deciding what to do in Java, and then sending another
command to change that state. The problem is the gap: **another client can change Redis after
your check but before your action**. Atomic individual commands do not make the whole Java
method atomic, even when command execution on the Redis node is serialized.

### Problem: two workers both claim the same refresh lease

Suppose only one replica should refresh a product's expensive cache entry. This ordering is
possible when acquisition checks existence and then writes unconditionally:

| Step | Worker A | Worker B | Redis key |
|---|---|---|---|
| 1 | Checks existence: absent | | Absent |
| 2 | | Checks existence: absent | Absent |
| 3 | Writes token A; reports success | | A |
| 4 | | Writes token B; reports success | B |
| 5 | Starts refreshing | Also starts refreshing | B, but both workers believe they acquired the lease |

Redis executed every command correctly. The application incorrectly treated **check + write**
as one operation. Java `synchronized` would only coordinate callers using the same monitor
inside one JVM, not independent service replicas.

### Problem code and fixed Spring code

The review target below has three related problems: non-atomic acquisition, a separate TTL
write, and release without checking ownership. The correct excerpts reuse the existing
`RedisUseCases` Spring bean and its [shared wiring](#spring-setup-shared-by-the-use-case-examples).
Its `key` helper applies the configured application/environment namespace to the product ID.

=== "Broken"

    ```java
    --8<-- "modules/31-redis/broken-examples/check-then-act-refresh-lease/RefreshLeaseService.java"
    ```

=== "Correct"

    **Acquire:** `setIfAbsent` with a duration uses conditional `SET` with expiry in one
    command. If the key already exists, the caller receives no lease; it must not start the
    refresh as if it had acquired one.

    ```java
    --8<-- "modules/31-redis/src/main/java/lab/redis/usecases/RedisUseCases.java:120:129"
    ```

    **Release:** compare the stored owner token and delete in the **same Lua script**.
    Do not replace this with separate Java `GET` and `DEL` calls.

    ```java
    --8<-- "modules/31-redis/src/main/java/lab/redis/usecases/RedisUseCases.java:49:60"
    --8<-- "modules/31-redis/src/main/java/lab/redis/usecases/RedisUseCases.java:131:138"
    --8<-- "modules/31-redis/src/main/java/lab/redis/usecases/RedisUseCases.java:222:227"
    ```

### Why each change matters

1. **Conditional acquisition:** only one contender can create an absent key at that Redis
   execution point. The server makes the decision and write together, rather than trusting
   an earlier client-side observation.
2. **TTL in the same command:** the broken code can crash after `SET` but before `EXPIRE`,
   leaving an abandoned key indefinitely. The fixed conditional write installs its ten-second
   expiry together with the token. A network timeout can still leave the caller unsure
   whether acquisition succeeded; do not assume a timeout means the key was never created.
3. **Token-checked release:** A can pause until its lease expires, then B acquires a new lease.
   A's later unconditional delete would remove B's key. The script deletes only if A still
   owns the current token, with no opportunity for another command between check and delete.

### Other check-then-act cases and the appropriate tool

| Workflow | Unsafe sequence | Appropriate Redis approach |
|---|---|---|
| Increment a counter | `GET`, add one in Java, `SET` | `INCR` avoids lost increments. |
| Admit only while usage is below a limit | Read usage, decide, then increment | A bounded Lua script checks/updates and returns the admission decision, or increments atomically and bases admission on that returned count. |
| Change several values based on an earlier read | Read values, then queue writes | `WATCH` with `MULTI`/`EXEC` can abort on watched-key changes; re-read and retry within a bounded deadline. |
| Release only your lease | `GET` token, compare in Java, `DEL` | Lua compare-and-delete keeps the ownership check and delete together. |

**What does not fix it:** pipelining reduces network round trips but does not prevent
interleaving. `MULTI`/`EXEC` alone groups queued commands but does not protect a read performed
before the transaction; use `WATCH` when the earlier observation must remain valid.
Short Lua scripts prevent other commands from interleaving on the executing node, but block
that node's other command work while running. Neither scripts nor Redis transactions provide
a general rollback guarantee for earlier writes if a later operation fails. In Redis Cluster,
keys used together by a multi-key script or transaction must share a hash slot.

**Boundary of the fix:** this is still a time-limited lease for suppressing duplicate work,
not a guarantee against all overlapping external work. Expiry does not stop a paused worker,
and failover can affect exclusivity. A Redis script cannot atomically commit PostgreSQL writes,
charge a payment provider, or enforce storage-side fencing. Put authoritative invariants in
the appropriate transactional storage or coordination design. Conversely, a cache-aside miss
followed by a load may intentionally tolerate duplicate work; not every check-then-act flow
requires strict exclusivity.

**Verified behavior:** real-Redis tests force both missing-key checks before either write,
observe the no-TTL gap between `SET` and `EXPIRE`, synchronize eight contenders against the
fixed acquisition and assert one winner with a TTL, and ensure stale-owner release cannot
delete a replacement token. They control ordering without `Thread.sleep`.

### Reading the four Lua scripts

If the `KEYS`/`ARGV` wiring is new, read [Lua scripting basics](lua-scripts.md) first.
The use-case examples below use four
`DefaultRedisScript<Long>` scripts. Each runs as one unit on the event loop — atomic,
but blocking while it runs, which is why they stay short.

**`CART`** — atomic "insert with capacity" for the session cart:

```lua
if redis.call('HEXISTS', KEYS[1], ARGV[1]) == 0 and redis.call('HLEN', KEYS[1]) >= 100 then
    return 0                                            -- new field and hash already has 100 items
end
redis.call('HSET', KEYS[1], ARGV[1], ARGV[2])           -- write the item
redis.call('EXPIRE', KEYS[1], 1800)                     -- renew the 30-min cart TTL
return 1                                                -- accepted
```

The check and the write happen in one server-side window: two concurrent adds of the *101st
distinct item* cannot both pass the `HLEN` check. Updating an *existing* item always succeeds
(the `HEXISTS` guard), so re-adding can't hit the cap. `EXPIRE` rides along so TTL renewal
can't be lost between commands.

**`INCREMENT`** — first-use-TTL counter for rate limiting:

```lua
local n = redis.call('INCR', KEYS[1])                   -- atomic count for this minute window
if n == 1 then redis.call('EXPIRE', KEYS[1], ARGV[1]) end  -- first hit starts the window's TTL
return n                                              -- caller compares n to its limit
```

If `EXPIRE` were a second command, a crash after `INCR` would leave a counter that never
expires — a permanently "used up" window. `n == 1` means "this increment created the key":
only the first request of the window sets the deadline, and `EXPIRE` later calls would be
harmless anyway since it always writes the same TTL.

**`RELEASE`** — owner-checked lease release:

```lua
if redis.call('GET', KEYS[1]) == ARGV[1] then
    return redis.call('DEL', KEYS[1])                   -- only our token deletes
end
return 0                                              -- someone else owns it now
```

This is the compare-and-delete the broken `releaseRefresh` lacked. A separate Java `GET` +
`DEL` leaves a window where the lease expires and a new owner's token lands between your
read and your delete. In-script, no command can interleave: either the token still matches
(and deletion is safe) or it doesn't (and you must not delete). `DEL`'s return (`1`/`0`)
doubles as the success signal.

**`SCORE`** — leaderboard write with attached TTL:

```lua
redis.call('ZADD', KEYS[1], ARGV[1], ARGV[2])           -- upsert member score
redis.call('EXPIRE', KEYS[1], 1296000)                  -- reset the 15-day board lifetime
return 1
```

No conditional here — the point is that the write and the expiry are inseparable: a `ZADD`
that lands but whose `EXPIRE` never arrives would leave an immortal board key.

**The anti-pattern** — the broken leaderboard rebuild shows the *wrong* way to use Lua:

```lua
local keys = redis.call('KEYS', 'score:' .. ARGV[1] .. ':*')   -- full keyspace scan, in-script
```

Running `KEYS` inside a script puts the worst blocking command inside the atomic window:
the event loop is held for the entire scan plus per-key `GET`/`ZADD`, and it fails in
cluster mode (`CROSSSLOT`) because the pattern spans slots. Scripts are for *short,
conditional, few-key* logic — iterate keyspaces client-side with `SCAN` and batch the
writes instead. See [slow Redis operations](code-review.md#slow-redis-operations).

[Review exercise](code-review.md#check-then-act-refresh-lease) ·
[Correct implementation and trade-offs](solutions.md#check-then-act-refresh-lease) ·
[Lease expiry and fencing](#4-distributed-lock-consensus-redlock-fencing-tokens)

## Redis Use Cases: Definitions, Examples, and Why to Choose It

Redis is a network-accessible, primarily in-memory data store with server-side data structures,
expiration, and atomic commands. **Caching is one use case, not its entire purpose.** The same
features can support shared application state, coordination, and messaging—but each needs a
different failure policy.

Before choosing it, ask: **Can this data be rebuilt? What happens if Redis is unavailable,
loses a recent write, or evicts the key?** Persistence and replication reduce some risks;
they do not automatically provide zero data loss or a transaction with your business database.

Only one example below is a *cache strategy* in the classic sense. Cache-aside assumes
**miss-tolerance**: the data has an authoritative home, so an eviction or outage merely
costs a reload. Most of these examples use Redis as the **primary store, coordinator, or
broker** — there is no database behind the value to reload from. Applying cache-aside's
"evict whatever is cold" mental model to those keys produces silent data loss: an evicted
cart empties, an evicted rate-limit counter resets quotas, an evicted dedup marker replays
a payment.

| Use case | Pattern | What a Redis miss means |
|---|---|---|
| 1. Product caching | Cache-aside | Recoverable: reload from PostgreSQL |
| 2. Cart / session | Primary store | Data loss — nothing behind it |
| 3. Rate limiting | Primary store | Quota resets |
| 4. Receipt dedup | Cache-aside over a DB dedup boundary | Miss is safe only because PostgreSQL enforces the operation ID |
| 5. Lease | Coordination | Another worker may claim the lease — intended, but not a reload |
| 6. Leaderboard | Serving projection | Lost unless score events are retained elsewhere |
| 7. Counters | Primary store | Counts lost unless events are retained elsewhere |
| 8. Presence | Primary store (ephemeral by design) | Client appears offline — acceptable staleness, not corruption |
| 9. Pub/Sub | Messaging | Message is gone — no storage semantics at all |
| 10. Streams write-behind | Write-behind | Pending entries may be lost before the database sink persists them |
| 11. Geo index | Primary index / projection | Stale or missing candidates; authoritative assignment still in PostgreSQL |

### Spring setup shared by the use-case examples

The examples below use the existing Spring Data Redis and Lettuce dependencies. Import
`RedisUseCaseConfiguration`, provide a `RedisConnectionFactory` with bounded connection and
command timeouts, and implement its `DashboardListener` callback for your dashboard refresh
logic. In a Boot application, the factory can come from Redis auto-configuration; set
`spring.data.redis.connect-timeout` and `spring.data.redis.timeout` explicitly. Use TLS and
least-privilege Redis credentials for non-local deployments.

Set `lab.redis.namespace` per application/environment. Inject the resulting `RedisUseCases`
bean into your application service. Its `Clock` is UTC; keep replica clocks synchronized for
fixed-window limits. These backend examples assume the caller has authenticated the request
and authorized access to the cart, user, product, or operation ID. UUIDs are not
authorization — see [cache security and ownership](../caching/concepts.md#cache-security-and-ownership)
for which layer enforces ownership and which only protects the store.

```java
--8<-- "modules/31-redis/src/main/java/lab/redis/usecases/RedisUseCaseConfiguration.java"
```

The snippets are methods and scripts from one compiled teaching service, grouped together
for navigation—not a recommendation to combine unrelated domains into one production service.
Redis errors propagate; choose the domain's timeout/fallback response explicitly rather than
silently treating failures as misses. The product cache and Streams worker retain their
[existing wiring](../caching/concepts.md#wire-the-spring-beans).

??? example "Full RedisUseCases service, imports, scripts, and helpers"

    ```java
    --8<-- "modules/31-redis/src/main/java/lab/redis/usecases/RedisUseCases.java"
    ```

### 1. Database and API response caching

- **Definition:** Keep a reusable copy of an expensive result so repeated reads avoid the original work.
- **Example:** Product pages across eight service replicas read a cached product description. On a miss, one application path loads PostgreSQL and populates Redis with a TTL. Checkout still validates the current price and stock in the authoritative transaction.
- **Why Redis:** All replicas reuse the same cached result; TTLs bound retention, and a shared cache can reduce database or downstream API traffic. Unlike a local Caffeine cache, the entries need not be loaded independently by every JVM.
- **Limits / alternative:** A network call may cost more than a cheap local calculation. Use Caffeine for process-local hot data when replica differences are acceptable. Redis needs invalidation, bounded timeouts, and a deliberate outage policy; it is not an automatic consistency layer. See [caching patterns](../caching/concepts.md#1-caching-architectural-patterns) and [cache failure modes](../caching/concepts.md#5-cache-failure-modes-stampede-penetration-avalanche).

??? example "Spring example — cache product reads across replicas"

    Call `SafeProductService.getProduct(1L)` through its Spring proxy. With the Redis cache
    manager, the first successful read populates Redis and the next reuses it. Import the
    [product cache configuration](../caching/concepts.md#redis-configuration-shared-by-the-product-examples); the
    annotation alone does not select Redis. The repository remains the source of truth.

    ```mermaid
    sequenceDiagram
        participant C as Client
        participant A as App replica
        participant R as Redis (cache)
        participant P as PostgreSQL
        C->>A: GET /products/1
        A->>R: GET product:1
        alt cache hit
            R-->>A: cached product
        else miss
            R-->>A: nil
            A->>P: SELECT product
            P-->>A: row
            A->>R: SET product:1 + TTL
        end
        A-->>C: product (checkout still revalidates in PG)
    ```

    ```java
    --8<-- "modules/13-caching/src/main/java/lab/caching/stalecache/SafeProductService.java:20:25"
    ```

### 2. Shared sessions and temporary user state

- **Definition:** Store short-lived state outside any one application instance so another instance can continue the interaction.
- **Example:** A user's opaque session ID identifies server-side login state with a 30-minute inactivity policy. A request reaching a different replica can retrieve that state. A temporary shopping cart can similarly store item quantities in a hash.
- **Why Redis:** Shared reads/writes, expiration, and hash field updates fit frequently accessed, small session/cart records. Application restarts do not themselves destroy the external state, and sticky routing is not required just to find a session.
- **Limits / alternative:** Redis loss or eviction can log users out or erase temporary carts. TTL renewal and concurrent updates need an explicit policy. Protect session identifiers and avoid storing unnecessary sensitive data. If cart recovery is a business promise, persist it durably rather than treating it as disposable session state. A stateless authentication design or database-backed state may be a better fit.

??? example "Spring example — temporary cart shared by replicas"

    `putCartItem(cartId, productId, 2)` writes a hash field; `cart(cartId)` on another replica
    reads it. Updating the cart renews its 30-minute TTL. A short Lua script keeps the write,
    expiry, and 100-distinct-item bound in one operation. Quantity is limited to 1–99.
    This is the temporary-cart example of shared user state, not a custom authentication
    implementation. For servlet login sessions, evaluate Spring Session Data Redis separately;
    it is not an added dependency of this module.

    ```mermaid
    sequenceDiagram
        participant C as Client
        participant A as Replica A
        participant B as Replica B
        participant R as Redis
        C->>A: add item (cartId, productId, qty)
        A->>R: EVAL cart script: capacity check + HSET + EXPIRE
        Note over R: hash cart:{id}, TTL 30m — renewed on each write
        C->>B: view cart (different replica)
        B->>R: HGETALL cart:{id}
        R-->>B: item fields
        B-->>C: cart contents
    ```

    ```java
    --8<-- "modules/31-redis/src/main/java/lab/redis/usecases/RedisUseCases.java:24:37"
    --8<-- "modules/31-redis/src/main/java/lab/redis/usecases/RedisUseCases.java:87:102"
    ```

### 3. Distributed rate limiting and quotas

- **Definition:** Count or budget operations so callers cannot exceed an agreed request rate.
- **Example:** Allow one API client 100 requests per minute across all service replicas. A fixed-window counter or a sorted-set sliding window records usage for that client.
- **Why Redis:** Replicas consult shared state instead of each granting its own full quota. Atomic counters and short server-side scripts can make the admission decision and associated state update one operation. Expiration removes old windows.
- **Limits / alternative:** Incrementing and setting expiration in separate calls creates a failure window; use an atomic design. Fixed windows permit boundary bursts, and high-cardinality client keys need memory bounds. Decide whether a Redis outage admits or rejects requests. For strict billing or financial quotas, use an authoritative transactional design; a Redis limiter with asynchronous replication can lose recent usage on failover. Independent local limits are simpler when a global budget is unnecessary.

??? example "Spring example — shared 100-request fixed window"

    Every replica calls `allowRequest(clientId)`. Calls 1–100 in a UTC minute return `true`;
    call 101 returns `false`. A controller can map rejection to HTTP 429. The minute is part
    of the key; old buckets expire after 120 seconds. Increment and initial expiry run in
    one script, so a process crash cannot occur between those two client calls. Fixed windows
    still allow boundary bursts; Redis failure throws rather than silently admitting traffic.

    ```mermaid
    sequenceDiagram
        participant C as API client
        participant A as Any replica
        participant R as Redis
        C->>A: request
        A->>R: EVAL: INCR limit:{client}:{minute}, EXPIRE if new
        alt within limit
            R-->>A: n under limit
            A-->>C: 200 response
        else over limit
            R-->>A: n = 101
            A-->>C: 429 Too Many Requests
        end
        Note over R: all replicas share the same counter key
    ```

    ```java
    --8<-- "modules/31-redis/src/main/java/lab/redis/usecases/RedisUseCases.java:38:48"
    --8<-- "modules/31-redis/src/main/java/lab/redis/usecases/RedisUseCases.java:104:108"
    ```

### 4. Retry deduplication and idempotency assistance

- **Definition:** Recognize a repeated operation ID so retries do not unnecessarily repeat work.
- **Example:** A webhook handler records an event ID while processing it and retains a completion result for a defined retry period. A retry can find that result instead of starting the same work again.
- **Why Redis:** Conditional insertion, TTLs, and fast shared lookups make a bounded duplicate-suppression window practical across replicas. Storing the result can also help a client recover after a response timeout.
- **Limits / alternative:** A Redis marker and a database commit are separate effects. A crash can leave a marker without completed work, or completed work without a marker; TTL expiry can also allow an old retry through. Define processing/completed states and recovery. For payments or orders, enforce the idempotency key with a database uniqueness constraint and the business write in the same transaction. Redis can assist that design, not replace its correctness boundary.

??? example "Spring example — cache a completed idempotent operation's receipt"

    Check `cachedReceipt(operationId)` first. On a miss, call the authoritative service that
    enforces the operation ID and business write in one database transaction. Only **after
    commit**, call `rememberReceipt` to retain the completed response for one hour. A cached
    receipt avoids repeated lookup; a cache miss must still go through database deduplication.
    Concurrent misses are therefore safe only because of that database contract—not because
    these two Redis methods make the operation exactly-once. Authorize receipt access and
    bind operation IDs to the authenticated principal in the authoritative service.

    ```mermaid
    sequenceDiagram
        participant W as Webhook (may retry)
        participant A as Handler
        participant R as Redis
        participant P as PostgreSQL (authoritative)
        W->>A: event with operationId
        A->>R: GET receipt:{opId}
        alt receipt found
            R-->>A: stored receipt
            A-->>W: previous result (no rework)
        else miss
            R-->>A: nil
            A->>P: tx: idempotency-key constraint + business write
            P-->>A: committed (unique violation → retry returns prior result)
            A->>R: SET receipt:{opId} EX 3600
            A-->>W: result
        end
    ```

    ```java
    --8<-- "modules/31-redis/src/main/java/lab/redis/usecases/RedisUseCases.java:110:118"
    ```

### 5. Short-lived leases and duplicate-work suppression

- **Definition:** Give one worker temporary permission to perform a task, reducing concurrent duplicate work.
- **Example:** Only one replica refreshes a hot product's cache entry while other replicas reuse a still-acceptable cached value or wait within a bounded deadline.
- **Why Redis:** A conditional key with expiration provides a shared, time-bounded claim without relying on a lock inside one JVM. Expiry lets other workers try again after an owner crashes.
- **Limits / alternative:** A paused worker can resume after its lease expires and overlap a new owner. Release must check an ownership token atomically; a plain delete can remove another owner's lease. Redis failover also affects exclusivity. Use this for best-effort coordination, not as the sole protection against double charging or stock corruption. Critical writes need database constraints/locking or storage-enforced fencing backed by a suitable token authority. See [lock and fencing hazards](#4-distributed-lock-consensus-redlock-fencing-tokens).

??? example "Spring example — lease a product-cache refresh"

    `tryAcquireRefresh(productId)` returns an owner token only for the successful claimant.
    If present, perform the bounded refresh and call `releaseRefresh(lease)` in `finally`.
    If absent, serve an acceptable existing value or use a bounded waiting policy. The
    ten-second lease is not extended automatically. The release script cannot delete a new
    owner's token after the old lease expired, but it cannot stop the old worker from doing
    work. This is duplicate-work suppression, not a fencing or transaction guarantee.

    ```mermaid
    sequenceDiagram
        participant A as Worker A
        participant B as Worker B
        participant R as Redis
        participant P as PostgreSQL
        A->>R: SET refresh:{id} tokenA NX PX 10000
        R-->>A: OK — A owns the lease
        B->>R: SET refresh:{id} tokenB NX PX 10000
        R-->>B: nil — rejected, B serves existing value
        A->>P: load fresh product data
        A->>R: refresh cache entry
        A->>R: EVAL: DEL only if value still equals tokenA
        R-->>A: 1 — released (a new owner's token is safe)
    ```

    ```java
    --8<-- "modules/31-redis/src/main/java/lab/redis/usecases/RedisUseCases.java:49:60"
    --8<-- "modules/31-redis/src/main/java/lab/redis/usecases/RedisUseCases.java:120:138"
    --8<-- "modules/31-redis/src/main/java/lab/redis/usecases/RedisUseCases.java:222:227"
    ```

### 6. Leaderboards and ranked indexes

- **Definition:** Maintain members ordered by a changing numeric score, with efficient rank and top-N queries.
- **Example:** A game's weekly leaderboard updates each player's score and reads the top 20 or a particular player's rank from a sorted set.
- **Why Redis:** Sorted sets maintain the index as scores change, instead of repeatedly sorting all players in application memory or recalculating a database ranking for every read. They are useful for an online ranking projection updated frequently.
- **Limits / alternative:** Define tie behavior: equal scores are ordered by member bytes, not automatically by who achieved the score first. Keep authoritative score events elsewhere if rankings must be rebuilt or audited, and expire/archive weekly boards. A database query may be simpler for small datasets, infrequent reads, or rankings requiring relational filters.

??? example "Spring example — weekly top-20 leaderboard"

    Record scores 10 and 20 for two players; `topPlayers()` returns the 20-point player first.
    `recordScore` sets an absolute score, not an increment. The UTC Monday date identifies
    the weekly key, and writes renew a 15-day retention TTL. Scores are bounded to integers
    exactly representable by Redis's double score format. Equal-score ordering follows Redis
    member ordering; it is not an achievement timestamp. The top-20 result is bounded, but
    leaderboard cardinality still needs an operational capacity limit.

    ```mermaid
    sequenceDiagram
        participant G as Game server
        participant A as App
        participant R as Redis (ZSET)
        G->>A: player finished with score
        A->>R: EVAL: ZADD leaderboard:{week} + EXPIRE 15d
        G->>A: request top players
        A->>R: ZREVRANGE leaderboard:{week} 0 19
        R-->>A: top-20 ordered by score
        Note over R: weekly key per UTC Monday — authoritative match events live elsewhere
    ```

    ```java
    --8<-- "modules/31-redis/src/main/java/lab/redis/usecases/RedisUseCases.java:61:72"
    --8<-- "modules/31-redis/src/main/java/lab/redis/usecases/RedisUseCases.java:140:149"
    --8<-- "modules/31-redis/src/main/java/lab/redis/usecases/RedisUseCases.java:207:212"
    ```

### 7. Real-time counters and bounded analytics

- **Definition:** Maintain small aggregates instead of scanning all underlying events on every request.
- **Example:** Increment page-view counts, use a bitmap for daily activity of densely numbered users, or use HyperLogLog to estimate distinct visitors to a campaign.
- **Why Redis:** Atomic increments avoid application-level read/modify/write races. Bitmaps compact boolean activity, while HyperLogLog bounds memory for approximate distinct counts rather than retaining every visitor ID.
- **Limits / alternative:** Choose semantics deliberately: increments count events, a set can retain exact unique members, and HyperLogLog estimates cardinality but cannot list the members. Sparse large bitmap offsets can waste memory. Hot counters can bottleneck, and retries can double-count unless deduplicated. Use a database or analytics pipeline when durable audit history, complex queries, or exact billing totals matter; Redis is often the serving projection, not the ledger.

??? example "Spring example — atomic daily page-view counter"

    Two calls to `countPageView(pageId)` return 1 then 2. All replicas increment the same
    UTC-date bucket with a two-day TTL set on the first increment. This counts accepted
    events, not unique people, and retries can count twice. It demonstrates the counter
    variant of analytics; HyperLogLog would deliberately change the requirement to an
    approximate unique count.

    ```mermaid
    sequenceDiagram
        participant V as Visitor
        participant A as Any app replica
        participant R as Redis
        participant D as Dashboard / report job
        V->>A: page view
        A->>R: EVAL: INCR views:{utc-date}:{page}, EXPIRE 2d if new
        R-->>A: running total n
        D->>R: GET views:{utc-date}:{page}
        R-->>D: today's count so far
        Note over R: the UTC date inside the key defines the counting window
    ```

    ```java
    --8<-- "modules/31-redis/src/main/java/lab/redis/usecases/RedisUseCases.java:38:48"
    --8<-- "modules/31-redis/src/main/java/lab/redis/usecases/RedisUseCases.java:151:159"
    ```

### 8. Presence, heartbeats, and expiring status

- **Definition:** Represent recent activity as state that becomes stale unless periodically renewed.
- **Example:** A connected chat client refreshes a presence key every 20 seconds with a 60-second TTL. If refreshes stop, readers eventually treat that client as offline.
- **Why Redis:** Shared expiring keys remove the need for every application replica to manage its own authoritative timer and let other replicas observe the same recent-activity signal.
- **Limits / alternative:** Presence is approximate: network delay and pauses can mark a live client offline. Expiration is not a precise job scheduler, and keyspace notifications are not a durable delivery mechanism. Use a scheduler or retained job queue for work that must execute reliably at a deadline; do not infer a permanent business failure from one expired heartbeat.

??? example "Spring example — renewable presence key"

    Call `heartbeat(userId)` on authenticated client activity, for example every 20 seconds.
    `online(userId)` is initially false, becomes true after a heartbeat, and becomes false
    after 60 seconds without renewal. The methods do not start a timer or establish client
    connectivity themselves. Treat false as "no recent heartbeat," not proof of a dead user
    or a signal to cancel an irreversible business operation.

    ```mermaid
    sequenceDiagram
        participant C as Chat client
        participant A as App replica
        participant R as Redis
        participant O as Other replica (reader)
        loop every ~20s on activity
            C->>A: activity / heartbeat
            A->>R: SET online:{user} online EX 60
        end
        O->>R: EXISTS online:{user}
        R-->>O: 1 — recent heartbeat seen
        Note over R: 60s without renewal → key expires → readers see offline
    ```

    ```java
    --8<-- "modules/31-redis/src/main/java/lab/redis/usecases/RedisUseCases.java:161:167"
    ```

### 9. Transient fan-out with Pub/Sub

- **Definition:** Broadcast a message to subscribers connected to a channel at publication time, without retaining a replayable history.
- **Example:** Notify connected application instances that a dashboard changed or that an L1 cache entry should be invalidated.
- **Why Redis:** Pub/Sub offers simple low-latency fan-out when Redis is already available and a missed notification is recoverable through a later refresh or bounded TTL.
- **Limits / alternative:** Disconnected or failing subscribers can miss messages; there is no retained consumer backlog or processing acknowledgment. An L1 invalidation subscriber therefore still needs a freshness backstop. Use Redis Streams or a message broker when messages must be retained for later processing. Pub/Sub is not a durable order-processing queue.

??? example "Spring example — publish and subscribe to dashboard changes"

    Call `publishDashboardChange(productId)` after the relevant business change commits.
    The shared configuration's `RedisMessageListenerContainer` subscribes to the same
    namespaced channel and invokes your `DashboardListener.changed` callback. The returned
    count reports Redis subscribers, **not completed processing**. A publish failure after
    commit still needs reconciliation or a later refresh; this is not a transactional outbox.
    Keep callbacks short or hand off to a bounded executor. Spring owns the container lifecycle.

    ```mermaid
    sequenceDiagram
        participant A as App A (writer)
        participant P as PostgreSQL
        participant R as Redis channel ns:dashboard
        participant B as Replica B (listener)
        participant D as Replica C (listener)
        A->>P: commit dashboard-affecting change
        A->>R: PUBLISH productId
        par fan-out to connected subscribers
            R-->>B: message
            B->>B: refresh view / invalidate L1
            R-->>D: message
            D->>D: refresh view / invalidate L1
        end
        Note over R: no retention — a disconnected replica misses it and relies on TTL/refresh
    ```

    ```java
    --8<-- "modules/31-redis/src/main/java/lab/redis/usecases/RedisUseCases.java:169:171"
    ```

### 10. Retained work and event processing with Streams

- **Definition:** Append records to a retained stream and let consumers track progress; consumer groups distribute work and track unacknowledged deliveries.
- **Example:** A bounded write-behind worker consumes popularity updates, persists a batch, and acknowledges successfully handled entries. Failed workers leave pending work that another worker can reclaim.
- **Why Redis:** Streams combine a log-like structure with consumer groups and pending-entry tracking in the same system as other Redis state. They fit workloads whose retention, recovery, and throughput needs match that operational model.
- **Limits / alternative:** Acknowledgments track processing progress; they do not themselves guarantee durable storage or exactly-once database effects. Configure persistence, replication, retention, pending-entry recovery, and idempotent handling. Trimming can remove data still needed for recovery. Evaluate Kafka for a broader partitioned replay ecosystem or RabbitMQ for routing/queueing requirements rather than assuming every broker use case fits Redis. See the [write-behind example](../caching/concepts.md#distributed-system-redis-cache-and-redis-streams).

??? example "Spring example — retained price updates with acknowledgment after persistence"

    Reuse the compiled `WriteBehindPrices` Spring bean. `put` appends a stream record and
    returns its ID; the scheduled worker reads pending/new entries, invokes the idempotent
    database sink, and acknowledges only after success. This concrete example uses price
    updates rather than popularity updates; the delivery mechanism is the same. Its
    [wiring and single-writer restriction](../caching/concepts.md#distributed-system-redis-cache-and-redis-streams)
    remain important. It retries its stable consumer's pending records, not arbitrary dead
    consumers' records; multi-worker recovery requires an explicit claim/reassignment design.

    ```mermaid
    sequenceDiagram
        participant A as App (writer)
        participant R as Redis Stream (price updates)
        participant W as Worker (consumer group)
        participant P as PostgreSQL (sink)
        A->>R: XADD prices entry
        W->>R: XREADGROUP — read new/pending entries
        R-->>W: entry id
        W->>P: idempotent batch upsert
        P-->>W: committed
        W->>R: XACK entry id
        Note over R: unacknowledged entries stay pending for reclaim after a worker crash
    ```

    ```java
    --8<-- "modules/13-caching/src/main/java/lab/caching/patterns/WriteBehindPrices.java"
    ```

### 11. Nearby-location lookup

- **Definition:** Index geographic points so the application can query candidates near a location.
- **Example:** Store available drivers' latest coordinates with the geospatial API, then search for drivers within a pickup radius before checking their availability and assignment in the authoritative workflow.
- **Why Redis:** Geospatial indexes support fast radius/box candidate lookup alongside rapidly changing shared state, avoiding a full scan of all coordinates for each request.
- **Limits / alternative:** A nearby result is neither a road travel-time estimate nor a reservation. Track location freshness separately; members of a geospatial index do not automatically receive individual key TTLs. Use PostGIS or another spatial database for rich geometry, spatial joins, or durable geospatial queries. Enforce exclusive assignment transactionally rather than relying on the search result.

??? example "Spring example — find nearby driver candidates"

    Update a driver's point with `locateDriver(driverId, 13.405, 52.52)` (longitude first).
    `nearbyDrivers(13.405, 52.52, 5)` returns at most 20 IDs ordered by increasing distance
    within 5 km. The service rejects invalid coordinates and radii above 50 km. Call
    `removeDriver` when a driver leaves service, and run a separate freshness/reconciliation
    policy for crashed clients: this shared index has no per-member expiry. Bound its active
    membership operationally. Results are candidates, not proof of freshness or a reservation;
    revalidate eligibility and assign a driver in the authoritative workflow.

    ```mermaid
    sequenceDiagram
        participant D as Driver app
        participant A as Dispatch service
        participant R as Redis geo index
        participant P as PostgreSQL (authoritative)
        D->>A: location update (lng, lat)
        A->>R: GEOADD drivers lng lat driverId
        A->>R: GEOSEARCH drivers within 5 km, nearest 20
        R-->>A: candidate driver IDs
        A->>P: validate availability + assign in transaction
        Note over R: index has no per-member TTL — removeDriver / reconciliation handles stale drivers
    ```

    ```java
    --8<-- "modules/31-redis/src/main/java/lab/redis/usecases/RedisUseCases.java:173:201"
    --8<-- "modules/31-redis/src/main/java/lab/redis/usecases/RedisUseCases.java:214:220"
    ```

### Choosing Redis rather than simply adding Redis

| Requirement | Starting point | Why |
|---|---|---|
| Very fast access inside one JVM; replica differences acceptable | Caffeine | Avoid network and serialization costs. |
| Shared low-latency state with TTLs or specialized data structures | Redis | Reuse state across replicas and perform suitable operations at the data store. |
| Durable business facts, constraints, joins, or atomic updates with existing business data | PostgreSQL or the authoritative database | Keep correctness and recovery in one transactional boundary. |
| Retained asynchronous delivery, replay, or complex routing | Evaluate Streams against Kafka/RabbitMQ requirements | Delivery, retention, recovery, and operational needs decide the tool—not the fact that Redis is already deployed. |

Keep disposable cache entries separate from correctness-sensitive state through an appropriate
deployment and memory policy. A cache's eviction policy can be acceptable for product copies
but disastrous for session records, deduplication markers, or pending work. Logical Redis
databases alone do not isolate memory/eviction policy; plan instance-level isolation where needed.

## 6. Redis Eviction Policies (`maxmemory-policy`)

When Redis memory consumption reaches the configured `maxmemory` limit, Redis reclaims memory according to its eviction policy:

| Policy | Eviction Target | Behavior / Best Fit |
|---|---|---|
| `noeviction` | None | Returns OOM error on mutating commands. Default in standalone Redis; protects against data loss. |
| `allkeys-lru` | All keys | Evicts least-recently-used keys regardless of TTL. **Recommended for pure cache deployments.** |
| `volatile-lru` | Expiring keys | Evicts least-recently-used keys only among keys configured with a TTL. |
| `allkeys-lfu` | All keys | Evicts least-frequently-used keys using a logarithmic frequency counter. Ideal when popularity varies. |
| `volatile-lfu` | Expiring keys | Evicts least-frequently-used keys only among keys with an expiration set. |
| `volatile-ttl` | Expiring keys | Evicts keys with the shortest remaining TTL first. |


## Redis Performance Engineering

Redis latency is dominated by the **network round trip**, the **serialized event loop**, and
**memory behavior** — not by command logic. Performance work means attacking those three.
For the forensic side (`SLOWLOG`, `--bigkeys`, INFO triage), see
[Redis in Production](production.md).

### 1. Throughput: kill round trips, not commands

Per-command latency ≈ RTT + server execution (~tens of microseconds for common operations).
With a 0.5 ms RTT, 2,000 serial commands cost ≥1 second regardless of how fast Redis is.

| Technique | What it buys | Caveat |
|---|---|---|
| **Pipelining** (`executePipelined`) | N commands share round trips; replies stream back together | Buffers replies client-side — don't pipeline unbounded batches. **Not atomic**: other clients' commands still interleave on the server. |
| **Batch commands** (`MGET`/`MSET`, `HMSET`, variadic `SADD`) | One command, one RTT, one lock window | Large `MGET` responses still pay serialization + network transfer cost. |
| **Lua scripts** | Multi-step logic executes server-side in one round trip | Blocks the event loop while running — keep scripts short and bounded. |
| **`UNLINK` vs `DEL`** | Reclaims large keys off the event loop (async free) | Only defers reclaim cost; the memory budget is unchanged. |

### 2. Memory efficiency: encodings and overhead

Redis stores small collections on compact encodings and upgrades past configured thresholds:

| Type | Compact encoding | Upgrades to | Controlling config |
|---|---|---|---|
| Hash | `listpack` | `hashtable` | `hash-max-listpack-entries` (128), `hash-max-listpack-value` (64) |
| List | `listpack` | `quicklist` of listpacks | `list-max-listpack-size` |
| Set (all ints) | `intset` | `hashtable` | `set-max-intset-entries` (512) |
| Sorted set | `listpack` | `skiplist` | `zset-max-listpack-entries` (128) |
| String | `int` / `embstr` (≤44 bytes) | `raw` | fixed boundary |

**Why it matters in interviews:** a "one field per hash" design or hash values over the
listpack threshold silently flips encodings and can multiply per-entry memory. Also:

- **Key name length is real overhead** — a 40-byte prefix on 100M keys is ~4 GB before values.
- **`mem_fragmentation_ratio` > 1.5** means allocator churn; `activedefrag yes` can reclaim.
- Expired-but-unreclaimed keys still consume memory until the expire cycle runs.

### 3. Slow commands block everyone

Command execution is serialized: one 100 ms command stalls *every* client's next command.

| Hazard | Safe replacement |
|---|---|
| `KEYS pattern` (O(N) keyspace scan) | `SCAN` with bounded `COUNT` batches |
| `SMEMBERS`/`HGETALL`/`ZRANGE 0 -1` on large collections | `SSCAN`/`HSCAN`/paged `ZRANGE` |
| `DEL` on a large key | `UNLINK` |
| Long Lua script or multi-key transaction | Short bounded script; hash-tag keys for slot locality |

### 4. Hot keys

A single key's load concentrates on one slot — one node's event loop, one network path.
Mitigations: **key splitting** (`hot:k:{0..15}` with read fan-in), **client-side caching**
(RESP3 tracking or a bounded L1), **read replicas** for hot read traffic, and **sharded
counters** (`INCR` per shard, sum on read) instead of one global counter.

### 5. Tail latency causes (p99, not averages)

| Cause | Mechanism | Mitigation |
|---|---|---|
| `BGSAVE`/AOF-rewrite fork | Copy-On-Write duplicates modified pages; the fork itself stalls the loop on large heaps | Keep heap small; snapshot on replicas; spread writes during fork |
| Mass expiry | A TTL storm runs the active-expire cycle synchronously | Jitter TTLs; watch `expired_keys` rate |
| Eviction pressure | `maxmemory-policy` eviction runs inside the write path | Headroom below `maxmemory`; sized payloads |
| Blocking ops | `BLPOP`-type waits and long scripts hold the loop | Bounded timeouts; short scripts |
| Transparent Huge Pages | THP defrag stalls during COW | Set THP to `never` on Redis hosts |
| Large payloads | Serialization + TCP transfer dominate | Compress/paginate big values; avoid 100KB+ strings |

The runnable **Q31** example measures serial vs pipelined throughput; **Q32** shows
`OBJECT ENCODING` flipping across thresholds; **Q33** is an INFO/SLOWLOG triage script.
See [Redis questions](questions.md#senior-engineering-production) for the interview angle.
The [slow Redis operations review exercise](code-review.md#slow-redis-operations) puts all
five hazards into one broken service with a production-grade fix in `SessionOps`.

## Internals

### 1. Redis Single-Threaded Event Loop (Reactor Pattern)

A common question is why Redis delivers >100,000 operations per second despite executing commands on a single main execution thread:

```mermaid
flowchart TD
    subgraph "OS Kernel Network Layer"
        Socket1["Client Socket 1 (Connected)"]
        Socket2["Client Socket 2 (Read Ready)"]
        Socket3["Client Socket 3 (Write Ready)"]
    end

    Multiplexer["I/O Multiplexer (epoll / kqueue / select)"]

    subgraph "Redis Server Process"
        EventLoop["Non-Blocking Event Loop (ae.c)"]
        FileEventHandler["File Event Dispatcher"]
        CommandHandler["Main Command Processor (Single Thread)<br/>- String, Hash, ZSet mutations in RAM<br/>- Command-specific time complexity<br/>- Zero thread context-switching"]
    end

    Socket1 --> Multiplexer
    Socket2 --> Multiplexer
    Socket3 --> Multiplexer
    Multiplexer --> EventLoop
    EventLoop --> FileEventHandler
    FileEventHandler --> CommandHandler
```

#### Why Redis is Fast
1. **In-Memory Storage**: All primary data resides directly in physical RAM. Memory access latency is measured in tens of nanoseconds, bypassing mechanical or SSD storage bottlenecks.
2. **Non-Blocking I/O Multiplexing**: Redis uses OS primitives (`epoll` on Linux, `kqueue` on macOS) to monitor thousands of client socket connections concurrently without spawning dedicated operating system threads.
3. **Zero Lock Contention**: Because core commands execute sequentially on a single thread, data structure mutations require zero mutex locks, condition variables, or synchronized blocks, eliminating lock contention and thread context-switching overhead.
4. **I/O Threading (Redis 6.0+)**: Depending on Redis version and configuration, network I/O and read parsing can use background threads. Ordinary command execution remains primarily serialized on the main thread. Many common key lookups are O(1), but collection operations and scripts can take longer and block other commands; check each command's complexity and bound payload sizes.

---

### 2. Client Driver Architecture: Lettuce vs Jedis

```mermaid
flowchart LR
    subgraph "Jedis Driver Architecture"
        J_T1["Thread 1"] -->|Acquire| J_Pool["Jedis Connection Pool"]
        J_T2["Thread 2"] -->|Acquire| J_Pool
        J_Pool -->|Dedicated Socket 1| S1["Redis Node"]
        J_Pool -->|Dedicated Socket 2| S2["Redis Node"]
    end

    subgraph "Lettuce Driver Architecture"
        L_T1["Thread 1"] -->|Non-blocking Channel| Netty["Netty EventLoop (Pipelined Multiplexing)"]
        L_T2["Thread 2"] -->|Non-blocking Channel| Netty
        L_T3["Thread N"] -->|Non-blocking Channel| Netty
        Netty -->|Single Shared Socket| SharedSocket["Redis Node"]
    end
```

#### Lettuce (Spring Boot Default)
- Built on **Netty** asynchronous event-driven I/O.
- Shares a single, thread-safe TCP connection across hundreds of concurrent threads.
- Automatically pipelines requests across the shared connection, dramatically reducing socket overhead.
- Under Java 21 Virtual Threads, virtual threads calling synchronous Lettuce methods yield cleanly without pinning carrier threads.

#### Jedis
- Synchronous, blocking client.
- Requires dedicated connection pooling (`GenericObjectPool`).
- Each concurrent worker thread must acquire a dedicated physical connection socket.
- Under high concurrent load (e.g. 10,000 virtual threads), connection pool exhaustion causes thread queuing and latency degradation.

---

### 3. Redis Cluster Hash Slot Partitioning

Redis Cluster implements shared-nothing horizontal sharding using **16,384 logical Hash Slots**:

$$\text{Hash Slot} = \text{CRC16}(\text{key}) \pmod{16384}$$

```mermaid
flowchart TD
    Key["Key: {user:101}:orders"]
    Extractor["Extract Hash Tag: 'user:101'"]
    HashAlgo["CRC16('user:101') % 16384"]
    SlotNode["Slot 7421 -> Redis Node 2"]

    Key --> Extractor
    Extractor --> HashAlgo
    HashAlgo --> SlotNode
```

#### Hash Tags (`{...}`)
- Multi-key transactions and Lua scripts require their keys to reside in the **same hash slot**, not merely on the same node. Multi-key commands generally have the same constraint unless documented otherwise.
- Pipelining is not an atomic multi-key operation. Cluster-aware clients can group and route independent pipelined commands across nodes; support and result ordering depend on the client.
- Wrapping a substring in braces `{...}` forces Redis to compute the hash slot using **only the text inside the braces**.
- Example: `{user:101}:profile` and `{user:101}:orders` hash to the exact same slot, allowing atomic multi-key transactions across them without triggering `CROSSSLOT Keys in request don't hash to the same slot`.

---

### 4. Distributed Lock Consensus: Redlock & Fencing Tokens

The naive distributed lock (`SET key value NX PX`) is safe for soft concurrency control, but in safety-critical systems, process pauses create split-brain hazards:

```mermaid
sequenceDiagram
    autonumber
    participant ClientA as Worker A
    participant Redis as Redis Lock Store
    participant DB as Storage / Database
    participant ClientB as Worker B

    ClientA->>Redis: SET lock:res A NX PX 5000 (Acquired)
    ClientA->>ClientA: Long JVM GC Pause (7000ms)
    Note over Redis: 5000ms elapsed: Lock expires!
    ClientB->>Redis: SET lock:res B NX PX 5000 (Acquired)
    ClientB->>DB: Write Data (Token 1)
    ClientA->>ClientA: GC Pause ends
    ClientA->>DB: Overwrite Data! (Split-Brain Hazard!)
```

#### The Solution: Fencing Tokens
To prevent a paused worker from executing writes after its lease has expired, the lock manager issues a **monotonically increasing fencing token** (e.g. token 31, 32, 33). The primary storage layer rejects any write that presents a token lower than the highest token previously committed.

---

## Related

- [Caching concepts](../caching/concepts.md)
- [Questions](questions.md)
- [Code review](code-review.md)
- [Exercises](exercises.md)
