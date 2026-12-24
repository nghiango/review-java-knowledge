# Redis Interview Questions

Answer each question before expanding its explanation. Caching-pattern questions are on the [Caching questions](../caching/questions.md) page.

<!-- --8<-- [start:basic] -->
## Basic Concepts

### What core data structures does Redis provide, and what is the optimal use case for each?

List Redis primitives from strings to streams and identify their primary production applications.

??? question "Reveal answer"
    - **String**: Binary-safe byte sequences up to 512MB. Used for serialized JSON objects, session tokens, string values, and atomic counters (`INCR`, `DECR`).
    - **Hash**: Field-value mapping. Efficient for modeling domain entities (user profiles, shopping carts) while saving memory via internal ziplist encoding.
    - **List**: Linked list of strings. Used for message queues, task buffers, and timeline pagination (`LPUSH`, `RPOP`, `BRPOP`).
    - **Set**: Unordered collection of unique strings. Used for tagging, mutual connections, IP blocklists, and set algebra (`SADD`, `SINTER`, `SUNION`).
    - **Sorted Set (ZSet)**: Sets where each element is mapped to a floating-point score. Used for real-time leaderboards, priority queues, and sliding-window rate limiters.
    - **Bitmaps & HyperLogLog**: Bitmaps track boolean states (daily active users); HyperLogLog provides approximate unique cardinality counts using fixed 12KB memory.
    - **Streams**: Append-only log with persistent consumer groups, message IDs, and acknowledgments (`XADD`, `XREADGROUP`).

??? example "Example"
    ```java
    --8<-- "modules/31-redis/src/examples/java/lab/redis/questions/Q05RedisDataStructuresOverview.java"
    ```

---
### What serialization mechanisms are available for Redis in Spring Data Redis, and why is JDK serialization avoided?

Explain `JdkSerializationRedisSerializer`, `StringRedisSerializer`, `GenericJackson2JsonRedisSerializer`, and typed JSON serializers.

??? question "Reveal answer"
    - **`JdkSerializationRedisSerializer` (Legacy default)**: Serializes objects into Java binary format. Strongly discouraged in modern architectures:
      1. Massive binary size overhead compared to JSON.
      2. Brittle against class changes, package moves, or `serialVersionUID` mismatches.
      3. Critical security vulnerability: Deserialization of untrusted payloads enables Remote Code Execution (RCE) via gadget chains.
    - **`StringRedisSerializer`**: Encodes simple strings as UTF-8 bytes. Lightweight, human-readable, and cross-platform.
    - **`GenericJackson2JsonRedisSerializer`**: Embeds `@class` type metadata in JSON payloads for polymorphic deserialization. Can leak Java package structures and introduces deserialization vulnerability risks if typing is unconstrained.
    - **`Jackson2JsonRedisSerializer<T>`**: Serializes specific Java record/DTO types to clean, schema-less JSON without class metadata. Best practice for microservices.

??? example "Example"
    ```java
    --8<-- "modules/31-redis/src/examples/java/lab/redis/questions/Q06RedisSerializationStrategies.java"
    ```

---
### How does Redis reclaim expired keys (passive vs active expiration), and why is TTL jitter critical?

Explain Redis expiration algorithms and the danger of simultaneous key expiration.

??? question "Reveal answer"
    - **Passive Expiration (Lazy)**: When a client attempts to read a key (`GET key`), Redis checks its expiration timestamp. If expired, Redis deletes the key and returns `nil`.
    - **Active Expiration (Periodic)**: 10 times per second, Redis randomly samples 20 keys with an expiration. It deletes all expired keys found. If more than 25% of sampled keys are expired, it repeats the sampling loop immediately until the expired ratio drops below 25%.
    - **TTL Jitter**: If thousands of keys are written at the same time with identical round TTLs (e.g. 1 hour), all keys expire at the exact same second. Active expiration locks Redis CPU in sampling loops, while incoming user requests miss the cache and hammer the database (Cache Avalanche). Adding random jitter (+/- 10–20%) distributes expirations evenly across time.

??? example "Example"
    ```java
    --8<-- "modules/31-redis/src/examples/java/lab/redis/questions/Q08RedisTtlAndKeyExpiration.java"
    ```

---
<!-- --8<-- [end:basic] -->

<!-- --8<-- [start:intermediate] -->
## Intermediate Architecture

### How is an atomic distributed lock implemented in Redis using SET key value NX PX, and why is Lua required for unlocking?

Detail the two-phase lock acquisition and atomic release mechanics.

??? question "Reveal answer"
    1. **Lock Acquisition**: Must be executed in a single atomic command:
       `SET lock:resource <unique_random_token> NX PX <lease_time_ms>`
       - `NX`: Ensures the key is written only if it does not already exist (mutual exclusion).
       - `PX <ms>`: Assigns an auto-release TTL to prevent deadlocks if the lock holder crashes.
       - `<unique_random_token>`: UUID identifying the lock holder so one client cannot release another's lock.
    2. **Lock Release via Lua Script**: A non-atomic `GET` followed by `DEL` introduces a race condition: if the lock expires after `GET` but before `DEL`, another worker acquires the lock, and the delayed `DEL` deletes the new worker's lock! An atomic Lua script verifies that the token matches before deleting:
       ```lua
       if redis.call('get', KEYS[1]) == ARGV[1] then
           return redis.call('del', KEYS[1])
       else
           return 0
       end
       ```

??? example "Example"
    ```java
    --8<-- "modules/31-redis/src/examples/java/lab/redis/questions/Q13DistributedLockSetnx.java"
    ```

---
### What are the fundamental pitfalls of Redis distributed locks (GC pauses, clock drift, Redlock controversy, fencing tokens)?

Explain why simple distributed locks cannot guarantee safety in storage systems without fencing tokens.

??? question "Reveal answer"
    - **Stop-the-World GC Pauses**: Worker A acquires a lock with a 5-second lease. A JVM GC pause halts Worker A for 7 seconds. The lock expires in Redis. Worker B acquires the lock. Worker A resumes and executes its write concurrently with Worker B, violating mutual exclusion.
    - **Clock Drift**: Systems relying on wall clocks across nodes can experience premature expiration if NTP shifts local time forward.
    - **Asynchronous Replication Hazard**: Worker A acquires a lock on the master. The master crashes before replicating to its replica. The replica is promoted to master, and Worker B acquires the exact same lock.
    - **Fencing Tokens**: To guarantee safety in storage layers, the lock manager must issue a monotonically increasing fencing token (e.g. 31, 32, 33). The database rejects any write carrying a token lower than the latest committed token.

??? example "Example"
    ```java
    --8<-- "modules/31-redis/src/examples/java/lab/redis/questions/Q14DistributedLockPitfalls.java"
    ```

---
### How does Redis Client-Side Caching (RESP3 tracking & invalidation messages) work?

Explain how server-assisted client-side caching delivers in-memory read speeds while maintaining cache consistency.

??? question "Reveal answer"
    Redis 6+ RESP3 introduced **Server-Assisted Client-Side Caching**, allowing application nodes to store cache entries directly in local JVM memory while delegating invalidation tracking to the Redis cluster.
    
    - **Default (Stateful) Mode**: The Redis server records the keys requested by each client connection in an internal tracking table. When any client modifies a tracked key (`SET`, `DEL`), the server pushes an out-of-band invalidation message to all clients holding that key, prompting them to evict their local entry.
    - **Broadcasting (BCAST) Mode**: Clients register key prefixes (e.g. `user:`, `catalog:`). The server tracks only prefixes rather than individual keys, drastically reducing server memory overhead. Whenever a key matching the prefix is modified, invalidation notices are broadcast to subscribed clients.
    - **Benefits**: Delivers sub-microsecond local in-memory read latency while eliminating the polling overhead or stale-read windows of independent local caches.

??? example "Example"
    ```java
    --8<-- "modules/31-redis/src/examples/java/lab/redis/questions/Q24ClientSideCachingResp3.java"
    ```

---
### How do Redis Keyspace Notifications work for expired events, and what are their production limitations?

Explain configuration of `notify-keyspace-events` and analyze why expired event notifications cannot be relied on for distributed cron scheduling.

??? question "Reveal answer"
    Redis can publish Pub/Sub events when keys are modified or expired.
    
    - **Configuration**: Enabling requires `notify-keyspace-events "Ex"` in `redis.conf` (`E` for keyevent events, `x` for expired events). Clients subscribe to channel `__keyevent@<db>__:expired`.
    - **Production Hazards & Limitations**:
      1. **Not Real-Time**: Redis does not maintain an exact timer per key. It fires the expired notification only when a key is accessed lazily or swept by the background active expiration random-sampling loop. A key with a 10s TTL may fire minutes late if the keyspace is cold.
      2. **At-Most-Once Delivery**: Redis Pub/Sub does not persist messages. If the consuming application instance restarts or experiences a network partition, expired events are permanently lost.
      3. **Missing Payload**: The event payload contains only the expired key string, not the deleted value.
    - **Conclusion**: Redis expired notifications should never be used as a reliable distributed task scheduler; use Redis Streams or dedicated message brokers (Kafka/RabbitMQ) instead.

??? example "Example"
    ```java
    --8<-- "modules/31-redis/src/examples/java/lab/redis/questions/Q25KeyspaceNotificationsExpiredEvents.java"
    ```

---
### How do you maximize Redis throughput without changing the server?

Explain network round trips, pipelining, batch commands, and why serialization of big payloads dominates.

??? question "Reveal answer"
    - **The bottleneck is usually the round trip, not Redis**: per-command cost ≈ RTT + ~tens of microseconds of server work. At 0.5 ms RTT, 2,000 serial commands floor at ~1 second no matter how fast the server is.
    - **Pipelining** (`executePipelined` in Spring Data Redis) batches commands on one connection and streams replies back together — often an order of magnitude faster. It amortizes latency but provides **no atomicity**: commands still interleave server-side with other clients.
    - **Batch commands** (`MGET`, `MSET`, `HMSET`, variadic `SADD`) collapse N round trips into one command — one RTT and one server lock window.
    - **Lua scripts** move multi-step logic server-side into one round trip, but block the event loop while running — keep them short.
    - **Watch payload size**: beyond network hops, large values pay serialization (CPU) and TCP transfer cost; 100KB+ strings need chunking or compression.
    - **`UNLINK` over `DEL`** for large keys: reclaiming a 1M-element structure on the event loop stalls all clients; `UNLINK` defers the free to a background thread.

??? example "Example"
    ```java
    --8<-- "modules/31-redis/src/examples/java/lab/redis/questions/Q31RedisThroughputPipelining.java"
    ```

---
<!-- --8<-- [end:intermediate] -->

<!-- --8<-- [start:senior] -->
## Senior Engineering & Production

### What is the difference between Redis Pipelines, MULTI/EXEC Transactions, and Lua Scripts?

Contrast execution atomicity, network roundtrip reduction, and rollback semantics.

??? question "Reveal answer"
    - **Redis Pipeline**: Batches multiple commands into a single TCP socket packet, reducing network roundtrip latency (RTT). However, operations are **not atomic**—other clients' commands can interleave between pipelined commands on the Redis server.
    - **MULTI/EXEC Transactions**: Commands are queued on the server and executed sequentially in a single atomic block without interleaving. However, Redis transactions **do not support rollback**—if one command fails with a runtime error, subsequent commands still execute.
    - **Lua Scripts (`EVAL` / `EVALSHA`)**: Atomic server-side execution. The entire Lua script executes uninterrupted on Redis's single-threaded engine, allowing developers to implement conditional logic (`if-else`), inspect intermediate results, and perform atomic multi-step mutations.

??? example "Example"
    ```java
    --8<-- "modules/31-redis/src/examples/java/lab/redis/questions/Q18RedisPipelineAndTransactions.java"
    ```

---
### How does Redis Cluster partition data using Hash Slots, and how do Hash Tags ({...}) enable multi-key operations?

Explain cluster slot assignment, cross-slot limitations, and hash tag syntax.

??? question "Reveal answer"
    Redis Cluster partitions the keyspace across **16,384 logical Hash Slots**:

    $\displaystyle \text{Slot} = \text{CRC16}(\text{key}) \pmod{16384}$
    Multi-key operations (MGET, MSET, transactions, Lua scripts) are rejected with a `CROSSSLOT` error if the involved keys belong to different hash slots residing on different physical cluster nodes.
    
    **Hash Tags (`{...}`)**:
    When a key contains `{...}`, Redis computes the CRC16 hash slot using **only the substring within the braces**. For example, `{user:1001}:profile` and `{user:1001}:orders` will always hash to the exact same slot, allowing atomic multi-key operations and transactions across them.

??? example "Example"
    ```java
    --8<-- "modules/31-redis/src/examples/java/lab/redis/questions/Q19RedisClusterPartitioning.java"
    ```

---
### What are the differences and operational trade-offs between RDB snapshots and AOF (Append-Only File) in Redis?

Compare disaster recovery, write throughput, fsync policies, and recovery duration.

??? question "Reveal answer"
    - **RDB (Redis Database Snapshot)**: Point-in-time binary snapshot created via background `BGSAVE` fork.
      - *Pros*: Extremely compact; minimal impact on disk I/O; fast server restart and replication initialization.
      - *Cons*: Higher data loss window (minutes of writes lost if crash occurs between scheduled snapshots); `fork()` memory copy-on-write overhead on large heaps.
    - **AOF (Append-Only File)**: Transaction log recording every write command.
      - *Fsync Policies*: `appendfsync always` (slowest, max safety), `appendfsync everysec` (standard baseline: at most 1s of data lost), `appendfsync no` (OS flushes buffer).
      - *Pros*: Minimal data loss; human-readable append log.
      - *Cons*: Larger file size; slower restart recovery time (must replay write log).
    - **Hybrid Persistence (Redis 4.0+)**: Combines RDB snapshot as the preamble with recent AOF write logs at the tail, achieving fast restarts and low data loss.

??? example "Example"
    ```java
    --8<-- "modules/31-redis/src/examples/java/lab/redis/questions/Q20RedisPersistenceRdbAof.java"
    ```

---
### How do Lettuce and Jedis Redis drivers interact with Project Loom Java 21 Virtual Threads?

Analyze thread pinning, connection pooling, and socket multiplexing under high virtual thread concurrency.

??? question "Reveal answer"
    - **Jedis**: Connection-per-thread architecture relying on `JedisPool`. Under Project Loom with 10,000+ virtual threads, a connection pool of 50–100 sockets quickly becomes a severe bottleneck. Thousands of virtual threads block waiting for pooled connections.
    - **Lettuce**: Netty-based asynchronous driver that multiplexes requests from thousands of concurrent threads across a single shared TCP socket connection using pipelining. Under Java 21, virtual threads invoking synchronous Lettuce operations unmount cleanly from OS carrier threads during socket I/O without pinning, making Lettuce the superior driver for Virtual Thread architectures.

??? example "Example"
    ```java
    --8<-- "modules/31-redis/src/examples/java/lab/redis/questions/Q21RedisVirtualThreadsReentrancy.java"
    ```

---
### How is memory fragmentation ratio diagnosed in Redis, and how does active defragmentation operate?

Analyze `INFO MEMORY` fragmentation metrics and explain online memory defragmentation tuning.

??? question "Reveal answer"
    Redis relies on jemalloc for memory allocation. Memory fragmentation occurs when memory freed by expired keys leaves small uncontiguous memory gaps that jemalloc cannot reuse.
    
    - **Diagnosis (`INFO MEMORY`)**:
      $$\text{mem\_fragmentation\_ratio} = \frac{\text{used\_memory\_rss}}{\text{used\_memory}}$$
      - **$\text{ratio} > 1.5$**: High fragmentation; $>50\%$ of physical RAM consumed by Redis is wasted allocation overhead.
      - **$1.0 \le \text{ratio} \le 1.5$**: Healthy normal operating range.
      - **$\text{ratio} < 1.0$**: Critical hazard; physical RAM is exhausted and the operating system is swapping Redis memory to disk, causing severe latency spikes.
    - **Active Defragmentation (Redis 4.0+)**:
      Configured via `activedefrag yes`. In background cycles, Redis scans the keyspace, allocates new contiguous memory for fragmented values, copies the data, updates pointer references, and releases old fragmented pages back to the OS—all without restarting the server.
      - Tunables: `active-defrag-ignore-bytes 100mb`, `active-defrag-threshold-lower 10` (begins defrag at 10% fragmentation), `active-defrag-cycle-max 75` (caps defrag CPU usage).

??? example "Example"
    ```java
    --8<-- "modules/31-redis/src/examples/java/lab/redis/questions/Q27MemoryFragmentationRatioActiveDefrag.java"
    ```

---
### How is Multi-Region Active-Active Redis replication designed, and how are write conflicts resolved?

Compare cross-region active-active architectures, CRDT conflict resolution, and Last-Write-Wins caveats.

??? question "Reveal answer"
    Standard Redis Sentinel or Cluster configurations operate in **Active-Passive** mode across regions: writes must route over high-latency WAN links to the primary region. **Active-Active Redis** allows local low-latency read and write operations in every region simultaneously.
    
    - **Conflict-Free Replicated Data Types (CRDTs)**:
      State-based or operation-based data structures that mathematically guarantee deterministic convergence across regions without centralized locking:
      - **PN-Counters**: Track positive increments and negative decrements independently per region; global value is the sum of all regional deltas.
      - **OR-Set (Observed-Removed Set)**: Uses unique element-tag IDs to ensure concurrent `add` and `remove` operations resolve deterministically (e.g. Add-Wins semantics).
    - **Last-Write-Wins (LWW) via Clocks**:
      Simpler scalar registers use timestamps for conflict resolution.
      - *Caveat*: Susceptible to clock drift across cloud regions. A server with NTP skew can overwrite newer valid data or silently drop incoming concurrent updates.

??? example "Example"
    ```java
    --8<-- "modules/31-redis/src/examples/java/lab/redis/questions/Q28MultiRegionActiveActiveCrdt.java"
    ```

---
### Why can identical-looking Redis data cost wildly different memory?

Explain Redis's adaptive encodings, key-name overhead, and fragmentation.

??? question "Reveal answer"
    - **Compact encodings for small collections**: hashes, lists, sets, and sorted sets start on `listpack` (or `intset` for all-integer sets) and upgrade to `hashtable`/`quicklist`/`skiplist` once thresholds like `hash-max-listpack-entries` (128) or `-value` (64 bytes) are exceeded. A single oversized field silently flips the whole structure.
    - **Per-entry overhead multiplies**: a hashtable entry carries dict/object pointers a listpack entry doesn't — flipping encoding can multiply memory per field.
    - **Key names are memory**: a 40-byte namespace prefix on 100M keys is ~4 GB. Keep keys short but scoped (`t:{id}:u:{uid}`).
    - **`int`/`embstr`/`raw` for strings**: values ≤44 bytes use `embstr` (single allocation); numeric strings use `int` encoding — effectively free storage.
    - **Fragmentation**: churn between sizes fragments the allocator — `mem_fragmentation_ratio` > 1.5 suggests enabling `activedefrag`. Expired-but-unreclaimed keys also hold memory until the expire cycle runs.

??? example "Example"
    ```java
    --8<-- "modules/31-redis/src/examples/java/lab/redis/questions/Q32RedisMemoryEncodings.java"
    ```

---

### What causes Redis tail-latency (p99) spikes, and how do you triage them?

Explain fork stalls, mass expiry, eviction pressure, blocking commands, THP, and the INFO evidence for each.

??? question "Reveal answer"
    - **`BGSAVE` / AOF-rewrite fork stalls**: Copy-On-Write means every page modified during the fork is duplicated; the fork call itself can stall the event loop on large heaps. Evidence: `latest_fork_usec` in INFO persistence.
    - **Mass expiry**: synchronized TTLs trigger the active-expire cycle as one synchronous storm. Evidence: `expired_keys` rate. Mitigate with TTL jitter.
    - **Eviction inside the write path**: under `maxmemory` pressure the configured policy evicts synchronously per write. Evidence: rising `evicted_keys`. Mitigate with headroom and sized payloads.
    - **Blocking clients and long commands**: `BLPOP`-style waits, long Lua, `KEYS`, big `SMEMBERS`. Evidence: `blocked_clients`, `SLOWLOG`.
    - **Transparent Huge Pages**: kernel THP defrag stalls during COW-heavy forks. Set `never` on Redis hosts.
    - **Replication/backlog**: full resyncs and `client-output-buffer-limit` hits add write-side stalls.
    - **Triage order**: check `SLOWLOG` for command evidence, `latest_fork_usec` for fork stalls, `mem_fragmentation_ratio`, `evicted_keys`, `blocked_clients` — match metric to mechanism before tuning. See [Redis in Production](/topics/redis/production.md).

??? example "Example"
    ```java
    --8<-- "modules/31-redis/src/examples/java/lab/redis/questions/Q33RedisTailLatencyTriage.java"
    ```

---
<!-- --8<-- [end:senior] -->

<!-- --8<-- [start:scenarios] -->
## Production Scenarios

### Incident Walkthrough: Production Redis frozen and cascading timeouts caused by KEYS wildcard scan

A live production incident occurred when an internal support tool ran a pattern query to delete stale user session records. Walk through the root cause and mitigation.

??? question "Reveal answer"
    - **Incident Timeline**: A customer support engineer triggered an admin maintenance endpoint that invoked `redisTemplate.keys("session:user:*")` on a production Redis instance containing 25 million keys. Redis CPU spiked to 100% on a single core, and all client traffic froze for 6.5 seconds. Microservices across the platform hit 2-second Redis command timeouts, and HikariCP connection pools backed up, producing hundreds of HTTP 504 errors. Redis Sentinel assumed the primary was dead and initiated an uncoordinated failover.
    - **Root Cause**: Redis is fundamentally single-threaded for command execution. The `KEYS` command runs in $O(N)$ time by scanning the entire internal dictionary sequentially. While executing `KEYS`, Redis cannot process any other commands (`GET`, `SET`, `PING`).
    - **Immediate Mitigation**: Terminated the blocking admin process, restarted the application connections, and removed the administrative endpoint.
    - **Permanent Fix**:
      1. Disabled the `KEYS` command entirely in `redis.conf`: `rename-command KEYS ""`.
      2. Replaced key-pattern searching with non-blocking cursor-based scanning (`SCAN cursor MATCH pattern COUNT 1000`), which yields execution between batches, ensuring the event loop remains responsive.

??? example "Example"
    ```java
    --8<-- "modules/31-redis/src/examples/java/lab/redis/questions/Q29KeysWildcardPatternScanOomIncident.java"
    ```

---
### Incident Walkthrough: Silent data corruption during Redis Sentinel failover due to split-brain asynchronous replication lag

During a network partition, Redis Sentinel promoted a new primary while the isolated old primary continued accepting writes, resulting in permanent data loss upon rejoin. Walk through the failure mode and preventative configuration.

??? question "Reveal answer"
    - **Incident Timeline**: A network switch partition isolated the primary Redis instance (Node A) alongside a minority of application instances and one Sentinel. The majority partition containing two Sentinels detected Node A as unreachable and promoted Replica B to be the new primary. Node A continued receiving writes from local clients for 30 seconds. When the network healed, Sentinel demoted Node A to a replica of Node B. Node A reconnected via `PSYNC` and flushed its entire memory to replicate Node B's state, permanently wiping all 30 seconds of client writes.
    - **Root Cause**: By default, Redis replication is completely asynchronous. A master node continues accepting writes even when completely severed from all replicas, creating split-brain vulnerabilities during network partitions.
    - **Permanent Fix**:
      Configured Redis safety guardrails in `redis.conf`:
      - `min-replicas-to-write 1`: Directs the primary to reject write operations with an error if it cannot reach at least 1 healthy replica.
      - `min-replicas-max-lag 10`: Directs the primary to halt write operations if replica acknowledgment lag exceeds 10 seconds.
      With these settings, an isolated master immediately halts mutating commands, preventing split-brain data loss.

??? example "Example"
    ```java
    --8<-- "modules/31-redis/src/examples/java/lab/redis/questions/Q30SentinelSplitBrainReplicationLagIncident.java"
    ```

---
<!-- --8<-- [end:scenarios] -->

## Practice Q&A

Quick-recall questions. Answers are collapsed; think before revealing.

### Why is `KEYS prefix*` unsafe for online invalidation?

??? question "Reveal answer"
    - **It scans the keyspace synchronously and can stall unrelated operations.**
    - **Mechanism:** Redis command execution shares critical server resources; large blocking commands and values increase tail latency for all clients.
    - **Failure:** SCAN-based deletion is not an atomic snapshot and may miss concurrently added keys; cluster scanning must cover relevant nodes.
    - **Fix:** use incremental SCAN with bounded batches and UNLINK, or versioned namespaces with TTL reclamation and a well-defined epoch-change protocol.
    - **Trade-off:** namespace changes leave old data consuming memory until expiry; UNLINK moves reclamation off the command path, not out of the memory budget.
    - **Follow-up:** How do writers learn the current namespace without racing a reset?
    - **Takeaway:** Operationally cheap invalidation still needs concurrency semantics.

### Why use Redis instead of PostgreSQL for frequently accessed data?

??? question "Reveal answer"
    - **In-memory latency + read offload: ~100µs vs ~1ms+ per read, and every cached hit is a query PostgreSQL never executes.**
    - **Mechanism:** Redis serves from memory with O(1) structures; PostgreSQL pays parser/planner + buffer/disk I/O per query. A cache tier absorbs the hot-read skew (top 5% of keys often = 80% of reads).
    - **Beyond cache:** atomic ops (`INCR`, `DECR`), TTLs, sorted sets, pub/sub, rate limiters, distributed locks — structures PostgreSQL can't match for that cost.
    - **What you give up:** durability (Redis persistence is best-effort: RDB snapshots/AOF can lose seconds of writes), rich queries/joins, transactions, and you now own a consistency boundary (cache vs DB drift).
    - **Rule of thumb:** PostgreSQL is the system of record; Redis is a *derived, disposable* tier — never the only copy of anything you can't recompute.
    - **Takeaway:** Redis trades durability and query power for latency and offload — use it for hot reads and ephemeral state, keep truth in the DB.

### How do you implement a distributed lock with Redis, and what are its limitations?

??? question "Reveal answer"
    - **`SET key value NX PX ttl` + Lua-checked release — correct for optimization, unsafe as a correctness guarantee.**
    - **Acquire:** `SET lock:res uuid NX PX 30000` — atomic set-if-absent with TTL; the `uuid` identifies the owner so only the owner can release.
    - **Release:** compare-and-delete via Lua (`if get(k)==uuid then del(k) end`) — a plain `DEL` can delete a *new owner's* lock after your TTL expired.
    - **Limitations:** TTL expiry mid-work → two holders; GC pause / slow call → lock expires silently under you; failover on async replication can lose the lock record (classic Redlock debate); no fencing token → old holder can still write.
    - **Mitigations:** fencing tokens (monotonic counter checked by the resource), keep critical sections ≪ TTL, renewal/watchdog (Redisson), and treat locks as *efficiency*, not safety — enforce invariants at the DB (unique constraint, optimistic version) too.
    - **Alternatives:** PostgreSQL advisory locks, `SELECT FOR UPDATE`, or a DB-based lease when correctness matters more than throughput.
    - **Takeaway:** a Redis lock without fencing is a best-effort mutex — fine for deduplicating work, not for guarding invariants.

---

## Related

- [Concepts](concepts.md)
- [Code Review](code-review.md)
- [Solutions](solutions.md)
