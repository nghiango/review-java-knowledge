package lab.cachingredis.patterns;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.springframework.data.redis.core.StringRedisTemplate;

public final class FlashSaleCacheWarmer {

    private final TwoTierProductCache cache;
    private final StringRedisTemplate redis;

    public FlashSaleCacheWarmer(TwoTierProductCache cache, StringRedisTemplate redis) {
        this.cache = cache;
        this.redis = redis;
    }

    public List<Long> warm(List<Long> productIds, Duration minimumRemainingTtl) {
        long minimumMillis = minimumRemainingTtl.toMillis();
        if (minimumMillis <= 0) {
            throw new IllegalArgumentException("Minimum remaining TTL must be at least one millisecond");
        }

        // Reuse the read path so a warm-up job and live traffic share the same refresh lease.
        for (long productId : productIds) {
            cache.findViaRedis(productId);
        }

        // Check remaining TTL after the batch. The first keys may have been loaded earlier.
        var notReady = new ArrayList<Long>();
        for (long productId : productIds) {
            Long remainingMillis =
                    redis.getExpire(TwoTierProductCache.redisKey(productId, "value"), TimeUnit.MILLISECONDS);
            if (remainingMillis == null || remainingMillis < minimumMillis) {
                notReady.add(productId);
            }
        }
        return List.copyOf(notReady);
    }
}
