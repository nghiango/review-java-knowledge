package lab.cachingredis.patterns;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;
import org.springframework.scheduling.annotation.Scheduled;

public final class LocalWriteBehindPrices {

    private final Cache<Long, BigDecimal> prices =
            Caffeine.newBuilder().maximumSize(10_000).expireAfterWrite(Duration.ofMinutes(5)).build();
    private final ArrayBlockingQueue<PriceUpdate> pending = new ArrayBlockingQueue<>(1_000);
    private final Consumer<PriceUpdate> database;

    public LocalWriteBehindPrices(Consumer<PriceUpdate> database) {
        this.database = database;
    }

    public synchronized UUID put(long productId, BigDecimal price) {
        Objects.requireNonNull(price);
        if (pending.remainingCapacity() == 0) {
            throw new RejectedExecutionException("Local price write buffer is full");
        }

        var update = new PriceUpdate(UUID.randomUUID(), productId, price);
        prices.put(productId, price);
        pending.add(update);
        return update.id();
    }

    public Optional<BigDecimal> cachedPrice(long productId) {
        return Optional.ofNullable(prices.getIfPresent(productId));
    }

    // One scheduled consumer drains the queue. A failed write leaves the head available to retry.
    @Scheduled(fixedDelay = 1000)
    public void flush() {
        for (int i = 0; i < 20; i++) {
            PriceUpdate update = pending.peek();
            if (update == null) {
                return;
            }
            database.accept(update);
            pending.remove();
        }
    }

    public record PriceUpdate(UUID id, long productId, BigDecimal price) {}
}
