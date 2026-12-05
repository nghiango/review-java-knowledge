package lab.cachingredis.patterns;

import java.util.function.LongFunction;
import lab.cachingredis.stalecache.Product;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Profile;

@Configuration(proxyBeanMethods = false)
@Import(TwoTierProductCacheConfiguration.class)
public class FlashSaleProductReadConfiguration {

    @Bean("flashSaleProductRead")
    @Profile("!flash-sale-redis-only")
    LongFunction<Product> readWithLocalCache(TwoTierProductCache cache) {
        return cache::find;
    }

    @Bean("flashSaleProductRead")
    @Profile("flash-sale-redis-only")
    LongFunction<Product> readViaRedis(TwoTierProductCache cache) {
        return cache::findViaRedis;
    }
}
