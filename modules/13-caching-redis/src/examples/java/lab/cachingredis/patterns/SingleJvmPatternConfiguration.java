package lab.cachingredis.patterns;

import java.util.function.Consumer;
import lab.cachingredis.stalecache.ProductRepository;
import lab.cachingredis.stalecache.SafeProductService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@Import({LocalProductCacheConfig.class, SafeProductService.class})
public class SingleJvmPatternConfiguration {

    @Bean
    ReadThroughProducts readThroughProducts(ProductRepository repository) {
        return new ReadThroughProducts(repository);
    }

    @Bean
    WriteThroughProducts writeThroughProducts(
            ProductRepository repository, PlatformTransactionManager transactions) {
        return new WriteThroughProducts(repository, transactions);
    }

    @Bean
    LocalWriteBehindPrices localWriteBehindPrices(
            Consumer<LocalWriteBehindPrices.PriceUpdate> localPriceSink) {
        return new LocalWriteBehindPrices(localPriceSink);
    }
}
