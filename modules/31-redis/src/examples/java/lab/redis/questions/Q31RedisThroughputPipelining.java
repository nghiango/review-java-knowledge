package lab.redis.questions;

import static java.nio.charset.StandardCharsets.UTF_8;

import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * Measures why pipelining matters: N individual commands pay N network round trips, while a
 * pipeline sends them in batches and reads the replies back together.
 *
 * <p>Run with a local Redis on localhost:6379, e.g. {@code docker run --rm -p 6379:6379 redis:7}.
 */
public final class Q31RedisThroughputPipelining {

    private static final int COMMANDS = 2_000;
    private static final byte[] KEY = "perf:counter".getBytes(UTF_8);

    public static void main(String[] args) {
        var factory = new LettuceConnectionFactory(new RedisStandaloneConfiguration());
        factory.afterPropertiesSet();
        try {
            var redis = new StringRedisTemplate(factory);
            redis.delete("perf:counter");

            long serialNanos =
                    timed(
                            () -> {
                                for (int i = 0; i < COMMANDS; i++) {
                                    redis.opsForValue().increment("perf:counter"); // 1 RTT each
                                }
                            });

            RedisCallback<Object> batch =
                    connection -> {
                        for (int i = 0; i < COMMANDS; i++) {
                            connection.stringCommands().incr(KEY);
                        }
                        return null;
                    };
            long pipelinedNanos = timed(() -> redis.executePipelined(batch));

            System.out.printf(
                    "serial: %d commands in %d ms -> %.0f ops/s%n",
                    COMMANDS, serialNanos / 1_000_000, COMMANDS * 1e9 / serialNanos);
            System.out.printf(
                    "pipelined: %d commands in %d ms -> %.0f ops/s%n",
                    COMMANDS, pipelinedNanos / 1_000_000, COMMANDS * 1e9 / pipelinedNanos);
            // Even at ~0.1 ms RTT, 2,000 serial commands floor at ~200 ms; the pipelined batch
            // pays roughly one round trip plus server execution time.
            // Pipelining amortizes latency but is NOT atomicity: see Q18/Q-check-then-act.

            redis.delete("perf:counter");
        } finally {
            factory.destroy();
        }
    }

    private static long timed(Runnable work) {
        long start = System.nanoTime();
        work.run();
        return System.nanoTime() - start;
    }

    private Q31RedisThroughputPipelining() {}
}
