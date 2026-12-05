package lab.cachingredis.patterns;

import java.util.NoSuchElementException;
import java.util.Objects;
import lab.cachingredis.stalecache.Product;
import lab.cachingredis.stalecache.ProductRepository;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

public final class RedisWriteThroughProducts {

    public static final String CACHE_NAME = "products-write-through";

    private final ProductRepository repository;
    private final Cache products;
    private final TransactionTemplate writes;

    public RedisWriteThroughProducts(
            ProductRepository repository,
            CacheManager cacheManager,
            PlatformTransactionManager transactionManager) {
        this.repository = repository;
        products = Objects.requireNonNull(cacheManager.getCache(CACHE_NAME));
        writes = new TransactionTemplate(transactionManager);
        writes.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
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

    public Product put(Product product) {
        Product committed =
                Objects.requireNonNull(writes.execute(status -> repository.save(product)));
        products.put(committed.id(), committed);
        return committed;
    }
}
