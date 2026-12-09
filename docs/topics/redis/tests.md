# Redis Tests

## Redis Testing Strategy

Redis semantics are infrastructure semantics: TTLs, conditional `SET`, Lua atomicity, and
pub/sub delivery cannot be proven with mocks. Test against a real Redis container.

1. **Real command semantics**: `SET NX PX`, `INCR`, TTL expiry, and Lua scripts execute against
   live Redis via `SharedRedisContainer` (Testcontainers).
2. **Race-condition proof**: the check-then-act tests force both existence checks before either
   write, show the missing-TTL gap between `SET` and `EXPIRE`, and race eight contenders against
   the fixed conditional acquisition — asserting exactly one winner.
3. **Ownership safety**: stale-owner release must fail and leave the replacement token intact.
4. **Listener delivery**: Spring `RedisMessageListenerContainer` receives Pub/Sub publications
   (Awaitility, never `Thread.sleep`).

## Test Suite Overview

```bash
./gradlew :modules:31-redis:test
./gradlew :modules:31-redis:integrationTest
```

| Test Class | Invariant Proved | Technique |
|---|---|---|
| `RedisIntegrationTest` | Real Redis container executes SET/GET with TTL and atomic SETNX locks | Lettuce + `SharedRedisContainer` (Docker) |
| `RedisUseCasesIntegrationTest` | Cart capacity Lua, rate limits, owner-checked leases, rankings, counters, presence, Pub/Sub, GEO; check-then-act race reproduced and fixed | `StringRedisTemplate` + `CountDownLatch`-synchronized contenders |

## Key Test Snippets

### Proving the Check-Then-Act Race and the Atomic Fix

```java
--8<-- "modules/31-redis/src/integrationTest/java/lab/redis/RedisUseCasesIntegrationTest.java"
```

### Proving Real Redis Container Distributed Lock

```java
--8<-- "modules/31-redis/src/integrationTest/java/lab/redis/RedisIntegrationTest.java"
```

## Related

- [Redis solutions](solutions.md)
- [Redis code review](code-review.md)
- [Redis production](production.md)
