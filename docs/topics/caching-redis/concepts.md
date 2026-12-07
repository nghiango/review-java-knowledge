# Caching and Redis Concepts

Core caching principles, architectural access patterns, Spring Cache semantics, and Redis primitives.

---

## 1. Caching Architectural Patterns

A read pattern answers **who loads a missing value**. A write pattern answers **who
persists a change and when the caller gets a success response**. You can combine read-through
with write-through or write-behind.

| Pattern | Read path | Write path | What the caller can expect | Main trade-off |
|---|---|---|---|---|
| **Cache-aside** | App reads cache; on a miss the application (or its cache interceptor) reads the database and populates the cache. | App writes to the database, then evicts or refreshes the cache entry. | An eligible successful read can populate the cache. | Invalidation can fail or race with a cache fill. Cache failure falls back to the database only if configured. |
| **Read-through** | App reads cache; on a miss a loader configured on the cache or cache facade fetches from the database and populates the entry. | Not defined — delegated to the write strategy you pair it with (see below). | The caller reads via a single cache entry point. | Loader latency and errors become part of the read path. |
| **Write-through** | App reads cache; on a miss the cache loads from the database (typically paired with read-through). | App writes to the cache-facing API, which synchronously writes to the backing store and updates the cache before acknowledging. | A successful return follows a successful database write. | Database latency is on the request path, and cache publication is a separate effect. |
| **Write-behind** | App reads cache (typically paired with read-through). | App writes to the cache-facing API, which records the new value and buffers the write; a worker persists it to the database later. | A successful return means accepted for persistence, which can still be pending. | Requires a durability policy, retry and deduplication, and monitoring for lag. |

### When and why to use each caching pattern

| Pattern | Choose it when | Why it fits | Reconsider when |
|---|---|---|---|
| **Cache-aside** | Reads are frequent, the database owns the data, and the application controls writes. Example: product details or customer preferences. | Cache only what gets requested. Write to the database and evict the old entry so a later read reloads it. This is a practical starting point for Spring Cache with Redis. | A stale read would cause an incorrect business decision, or multiple writers cannot reliably invalidate the same key. |
| **Read-through** | Several callers need the same lookup and should share one loading policy. Example: multiple features reading the same product catalog. | A cache loader or facade owns the database lookup, so callers use one read API on hits and misses. Choose a write strategy separately. | Different callers need different freshness or fallback rules, or the loader cannot meet the latency budget during misses. |
| **Write-through** | A successful update must mean the database has committed and the cache was refreshed, and callers can wait for both operations. Example: an admin updates a product that is frequently read immediately afterward. | The cache-facing API owns the save-and-publish sequence. A later cached read can see the new value without a database round trip. | Most written keys are rarely read, writes must be fast, or concurrent publishers could overwrite newer values. A database commit and Redis update still have separate failure modes. |
| **Write-behind** | The caller can accept “queued for persistence,” and delayed database updates are acceptable. Example: a rebuildable popularity counter. | A worker can smooth bursts and, where the data model permits it, batch or combine writes. | The response must confirm a durable database commit, as with checkout stock or payments. A buffered design needs replay, deduplication, backlog monitoring, and an explicit durability policy. |

Start with the business requirement. If callers must see the latest price at checkout,
verify it in the authoritative transaction. The cached price can still serve the product page.
A local cache helps when one JVM can own the entries or brief differences between replicas are
acceptable. Use a shared Redis cache when replicas need to reuse the same value or coordinate
refreshes. The deployment choice and the read/write pattern are independent.

### Why these trade-offs exist

Suppose a product costs **$30** and a seller changes the price to **$50**.

#### Cache-aside

A reader can fetch the old price just before the database update, then put that
old price back after the writer clears the cache. A short TTL limits how long the
stale entry sticks around. A Redis outage needs an explicit database fallback.

```mermaid
flowchart LR
    A["Reader fetches $30 from database"] --> B["Writer saves $50 and clears cache"]
    B --> C["Reader puts $30 back into cache"]
    C --> D["Next cache hit returns $30"]
```

#### Read-through

This read starts before the price changes. A cache hit returns immediately. On a
miss, the reader has to wait for the loader's database query.

```mermaid
flowchart LR
    A["Read price"] --> B{"Price in cache?"}
    B -->|"Yes"| C["Return cached price"]
    B -->|"No"| D["Loader fetches $30 from database"]
    D --> E["Cache $30 and return it"]
```

#### Write-through

The caller waits for both writes. If the cache update fails, the database may
already contain $50. Check the saved price before retrying.

```mermaid
flowchart LR
    A["Request price change to $50"] --> B["Save $50 in database"]
    B --> C["Update cache to $50"]
    C -->|"Success"| D["Reply to caller"]
    C -->|"Failure"| E["Caller sees an error; database holds $50"]
```

#### Write-behind

The caller hears back before the database changes. The queued update needs to
survive a restart, and the worker needs to handle being given the same update twice.

```mermaid
flowchart LR
    A["Request price change to $50"] --> B["Redis queues update and caches $50"]
    B --> C["Reply to caller"]
    B -->|"Worker processes the queued change"| D["Save $50 in database"]
```

#### Normal read and write flows

The diagrams above explain the trade-offs. These flowcharts show the usual path,
including who handles a cache miss and when the caller gets a response.

##### Read flow

```mermaid
flowchart TD
    Start["Caller requests a product"] --> Pattern{"Who owns the lookup?"}
    Pattern -->|"Cache-aside"| Aside["Application or Spring interceptor checks cache"]
    Pattern -->|"Read-through"| Through["Cache facade checks cache"]
    Aside --> AHit{"Cache hit?"}
    Through --> THit{"Cache hit?"}
    AHit -->|"Yes"| Return["Return product"]
    THit -->|"Yes"| Return
    AHit -->|"No"| AppLoad["Application method reads database"]
    THit -->|"No"| CacheLoad["Configured loader reads database"]
    AppLoad --> Store["Cache the product if found"]
    CacheLoad --> Store
    Store --> Result["Return product or report it missing"]
```

##### Write flow

```mermaid
flowchart TD
    Start["Caller changes price to $50"] --> Pattern{"Which write pattern?"}
    Pattern -->|"Cache-aside"| ASave["Application commits $50 in database"]
    ASave --> Evict["Evict cached price"]
    Evict --> AReply["Reply to caller"]
    Pattern -->|"Write-through"| TSave["Cache facade commits $50 in database"]
    TSave --> Publish["Cache the new price"]
    Publish --> TReply["Reply to caller"]
    Pattern -->|"Write-behind"| Queue["Redis queues update and caches $50"]
    Queue --> BReply["Reply that the update was accepted"]
    Queue -->|"Background worker"| BSave["Commit $50 in database"]
    BSave --> Ack["Acknowledge queued entry"]
```

Read-through can be paired with any suitable write strategy. In the write-behind branch,
the response and the worker run independently after Redis accepts the update.

### Spring examples by deployment model

| Pattern | Single JVM | Distributed system |
|---|---|---|
| Cache-aside | [Spring Cache with Caffeine](#single-jvm-caffeine-cache-manager). Each process owns its entries. | [Spring Cache with Redis](#distributed-system-redis-cache-manager). Replicas share the entries. |
| Read-through | [Caffeine loader](#single-jvm-caffeine-loader) fills the in-process cache. | [Spring cache facade](#distributed-system-read-through-with-redis) fills Redis on a miss. |
| Write-through | [Caffeine facade](#single-jvm-synchronous-caffeine-facade) commits before updating the local cache. | [Redis facade](#distributed-system-write-through-with-redis) commits before publishing to the shared cache. |
| Write-behind | [In-memory queue](#single-jvm-caffeine-and-an-in-memory-queue) buffers changes in one process. | [Redis Streams](#distributed-system-redis-cache-and-redis-streams) buffers changes for a worker. |

Start with the Single JVM example to see the pattern. Then compare its distributed version
and trace what happens if a second replica makes the same request or the writer restarts.

### Wire the Spring beans

Import one of these configurations into your Spring application. Both register the existing
cache-aside service and expose the other three patterns as injectable beans. The table above
leads to each implementation. The configurations are for comparing the patterns side by side.
In an application, wire the strategy you intend to use for each dataset.

=== "Single JVM"

    Provide a `ProductRepository`, its `PlatformTransactionManager`, and a
    `Consumer<LocalWriteBehindPrices.PriceUpdate>` that commits the queued price update.
    Scheduling is enabled in this JVM.

    ```java
    --8<-- "modules/13-caching-redis/src/examples/java/lab/cachingredis/patterns/SingleJvmPatternConfiguration.java"
    ```

=== "Distributed system"

    Provide a `ProductRepository`, its `PlatformTransactionManager`, a
    `RedisConnectionFactory`, and a transactional `WriteBehindPrices.PriceSink`.
    Import this wiring on application replicas. Enable Spring scheduling on only the
    designated writer instance for this example. It uses one stable Redis consumer name.

    ```java
    --8<-- "modules/13-caching-redis/src/examples/java/lab/cachingredis/patterns/DistributedPatternConfiguration.java"
    ```

Inject the bean you want into a controller or service and call it through Spring:

| Pattern | Single-JVM call | Distributed call |
|---|---|---|
| Cache-aside | `SafeProductService.getProduct(1L)`, then `updatePrice(1L, price)` for a write | Same service calls with the Redis cache manager |
| Read-through | `ReadThroughProducts.find(1L)` | `RedisReadThroughProducts.find(1L)` |
| Write-through | `WriteThroughProducts.put(product)` | `RedisWriteThroughProducts.put(product)` |
| Write-behind | `LocalWriteBehindPrices.put(1L, price)` returns an update ID | `WriteBehindPrices.put(1L, price)` returns a stream entry ID |

### Redis configuration shared by the product examples

Import this configuration in a Spring application that supplies a `RedisConnectionFactory`
and the product repository. The three product caches use distinct names, a five-minute TTL,
and JSON serialization for `Product` values. The configuration limits cache creation to
those names. Use a namespace prefix per application or environment if you share a Redis
deployment. Configure bounded connection and command timeouts on the client.

```java
--8<-- "modules/13-caching-redis/src/main/java/lab/cachingredis/patterns/RedisProductCacheConfig.java"
```

The examples treat each cache name as a separate demonstration. For a real product
workload, choose one strategy or design invalidation across every cache that reads the
same data. The lab's `ProductRepository` is an in-memory stand-in. For transactional writes,
use a database-backed repository and its transaction manager.
[Spring Data Redis cache configuration](https://docs.spring.io/spring-data/redis/reference/redis/redis-cache.html)

### Spring example — Cache-aside with Spring Cache

The same service works with either cache manager. Call it through its Spring proxy.
On a cache miss, the interceptor runs `getProduct`, then caches the result if
the `unless` expression allows it. A successful price update evicts the existing entry.
Eviction after method success and eviction after database commit can occur at different
times. When the write joins a larger transaction, use a transaction-aware cache setup or
an explicit post-commit action.

```java
--8<-- "modules/13-caching-redis/src/main/java/lab/cachingredis/stalecache/SafeProductService.java"
```

#### Single JVM — Caffeine cache manager

Import this configuration for a local cache. Entries stay in the JVM and are cleared on
restart. Each application replica would have its own entries and invalidate them independently.

```java
--8<-- "modules/13-caching-redis/src/main/java/lab/cachingredis/patterns/LocalProductCacheConfig.java"
```

#### Distributed system — Redis cache manager

Import the Redis configuration above in place of the Caffeine configuration. Product ID 1
uses the Redis key `products::1` with the default prefix. An eviction is visible to other
replicas using the same cache. All replicas still need to respect the same write and
invalidation rules.

### Spring example — Read-through

#### Single JVM — Caffeine loader

Register this class as a Spring bean, supplying the lab's `ProductRepository`. The caller
uses `find`. Caffeine's `LoadingCache` holds the loader and fetches from the repository when
there is no cache entry. A missing product returns `null` and leaves the cache unpopulated.
This cache is local to each process.

```java
--8<-- "modules/13-caching-redis/src/main/java/lab/cachingredis/patterns/ReadThroughProducts.java"
```

#### Distributed system — Read-through with Redis

Register `RedisReadThroughProducts` as a Spring bean using the configured
`RedisCacheManager`. The caller invokes `find`, and Spring's `Cache.get(key, loader)` loads
through the repository on a Redis miss. A miss for an unknown product raises an error and
leaves the key unpopulated. Redis stores the result for other application instances. The
loader runs in the application process, and the default Redis cache writer does not
guarantee that concurrent misses across replicas coalesce into one database read.

```java
--8<-- "modules/13-caching-redis/src/main/java/lab/cachingredis/patterns/RedisReadThroughProducts.java"
```

### Spring example — Write-through

#### Single JVM — Synchronous Caffeine facade

Register the facade as a Spring bean with a database-backed repository and its transaction
manager. Callers write through `put`. The facade commits in its own Spring transaction,
updates its local Caffeine entry, and then returns. A failed commit throws before cache
publication. The example serializes facade operations within one process. External writers,
other app replicas, and failures between database commit and cache update still need an
invalidation and repair strategy. The independent transaction can commit even if an outer
transaction rolls back, so use this boundary only when independent commits fit the operation.

```java
--8<-- "modules/13-caching-redis/src/main/java/lab/cachingredis/patterns/WriteThroughProducts.java"
```

#### Distributed system — Write-through with Redis

Register `RedisWriteThroughProducts` as a bean with the product cache manager and the
database transaction manager. Callers write via `put` and read via `find`. With the
immediate cache manager shown above, a successful `put` means the database transaction
has committed and Redis has accepted the cache write, so subsequent `find` calls hit
Redis without querying the database. The cache-facing facade owns this sequence. A plain
Redis `SET` cannot persist to your database.

```java
--8<-- "modules/13-caching-redis/src/main/java/lab/cachingredis/patterns/RedisWriteThroughProducts.java"
```

If Redis fails after the commit, the database write can already be durable even though
the call fails. Reconcile the outcome before retrying a mutation. Concurrent writers on
different replicas can also publish an older value after a newer commit. Use a
version-aware publication strategy or prefer post-commit eviction when that trade-off
fits. Unlike the local facade, this example has no process-wide lock, which would not
coordinate replicas anyway.

### Spring example — Write-behind

#### Single JVM — Caffeine and an in-memory queue

Register the facade as a bean, enable Spring scheduling, and supply a database writer that
returns after committing the update. It should record the update ID in the same transaction
as the price change so retrying an uncertain outcome can be safe. The request publishes the
cached price and adds the write to a bounded in-memory queue. The scheduled worker removes
an entry only after the writer returns successfully. If the queue is full, the request fails
before changing the cached price.

```java
--8<-- "modules/13-caching-redis/src/main/java/lab/cachingredis/patterns/LocalWriteBehindPrices.java"
```

Use this version only when losing pending changes on a process restart is acceptable.
Each JVM has its own cache and queue, so replicas have neither a shared backlog nor shared
ordering. A failed entry waits at the front of the queue for the next scheduled attempt.

#### Distributed system — Redis cache and Redis Streams

A price update appends to a Redis Stream and publishes a short-lived cache value in one
Redis script. The method returns the stream entry ID when Redis accepts it. A scheduled
writer applies each update, then acknowledges the stream entry after the database commit.
If the process fails after the commit and before acknowledgment, the entry can be delivered
again. The database sink deduplicates using the stream entry ID.

```mermaid
sequenceDiagram
    participant App as Application
    participant Redis as Redis cache and stream
    participant Worker as Spring scheduled writer
    participant DB as Database
    App->>Redis: Append write and publish cached value
    Redis-->>App: Accepted with stream ID
    Worker->>Redis: Read pending or new entries
    Worker->>DB: Commit update and deduplication marker
    DB-->>Worker: Committed
    Worker->>Redis: Acknowledge stream entry
```

```java
--8<-- "modules/13-caching-redis/src/main/java/lab/cachingredis/patterns/WriteBehindPrices.java"
```

Register the writer as a bean and enable scheduling; `@PostConstruct` (`ensureConsumerGroup`)
idempotently provisions the consumer group with `MKSTREAM` from offset `0-0`. Use a Redis
client with bounded command timeouts. Supply a `PriceSink` whose database transaction
commits the price and deduplication marker together. Run one active writer with the stable
consumer name shown here so it can resume its pending entries after restart. Multiple
writers need explicit pending-entry recovery and ordering rules. The matching
`{price-writes}` hash tags keep both script keys in the same Redis Cluster slot (at the
cost of pinning all price-write stream traffic to one slot unless sharded by key prefix).

Treat Redis persistence, replication, key eviction, and backlog retention as part of
the acceptance guarantee. Stream acknowledgment removes an entry from the group's
pending list. It does not delete the stream record, so the Lua script bounds stream memory
with `MAXLEN ~ 10000`. If the backlog exceeds that limit, trimming can remove work the
worker has yet to persist. For loss-sensitive writes, use retention that accounts for
consumer progress and apply backpressure before the backlog grows too large. Monitor pending age. A cached price
can expire before the worker catches up, so avoid using this design for checkout prices
that require immediate durable consistency. [Spring Data Redis streams and acknowledgment](https://docs.spring.io/spring-data/redis/reference/redis/redis-streams.html)

### Pairing read-through with a write strategy

Read-through defines nothing about writes — it is a read-path contract only. The write
strategy is a separate, independent choice:

| Pairing | How writes work | Trade-off |
|---|---|---|
| **Read-through + write-through** | Callers write through the cache-facing API, which synchronously persists to the database. | Centralizes save-and-publish logic, but does not make database commit and cache publication atomic. Concurrent writers or fills can publish stale values unless ordering is enforced. Write latency includes the database write. |
| **Read-through + write-behind** | Writes are buffered and flushed asynchronously. | Highest write throughput. A durability gap exists until the worker commits; other database readers see stale data in that window. |
| **Read-through + write-around** | Callers write directly to the database, bypassing the cache. | Simple and avoids polluting the cache with write-once-read-never data. The cache entry is stale until it expires or is reloaded, and the next read pays a miss. |
| **Read-through + database write + invalidate** | Callers write directly to the database, then evict the cache entry. | The next read misses and the loader repopulates. A lost eviction leaves stale data until TTL expiry — the same race window as cache-aside. |

Read and write patterns are orthogonal axes: the read axis decides **who loads on a miss**
(application in cache-aside, loader in read-through); the write axis decides **how writes
reach the database and how the cache stays coherent**. "Cache-aside" in practice names a
combination — application-managed loads plus write-to-database-then-evict.

Read-through centralizes **loading policy**, not consistency guarantees. Even when every
writer uses the same facade, database commit and cache publication remain separate effects:
writer A can commit version 1, writer B can commit and cache version 2, and then writer A
can publish version 1. In-flight cache fills can race with writes too. Define ordering,
version-aware publication, and repair after publication failures separately. Write-behind
also has intentional database lag; a common entry point does not remove it.

Enumerate every writer (service replicas, batch jobs, manual SQL). Writers that bypass the
facade need coordinated invalidation or another freshness policy. Choose the pairing from
those constraints rather than assuming read-through makes cached values current.

---

## 2. Local In-Memory vs Distributed Caching

```mermaid
flowchart LR
    subgraph "Application Node 1"
        L1_1["Caffeine L1 Cache<br/>In-Process JVM Heap<br/>&lt; 100ns latency"]
    end
    subgraph "Application Node 2"
        L1_2["Caffeine L1 Cache<br/>In-Process JVM Heap<br/>&lt; 100ns latency"]
    end
    subgraph "Shared Distributed Layer"
        Redis["Redis Cluster (L2)<br/>Out-of-Process In-Memory<br/>~0.5 - 2ms network latency"]
    end

    L1_1 -->|Read L2 on L1 miss| Redis
    L1_2 -->|Read L2 on L1 miss| Redis
```

L1 invalidation is **application-managed**, not automatic: clearing Redis does not clear
Caffeine on every replica. Use an explicit invalidation mechanism, or accept a bounded
staleness window through local TTLs. The latency figures are illustrative, not guarantees.

### Caffeine (Local In-Process)
- **Advantages:** Sub-microsecond access times; no network roundtrip; no data serialization/deserialization overhead; zero external infrastructure dependencies.
- **Disadvantages:** Bounded by JVM heap memory; GC pressure on huge caches; data lost on application restart; cache state diverges across horizontal application replicas without a distributed coordination bus.

### Redis (Distributed Out-of-Process)
- **Advantages:** Centralized state shared across hundreds of microservice instances; survives application node restarts; advanced data structures (Sorted Sets, Hashes, Bitmaps, Streams); atomic operations via Lua scripts.
- **Disadvantages:** Network latency (~0.5–2ms); socket network I/O serialization costs; operational cluster management and high availability failover.

---

## 3. Spring Cache Abstraction

Spring Framework decouples caching operations from specific store implementations through annotations and the `CacheManager` SPI:

```java
--8<-- "modules/13-caching-redis/src/examples/java/lab/cachingredis/questions/Q03SpringCacheAnnotations.java"
```

---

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

## 5. Cache Failure Modes: Stampede, Penetration, Avalanche

### Choose the mitigation by the shape of the misses

| What you observe | Use | Why |
|---|---|---|
| Many requests miss **one hot key** at the same time | One in-flight load per key in each JVM, plus a shared refresh lease if multiple replicas share Redis. For a scheduled spike, warm the hottest keys first. | Waiting callers can reuse the same refresh instead of starting duplicate database queries. |
| Requests repeatedly ask for **the same missing ID** | A short-lived negative cache entry after a confirmed database miss. | Redis remembers that the ID was checked. Keep the TTL short when rows can be created soon, and evict the miss after creation commits when readers need immediate visibility. |
| Requests ask for **many different missing IDs** | Validate IDs and rate-limit callers. Consider a maintained membership filter when you have a reliable way to keep it current. | Each new ID misses a negative cache. Filtering or limiting these requests reduces database work and cache churn. |
| **Many keys expire together** | Jitter the TTLs independently when writing entries. | Expirations spread out, so fewer keys need database reads at the same instant. |
| Redis is flushed or unavailable and the app can fall back | Bound database concurrency and rewarm gradually. Reject excess requests when capacity is exhausted. | Jitter cannot stagger a cache-wide loss. A capacity limit keeps fallback traffic within the database's budget. |

### 1. Cache Stampede (Thundering Herd)
- **Problem:** When a hot, high-traffic key expires, hundreds of concurrent requests encounter a cache miss at the exact same moment. All threads bypass the cache and simultaneously query the database, causing DB CPU saturation and connection exhaustion.
- **Remediation:** Single-flight locking (distributed mutex via `SET lock:key token NX PX 5000`) or Probabilistic Early Expiration (XFetch algorithm).

#### Spring example — L1 Caffeine and L2 Redis for one hot product

Suppose hundreds of requests for product 42 arrive across two replicas. Each replica
checks its own **L1 Caffeine cache**. On a local miss, Caffeine runs one concurrent load
for this key in that JVM. The load checks **L2 Redis**. If Redis also misses, only the
replica that wins the Redis refresh lease queries the database. The other replica waits
briefly for the published value and then fills its own L1.

```mermaid
sequenceDiagram
    participant A as Replica A and L1
    participant B as Replica B and L1
    participant R as Shared Redis L2
    participant DB as Database
    A->>R: L1 miss and L2 miss
    B->>R: L1 miss and L2 miss
    A->>R: Acquire refresh lease
    R-->>A: Granted
    B->>R: Try refresh lease
    R-->>B: Held by A
    A->>DB: Load product 42
    DB-->>A: Product
    A->>R: Publish product and release lease
    B->>R: Check for published value
    R-->>B: Product
    Note over A,B: Each replica stores the product in its own L1
```

Import this configuration and supply a `StringRedisTemplate`, `ProductRepository`, and
`ObjectMapper`. Inject `TwoTierProductCache` and call `find(42L)` from the read path.

```java
--8<-- "modules/13-caching-redis/src/examples/java/lab/cachingredis/patterns/TwoTierProductCacheConfiguration.java"
```

```java
--8<-- "modules/13-caching-redis/src/examples/java/lab/cachingredis/patterns/TwoTierProductCache.java"
```

The example uses a two-second local TTL and a 30-second Redis TTL. The local cache
absorbs repeat reads, and the lease protects the database when both tiers miss.
Callers without the lease poll Redis briefly and can receive a temporary failure
instead of opening more database requests. In an HTTP API, map that failure to
`503 Service Unavailable` and use bounded retries with backoff. Configure command and
database timeouts, and choose the lease and wait budget from measured latency.

If a loader fails, its lease expires. If a slow loader loses its lease, the publish
script checks the token and refuses to overwrite a newer fill. The lease reduces
duplicate loads during normal operation. It cannot guarantee only one database query
during long pauses or Redis failover. For mutable data, define L2 invalidation and how
each replica clears L1 or tolerates its remaining TTL. This example is for hot reads
of existing products. Caching missing IDs is a separate policy.
[Redis lease and ownership checks](https://redis.io/docs/latest/develop/clients/patterns/distributed-locks/)

#### Worked flash-sale example — 1,000 reads of the same product

Assume ten app replicas receive 1,000 reads of product 1 within one second. Redis already
has the product, and all local caches start empty. With **Redis only**, every request hits
Redis, so Redis receives 1,000 value lookups. With **Caffeine + Redis**, each replica loads
once from Redis and then serves the rest from Caffeine. If all ten replicas receive
traffic and none of the entries expires or is evicted, that is ten Redis value lookups
and zero database reads in either version.

| What happens | Redis only | Caffeine + Redis |
|---|---|---|
| Redis is warm | Every request reads Redis. | The first load in each JVM reads Redis. Local hits stay in the JVM. |
| Redis is cold | The refresh lease limits database fan-out for the hot key. | Caffeine combines misses within each JVM. The shared lease coordinates across replicas. |
| A seller changes the displayed price | Redis invalidation applies to subsequent reads once the shared entry is removed, subject to in-flight refreshes. | Redis invalidation also needs L1 invalidation or a short, acceptable freshness window. |

Import this Spring configuration and inject the named `flashSaleProductRead` bean
as a `LongFunction<Product>` in the product-page handler. Call `apply(1L)` in either mode.
Activate the `flash-sale-redis-only` profile to bypass Caffeine. Both modes use the same
Redis lease and ownership-checked publish logic, so the comparison isolates the effect
of L1. The Redis-only mode uses Spring Data Redis, the same role that a Redisson-based
design would fill with its own lock coordination.

```java
--8<-- "modules/13-caching-redis/src/examples/java/lab/cachingredis/patterns/FlashSaleProductReadConfiguration.java"
```

Use the product cache for the **sale page**. Checkout must read the authoritative price
and reserve stock atomically in the database transaction. If a refresh times out,
show temporary unavailability instead of sending every waiting request to the database.
The lookup counts above follow from the example assumptions. Measure Redis commands,
database reads, and request latency during your own load test.

#### Cold flash sale — eight callers, one repository load

When both caches are empty, these are the two checks that keep a burst from turning
into eight database calls:

1. Inside one JVM, `local.get(productId, this::findViaRedis)` runs one load for the key
   while other callers wait for it.
2. Across replicas, `setIfAbsent(leaseKey, token, LEASE)` chooses the refresher.
   The winner checks Redis again before calling the repository. A caller that does not acquire the
   lease waits for a cached value and never falls back to the repository in this path.

```java
--8<-- "modules/13-caching-redis/src/examples/java/lab/cachingredis/patterns/TwoTierProductCache.java:53:84"
```

Call `FlashSaleColdCacheExample.verify(redis)` with a Spring `StringRedisTemplate`
connected to sandbox Redis. The driver starts eight callers against two independent
L1 instances that share Redis. It uses the lab's counting repository and a fresh
product key, then asserts that all eight callers get the product and the repository
was called exactly once. This checks a successful refresh within the lease and
wait budgets. If a refresh fails or the lease expires, callers can time out and
a later request can retry the refresh.

```java
--8<-- "modules/13-caching-redis/src/examples/java/lab/cachingredis/patterns/FlashSaleColdCacheExample.java"
```

#### Before the sale — warm Redis with a scheduled job

1. Get the list of featured product IDs from the sale configuration. Start with the
   hottest products and use small batches to protect the database.
2. Run **one** warm-up job shortly before launch. With the example's 30-second Redis
   TTL, a small batch might start 15 seconds before launch. Tune the lead time and
   TTL against the time needed to finish the batch and the expected opening spike.
3. Inject `FlashSaleCacheWarmer` from the flash-sale Spring configuration. From the job,
   call `warm(List.of(1L, 2L), Duration.ofSeconds(10))` to require at least ten seconds
   remaining **when the check runs**. An empty returned list means every requested Redis
   key met that threshold. Choose a threshold that covers the remaining time to launch
   and the portion of the spike you want to absorb.
4. Treat failed loads and reported IDs as a warm-up failure. An existing entry's TTL
   stays as it was on a cache hit. If it is about to expire, recheck and refill after
   expiry when there is time, or use the application's controlled refresh policy.
   Avoid deleting popular keys just to reset their TTL while live requests are using them.

```java
--8<-- "modules/13-caching-redis/src/examples/java/lab/cachingredis/patterns/FlashSaleCacheWarmer.java"
```

The job calls `findViaRedis` directly so a warm Caffeine entry cannot hide a missing
Redis key. The same refresh lease protects the database if a customer requests that
key during warm-up. Once traffic starts, each JVM fills its own Caffeine cache from
Redis. Verify that later bursts still have a working miss path and measure cache hits,
repository calls, and refresh timeouts.

### 2. Cache Penetration
- **Problem:** Incoming queries search for non-existent keys (e.g. IDs not in the database). Because the data does not exist, neither the cache nor the DB satisfies the read, causing every request to hit the database.
- **Remediation:** Cache a sentinel `NULL` object with a short TTL (e.g. 30–60 seconds), or screen requests using an in-memory Bloom filter.

#### Spring example — Cache a confirmed miss for 15 seconds

Import the Redis configuration in the next section and inject `ProtectedProductReads`.
Call `find(id)` through its Spring proxy. A missing product returns a non-null `Lookup`
whose `product` is null. Redis stores that wrapper for 15 seconds. Repeated requests
for the missing ID can return 404 without querying the repository again. If the repository
throws, the call fails and Spring leaves the key unpopulated. A successful `save` evicts
the previous entry, including a cached miss. For transactional writes, arrange eviction
after commit.

```java
--8<-- "modules/13-caching-redis/src/examples/java/lab/cachingredis/patterns/ProtectedProductReads.java"
```

This helps when the **same missing ID** is requested repeatedly. If traffic keeps
generating new IDs, validate inputs, rate-limit requests, and remember that each new
negative entry consumes Redis memory.

### 3. Cache Avalanche
- **Problem:** Thousands of keys are configured with the exact same expiration duration and expire simultaneously, or the entire Redis cluster restarts. All subsequent traffic cascades directly into the database.
- **Remediation:** Apply random TTL jitter (+/- 10–20% of base TTL) to distribute expiration timestamps evenly over time.


#### Spring example — Spread expiration and cap database load

This cache manager gives each found product a random TTL of **240–360 seconds**.
If a warm-up loads 1,000 products together, their expiry times spread across about
two minutes. Missing products keep the short TTL from the previous example. Import
this configuration with a `RedisConnectionFactory` and `ProductRepository`, then reuse
the same Spring service.

```java
--8<-- "modules/13-caching-redis/src/examples/java/lab/cachingredis/patterns/ProtectedProductCacheConfiguration.java"
```

Jitter helps when entries expire together. If Redis is flushed, all keys can still
miss at once. The semaphore in `ProtectedProductReads.find` caps concurrent
repository calls to **eight per JVM** and rejects excess misses immediately.
Map `RepositoryBusyException` to a temporary response such as HTTP 503, and size the
limit across all replicas against database capacity. If Redis is unreachable,
Spring propagates cache errors by default. If you enable database fallback, keep
that fallback behind the same capacity limit. Gradual rewarming can help restore
hit rates after recovery.
[Spring Data Redis per-entry TTL](https://docs.spring.io/spring-data/redis/reference/redis/redis-cache.html)

---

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


## Internals

Deep dive into Spring's cache proxy mechanics, Redis event loop architecture, Lettuce Netty multiplexing, and distributed lock consensus.

---

### 1. Spring CacheInterceptor & AOP Proxy Mechanics

Spring declarative caching is implemented via an AOP method interception pipeline driven by `CacheInterceptor`:

```mermaid
sequenceDiagram
    autonumber
    participant Caller
    participant Proxy as Spring AOP Proxy (CGLIB)
    participant Interceptor as CacheInterceptor
    participant CacheMgr as CacheManager (RedisCacheManager)
    participant Target as Target Business Bean
    participant Redis as Redis Server

    Caller->>Proxy: invoke getProduct(1L)
    Proxy->>Interceptor: invoke(MethodInvocation)
    Interceptor->>Interceptor: Evaluate key SpEL (#id -> 1L)
    Interceptor->>CacheMgr: getCache("products")
    CacheMgr->>Redis: GET products::1
    alt Cache Hit
        Redis-->>CacheMgr: Serialized Payload
        CacheMgr-->>Interceptor: Product(1, "Laptop", ...)
        Interceptor-->>Caller: Return Cached Object
    else Cache Miss
        Redis-->>CacheMgr: nil
        Interceptor->>Target: proceed() (Target DB Query)
        Target-->>Interceptor: Fresh Product from DB
        Interceptor->>CacheMgr: put("products::1", Product)
        CacheMgr->>Redis: SET products::1 <json> EX <ttl>
        Interceptor-->>Caller: Return Fresh Object
    end
```

#### Key Internal Classes
- `CacheAspectSupport`: Base class managing cache operation metadata, key generation, and condition evaluation.
- `CacheOperationSource`: Parses annotations (`@Cacheable`, `@CachePut`, `@CacheEvict`) into runtime `CacheOperation` definitions.
- `KeyGenerator`: Generates a key when no explicit annotation `key` expression is supplied; the default `SimpleKeyGenerator` uses method arguments. Explicit `key` SpEL expressions are evaluated by Spring's cache expression machinery instead.

---

### 2. Redis Single-Threaded Event Loop (Reactor Pattern)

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

### 3. Client Driver Architecture: Lettuce vs Jedis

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

### 4. Redis Cluster Hash Slot Partitioning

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

### 5. Distributed Lock Consensus: Redlock & Fencing Tokens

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

- [Interview Questions](questions.md) — cache pattern selection, stampede and eviction questions
- [Code Review](code-review.md) — broken caching implementations to review
- [Solutions](solutions.md) — correct cache-aside implementations with trade-offs
- [Production](production.md) — Redis memory sizing, eviction tuning and production checklist
