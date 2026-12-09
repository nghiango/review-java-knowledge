# Redis Exercises

Hands-on exercises to practice atomic Redis scripting.

---

## Exercise 1: Implement an Atomic Sliding-Window Rate Limiter Using Redis Sorted Sets

Implement a distributed sliding-window rate limiter using Redis Sorted Sets (`ZADD`, `ZREMRANGEBYSCORE`, `ZCARD`) wrapped in an atomic Lua script to prevent race conditions.

### Requirements
- Execute within an atomic Lua script to ensure zero race conditions between sliding window evaluation and counter increment.
- Set member score = current timestamp in milliseconds.
- Remove elements older than `(currentTimeMs - windowSizeMs)`.
- Count remaining elements (`ZCARD`). If count `< limit`, add member (`ZADD`) and return `true`; else return `false`.
- Set TTL on the key to `windowSizeMs / 1000 + 1` to prevent storage leaks.

??? question "Reveal solution"
    ```java
    @Component
    public class RedisSlidingWindowRateLimiter {

        private final StringRedisTemplate redisTemplate;
        private final RedisScript<Long> rateLimitScript;

        public RedisSlidingWindowRateLimiter(StringRedisTemplate redisTemplate) {
            this.redisTemplate = redisTemplate;

            String lua =
                    """
                    local key = KEYS[1]
                    local now = tonumber(ARGV[1])
                    local window = tonumber(ARGV[2])
                    local limit = tonumber(ARGV[3])
                    local clearBefore = now - window

                    redis.call('ZREMRANGEBYSCORE', key, 0, clearBefore)
                    local currentRequests = redis.call('ZCARD', key)

                    if currentRequests < limit then
                        redis.call('ZADD', key, now, now .. '-' .. math.random(100000))
                        redis.call('EXPIRE', key, math.ceil(window / 1000) + 1)
                        return 1
                    else
                        return 0
                    end
                    """;
            this.rateLimitScript = RedisScript.of(lua, Long.class);
        }

        public boolean isAllowed(String clientKey, int limit, Duration window) {
            long now = System.currentTimeMillis();
            long windowMs = window.toMillis();

            Long result =
                    redisTemplate.execute(
                            rateLimitScript,
                            List.of("rate:limit:" + clientKey),
                            String.valueOf(now),
                            String.valueOf(windowMs),
                            String.valueOf(limit));

            return result != null && result == 1L;
        }
    }
    ```

    **How the script works, line by line:**

    1. `ZREMRANGEBYSCORE key 0 (now - window)` — evicts every request timestamp older than the
       sliding window, so `ZCARD` counts only recent requests.
    2. `ZCARD key` — the number of requests still inside the window.
    3. If under the limit: `ZADD key now now-<rand>` inserts this request (the random suffix
       keeps members unique so two requests in the same millisecond don't collide), and
       `EXPIRE` bounds the key's lifetime so idle clients don't leak memory.
    4. Returns `1` = allowed, `0` = rejected.

    Doing this as separate Java calls (`ZREMRANGEBYSCORE`, `ZCARD`, decide, `ZADD`) is exactly
    the [check-then-act race](concepts.md#redis-check-then-act-atomic-commands-do-not-make-a-workflow-atomic):
    two concurrent requests could both see `count < limit` and both insert, breaching the
    quota. In the script, the count and the admission decision are one atomic step.

## Related

- [Redis concepts](concepts.md)
- [Redis questions](questions.md)
