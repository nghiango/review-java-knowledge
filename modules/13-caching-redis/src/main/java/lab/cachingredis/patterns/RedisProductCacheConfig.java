package lab.cachingredis.patterns;

import java.time.Duration;
import java.util.Set;
import lab.cachingredis.stalecache.Product;
import lab.cachingredis.stalecache.SafeProductService;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.Jackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;

@Configuration(proxyBeanMethods = false)
@EnableCaching
public class RedisProductCacheConfig {

    @Bean
    public RedisCacheManager cacheManager(RedisConnectionFactory connectionFactory) {
        var productValues = new Jackson2JsonRedisSerializer<>(Product.class);
        var productCache =
                RedisCacheConfiguration.defaultCacheConfig()
                        .entryTtl(Duration.ofMinutes(5))
                        .disableCachingNullValues()
                        .serializeValuesWith(
                                RedisSerializationContext.SerializationPair.fromSerializer(
                                        productValues));

        return RedisCacheManager.builder(connectionFactory)
                .cacheDefaults(productCache)
                .initialCacheNames(
                        Set.of(
                                SafeProductService.CACHE_NAME,
                                RedisReadThroughProducts.CACHE_NAME,
                                RedisWriteThroughProducts.CACHE_NAME))
                .disableCreateOnMissingCache()
                .build();
    }
}
