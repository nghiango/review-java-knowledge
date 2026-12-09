package lab.redis.questions;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.util.Properties;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;

/**
 * Tail-latency triage: pulls the INFO fields that distinguish the common causes of Redis p99 spikes
 * — fork stalls (RDB/AOF rewrite), eviction pressure, blocked clients, and fragmentation — plus the
 * SLOWLOG length. Run against a local Redis.
 */
public final class Q33RedisTailLatencyTriage {

    public static void main(String[] args) {
        var factory = new LettuceConnectionFactory(new RedisStandaloneConfiguration());
        factory.afterPropertiesSet();
        try {
            var conn = factory.getConnection();
            Properties memory = conn.serverCommands().info("memory");
            Properties persistence = conn.serverCommands().info("persistence");
            Properties stats = conn.serverCommands().info("stats");
            Properties clients = conn.serverCommands().info("clients");

            // 1. Fork stalls: latest_fork_usec spikes correlate with BGSAVE/AOF-rewrite stalls
            //    (Copy-On-Write page duplication blocks the event loop).
            System.out.println(
                    "latest_fork_usec        = " + persistence.getProperty("latest_fork_usec"));
            System.out.println(
                    "aof_rewrite_in_progress = "
                            + persistence.getProperty("aof_rewrite_in_progress"));

            // 2. Memory pressure: evictions mean maxmemory-policy is shedding keys mid-request;
            //    fragmentation > 1.5 suggests allocator churn (consider activedefrag).
            System.out.println(
                    "used_memory_rss          = " + memory.getProperty("used_memory_rss"));
            System.out.println(
                    "mem_fragmentation_ratio  = " + memory.getProperty("mem_fragmentation_ratio"));
            System.out.println("evicted_keys             = " + stats.getProperty("evicted_keys"));
            System.out.println("expired_keys             = " + stats.getProperty("expired_keys"));

            // 3. Blocked/slow clients: blocked_clients > 0 means someone holds a BLPOP-type
            //    wait or a long command; reject_connections reveals maxclients churn.
            System.out.println(
                    "blocked_clients          = " + clients.getProperty("blocked_clients"));
            System.out.println(
                    "rejected_connections     = " + stats.getProperty("rejected_connections"));

            // 4. Slowlog length: entries are the forensic record of commands that exceeded
            //    slowlog-log-slower-than (default 10 ms).
            Object slowlogLen = conn.execute("SLOWLOG", "LEN".getBytes(UTF_8));
            System.out.println("slowlog entries          = " + slowlogLen);
        } finally {
            factory.destroy();
        }
    }

    private Q33RedisTailLatencyTriage() {}
}
