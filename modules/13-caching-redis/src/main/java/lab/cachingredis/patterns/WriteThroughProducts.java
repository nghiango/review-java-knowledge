package lab.cachingredis.patterns;

import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.LoadingCache;
import java.time.Duration;
import java.util.Objects;
import lab.cachingredis.stalecache.Product;
import lab.cachingredis.stalecache.ProductRepository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

public final class WriteThroughProducts {

    private final ProductRepository repository;
    private final TransactionTemplate writes;
    private final LoadingCache<Long, Product> products;

    public WriteThroughProducts(
            ProductRepository repository, PlatformTransactionManager transactions) {
        this.repository = repository;
        writes = new TransactionTemplate(transactions);
        writes.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        products =
                Caffeine.newBuilder()
                        .maximumSize(10_000)
                        .expireAfterWrite(Duration.ofMinutes(5))
                        .build(id -> repository.findById(id).orElse(null));
    }

    public synchronized Product find(long id) {
        return products.get(id);
    }

    public synchronized Product put(Product product) {
        Product committed =
                Objects.requireNonNull(writes.execute(status -> repository.save(product)));
        products.put(committed.id(), committed);
        return committed;
    }
}
