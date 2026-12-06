package lab.cachingredis.patterns;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Duration;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;
import java.util.concurrent.locks.LockSupport;
import lab.cachingredis.stalecache.Product;
import lab.cachingredis.stalecache.ProductRepository;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

public final class TwoTierProductCache {

    private static final Duration LEASE = Duration.ofSeconds(3);
    private static final Duration WAIT = Duration.ofMillis(250);
    private static final DefaultRedisScript<Long> PUBLISH =
            new DefaultRedisScript<>(
                    """
                    if redis.call('GET', KEYS[1]) ~= ARGV[1] then return 0 end
                    redis.call('SET', KEYS[2], ARGV[2], 'EX', 30)
                    redis.call('DEL', KEYS[1])
                    return 1
                    """,
                    Long.class);
    private static final DefaultRedisScript<Long> RELEASE =
            new DefaultRedisScript<>(
                    """
                    if redis.call('GET', KEYS[1]) == ARGV[1] then
                        return redis.call('DEL', KEYS[1])
                    end
                    return 0
                    """,
                    Long.class);

    private final Cache<Long, Product> local =
            Caffeine.newBuilder().maximumSize(10_000).expireAfterWrite(Duration.ofSeconds(2)).build();
    private final StringRedisTemplate redis;
    private final ProductRepository repository;
    private final ObjectMapper json;

    public TwoTierProductCache(
            StringRedisTemplate redis, ProductRepository repository, ObjectMapper json) {
        this.redis = redis;
        this.repository = repository;
        this.json = json;
    }

    public Product find(long productId) {
        // Caffeine coalesces simultaneous loads for this key within this JVM.
        return local.get(productId, this::findViaRedis);
    }

    public Product findViaRedis(long id) {
        String entryKey = redisKey(id, "value");
        String leaseKey = redisKey(id, "lease");

        String cached = redis.opsForValue().get(entryKey);
        if (cached != null) {
            return decode(cached);
        }

        String token = UUID.randomUUID().toString();
        if (Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(leaseKey, token, LEASE))) {
            // Another replica may have published between our first miss and lease acquisition.
            cached = redis.opsForValue().get(entryKey);
            if (cached != null) {
                redis.execute(RELEASE, List.of(leaseKey), token);
                return decode(cached);
            }

            Product fresh = repository.findById(id).orElseThrow(NoSuchElementException::new);
            Long published = redis.execute(PUBLISH, List.of(leaseKey, entryKey), token, encode(fresh));
            if (Long.valueOf(1).equals(published)) {
                return fresh;
            }
        }

        return awaitSharedValue(entryKey);
    }

    static String redisKey(long productId, String suffix) {
        return "two-tier:{" + productId + "}:" + suffix;
    }

    private Product awaitSharedValue(String entryKey) {
        long deadline = System.nanoTime() + WAIT.toNanos();
        do {
            String cached = redis.opsForValue().get(entryKey);
            if (cached != null) {
                return decode(cached);
            }
            // Let the lease holder refresh without sending waiting requests to the database.
            LockSupport.parkNanos(Duration.ofMillis(20).toNanos());
        } while (!Thread.currentThread().isInterrupted() && System.nanoTime() - deadline < 0);

        throw new CacheRefreshUnavailableException();
    }

    private String encode(Product product) {
        try {
            return json.writeValueAsString(product);
        } catch (JsonProcessingException failure) {
            throw new IllegalStateException("Could not encode cached product", failure);
        }
    }

    private Product decode(String value) {
        try {
            return json.readValue(value, Product.class);
        } catch (JsonProcessingException failure) {
            throw new IllegalStateException("Could not decode cached product", failure);
        }
    }

    public static final class CacheRefreshUnavailableException extends RuntimeException {
        private CacheRefreshUnavailableException() {
            super("Product cache refresh is unavailable");
        }
    }
}
