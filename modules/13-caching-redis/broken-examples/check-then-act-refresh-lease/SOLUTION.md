# Solution: Check-then-act refresh lease

## Annotated code

<!-- --8<-- [start:annotated] -->
```java
package lab.cachingredis.broken.checkthenact;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
public final class RefreshLeaseService {
    private final StringRedisTemplate redis;
    private final String namespace;

    public RefreshLeaseService(StringRedisTemplate redis,
            @Value("${lab.redis.namespace:redis-use-cases}") String namespace) {
        this.redis = redis;
        this.namespace = namespace;
    }

    public Optional<UUID> tryAcquireRefresh(UUID productId) {
        String key = namespace + ":refresh:" + productId;
        // Concurrency issue: Another worker can pass this same check before either SET runs.
        if (Boolean.TRUE.equals(redis.hasKey(key))) {
            return Optional.empty();
        }
        UUID owner = UUID.randomUUID();
        // Reliability issue: A crash after SET but before EXPIRE leaves a key without a deadline.
        redis.opsForValue().set(key, owner.toString());
        redis.expire(key, Duration.ofSeconds(10));
        return Optional.of(owner);
    }

    public void releaseRefresh(UUID productId) {
        // Concurrency issue: An expired owner can delete the current owner's replacement lease.
        redis.delete(namespace + ":refresh:" + productId);
    }
}
```
<!-- --8<-- [end:annotated] -->

## Issues

| # | Category | Severity | Location | Summary |
|---|---|---|---|---|
| 1 | Concurrency issue | High | `tryAcquireRefresh` | Existence check and unconditional write are separate operations. |
| 2 | Reliability issue | High | `tryAcquireRefresh` | Value and expiry are written separately. |
| 3 | Concurrency issue | High | `releaseRefresh` | Release does not verify ownership atomically. |

## Issue details

### Non-atomic Redis lease acquisition

<!-- --8<-- [start:acquisition] -->
**Type:** Concurrency issue · **Severity:** High · **Difficulty:** Intermediate  
**Technology:** Spring Data Redis, Redis · **Interview frequency:** High · **Production impact:** High

**Location:** `RefreshLeaseService.tryAcquireRefresh`

#### Problem
Two callers can both return a successful claim for the same resource.

#### Why it happens
Both observe an absent key before either unconditional `SET`; Redis serializes commands,
not the entire Java method or the gap between requests.

#### Production impact
Duplicate refreshes multiply expensive database work at exactly the time a hot cache is empty.

#### Broken implementation
The existence check followed by `opsForValue().set` in the annotated source is not one operation.

#### Correct implementation
Use `RedisUseCases.tryAcquireRefresh`: `setIfAbsent` with a duration sends conditional creation
and expiry together. Only the successful caller gets a lease token.

#### Why the solution works
Conditional creation makes the existence decision at the same Redis execution point as the write.

#### Trade-offs
This is a lease for duplicate-work suppression. Failover, expiry, and paused workers still
prevent it from being a complete mutual-exclusion guarantee for external writes.

#### How to detect it
Force both existence checks before either write; observe two successful Java decisions and
one overwritten Redis token. Measure concurrent refreshes per product in production.

#### Interview follow-up
Why does wrapping this Java method in `synchronized` not coordinate different JVMs?

#### Related
[Concept and code comparison](/topics/caching-redis/concepts.md#redis-check-then-act-atomic-commands-do-not-make-a-workflow-atomic) ·
[Review](/topics/caching-redis/code-review.md#check-then-act-refresh-lease) ·
[Correct implementation](/topics/caching-redis/solutions.md#check-then-act-refresh-lease)
<!-- --8<-- [end:acquisition] -->

### Separate Redis value and expiry writes

<!-- --8<-- [start:expiry] -->
**Type:** Reliability issue · **Severity:** High · **Difficulty:** Intermediate  
**Technology:** Spring Data Redis, Redis TTL · **Interview frequency:** High · **Production impact:** High

**Location:** `RefreshLeaseService.tryAcquireRefresh`

#### Problem
A newly created lease can exist without an expiration deadline.

#### Why it happens
The process can fail after `SET` succeeds but before the separate `EXPIRE` reaches Redis.

#### Production impact
An abandoned key can suppress future refreshes indefinitely instead of recovering after ten seconds.

#### Broken implementation
The adjacent `set` and `expire` Java calls are separate network operations, even if the client pipelines them.

#### Correct implementation
Use `RedisUseCases.tryAcquireRefresh`, which supplies the duration to `setIfAbsent` in the same command.

#### Why the solution works
The successful conditional write installs the token and its TTL together; there is no client crash gap.

#### Trade-offs
A TTL bounds lease lifetime, not task lifetime. Choose a bounded refresh deadline and do not assume
expiry stops a paused worker. A command timeout can still leave acquisition outcome unknown.

#### How to detect it
Check `TTL`: `-1` means a key exists without expiry. The integration test examines this state
between the two commands without sleeping or killing a process.

#### Interview follow-up
Why does pipelining reduce latency without guaranteeing all-or-nothing execution?

#### Related
[Concept and code comparison](/topics/caching-redis/concepts.md#redis-check-then-act-atomic-commands-do-not-make-a-workflow-atomic) ·
[Review](/topics/caching-redis/code-review.md#check-then-act-refresh-lease) ·
[Correct implementation](/topics/caching-redis/solutions.md#check-then-act-refresh-lease)
<!-- --8<-- [end:expiry] -->

### Redis lease release without an ownership check

<!-- --8<-- [start:release] -->
**Type:** Concurrency issue · **Severity:** High · **Difficulty:** Intermediate  
**Technology:** Redis Lua, Spring Data Redis · **Interview frequency:** High · **Production impact:** High

**Location:** `RefreshLeaseService.releaseRefresh`

#### Problem
A slow worker can delete another worker's valid lease.

#### Why it happens
Worker A's lease expires, worker B acquires the key, then A resumes and deletes it using only the product ID.

#### Production impact
A third worker can start refreshing while B is already working, increasing load and confusing ownership.

#### Broken implementation
`redis.delete` neither receives nor compares the claimant's owner token.

#### Correct implementation
Use `RedisUseCases.releaseRefresh`: its Lua script compares the token and deletes only on a match.

#### Why the solution works
No other Redis command can replace the key between the script's comparison and conditional delete.
A separate `GET` followed by `DEL` would introduce another check-then-act race.

#### Trade-offs
Token-checked release prevents deleting a replacement lease; it does not stop a stale worker's
external writes. Critical storage operations need their own constraints or suitable fencing.

#### How to detect it
Replace the stored token with a new owner before releasing the old lease; assert the old release
returns false and the new token remains. This is covered by the real-Redis integration test.

#### Interview follow-up
Why must fencing be enforced by the protected storage, not merely checked by the worker?

#### Related
[Concept and code comparison](/topics/caching-redis/concepts.md#redis-check-then-act-atomic-commands-do-not-make-a-workflow-atomic) ·
[Review](/topics/caching-redis/code-review.md#check-then-act-refresh-lease) ·
[Correct implementation](/topics/caching-redis/solutions.md#check-then-act-refresh-lease)
<!-- --8<-- [end:release] -->

## Correct implementation

Package: `lab.cachingredis.patterns`. The correct counterpart is
`src/main/java/lab/cachingredis/patterns/RedisUseCases.java`, specifically its
`tryAcquireRefresh`, `releaseRefresh`, `RELEASE` script, and `Lease` value type.
Its existing Spring wiring is `RedisUseCaseConfiguration`.

The Testcontainers test `RedisUseCasesIntegrationTest` reproduces the broken command ordering,
checks the missing-TTL window, verifies one winner among eight simultaneous conditional claims,
and rejects stale-owner release. Neither the review target nor annotated answers are part of
the ordinary main build; the source target is checked by `compileBrokenExamples`.

[Explanation and trade-offs](/topics/caching-redis/solutions.md#check-then-act-refresh-lease)
