package lab.redis.questions;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.util.List;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * Shows Redis's adaptive encodings via OBJECT ENCODING: small collections stay on compact
 * listpack/intset encodings and only convert to hashtable/skiplist once configured thresholds are
 * exceeded. Run against a local Redis 7.x ({@code docker run -p 6379:6379 redis:7}).
 */
public final class Q32RedisMemoryEncodings {

    public static void main(String[] args) {
        var factory = new LettuceConnectionFactory(new RedisStandaloneConfiguration());
        factory.afterPropertiesSet();
        try {
            var redis = new StringRedisTemplate(factory);
            var conn = redis.getRequiredConnectionFactory().getConnection();

            redis.delete("mem:hash:small");
            redis.delete("mem:hash:large");
            redis.delete("mem:set:ints");
            redis.delete("mem:set:mixed");

            // Small hash (<= hash-max-listpack-entries / -value, defaults 128 entries / 64 bytes)
            for (int i = 0; i < 3; i++) {
                redis.opsForHash().put("mem:hash:small", "f" + i, "v" + i);
            }
            // Large hash exceeding the listpack thresholds -> hashtable encoding
            for (int i = 0; i < 200; i++) {
                redis.opsForHash().put("mem:hash:large", "f" + i, "v" + i);
            }
            redis.opsForSet().add("mem:set:ints", "1", "2", "3");
            redis.opsForSet().add("mem:set:mixed", "1", "two");

            for (String key :
                    List.of("mem:hash:small", "mem:hash:large", "mem:set:ints", "mem:set:mixed")) {
                String encoding =
                        new String(
                                (byte[])
                                        conn.execute(
                                                "OBJECT",
                                                "ENCODING".getBytes(UTF_8),
                                                key.getBytes(UTF_8)),
                                UTF_8);
                System.out.printf("%-16s -> %s%n", key, encoding);
            }
            // Expected on Redis 7.x:
            //   mem:hash:small -> listpack     (compact: field+value+entry in one buffer)
            //   mem:hash:large -> hashtable    (per-entry objects + dict overhead)
            //   mem:set:ints   -> intset       (all-integer members)
            //   mem:set:mixed  -> hashtable    (non-integer member forces upgrade)

            redis.delete(
                    List.of("mem:hash:small", "mem:hash:large", "mem:set:ints", "mem:set:mixed"));
        } finally {
            factory.destroy();
        }
    }

    private Q32RedisMemoryEncodings() {}
}
