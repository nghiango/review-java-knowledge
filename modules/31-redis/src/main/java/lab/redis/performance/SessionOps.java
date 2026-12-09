package lab.redis.performance;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

/**
 * Session/maintenance operations implemented with incremental scans, batched reads, and
 * non-blocking deletes so large keyspaces never stall the serialized event loop.
 */
@Service
public final class SessionOps {

    private static final int SCAN_BATCH = 500;

    private final StringRedisTemplate redis;

    public SessionOps(StringRedisTemplate redis) {
        this.redis = Objects.requireNonNull(redis);
    }

    /** Deletes session keys whose last-seen timestamp is older than maxIdle. */
    public int cleanupInactiveSessions(Duration maxIdle, Instant now) {
        int removed = 0;
        List<String> batch = new ArrayList<>(SCAN_BATCH);
        for (String key : scanKeys("session:*")) {
            batch.add(key);
            if (batch.size() == SCAN_BATCH) {
                removed += cleanupBatch(batch, maxIdle, now);
                batch.clear();
            }
        }
        if (!batch.isEmpty()) {
            removed += cleanupBatch(batch, maxIdle, now);
        }
        return removed;
    }

    private int cleanupBatch(List<String> keys, Duration maxIdle, Instant now) {
        // One MGET round trip per batch instead of one GET per key.
        List<String> lastSeenValues = redis.opsForValue().multiGet(keys);
        List<String> stale = new ArrayList<>(keys.size());
        for (int i = 0; i < keys.size(); i++) {
            String lastSeenRaw = lastSeenValues == null ? null : lastSeenValues.get(i);
            if (isStale(lastSeenRaw, maxIdle, now)) {
                stale.add(keys.get(i));
            }
        }
        if (stale.isEmpty()) {
            return 0;
        }
        // UNLINK reclaims memory asynchronously — safe on large session payloads.
        Long unlinked = redis.unlink(stale);
        return unlinked == null ? 0 : unlinked.intValue();
    }

    /** Streams every blacklisted IP to the sink without materializing the whole set. */
    public void exportBlacklist(Consumer<String> sink) {
        try (Cursor<String> cursor =
                redis.opsForSet()
                        .scan(
                                "security:ip-blacklist",
                                ScanOptions.scanOptions().match("*").count(SCAN_BATCH).build())) {
            cursor.forEachRemaining(sink);
        }
    }

    /** Rebuilds a daily leaderboard by paging score keys client-side, then batched ZADD. */
    public long rebuildDailyLeaderboard(String day) {
        String boardKey = "board:" + day;
        long written = 0;
        List<String> batch = new ArrayList<>(SCAN_BATCH);
        for (String key : scanKeys("score:" + day + ":*")) {
            batch.add(key);
            if (batch.size() == SCAN_BATCH) {
                written += zaddBatch(boardKey, batch);
                batch.clear();
            }
        }
        if (!batch.isEmpty()) {
            written += zaddBatch(boardKey, batch);
        }
        return written;
    }

    private long zaddBatch(String boardKey, List<String> scoreKeys) {
        List<String> scores = redis.opsForValue().multiGet(scoreKeys);
        if (scores == null) {
            return 0;
        }
        return redis.execute(
                (RedisCallback<Long>)
                        connection -> {
                            long n = 0;
                            for (int i = 0; i < scoreKeys.size(); i++) {
                                String raw = scores.get(i);
                                if (raw != null) {
                                    connection
                                            .zSetCommands()
                                            .zAdd(
                                                    boardKey.getBytes(UTF_8),
                                                    Double.parseDouble(raw),
                                                    scoreKeys.get(i).getBytes(UTF_8));
                                    n++;
                                }
                            }
                            return n;
                        },
                true); // pipeline: one round trip for the whole ZADD batch
    }

    private Iterable<String> scanKeys(String pattern) {
        return () ->
                new java.util.Iterator<>() {
                    private final Cursor<String> cursor =
                            redis.scan(
                                    ScanOptions.scanOptions()
                                            .match(pattern)
                                            .count(SCAN_BATCH)
                                            .build());

                    @Override
                    public boolean hasNext() {
                        return cursor.hasNext();
                    }

                    @Override
                    public String next() {
                        return cursor.next();
                    }
                };
    }

    private static boolean isStale(String lastSeenRaw, Duration maxIdle, Instant now) {
        if (lastSeenRaw == null) {
            return true;
        }
        return Instant.ofEpochMilli(Long.parseLong(lastSeenRaw)).isBefore(now.minus(maxIdle));
    }
}
