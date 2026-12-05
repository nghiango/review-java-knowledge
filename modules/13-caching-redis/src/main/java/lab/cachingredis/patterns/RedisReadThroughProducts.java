package lab.cachingredis.patterns;

import java.util.NoSuchElementException;
import java.util.Objects;
import lab.cachingredis.stalecache.Product;
import lab.cachingredis.stalecache.ProductRepository;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;

public final class RedisReadThroughProducts {

    public static final String CACHE_NAME = "products-read-through";

    private final ProductRepository repository;
    private final Cache products;

    public RedisReadThroughProducts(ProductRepository repository, CacheManager cacheManager) {
        this.repository = repository;
        products = Objects.requireNonNull(cacheManager.getCache(CACHE_NAME));
    }

    public Product find(long id) {
        try {
            return products.get(
                    id,
                    () ->
                            repository
                                    .findById(id)
                                    .orElseThrow(
                                            () ->
                                                    new NoSuchElementException(
                                                            "Unknown product: " + id)));
        } catch (Cache.ValueRetrievalException failure) {
            if (failure.getCause() instanceof NoSuchElementException missing) {
                throw missing;
            }
            throw failure;
        }
    }
}
