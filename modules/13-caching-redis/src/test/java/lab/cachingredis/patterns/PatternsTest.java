package lab.cachingredis.patterns;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.ArrayList;
import lab.cachingredis.stalecache.Product;
import lab.cachingredis.stalecache.ProductRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

class PatternsTest {

    @Test
    @DisplayName("Caffeine read-through loads on miss, serves hits from cache, and skips nulls")
    void readThroughProducts_cachesPresentAndSkipsMissing() {
        ProductRepository repository = new ProductRepository();
        ReadThroughProducts cache = new ReadThroughProducts(repository);

        Product first = cache.find(1L);
        Product second = cache.find(1L);

        assertThat(first).isNotNull();
        assertThat(second).isEqualTo(first);
        assertThat(repository.getReadCount()).isEqualTo(1);

        assertThat(cache.find(999L)).isNull();
        assertThat(cache.find(999L)).isNull();
        assertThat(repository.getReadCount()).isEqualTo(3);
    }

    @Test
    @DisplayName("Caffeine write-through commits to repository before updating cache")
    void writeThroughProducts_updatesCacheAfterCommitAndSkipsOnFailure() {
        ProductRepository failingOnSave =
                new ProductRepository() {
                    @Override
                    public Product save(Product product) {
                        if (product.id() == 99L) {
                            throw new IllegalStateException("DB write failed");
                        }
                        return super.save(product);
                    }
                };
        WriteThroughProducts cache =
                new WriteThroughProducts(failingOnSave, new InMemoryTransactionManager());

        Product updated = new Product(1L, "Laptop", new BigDecimal("1499.00"), 8);
        cache.put(updated);

        assertThat(cache.find(1L)).isEqualTo(updated);
        assertThat(failingOnSave.getReadCount()).isZero();

        Product failing = new Product(99L, "Broken", new BigDecimal("10.00"), 1);
        assertThatThrownBy(() -> cache.put(failing))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("DB write failed");
        assertThat(cache.find(99L)).isNull();
    }

    @Test
    void localWriteBehind_retriesFailedHeadBeforeLaterUpdates() {
        var attempts = new ArrayList<LocalWriteBehindPrices.PriceUpdate>();
        var cache =
                new LocalWriteBehindPrices(
                        update -> {
                            attempts.add(update);
                            if (attempts.size() == 1) {
                                throw new IllegalStateException("Database unavailable");
                            }
                        });
        var first = cache.put(1L, new BigDecimal("30.00"));
        var second = cache.put(1L, new BigDecimal("50.00"));

        assertThat(cache.cachedPrice(1L)).contains(new BigDecimal("50.00"));
        assertThat(attempts).isEmpty();
        assertThatThrownBy(cache::flush).isInstanceOf(IllegalStateException.class);
        cache.flush();

        assertThat(attempts)
                .extracting(LocalWriteBehindPrices.PriceUpdate::id)
                .containsExactly(first, first, second);
    }

    private static final class InMemoryTransactionManager
            extends AbstractPlatformTransactionManager {

        @Override
        protected Object doGetTransaction() throws TransactionException {
            return new Object();
        }

        @Override
        protected void doBegin(Object transaction, TransactionDefinition definition)
                throws TransactionException {}

        @Override
        protected void doCommit(DefaultTransactionStatus status) throws TransactionException {}

        @Override
        protected void doRollback(DefaultTransactionStatus status) throws TransactionException {}
    }
}
