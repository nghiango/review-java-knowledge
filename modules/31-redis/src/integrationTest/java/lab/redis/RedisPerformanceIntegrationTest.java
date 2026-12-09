package lab.redis;

import static org.assertj.core.api.Assertions.assertThat;

import io.lettuce.core.RedisClient;
import io.lettuce.core.RedisURI;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.api.sync.RedisCommands;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import lab.redis.performance.SessionOps;
import lab.testsupport.SharedRedisContainer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;

class RedisPerformanceIntegrationTest {

    private static RedisClient redisClient;
    private static StatefulRedisConnection<String, String> connection;
    private static RedisCommands<String, String> sync;
    private static StringRedisTemplate redis;
    private static SessionOps ops;

    @BeforeAll
    static void startRedis() {
        GenericContainer<?> container = SharedRedisContainer.instance();
        redisClient =
                RedisClient.create(
                        RedisURI.Builder.redis(container.getHost(), container.getFirstMappedPort())
                                .build());
        connection = redisClient.connect();
        sync = connection.sync();
        var factory =
                new LettuceConnectionFactory(container.getHost(), container.getFirstMappedPort());
        factory.afterPropertiesSet();
        redis = new StringRedisTemplate(factory);
        ops = new SessionOps(redis);
    }

    @AfterAll
    static void closeRedis() {
        if (connection != null) connection.close();
        if (redisClient != null) redisClient.shutdown();
    }

    @BeforeEach
    void clean() {
        sync.flushall();
    }

    @Test
    void cleanupInactiveSessions_scanFindsAndUnlinksOnlyStaleKeys() {
        long now = Instant.now().toEpochMilli();
        long stale = now - Duration.ofHours(2).toMillis();
        for (int i = 0; i < 50; i++) {
            sync.set("session:stale:" + i, String.valueOf(stale));
            sync.set("session:fresh:" + i, String.valueOf(now));
        }

        int removed = ops.cleanupInactiveSessions(Duration.ofHours(1), Instant.now());

        assertThat(removed).isEqualTo(50);
        assertThat(sync.keys("session:stale:*")).isEmpty();
        assertThat(sync.keys("session:fresh:*")).hasSize(50);
    }

    @Test
    void exportBlacklist_streamsAllMembersWithoutMaterializing() {
        for (int i = 0; i < 10_000; i++) {
            sync.sadd("security:ip-blacklist", "10.0.0." + i);
        }
        var collected = new ArrayList<String>();

        ops.exportBlacklist(collected::add);

        assertThat(collected).hasSize(10_000);
        assertThat(sync.scard("security:ip-blacklist")).isEqualTo(10_000);
    }

    @Test
    void rebuildDailyLeaderboard_writesScoresViaBatchedZadd() {
        for (int i = 0; i < 1_200; i++) {
            sync.set("score:2024-01-15:user:" + i, String.valueOf(i * 10));
        }

        long written = ops.rebuildDailyLeaderboard("2024-01-15");

        assertThat(written).isEqualTo(1_200);
        assertThat(sync.zcard("board:2024-01-15")).isEqualTo(1_200);
        assertThat(sync.zscore("board:2024-01-15", "score:2024-01-15:user:5")).isEqualTo(50.0);
    }
}
