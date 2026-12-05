package lab.cachingredis.patterns;

import com.fasterxml.jackson.databind.ObjectMapper;
import lab.cachingredis.stalecache.ProductRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

@Configuration(proxyBeanMethods = false)
public class TwoTierProductCacheConfiguration {

    @Bean
    TwoTierProductCache twoTierProductCache(
            StringRedisTemplate redis, ProductRepository repository, ObjectMapper json) {
        return new TwoTierProductCache(redis, repository, json);
    }
}
