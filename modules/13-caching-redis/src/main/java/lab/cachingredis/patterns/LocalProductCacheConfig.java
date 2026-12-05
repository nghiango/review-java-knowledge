package lab.cachingredis.patterns;

import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Duration;
import lab.cachingredis.stalecache.SafeProductService;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableCaching
public class LocalProductCacheConfig {

    @Bean
    public CaffeineCacheManager cacheManager() {
        var manager = new CaffeineCacheManager(SafeProductService.CACHE_NAME);
        manager.setAllowNullValues(false);
        manager.setCaffeine(
                Caffeine.newBuilder().maximumSize(10_000).expireAfterWrite(Duration.ofMinutes(5)));
        return manager;
    }
}
