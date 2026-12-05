package lab.cachingredis.patterns;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import lab.cachingredis.stalecache.Product;
import lab.cachingredis.stalecache.ProductRepository;
import lab.cachingredis.stalecache.SafeProductService;
import lab.testsupport.SharedRedisContainer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.testcontainers.containers.GenericContainer;

class PatternsRedisIntegrationTest {

    private AnnotationConfigApplicationContext context;
    private StringRedisTemplate redis;
    private RecordingProductRepository repository;
    private SafeProductService cacheAside;
    private RedisReadThroughProducts readThrough;
    private RedisWriteThroughProducts writeThrough;

    @BeforeEach
    void setUp() {
        context =
                new AnnotationConfigApplicationContext(
                        TestRedisConfig.class, RedisProductCacheConfig.class);
        redis = context.getBean(StringRedisTemplate.class);
        try (var connection = context.getBean(RedisConnectionFactory.class).getConnection()) {
            connection.serverCommands().flushDb();
        }
        repository = context.getBean(RecordingProductRepository.class);
        cacheAside = context.getBean(SafeProductService.class);
        readThrough = context.getBean(RedisReadThroughProducts.class);
        writeThrough = context.getBean(RedisWriteThroughProducts.class);
    }

    @AfterEach
    void tearDown() {
        if (context != null) {
            context.close();
        }
    }

    @Test
    @DisplayName("Cache-aside populates Redis on miss and evicts key on mutation")
    void cacheAside_populatesAndEvictsRedisKeys() {
        Product first = cacheAside.getProduct(1L);
        Product cached = cacheAside.getProduct(1L);

        assertThat(first).isNotNull();
        assertThat(cached).isEqualTo(first);
        assertThat(repository.getReadCount()).isEqualTo(1);
        assertThat(redis.hasKey("products::1")).isTrue();
        assertThat(redis.getExpire("products::1")).isBetween(1L, 300L);

        assertThat(cacheAside.getProduct(999L)).isNull();
        assertThat(redis.hasKey("products::999")).isFalse();

        cacheAside.updatePrice(1L, new BigDecimal("1350.00"));
        assertThat(redis.hasKey("products::1")).isFalse();

        Product reloaded = cacheAside.getProduct(1L);
        assertThat(reloaded.price()).isEqualByComparingTo("1350.00");
        assertThat(redis.hasKey("products::1")).isTrue();
    }

    @Test
    @DisplayName("Redis read-through caches present entities and leaves missing keys unpopulated")
    void readThrough_cachesHitsAndThrowsOnMissing() {
        Product first = readThrough.find(1L);
        Product second = readThrough.find(1L);

        assertThat(second).isEqualTo(first);
        assertThat(repository.getReadCount()).isEqualTo(1);
        assertThat(redis.hasKey("products-read-through::1")).isTrue();

        assertThatThrownBy(() -> readThrough.find(999L))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("999");
        assertThat(redis.hasKey("products-read-through::999")).isFalse();
    }

    @Test
    @DisplayName("Redis write-through updates Redis after commit and skips Redis on rollback")
    void writeThrough_updatesRedisAfterCommitAndSkipsOnRollback() {
        Product updated = new Product(1L, "Laptop", new BigDecimal("1499.00"), 7);
        writeThrough.put(updated);

        assertThat(redis.hasKey("products-write-through::1")).isTrue();
        assertThat(writeThrough.find(1L)).isEqualTo(updated);
        assertThat(repository.getReadCount()).isZero();

        repository.failSaveOnId(99L);
        Product failing = new Product(99L, "Broken", new BigDecimal("10.00"), 1);
        assertThatThrownBy(() -> writeThrough.put(failing))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Simulated DB write failure");
        assertThat(redis.hasKey("products-write-through::99")).isFalse();
    }

    @Test
    @DisplayName(
            "Write-behind buffers price in Redis Stream, updates cache, and retries pending entries")
    void writeBehind_buffersRetriesAndDeduplicates() {
        Map<Long, BigDecimal> committedPrices = new ConcurrentHashMap<>();
        Set<String> appliedStreamIds = ConcurrentHashMap.newKeySet();
        AtomicInteger attempts = new AtomicInteger();

        WriteBehindPrices writeBehind =
                new WriteBehindPrices(
                        redis,
                        (streamId, productId, price) -> {
                            if (attempts.incrementAndGet() == 1) {
                                throw new IllegalStateException("Transient DB error");
                            }
                            if (appliedStreamIds.add(streamId)) {
                                committedPrices.put(productId, price);
                            }
                        });
        writeBehind.ensureConsumerGroup();
        writeBehind.ensureConsumerGroup();

        String streamId = writeBehind.put(1L, new BigDecimal("1299.50"));
        assertThat(streamId).isNotBlank();
        assertThat(writeBehind.cachedPrice(1L)).contains(new BigDecimal("1299.50"));
        assertThat(redis.getExpire(WriteBehindPrices.priceKey(1L))).isBetween(1L, 300L);

        assertThatThrownBy(writeBehind::flush)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Transient DB error");
        assertThat(committedPrices).isEmpty();

        Long pendingBeforeRetry =
                redis.opsForStream()
                        .pending(WriteBehindPrices.STREAM, WriteBehindPrices.GROUP)
                        .getTotalPendingMessages();
        assertThat(pendingBeforeRetry).isEqualTo(1L);

        writeBehind.flush();

        assertThat(committedPrices.get(1L)).isEqualByComparingTo("1299.50");
        Long pendingAfterRetry =
                redis.opsForStream()
                        .pending(WriteBehindPrices.STREAM, WriteBehindPrices.GROUP)
                        .getTotalPendingMessages();
        assertThat(pendingAfterRetry).isZero();
    }

    @Configuration(proxyBeanMethods = false)
    static class TestRedisConfig {

        @Bean
        LettuceConnectionFactory redisConnectionFactory() {
            GenericContainer<?> container = SharedRedisContainer.instance();
            return new LettuceConnectionFactory(
                    new RedisStandaloneConfiguration(
                            container.getHost(), container.getFirstMappedPort()));
        }

        @Bean
        StringRedisTemplate stringRedisTemplate(RedisConnectionFactory connectionFactory) {
            return new StringRedisTemplate(connectionFactory);
        }

        @Bean
        RecordingProductRepository productRepository() {
            return new RecordingProductRepository();
        }

        @Bean
        PlatformTransactionManager transactionManager() {
            return new InMemoryTransactionManager();
        }

        @Bean
        SafeProductService safeProductService(RecordingProductRepository repository) {
            return new SafeProductService(repository);
        }

        @Bean
        RedisReadThroughProducts redisReadThroughProducts(
                RecordingProductRepository repository,
                org.springframework.cache.CacheManager cacheManager) {
            return new RedisReadThroughProducts(repository, cacheManager);
        }

        @Bean
        RedisWriteThroughProducts redisWriteThroughProducts(
                RecordingProductRepository repository,
                org.springframework.cache.CacheManager cacheManager,
                PlatformTransactionManager transactionManager) {
            return new RedisWriteThroughProducts(repository, cacheManager, transactionManager);
        }
    }

    static class RecordingProductRepository extends ProductRepository {

        private volatile long failSaveId = -1L;

        void failSaveOnId(long id) {
            failSaveId = id;
        }

        @Override
        public Product save(Product product) {
            if (product.id() == failSaveId) {
                throw new IllegalStateException("Simulated DB write failure");
            }
            return super.save(product);
        }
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
