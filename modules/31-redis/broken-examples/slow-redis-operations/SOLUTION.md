# Solution: Slow Redis operations

## Annotated code

<!-- --8<-- [start:annotated] -->
```java
package lab.redis.broken.slowops;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

@Service
public final class SessionCleanupService {

    private static final DefaultRedisScript<Long> REBUILD_BOARD =
            new DefaultRedisScript<>(
                    """
            // Performance issue: KEYS inside a Lua script runs a full keyspace
            // scan inside the atomic script window — worst-case blocking, and
            // it fails in Redis Cluster (keys span multiple slots).
            local keys = redis.call('KEYS', 'score:' .. ARGV[1] .. ':*')
            for _, k in ipairs(keys) do
                local v = redis.call('GET', k)
                redis.call('ZADD', 'board:' .. ARGV[1], tonumber(v), k)
            end
            return #keys
            """,
                    Long.class);

    private final StringRedisTemplate redis;

    public SessionCleanupService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /** Deletes session keys whose last-seen timestamp is older than maxIdle. */
    public int cleanupInactiveSessions(Duration maxIdle, Instant now) {
        // Performance issue: KEYS scans the whole keyspace on the serialized
        // event loop — every other client stalls while it runs.
        Set<String> keys = redis.keys("session:*");
        if (keys == null) {
            return 0;
        }
        int removed = 0;
        for (String key : keys) {
            // Performance issue: one GET per key costs N round trips.
            String lastSeenRaw = redis.opsForValue().get(key);
            if (isStale(lastSeenRaw, maxIdle, now)) {
                // Performance issue: DEL reclaims the value synchronously;
                // large payloads block the event loop. UNLINK defers reclaim.
                redis.delete(key);
                removed++;
            }
        }
        return removed;
    }

    /** Returns every blacklisted IP for the nightly audit export. */
    public List<String> exportBlacklist() {
        // Performance issue: SMEMBERS materializes the entire set in one
        // command — O(N) event-loop time and a giant reply buffer.
        Set<String> members = redis.opsForSet().members("security:ip-blacklist");
        return members == null ? List.of() : List.copyOf(members);
    }

    /** Rebuilds a daily leaderboard by aggregating all per-user score keys. */
    public long rebuildDailyLeaderboard(String day) {
        Long count = redis.execute(REBUILD_BOARD, List.of(), day);
        return count == null ? 0 : count;
    }

    private static boolean isStale(String lastSeenRaw, Duration maxIdle, Instant now) {
        if (lastSeenRaw == null) {
            return true;
        }
        return Instant.ofEpochMilli(Long.parseLong(lastSeenRaw)).isBefore(now.minus(maxIdle));
    }
}
```
<!-- --8<-- [end:annotated] -->

## Issues

| # | Category | Severity | Location | Summary |
|---|---|---|---|---|
| 1 | Performance issue | High | `cleanupInactiveSessions` | `KEYS` full-keyspace scan blocks the event loop |
| 2 | Performance issue | High | `cleanupInactiveSessions` | N serial `GET`s pay N round trips |
| 3 | Performance issue | Medium | `cleanupInactiveSessions` | `DEL` reclaims large values on the event loop |
| 4 | Performance issue | High | `exportBlacklist` | `SMEMBERS` materializes a large set in one blocking command |
| 5 | Performance issue | High | `REBUILD_BOARD` script | `KEYS` inside Lua: blocking scan inside the atomic window, breaks in Cluster |

## Issue details

### Full keyspace scan with KEYS

<!-- --8<-- [start:keysscan] -->
**Type:** Performance issue · **Severity:** High · **Difficulty:** Intermediate  
**Technology:** Redis commands · **Interview frequency:** High · **Production impact:** High

**Location:** `SessionCleanupService.cleanupInactiveSessions`

#### Problem
`KEYS pattern` walks the entire keyspace in one event-loop pass.

#### Why it happens
Command execution is serialized; a scan over 10M keys is a single command that stalls every
other client for its whole duration. It also produces a giant intermediate result set.

#### Production impact
User-facing commands queue behind the scan; latency spikes look like a Redis outage.

#### Broken implementation
`redis.keys("session:*")`

#### Correct implementation
`SessionOps.scanKeys` uses `SCAN` (via `ScanOptions.match(...).count(500)`) — incremental
cursors that yield the loop between batches.

#### Trade-offs
`SCAN` is not a snapshot: keys added/removed during iteration may be missed or revisited.
Acceptable for maintenance jobs; never for correctness-critical reads.

#### How to detect it
`SLOWLOG` shows `KEYS`; latency spikes correlate with maintenance windows.

#### Interview follow-up
Why is `SCAN COUNT 500` still not free, and what does COUNT actually bound?

#### Related
[Redis performance engineering](/topics/redis/concepts.md#redis-performance-engineering) ·
[Correct implementation](/topics/redis/solutions.md#slow-redis-operations)
<!-- --8<-- [end:keysscan] -->

### One round trip per key

<!-- --8<-- [start:rt] -->
**Type:** Performance issue · **Severity:** High · **Difficulty:** Intermediate  
**Technology:** Spring Data Redis · **Interview frequency:** High · **Production impact:** Medium

**Location:** `SessionCleanupService.cleanupInactiveSessions`

#### Problem
A `GET` per key costs one network round trip each — with 0.5 ms RTT, 10k keys ≈ 5 s of pure latency.

#### Correct implementation
`SessionOps.cleanupBatch` uses `multiGet` (one `MGET` per 500-key batch).

#### How to detect it
Command statistics (`INFO commandstats`) show GET counts proportional to the loop size.

#### Interview follow-up
When would you pipeline instead of `MGET`, and what does each lose?

#### Related
[Throughput section](/topics/redis/concepts.md#1-throughput-kill-round-trips-not-commands) ·
[Correct implementation](/topics/redis/solutions.md#slow-redis-operations)
<!-- --8<-- [end:rt] -->

### Synchronous delete of large keys

<!-- --8<-- [start:del] -->
**Type:** Performance issue · **Severity:** Medium · **Difficulty:** Intermediate  
**Technology:** Redis memory management · **Interview frequency:** Medium · **Production impact:** Medium

**Location:** `SessionCleanupService.cleanupInactiveSessions`

#### Problem
`DEL` frees the value's memory on the event loop; reclaiming a large structure stalls clients.

#### Correct implementation
`SessionOps.cleanupBatch` uses `redis.unlink(stale)` — same semantics, deferred reclaim.

#### Trade-offs
`UNLINK` only moves the cost; total memory pressure is unchanged.

#### Related
[Correct implementation](/topics/redis/solutions.md#slow-redis-operations)
<!-- --8<-- [end:del] -->

### SMEMBERS on a large set

<!-- --8<-- [start:smembers] -->
**Type:** Performance issue · **Severity:** High · **Difficulty:** Intermediate  
**Technology:** Redis commands · **Interview frequency:** High · **Production impact:** Medium

**Location:** `SessionCleanupService.exportBlacklist`

#### Problem
`SMEMBERS` returns the whole set in one command — O(N) loop time plus a giant reply buffer.

#### Correct implementation
`SessionOps.exportBlacklist` streams via `SSCAN` (`opsForSet().scan`) and hands each member to
a consumer — bounded memory and interleaved event-loop time.

#### Related
[Slow-command table](/topics/redis/concepts.md#3-slow-commands-block-everyone) ·
[Correct implementation](/topics/redis/solutions.md#slow-redis-operations)
<!-- --8<-- [end:smembers] -->

### KEYS inside a Lua script

<!-- --8<-- [start:luakeys] -->
**Type:** Performance issue · **Severity:** High · **Difficulty:** Senior  
**Technology:** Redis Lua, Redis Cluster · **Interview frequency:** High · **Production impact:** High

**Location:** `SessionCleanupService.REBUILD_BOARD`

#### Problem
The script runs `KEYS` *inside* the atomic script window: a full keyspace scan plus a `GET` and
`ZADD` per key, all while holding the event loop. In Redis Cluster it also fails — the pattern
spans multiple hash slots (`CROSSSLOT`).

#### Correct implementation
`SessionOps.rebuildDailyLeaderboard` iterates with `SCAN` client-side, batches reads with
`MGET`, and writes with a pipelined `ZADD` batch — no full scan, no giant script window.

#### Trade-offs
Loses the script's atomicity: the board reflects a paged snapshot. For a maintenance rebuild
that is correct; for strict atomicity, restructure data (single sorted set, hash-tagged slot).

#### How to detect it
`SLOWLOG` shows a single `EVALSHA` entry with huge duration; cluster deployments throw
`CROSSSLOT`.

#### Interview follow-up
How would you make this rebuild slot-safe on a cluster?

#### Related
[Check-then-act and Lua boundaries](/topics/redis/concepts.md#redis-check-then-act-atomic-commands-do-not-make-a-workflow-atomic) ·
[Correct implementation](/topics/redis/solutions.md#slow-redis-operations)
<!-- --8<-- [end:luakeys] -->

## Correct implementation

Package: `lab.redis.performance` — `src/main/java/lab/redis/performance/SessionOps.java`.
`RedisPerformanceIntegrationTest` proves on real Redis: stale-only cleanup via SCAN+UNLINK,
streaming export of a 10k-member set, and a 1.2k-score leaderboard rebuild via batched ZADD.

[Explanation and trade-offs](/topics/redis/solutions.md#slow-redis-operations)
