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
        Set<String> keys = redis.keys("session:*");
        if (keys == null) {
            return 0;
        }
        int removed = 0;
        for (String key : keys) {
            String lastSeenRaw = redis.opsForValue().get(key);
            if (isStale(lastSeenRaw, maxIdle, now)) {
                redis.delete(key);
                removed++;
            }
        }
        return removed;
    }

    /** Returns every blacklisted IP for the nightly audit export. */
    public List<String> exportBlacklist() {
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
