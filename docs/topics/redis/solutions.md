# Redis Solutions

Production-grade implementations corresponding to the code review exercises.

## Check-then-act refresh lease


The correct counterpart is the existing `lab.caching.patterns.RedisUseCases` bean,
registered by `RedisUseCaseConfiguration`. Only its refresh-lease methods are relevant here.

### Implementation

```java
--8<-- "modules/31-redis/src/main/java/lab/redis/usecases/RedisUseCases.java:120:129"
--8<-- "modules/31-redis/src/main/java/lab/redis/usecases/RedisUseCases.java:49:60"
--8<-- "modules/31-redis/src/main/java/lab/redis/usecases/RedisUseCases.java:131:138"
--8<-- "modules/31-redis/src/main/java/lab/redis/usecases/RedisUseCases.java:222:227"
```

### Why it works

1. Conditional `SET` makes the absence decision and creation one server operation.
2. Its duration installs the ten-second TTL in that same operation, removing the separate-expiry crash window.
3. The Lua release script checks the UUID owner token and deletes only on a match, without interleaving.

A successful caller performs bounded refresh work and releases its lease in `finally`.
A caller receiving an empty result does not start work as an owner. A timeout leaves the
outcome uncertain and must not be treated as proof that acquisition failed on the server.

### Trade-offs and verification

Lease expiry and failover still allow overlapping external work; this is not a safety-critical
storage lock. Token-checked release prevents deleting another owner's key, not stale writes.
Use authoritative storage constraints or appropriate fencing for business invariants.

`RedisUseCasesIntegrationTest` forces the broken check/write ordering, inspects the separate
expiry gap, races eight real Redis contenders against the fixed acquisition, and verifies
that an old owner cannot release a replacement token.

[Race walkthrough and Broken/Correct comparison](concepts.md#redis-check-then-act-atomic-commands-do-not-make-a-workflow-atomic) ·
[Review target](code-review.md#check-then-act-refresh-lease)

## Slow Redis operations

The correct counterpart is `lab.redis.performance.SessionOps`, backed by
`RedisPerformanceIntegrationTest` on a real Redis container.

### Implementation

```java
--8<-- "modules/31-redis/src/main/java/lab/redis/performance/SessionOps.java"
```

### Why it works

1. `SCAN` cursors replace `KEYS` — incremental batches yield the event loop between iterations.
2. `multiGet` (`MGET`) replaces per-key `GET` loops — one round trip per 500-key batch.
3. `UNLINK` replaces `DEL` — large value reclamation happens off the event loop.
4. `SSCAN` streaming replaces `SMEMBERS` — bounded memory and interleaved loop time.
5. The leaderboard rebuild pages keys client-side and pipelines `ZADD` batches — no `KEYS`
   inside Lua, no giant atomic script window, cluster-safe.

### Trade-offs and verification

Scans are not snapshots — keys created or deleted mid-iteration may be missed or revisited;
fine for maintenance jobs. The paged rebuild loses script atomicity; strict atomicity needs
restructured data, not bigger scripts.

The integration test verifies stale-only cleanup over 100 keys, streaming export of a
10k-member set, and a 1.2k-score rebuild with correct scores.

[Performance engineering concepts](concepts.md#redis-performance-engineering) ·
[Review target](code-review.md#slow-redis-operations)

## Related

- [Redis concepts](concepts.md)
- [Redis code review](code-review.md)
