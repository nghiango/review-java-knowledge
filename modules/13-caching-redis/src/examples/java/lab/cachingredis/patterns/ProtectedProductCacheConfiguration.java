package lab.cachingredis.patterns;

import java.time.Duration;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import lab.cachingredis.stalecache.ProductRepository;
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
public class ProtectedProductCacheConfiguration {

    @Bean
    ProtectedProductReads protectedProductReads(ProductRepository repository) {
        return new ProtectedProductReads(repository);
    }

    @Bean
    RedisCacheManager protectedProductCacheManager(RedisConnectionFactory connectionFactory) {
        var values = new Jackson2JsonRedisSerializer<>(ProtectedProductReads.Lookup.class);
        var configuration =
                RedisCacheConfiguration.defaultCacheConfig()
                        .disableCachingNullValues()
                        .serializeValuesWith(
                                RedisSerializationContext.SerializationPair.fromSerializer(values))
                        .entryTtl(
                                (key, value) -> {
                                    var lookup = (ProtectedProductReads.Lookup) value;
                                    return lookup != null && lookup.product() == null
                                            ? Duration.ofSeconds(15)
                                            : Duration.ofSeconds(
                                                    ThreadLocalRandom.current().nextInt(240, 361));
                                });

        return RedisCacheManager.builder(connectionFactory)
                .cacheDefaults(configuration)
                .initialCacheNames(Set.of(ProtectedProductReads.CACHE))
                .disableCreateOnMissingCache()
                .build();
    }
}
