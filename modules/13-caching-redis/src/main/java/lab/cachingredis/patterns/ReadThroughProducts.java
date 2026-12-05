package lab.cachingredis.patterns;

import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.LoadingCache;
import java.time.Duration;
import lab.cachingredis.stalecache.Product;
import lab.cachingredis.stalecache.ProductRepository;

public final class ReadThroughProducts {

    private final LoadingCache<Long, Product> products;

    public ReadThroughProducts(ProductRepository repository) {
        products =
                Caffeine.newBuilder()
                        .maximumSize(10_000)
                        .expireAfterWrite(Duration.ofMinutes(5))
                        .build(id -> repository.findById(id).orElse(null));
    }

    public Product find(long id) {
        return products.get(id);
    }
}
