# Redis Code Review

Review each clean source before expanding its answer.

## Check-then-act refresh lease


A product-cache refresh service coordinates replicas through a ten-second Redis lease.
Review concurrent claims, failures between network calls, and release after a slow worker
resumes. Write findings before opening the reveal.

```java
--8<-- "modules/31-redis/broken-examples/check-then-act-refresh-lease/RefreshLeaseService.java"
```

??? warning "Reveal issues"

    --8<-- "modules/31-redis/broken-examples/check-then-act-refresh-lease/SOLUTION.md:annotated"

    ### Non-atomic Redis lease acquisition

    --8<-- "modules/31-redis/broken-examples/check-then-act-refresh-lease/SOLUTION.md:acquisition"

    ### Separate Redis value and expiry writes

    --8<-- "modules/31-redis/broken-examples/check-then-act-refresh-lease/SOLUTION.md:expiry"

    ### Redis lease release without an ownership check

    --8<-- "modules/31-redis/broken-examples/check-then-act-refresh-lease/SOLUTION.md:release"

[Correct implementation](solutions.md#check-then-act-refresh-lease)

---

## Slow Redis operations

A maintenance service cleans stale sessions, exports a security blacklist, and rebuilds a
daily leaderboard on a Redis instance that also serves user traffic. Review command complexity,
round-trip count, reclaim behavior, script cost, and cluster compatibility.

```java
--8<-- "modules/31-redis/broken-examples/slow-redis-operations/SessionCleanupService.java"
```

??? warning "Reveal issues"

    --8<-- "modules/31-redis/broken-examples/slow-redis-operations/SOLUTION.md:annotated"

    ### Full keyspace scan with KEYS

    --8<-- "modules/31-redis/broken-examples/slow-redis-operations/SOLUTION.md:keysscan"

    ### One round trip per key

    --8<-- "modules/31-redis/broken-examples/slow-redis-operations/SOLUTION.md:rt"

    ### Synchronous delete of large keys

    --8<-- "modules/31-redis/broken-examples/slow-redis-operations/SOLUTION.md:del"

    ### SMEMBERS on a large set

    --8<-- "modules/31-redis/broken-examples/slow-redis-operations/SOLUTION.md:smembers"

    ### KEYS inside a Lua script

    --8<-- "modules/31-redis/broken-examples/slow-redis-operations/SOLUTION.md:luakeys"

[Correct implementation](solutions.md#slow-redis-operations)

## Related

- [Redis concepts](concepts.md)
- [Redis solutions](solutions.md)
