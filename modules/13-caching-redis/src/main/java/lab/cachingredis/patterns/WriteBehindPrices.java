package lab.cachingredis.patterns;

import io.lettuce.core.RedisBusyException;
import jakarta.annotation.PostConstruct;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.data.redis.RedisSystemException;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.connection.stream.StreamReadOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.scheduling.annotation.Scheduled;

public final class WriteBehindPrices {

    public static final String STREAM = "{price-writes}:stream";
    public static final String GROUP = "price-writers";
    private static final Consumer WRITER = Consumer.from(GROUP, "single-writer");
    private static final DefaultRedisScript<String> BUFFER =
            new DefaultRedisScript<>(
                    """
                    local id = redis.call('XADD', KEYS[1], 'MAXLEN', '~', 10000, '*', 'productId', ARGV[1], 'price', ARGV[2])
                    redis.call('SET', KEYS[2], ARGV[2], 'EX', 300)
                    return id
                    """,
                    String.class);

    private final StringRedisTemplate redis;
    private final PriceSink database;

    public WriteBehindPrices(StringRedisTemplate redis, PriceSink database) {
        this.redis = redis;
        this.database = database;
    }

    @PostConstruct
    public void ensureConsumerGroup() {
        try {
            redis.opsForStream().createGroup(STREAM, ReadOffset.from("0-0"), GROUP);
        } catch (RedisSystemException ex) {
            if (!isBusyGroup(ex)) {
                throw ex;
            }
        }
    }

    public String put(long productId, BigDecimal price) {
        return Objects.requireNonNull(
                redis.execute(
                        BUFFER,
                        List.of(STREAM, priceKey(productId)),
                        Long.toString(productId),
                        price.toPlainString()));
    }

    public Optional<BigDecimal> cachedPrice(long productId) {
        String cached = redis.opsForValue().get(priceKey(productId));
        return cached == null ? Optional.empty() : Optional.of(new BigDecimal(cached));
    }

    @Scheduled(fixedDelay = 1000)
    public void flush() {
        var stream = redis.<String, String>opsForStream();
        var options = StreamReadOptions.empty().count(20);
        List<MapRecord<String, String, String>> pending =
                stream.read(WRITER, options, StreamOffset.create(STREAM, ReadOffset.from("0")));
        List<MapRecord<String, String, String>> records =
                pending == null || pending.isEmpty()
                        ? stream.read(
                                WRITER,
                                options,
                                StreamOffset.create(STREAM, ReadOffset.lastConsumed()))
                        : pending;
        if (records == null || records.isEmpty()) {
            return;
        }
        for (var record : records) {
            long productId =
                    Long.parseLong(Objects.requireNonNull(record.getValue().get("productId")));
            BigDecimal price =
                    new BigDecimal(Objects.requireNonNull(record.getValue().get("price")));
            database.applyOnce(record.getId().getValue(), productId, price);
            stream.acknowledge(STREAM, GROUP, record.getId());
        }
    }

    public static String priceKey(long productId) {
        return "{price-writes}:current:" + productId;
    }

    private static boolean isBusyGroup(Throwable error) {
        for (Throwable current = error; current != null; current = current.getCause()) {
            if (current instanceof RedisBusyException) {
                return true;
            }
            String message = current.getMessage();
            if (message != null && message.contains("BUSYGROUP")) {
                return true;
            }
        }
        return false;
    }

    @FunctionalInterface
    public interface PriceSink {
        // Commit the update and its deduplication marker in the same database transaction.
        void applyOnce(String streamId, long productId, BigDecimal price);
    }
}
