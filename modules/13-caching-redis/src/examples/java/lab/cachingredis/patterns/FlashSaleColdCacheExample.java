package lab.cachingredis.patterns;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import lab.cachingredis.stalecache.Product;
import lab.cachingredis.stalecache.ProductRepository;
import org.springframework.data.redis.core.StringRedisTemplate;

public final class FlashSaleColdCacheExample {

    private static final int CALLERS = 8;

    private FlashSaleColdCacheExample() {}

    public static void verify(StringRedisTemplate redis) throws Exception {
        var ready = new CountDownLatch(CALLERS);
        var start = new CountDownLatch(1);
        var enteringRead = new CountDownLatch(CALLERS);
        var repository =
                new ProductRepository() {
                    @Override
                    public Optional<Product> findById(Long id) {
                        await(enteringRead);
                        return super.findById(id);
                    }
                };

        // A fresh example key keeps the shared cache cold without flushing Redis.
        long productId = ThreadLocalRandom.current().nextLong(1_000_000, Long.MAX_VALUE);
        var expected = new Product(productId, "Flash sale headphones", new BigDecimal("50.00"), 20);
        repository.save(expected);

        var mapper = new ObjectMapper();
        var replicas =
                List.of(
                        new TwoTierProductCache(redis, repository, mapper),
                        new TwoTierProductCache(redis, repository, mapper));

        try (var pool = Executors.newFixedThreadPool(CALLERS)) {
            var results = new ArrayList<Future<Product>>();
            for (int index = 0; index < CALLERS; index++) {
                var replica = replicas.get(index % replicas.size());
                results.add(
                        pool.submit(
                                () -> {
                                    ready.countDown();
                                    await(start);
                                    enteringRead.countDown();
                                    return replica.find(productId);
                                }));
            }
            // Always release the worker gate, even if the readiness check times out.
            try {
                await(ready);
            } finally {
                start.countDown();
            }
            for (var result : results) {
                if (!expected.equals(result.get(5, TimeUnit.SECONDS))) {
                    throw new AssertionError("A caller did not receive the flash-sale product");
                }
            }
        }

        if (repository.getReadCount() != 1) {
            throw new AssertionError("Expected one repository load, got " + repository.getReadCount());
        }
    }

    private static void await(CountDownLatch gate) {
        try {
            if (!gate.await(2, TimeUnit.SECONDS)) {
                throw new AssertionError("Concurrent callers did not reach the test gate");
            }
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while coordinating callers", failure);
        }
    }
}
