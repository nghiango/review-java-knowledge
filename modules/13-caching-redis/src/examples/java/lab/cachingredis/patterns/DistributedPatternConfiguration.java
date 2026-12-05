package lab.cachingredis.patterns;

import lab.cachingredis.stalecache.ProductRepository;
import lab.cachingredis.stalecache.SafeProductService;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration(proxyBeanMethods = false)
@Import({RedisProductCacheConfig.class, SafeProductService.class})
public class DistributedPatternConfiguration {

    @Bean
    RedisReadThroughProducts redisReadThroughProducts(
            ProductRepository repository, CacheManager cacheManager) {
        return new RedisReadThroughProducts(repository, cacheManager);
    }

    @Bean
    RedisWriteThroughProducts redisWriteThroughProducts(
            ProductRepository repository,
            CacheManager cacheManager,
            PlatformTransactionManager transactions) {
        return new RedisWriteThroughProducts(repository, cacheManager, transactions);
    }

    @Bean
    WriteBehindPrices redisWriteBehindPrices(
            RedisConnectionFactory connectionFactory, WriteBehindPrices.PriceSink priceSink) {
        return new WriteBehindPrices(new StringRedisTemplate(connectionFactory), priceSink);
    }
}
