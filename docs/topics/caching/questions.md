# Caching Interview Questions

Answer each question before expanding its explanation. Redis-specific questions (data structures, locks, cluster, persistence) are on the [Redis questions](../redis/questions.md) page.

<!-- --8<-- [start:basic] -->
## Basic Concepts

### What are the fundamental caching patterns, and when should each be used?

Explain Cache-Aside (Lazy Loading), Read-Through, Write-Through, and Write-Behind (Write-Back).

??? question "Reveal answer"
    - **Cache-Aside (Lazy Loading)**: The application directly coordinates between cache and persistent storage. On reads, the application checks the cache; on a miss, it queries the database and populates the cache. On writes, the application updates the database and deletes/evicts the cache entry. Highly resilient because cache failures do not crash the primary datastore.
    - **Read-Through**: The application interacts exclusively with the caching layer as the primary datastore. On a cache miss, the cache provider itself fetches the entity from the database and returns it.
    - **Write-Through**: The application writes to the cache, and the cache provider synchronously writes to the primary database before acknowledging success. Guarantees cache-DB consistency on writes, but incurs higher write latency.
    - **Write-Behind (Write-Back)**: The application writes to the cache, which acknowledges immediately and asynchronously flushes dirty writes to the database in background batches. Delivers extreme write throughput, but risks data loss if the cache node crashes before pending writes flush.

??? example "Example"
    ```java
    --8<-- "modules/13-caching/src/examples/java/lab/caching/questions/Q01CachePatternsComparison.java"
    ```

---
### What are the primary trade-offs between local in-memory caches (Caffeine) and distributed caches (Redis)?

Compare access latency, memory constraints, cluster consistency, and resilience to node crashes.

??? question "Reveal answer"
    - **Local In-Memory Cache (Caffeine)**: Lives directly inside the JVM heap. Delivers sub-microsecond access times (nanoseconds) with zero network overhead, zero serialization costs, and zero external infrastructure. However, data is bounded by JVM heap limits and is lost when the JVM restarts. In multi-instance deployments, local caches diverge, leading to inconsistent state across nodes unless synchronized via an invalidation message bus.
    - **Distributed Cache (Redis)**: Out-of-process in-memory store accessed over the network. Incurs ~0.5ms–2ms network latency and socket serialization overhead. However, it provides a centralized, authoritative cache shared by all application replicas, survives application restarts, and offers rich data structures and replication primitives.

??? example "Example"
    ```java
    --8<-- "modules/13-caching/src/examples/java/lab/caching/questions/Q02LocalVsDistributedCache.java"
    ```

---
### How do Spring Cache annotations (@Cacheable, @CachePut, @CacheEvict, condition, unless) operate?

Detail the lifecycle and conditional evaluation rules of Spring's declarative caching annotations.

??? question "Reveal answer"
    - **`@Cacheable`**: Intercepts method invocation. If the key exists in the target cache, the cached value is returned immediately without executing the method body. If absent, the method executes and the returned result is stored in the cache.
    - **`@CachePut`**: Always executes the underlying method body and updates the cache with the returned result. Used for resource creation or updates.
    - **`@CacheEvict`**: Removes the specified key (or all entries with `allEntries = true`) from the cache. `beforeInvocation = false` (default) ensures eviction occurs only if the method completes successfully without throwing an exception.
    - **`condition`**: SpEL expression evaluated **before** method invocation. If `false`, caching is completely skipped.
    - **`unless`**: SpEL expression evaluated **after** method invocation with access to `#result`. If `true`, the returned result is not cached (e.g. `unless = "#result == null"`).

??? example "Example"
    ```java
    --8<-- "modules/13-caching/src/examples/java/lab/caching/questions/Q03SpringCacheAnnotations.java"
    ```

---
### How are cache keys generated in Spring Cache via SpEL and custom KeyGenerator beans?

Contrast default `SimpleKeyGenerator` behavior with custom SpEL expressions and dedicated `KeyGenerator` components.

??? question "Reveal answer"
    - **`SimpleKeyGenerator` (Default)**: If a method takes 0 parameters, it returns `SimpleKey.EMPTY`. If 1 parameter, it uses that parameter directly. If multiple parameters, it wraps them into a composite `SimpleKey`. This default is hazardous for multi-tenant applications or when parameters lack proper `equals()` and `hashCode()` implementations.
    - **SpEL Expressions**: Allows fine-grained key construction using parameter references (`key = "#userId"`), nested properties (`key = "#order.id"`), or composite expressions (`key = "#tenantId + ':' + #reportId"`).
    - **Custom `KeyGenerator`**: Implementing `org.springframework.cache.interceptor.KeyGenerator` allows injecting global key formatting rules, automatic tenant prefixes, or hashing strategies across all cached methods.

??? example "Example"
    ```java
    --8<-- "modules/13-caching/src/examples/java/lab/caching/questions/Q04CacheKeyGenerationSpEL.java"
    ```

---
### How do Redis memory eviction policies (maxmemory-policy) operate when memory limits are reached?

Contrast `noeviction`, `allkeys-lru`, `volatile-lru`, `allkeys-lfu`, and `volatile-ttl`.

??? question "Reveal answer"
    - **`noeviction`**: Default policy in standalone Redis. When `maxmemory` is reached, Redis rejects all mutating write commands (`SET`, `HSET`, `LPUSH`) with an OOM error, but continues serving read commands.
    - **`allkeys-lru`**: Evicts the least-recently-used keys among all keys in the database. Recommended configuration for dedicated caching clusters.
    - **`volatile-lru`**: Evicts least-recently-used keys only among keys that have an explicit expiration TTL configured. Keys without TTL are never evicted.
    - **`allkeys-lfu`**: Evicts least-frequently-used keys across all keys using a 24-bit logarithmic frequency counter. Ideal when popularity distribution is skewed.
    - **`volatile-ttl`**: Evicts keys with the shortest remaining TTL first.

??? example "Example"
    ```java
    --8<-- "modules/13-caching/src/examples/java/lab/caching/questions/Q07CacheEvictionPolicies.java"
    ```

---
<!-- --8<-- [end:basic] -->

<!-- --8<-- [start:intermediate] -->
## Intermediate Architecture

### What is a Cache Stampede (Thundering Herd), and what strategies effectively prevent it?

Explain how hot key expiration can take down primary database clusters, and detail mitigation techniques.

??? question "Reveal answer"
    A **Cache Stampede** occurs when a high-traffic cached resource expires. Hundreds or thousands of concurrent threads observe a cache miss simultaneously, and all proceed to execute the expensive database query or aggregation at the same time.
    
    **Prevention Strategies:**
    1. **Distributed Mutex (Lock-Aside)**: On cache miss, threads attempt to acquire a short-lived distributed lock (`SET lock:key token NX PX 5000`). Only the thread that acquires the lock recomputes the resource and updates the cache. Other threads await completion or fall back to stale data.
    2. **Probabilistic Early Recomputation (XFetch)**: Calculates early refresh probability based on remaining TTL, computation duration, and an aggressive factor $\beta$. Keys are refreshed asynchronously in the background before they expire.
    3. **Background Pre-Warming**: Critical hot keys are assigned permanent TTLs and refreshed periodically by scheduled background worker tasks.

??? example "Example"
    ```java
    --8<-- "modules/13-caching/src/examples/java/lab/caching/questions/Q09CacheStampedeThunderingHerd.java"
    ```

---
### What is Cache Penetration, and how do Bloom Filters and Sentinel Null Objects mitigate it?

Explain the security and resilience hazards of querying non-existent IDs.

??? question "Reveal answer"
    **Cache Penetration** occurs when incoming queries request keys that exist neither in the cache nor in the primary database (e.g. non-existent user IDs or malicious automated scans). Because the data does not exist, standard caching logic stores nothing, causing every request to bypass the cache and query the database directly.
    
    **Mitigations:**
    1. **Sentinel Null Object Caching**: When the database returns `null` or empty, cache a sentinel object with a short TTL (e.g. 30–60 seconds). Subsequent requests hit the sentinel in cache and return `null` immediately without querying the database.
    2. **Bloom Filter Screening**: A space-efficient probabilistic data structure placed ahead of the cache. If the Bloom filter reports an ID does not exist, the ID is guaranteed not to exist, rejecting the query immediately with zero database operations.
    3. **API Gateway Input Validation**: Reject malformed IDs, negative numbers, or invalid formats before queries reach backend microservices.

??? example "Example"
    ```java
    --8<-- "modules/13-caching/src/examples/java/lab/caching/questions/Q10CachePenetrationMitigation.java"
    ```

---
### What is a Cache Avalanche, and how do clustered architecture and jittered TTL prevent cascading failures?

Explain how mass key expiration or cache cluster failure cascades into database outages.

??? question "Reveal answer"
    A **Cache Avalanche** occurs when a large proportion of cache entries expire at the same time, or when the entire caching cluster becomes unavailable. The sudden torrent of read traffic overwhelms the primary database, exhausting connection pools and causing cascading system failure.
    
    **Prevention Techniques:**
    1. **TTL Random Jitter**: Add randomized variation (e.g. `baseTtl + random(-300, 300)`) to ensure keys expire in a smooth, continuous distribution rather than synchronized cliffs.
    2. **High-Availability Cluster Architecture**: Deploy Redis Sentinel or Redis Cluster with automatic master-replica failover to eliminate single points of failure.
    3. **Multi-Tier Caching (L1/L2)**: Maintain an in-memory L1 Caffeine cache that continues serving traffic during transient Redis network partitions.
    4. **Circuit Breaking & Rate Limiting**: Configure Resilience4j circuit breakers to fail fast or return fallback responses when database latency spikes.

??? example "Example"
    ```java
    --8<-- "modules/13-caching/src/examples/java/lab/caching/questions/Q11CacheAvalanchePrevention.java"
    ```

---
### How are Hot Keys detected in Redis, and what architectural designs protect single Redis nodes from hot-key saturation?

Explain how single-key read traffic can saturate Redis network interfaces, and how to distribute hot load.

??? question "Reveal answer"
    Because Redis shards keys by hash slots, an ultra-popular hot key (e.g. a flash sale item or viral tweet) resides on a single Redis node. Thousands of requests per second can saturate that single node's CPU or network bandwidth while other cluster nodes remain idle.
    
    **Detection:**
    - `redis-cli --hotkeys`: Scans the keyspace using LFU counters to identify hot keys.
    - Client-side metrics and Micrometer request counters tracking key frequency at application boundaries.
    
    **Mitigation:**
    1. **Two-Tier Caching (L1 Local Cache)**: Buffer hot keys in local Caffeine memory on application instances for 5–10 seconds, reducing Redis requests by >99%.
    2. **Key Sharding / Salted Replication**: Duplicate the hot key across multiple slots by appending random suffixes (e.g. `item:1001_1`, `item:1001_2`, `item:1001_N`), scattering reads across cluster nodes.
    3. **Read Replicas**: Direct read traffic across Redis read replicas via a load balancer.

??? example "Example"
    ```java
    --8<-- "modules/13-caching/src/examples/java/lab/caching/questions/Q12HotKeyDetectionAndHandling.java"
    ```

---
### In Cache-Aside architecture, why is "Write to DB, then Delete Cache" preferred over "Write to DB, then Update Cache"?

Analyze the race conditions between concurrent database writers and cache mutators.

??? question "Reveal answer"
    If we choose **Update DB, then Update Cache**, concurrent writes trigger race conditions:
    1. Thread 1 updates DB (value = A).
    2. Thread 2 updates DB (value = B).
    3. Thread 2 updates Cache (value = B).
    4. Thread 1 updates Cache (value = A) due to network delays.
    Now the database holds value B, but the cache permanently holds stale value A!
    
    If we choose **Update DB, then Delete Cache (Eviction)**:
    Deleting the cache forces the subsequent read to fetch the latest committed DB value. The probability of an out-of-order race during read-repopulation is orders of magnitude lower because database reads and cache writes are much faster than database writes.

??? example "Example"
    ```java
    --8<-- "modules/13-caching/src/examples/java/lab/caching/questions/Q15DualWriteConsistencyTradeoffs.java"
    ```

---
### Why should cache evictions be deferred until afterCommit in Spring @Transactional methods?

Explain how transactional dirty writes and phantom cache state occur when evicting inside open transactions.

??? question "Reveal answer"
    If cache eviction is performed **inside** an open `@Transactional` method:
    1. The method executes an update and evicts the cache entry.
    2. A concurrent reading thread misses the cache and reads the database **before the active transaction has committed**.
    3. The reading thread fetches the OLD uncommitted database record and repopulates the cache with stale data.
    4. Alternatively, if the database transaction encounters an error and rolls back, the cache eviction or write cannot be rolled back, leaving inconsistent state.
    
    **Remediation**: Use `TransactionSynchronizationManager.registerSynchronization(afterCommit)` or `@TransactionalEventListener(phase = AFTER_COMMIT)` to ensure cache invalidation runs only after the relational database transaction physically commits.

??? example "Example"
    ```java
    --8<-- "modules/13-caching/src/examples/java/lab/caching/questions/Q16TransactionalCacheSynchronization.java"
    ```

---
<!-- --8<-- [end:intermediate] -->

<!-- --8<-- [start:senior] -->
## Senior Engineering & Production

### How is a Two-Tier Cache (L1 Caffeine + L2 Redis) architected, and how is cross-node invalidation handled?

Explain the motivation for two-tier caching and how Redis Pub/Sub coordinates multi-instance synchronization.

??? question "Reveal answer"
    A Two-Tier cache combines an in-process L1 Caffeine cache (<100ns latency) with a centralized L2 Redis cluster (~1ms latency). L1 absorbs massive read spikes and protects Redis network interfaces, while L2 maintains cluster consistency.
    
    **Cross-Node Invalidation:**
    When Node A updates or deletes an entity:
    1. Node A writes to the primary database and commits.
    2. Node A evicts its local L1 cache and the centralized L2 Redis cache.
    3. Node A publishes an invalidation message (e.g. `cache:invalidation:products:101`) to a Redis Pub/Sub topic or Redis Stream.
    4. All other application nodes subscribed to the topic receive the message and evict the specified key from their local L1 caches within milliseconds.

??? example "Example"
    ```java
    --8<-- "modules/13-caching/src/examples/java/lab/caching/questions/Q17TwoTierCachingL1L2.java"
    ```

---
### How does the XFetch probabilistic early expiration algorithm prevent cache stampedes without locking?

Detail the mathematical foundation of XFetch and contrast its performance with distributed mutex locks.

??? question "Reveal answer"
    Under intense read load, distributed locks force thousands of threads into lock acquisition loops or blocking waits. The **XFetch algorithm** prevents cache stampedes without any locking by computing a probabilistic early refresh:
    
    - **Formula**: A worker recomputes the cache entry if:
      $$\Delta - \beta \times \delta \times \ln(\text{random}()) \le 0$$
      Where $\Delta$ is remaining TTL, $\delta$ is the time required to recompute the value, $\beta > 0$ is an aggressiveness factor (default 1.0), and $\text{random}() \in (0, 1]$.
    - **Dynamic Behavior**: As remaining TTL approaches zero, $-\ln(\text{random}())$ scales up, increasing the likelihood that one of the incoming read requests voluntarily computes the new value and updates Redis before the key ever expires.
    - **Advantage**: Higher read traffic increases the probability that the cache is pre-warmed early. Zero threads block; no deadlocks or distributed lock timeouts can occur.

??? example "Example"
    ```java
    --8<-- "modules/13-caching/src/examples/java/lab/caching/questions/Q26XFetchProbabilisticEarlyExpiration.java"
    ```

---
<!-- --8<-- [end:senior] -->

<!-- --8<-- [start:scenarios] -->
## Production Scenarios

### Incident Walkthrough: Database pool exhausted after midnight cache expiration

A high-traffic e-commerce portal crashed at 00:00:00 when all promotional product caches expired simultaneously. Walk through root cause analysis and immediate remediation.

??? question "Reveal answer"
    - **Incident Timeline**: At 00:00:00, the daily deals cache key expired. Over 15,000 concurrent requests missed the cache simultaneously. All 15,000 threads queried PostgreSQL with heavy multi-table joins, exhausting HikariCP within 300ms. The entire web application began failing health checks and returning HTTP 504 Gateway Timeout.
    - **Immediate Mitigation**: An engineer used `redis-cli` to manually set the hot deal key with a temporary 24-hour TTL, instantly dropping database load and allowing HikariCP connections to recover.
    - **Root Cause**: The caching implementation used fixed-duration TTLs without single-flight locking (distributed mutex) or probabilistic early expiration.
    - **Permanent Fix**: Introduced single-flight mutex locking via Redis `SETNX` so that only 1 worker recomputes the deal payload on expiration, and added randomized TTL jitter (+/- 15%) across all product caches.

??? example "Example"
    ```java
    --8<-- "modules/13-caching/src/examples/java/lab/caching/questions/Q22CacheStampedeDowntimeIncident.java"
    ```

---
### Incident Walkthrough: Payment rollback left phantom credits in Redis cache

A financial wallet transfer failed and rolled back in PostgreSQL, but customer accounts retained cached balances in Redis. Walk through the dual-write violation and fix.

??? question "Reveal answer"
    - **Incident Timeline**: A wallet transfer service executed inside a Spring `@Transactional` method: it credited the receiver's account in PostgreSQL, immediately updated Redis with the new receiver balance, and then performed a secondary compliance check. The compliance check failed and threw an exception. Spring rolled back the PostgreSQL database transaction. However, the Redis write remained committed, displaying phantom funds that the user immediately withdrew.
    - **Root Cause**: Mutating an external non-transactional cache directly inside a relational database transaction violates two-phase consistency. External cache mutations cannot be rolled back by Spring's `PlatformTransactionManager`.
    - **Permanent Fix**: Refactored to Cache-Aside with Post-Commit Eviction. Instead of updating the cache inside the transaction, the service registers a cache eviction hook via `TransactionSynchronizationManager.registerSynchronization(afterCommit)`. If the transaction rolls back, the hook never executes, leaving the cache clean.

??? example "Example"
    ```java
    --8<-- "modules/13-caching/src/examples/java/lab/caching/questions/Q23DualWriteRollbackDirtyCacheIncident.java"
    ```

---
<!-- --8<-- [end:scenarios] -->

## Practice Q&A

Quick-recall questions. Answers are collapsed; think before revealing.

### How should a two-tier Caffeine and Redis read path work?

??? question "Reveal answer"
    - **Use L1 for local hot data and L2 for cross-pod reuse, with explicit freshness and failure budgets.**
    - **Mechanism:** L1 miss checks L2, then the source of truth; successful loads populate tiers with bounded sizes and TTLs.
    - **Failure:** promotion can extend stale data's lifetime; per-pod caches diverge; JSON decoding or large values dominate nominal cache speed.
    - **Fix:** include tenant, schema version, and relevant query parameters in keys; retain source versions or expiry metadata when promoting entries.
    - **Verify/trade-off:** measure total request latency, per-tier hit rates, load concurrency, retained bytes, and stale-read frequency. L1 speed costs coherence complexity.
    - **Follow-up:** Can L1 continue serving safely when L2 is unavailable?
    - **Takeaway:** A cache hierarchy needs a consistency contract, not just lookup order.

---
### Cache-aside, read-through, write-through, or write-behind?

??? question "Reveal answer"
    - **Choose by acceptable staleness, write durability, and ownership of the loading policy.**
    - **Mechanism:** cache-aside is application-managed; read-through delegates loading; write-through synchronously persists; write-behind defers persistence.
    - **Failure:** synchronous DB/cache writes are not automatically atomic; write-behind can lose accepted writes without a durable journal.
    - **Fix:** make the DB authoritative for orders, commit first, then invalidate through a recoverable path. Use refresh-ahead only with bounded loaders and a documented stale window.
    - **Trade-off:** invalidation is idempotent but still races; updating can work with version checks. Neither is universally consistent without a protocol.
    - **Follow-up:** What durability does a successful cache write actually acknowledge?
    - **Takeaway:** Cache policy must preserve the business write guarantee.

---
### How do you prevent a hot-key stampede?

??? question "Reveal answer"
    - **Coalesce loads, spread expirations, and cap total source concurrency.**
    - **Mechanism:** Caffeine atomic loading coalesces one key within one cache instance; N pods can still issue N loads. Jitter spreads unrelated expirations.
    - **Failure:** distributed lock expiry permits overlapping loaders; a loader returning nothing may trigger repeated misses. Unbounded waiting turns stampedes into request pileups.
    - **Fix:** use local single-flight, bounded refresh-ahead or stale-while-revalidate where allowed, and admission limits. If distributed coordination is needed, use ownership-safe release and bounded leases.
    - **Trade-off:** stale serving protects availability but is inappropriate for inventory decisions or authorization.
    - **Follow-up:** How will a slow old loader be prevented from overwriting a newer value?
    - **Takeaway:** Coordinate loads without making a lock the next outage source.

---
### How do penetration, hot-key breakdown, and avalanche differ?

??? question "Reveal answer"
    - **They stress the source differently: absent keys, one expired hot key, or mass misses.**
    - **Mechanism:** absent results may never be cached; synchronized expirations and tier outages suddenly restore all DB demand.
    - **Failure:** unlimited negative-cache entries create their own memory attack; Bloom filters can falsely reject newly created keys if maintenance is wrong.
    - **Fix:** bounded short-lived negative entries, validation, single-flight, jitter, circuit breakers, and source admission limits. Rate-limit using trustworthy identity.
    - **Verify/trade-off:** load-test random nonexistent keys, hot-key expiry, and total Redis loss separately. Negative TTL trades DB protection for delayed visibility of creation.
    - **Follow-up:** How are negative entries invalidated when a new object appears?
    - **Takeaway:** Protect the source against both ordinary misses and adversarial cardinality.

---
### How do you invalidate every pod without confusing Kafka groups with broadcast?

??? question "Reveal answer"
    - **Every independent L1 cache must receive invalidations or have a bounded recovery strategy.**
    - **Mechanism:** one Kafka group shares partitions among members; separate groups each receive the stream. Publish invalidation after the source commit through durable intent if necessary.
    - **Failure:** one shared group invalidates only some pods; random new groups with unsuitable initial offsets miss startup events. Offline pods and lost publications leave stale data.
    - **Fix:** define group lifecycle, start position, startup clearing, TTL fallback, and replay behavior. Ensure invalidation does not recreate expired data with a new freshness clock.
    - **Trade-off:** per-pod groups multiply broker overhead; version checks or namespace epochs can reduce fan-out dependence.
    - **Follow-up:** What happens if a pod disconnects longer than topic retention?
    - **Takeaway:** Invalidation delivery is part of the coherence protocol.

---
### Why does commit-then-delete still permit stale cache entries?

Merged from: §5 invalidation race + §15 invalidation follow-up

??? question "Reveal answer"
    - **A reader can repopulate old state after the writer's invalidation.**
    - **Mechanism:** the reader loads version 1, the writer commits version 2 and deletes, then the reader stores version 1; replicas widen this window.
    - **Failure:** double-delete and repeated broadcasts reduce probability but do not prove correctness. CDC ordering alone does not order concurrent cache fills.
    - **Fix:** validate versions against retained watermarks/tombstones, use generation tokens, or route strict reads to the authority. After-commit invalidation plus TTL may suffice only for an explicit eventual-consistency contract.
    - **Verify/trade-off:** test the interleaving with barriers; stronger coordination increases writes, storage, and latency.
    - **Follow-up:** If deletion removes the version, what stops an old fill from winning afterward?
    - **Takeaway:** A delete is not a fence against in-flight readers.

---
### How should Redis failure degrade without taking down the database?

Merged from: §5 outage + §15 Redis-down follow-up

??? question "Reveal answer"
    - **Fail open only when the source can absorb bounded fallback demand.**
    - **Mechanism:** L1 continues serving; L2 failures bypass Redis after short deadline-aware timeouts and a circuit breaker opens.
    - **Failure:** one second of Redis waiting already violates a 200 ms budget; connect/read/pool/retry costs can exceed any one configured timeout.
    - **Fix:** apply total budgets, bulkhead fallback DB reads, coalesce loads, and shed low-priority work. Use stale values only for permitted data.
    - **Trade-off:** Redis HA reduces outages but does not remove the need for cold-cache qualification or circuit-breaker recovery controls.
    - **Follow-up:** How do half-open probes avoid a second load spike?
    - **Takeaway:** Optional caches must be optional under actual failure load.

---
### Why does Caffeine outperform a simple LRU under scan-heavy load?

??? question "Reveal answer"
    - **Admission policy prevents one-hit scans from evicting the useful working set.**
    - **Mechanism:** Window TinyLFU combines a recency window, frequency estimation, and a main eviction region; it is not pure LRU.
    - **Failure:** labeling every size eviction as LRU misleads diagnosis. Entry count also ignores variable-sized payloads.
    - **Fix:** choose size or weight bounds appropriate to values; measure hit rates and load cost with realistic skew rather than synthetic uniform access alone.
    - **Trade-off:** approximate frequency saves memory but is not exact; workload changes and large entries still need capacity analysis.
    - **Follow-up:** Why can a high hit rate coexist with poor latency?
    - **Takeaway:** Optimize avoided cost, not only hit count.

---
### Which cache metrics demonstrate value and reveal harm?

??? question "Reveal answer"
    - **Measure load avoided, user latency, freshness, and failure amplification together.**
    - **Mechanism:** per-tier hits/misses, loader latency, concurrent loads, failures, eviction causes, and invalidation delay explain the read path.
    - **Failure:** a global hit ratio hides expensive misses; idle time since the last event is not invalidation lag. Raw keys as metric labels explode cardinality.
    - **Fix:** use bounded cache/level/outcome labels; compare equivalent warm and cold workloads; track source QPS and latency alongside stale-read checks.
    - **Trade-off:** the source case study's benchmark is illustrative, not a verified lab result or proof of other endpoints' capacity.
    - **Follow-up:** Does your miss denominator count requests or actual coalesced loads?
    - **Takeaway:** Prove the cache helps the service, not merely itself.

---
### Which data should not use ordinary stale cache-aside reads?

??? question "Reveal answer"
    - **Avoid stale caching where incorrect decisions have financial, security, or legal consequences.**
    - **Mechanism:** cache-aside commonly offers eventual freshness, not linearizable read-your-writes. Cross-tenant keys and mutable values introduce additional correctness risks.
    - **Failure:** cached stock authorizes overselling; revoked access remains usable; global keys expose another customer's order.
    - **Fix:** keep authoritative decisions on transactional state, enforce authorization independently, scope keys, and document invalidation plus TTL guarantees.
    - **Trade-off:** immutable reference data is often ideal; user-specific data may still be cacheable with correct scoping and low reuse considered.
    - **Follow-up:** Can a cached price be displayed while checkout uses a versioned authoritative quote?
    - **Takeaway:** Cache representations, not unvalidated authority.

---
### How would you implement and review a small access-order LRU?

??? question "Reveal answer"
    - **An access-order `LinkedHashMap` can demonstrate LRU, but is not a production cache by itself.**
    - **Mechanism:** access moves an entry in order; `removeEldestEntry` can enforce a positive capacity after insertion.
    - **Failure:** even reads can change access order, so concurrent `get` is not automatically safe. Iteration and compound loads need coordinated locking.
    - **Fix:** validate capacity, synchronize the complete protocol, and test eviction order and concurrency; prefer Caffeine for bounded loading, expiry, and metrics.
    - **Trade-off:** a synchronized wrapper serializes operations and does not automatically make an external get-then-load sequence atomic.
    - **Follow-up:** How would two simultaneous misses avoid duplicate expensive loads?
    - **Takeaway:** Demonstrating eviction is simpler than engineering a cache.

---
### How does Spring `@Cacheable` work internally?

??? question "Reveal answer"
    - **An AOP proxy intercepts the method, builds a key, checks the `CacheManager`, and either returns the cached value or executes and stores the result.**
    - **Mechanism:** `CacheInterceptor` (advice on a proxy) resolves caches by name, generates the key (default: all params via `SimpleKey`; override with `key`/`keyGenerator`/SpEL), then `cache.get(key)` → on miss, invoke + `put`.
    - **Annotations:** `@Cacheable` (read-through), `@CachePut` (always execute, then store — for writes), `@CacheEvict` (invalidate, `allEntries` or by key), `@Caching` to combine.
    - **Same proxy limits as `@Transactional`:** self-invocation bypasses caching; `private`/`final` methods can't be intercepted; only Spring beans are advised.
    - **Failure:** caching `Optional`/nulls needs `unless`/config; exceptions are never cached (good — but retries hammer the DB); mutable cached objects are shared across callers — cache immutable values or serialized copies.
    - **Trade-off:** `sync=true` on `@Cacheable` guards against stampedes only on local (Caffeine) managers — Redis-backed stampedes need different tools.
    - **Takeaway:** `@Cacheable` is method-level cache-aside implemented by a proxy — the same proxy semantics (and limits) as transactions.

### How would you cache a paginated user list with many filter combinations?

??? question "Reveal answer"
    - **The filter space is the enemy: normalize the key, bound the cacheable combinations, and cache hot pages — or rethink whether pagination belongs in cache at all.**
    - **Key design:** canonicalize params (sort filters, lowercase, defaults applied) so `?a=1&b=2` and `?b=2&a=1` share a key; hash the normalized query into the key (`users:page:<sha256>`) — don't put raw PII in keys.
    - **Bound the space:** cache only page 1–N and the top filter combinations; let deep pages and rare filters hit the DB — combinatorial filters × pages can exceed memory and hit-ratio never rewards you.
    - **Invalidation:** a user write can't enumerate affected pages → use short TTLs for lists, a versioned namespace (`users:v3:...`, bump on write), or event-driven eviction.
    - **Alternative:** cache the *entities* (`user:{id}`) and let pages query by ID lists — hit ratio survives pagination better; or materialize the filtered list as a read model.
    - **Takeaway:** pagination caching is key design + cardinality control — canonicalize, bound, and prefer entity-level or versioned-namespace strategies over exact-page-key sprawl.

---

## Related

- [Concepts](concepts.md)
- [Code Review](code-review.md)
- [Solutions](solutions.md)
