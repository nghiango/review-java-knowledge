package lab.cachingredis.patterns;

import java.util.concurrent.Semaphore;
import lab.cachingredis.stalecache.Product;
import lab.cachingredis.stalecache.ProductRepository;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;

public class ProtectedProductReads {

    static final String CACHE = "protected-products";
    private static final String MANAGER = "protectedProductCacheManager";

    private final ProductRepository repository;
    private final Semaphore repositorySlots = new Semaphore(8);

    public ProtectedProductReads(ProductRepository repository) {
        this.repository = repository;
    }

    @Cacheable(cacheNames = CACHE, key = "#p0", cacheManager = MANAGER)
    public Lookup find(long productId) {
        if (!repositorySlots.tryAcquire()) {
            throw new RepositoryBusyException();
        }
        try {
            // Only an empty repository result becomes a cached miss.
            return new Lookup(repository.findById(productId).orElse(null));
        } finally {
            repositorySlots.release();
        }
    }

    @CacheEvict(cacheNames = CACHE, key = "#p0.id()", cacheManager = MANAGER)
    public Product save(Product product) {
        return repository.save(product);
    }

    public record Lookup(Product product) {}

    public static final class RepositoryBusyException extends RuntimeException {

        public RepositoryBusyException() {
            super("Product reads are temporarily busy");
        }
    }
}
