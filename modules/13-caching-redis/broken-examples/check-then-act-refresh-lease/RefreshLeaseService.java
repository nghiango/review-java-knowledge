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
        if (Boolean.TRUE.equals(redis.hasKey(key))) {
            return Optional.empty();
        }
        UUID owner = UUID.randomUUID();
        redis.opsForValue().set(key, owner.toString());
        redis.expire(key, Duration.ofSeconds(10));
        return Optional.of(owner);
    }

    public void releaseRefresh(UUID productId) {
        redis.delete(namespace + ":refresh:" + productId);
    }
}
