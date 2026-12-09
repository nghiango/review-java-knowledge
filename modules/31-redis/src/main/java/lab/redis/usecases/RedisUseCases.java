package lab.redis.patterns;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.geo.Distance;
import org.springframework.data.geo.Metrics;
import org.springframework.data.geo.Point;
import org.springframework.data.redis.connection.RedisGeoCommands;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.domain.geo.GeoReference;

public final class RedisUseCases {
    // Lua mapping: execute(script, List.of(k1,...), a1, a2,...) -> KEYS[1..n] and ARGV[1..m].
    private static final DefaultRedisScript<Long> CART =
            new DefaultRedisScript<>(
                    """
            -- KEYS[1] = cart hash key; ARGV[1] = productId field; ARGV[2] = quantity.
            -- Reject a NEW item only when the cart already holds 100 distinct products.
            if redis.call('HEXISTS', KEYS[1], ARGV[1]) == 0 and redis.call('HLEN', KEYS[1]) >= 100 then
                return 0
            end
            redis.call('HSET', KEYS[1], ARGV[1], ARGV[2])
            redis.call('EXPIRE', KEYS[1], 1800)  -- renew the 30-min TTL in the same atomic step
            return 1
            """,
                    Long.class);
    private static final DefaultRedisScript<Long> INCREMENT =
            new DefaultRedisScript<>(
                    """
            -- KEYS[1] = per-minute counter key; ARGV[1] = TTL seconds for the window.
            local n = redis.call('INCR', KEYS[1])
            -- n == 1 means this INCR created the key: only then attach the expiry,
            -- so a crash between INCR and a separate EXPIRE cannot leave an immortal counter.
            if n == 1 then redis.call('EXPIRE', KEYS[1], ARGV[1]) end
            return n  -- caller compares n to its limit
            """,
                    Long.class);
    private static final DefaultRedisScript<Long> RELEASE =
            new DefaultRedisScript<>(
                    """
            -- KEYS[1] = lease key; ARGV[1] = the caller's owner token (UUID string).
            -- Compare-and-delete in one step: no other command can replace the token
            -- between our check and our DEL (that gap exists with Java GET + DEL).
            if redis.call('GET', KEYS[1]) == ARGV[1] then
                return redis.call('DEL', KEYS[1])
            end
            return 0  -- not our lease anymore; must not delete it
            """,
                    Long.class);
    private static final DefaultRedisScript<Long> SCORE =
            new DefaultRedisScript<>(
                    """
            -- KEYS[1] = leaderboard sorted set; ARGV[1] = score; ARGV[2] = member id.
            -- Write and TTL renewal are inseparable: a ZADD that lands without EXPIRE
            -- would leave an immortal board key.
            redis.call('ZADD', KEYS[1], ARGV[1], ARGV[2])
            redis.call('EXPIRE', KEYS[1], 1296000)
            return 1
            """,
                    Long.class);

    private final StringRedisTemplate redis;
    private final Clock clock;
    private final String namespace;

    public RedisUseCases(StringRedisTemplate redis, Clock clock, String namespace) {
        this.redis = Objects.requireNonNull(redis);
        this.clock = Objects.requireNonNull(clock);
        if (namespace == null || !namespace.matches("[a-zA-Z0-9:-]{1,80}")) {
            throw new IllegalArgumentException(
                    "A bounded application/environment namespace is required");
        }
        this.namespace = namespace;
    }

    public void putCartItem(UUID cartId, UUID productId, int quantity) {
        if (quantity < 1 || quantity > 99)
            throw new IllegalArgumentException("Quantity must be 1..99");
        Long updated =
                redis.execute(
                        CART,
                        List.of(key("cart", cartId)),
                        productId.toString(),
                        Integer.toString(quantity));
        if (!Long.valueOf(1).equals(updated))
            throw new IllegalStateException("Cart item limit reached");
    }

    public Map<Object, Object> cart(UUID cartId) {
        return redis.opsForHash().entries(key("cart", cartId));
    }

    public boolean allowRequest(UUID clientId) {
        long minute = clock.instant().getEpochSecond() / 60;
        Long used = redis.execute(INCREMENT, List.of(key("limit", clientId) + ":" + minute), "120");
        return Objects.requireNonNull(used) <= 100;
    }

    public Optional<String> cachedReceipt(UUID operationId) {
        return Optional.ofNullable(redis.opsForValue().get(key("receipt", operationId)));
    }

    public void rememberReceipt(UUID operationId, String receipt) {
        if (receipt == null || receipt.length() > 4096)
            throw new IllegalArgumentException("Receipt must be at most 4096 characters");
        redis.opsForValue().set(key("receipt", operationId), receipt, Duration.ofHours(1));
    }

    public Optional<Lease> tryAcquireRefresh(UUID productId) {
        var lease = new Lease(productId, UUID.randomUUID());
        Boolean acquired =
                redis.opsForValue()
                        .setIfAbsent(
                                key("refresh", productId),
                                lease.owner().toString(),
                                Duration.ofSeconds(10));
        return Boolean.TRUE.equals(acquired) ? Optional.of(lease) : Optional.empty();
    }

    public boolean releaseRefresh(Lease lease) {
        return Long.valueOf(1)
                .equals(
                        redis.execute(
                                RELEASE,
                                List.of(key("refresh", lease.productId())),
                                lease.owner().toString()));
    }

    public void recordScore(UUID playerId, long score) {
        if (score < 0 || score > 9_007_199_254_740_992L)
            throw new IllegalArgumentException(
                    "Score must be an exactly representable nonnegative integer");
        redis.execute(SCORE, List.of(leaderboardKey()), Long.toString(score), playerId.toString());
    }

    public Set<String> topPlayers() {
        return Objects.requireNonNull(redis.opsForZSet().reverseRange(leaderboardKey(), 0, 19));
    }

    public long countPageView(UUID pageId) {
        String key =
                namespace
                        + ":views:"
                        + LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC)
                        + ":"
                        + Objects.requireNonNull(pageId);
        return Objects.requireNonNull(redis.execute(INCREMENT, List.of(key), "172800"));
    }

    public void heartbeat(UUID userId) {
        redis.opsForValue().set(key("online", userId), "online", Duration.ofSeconds(60));
    }

    public boolean online(UUID userId) {
        return Boolean.TRUE.equals(redis.hasKey(key("online", userId)));
    }

    public long publishDashboardChange(UUID productId) {
        return redis.convertAndSend(namespace + ":dashboard", productId.toString());
    }

    public void locateDriver(UUID driverId, double longitude, double latitude) {
        requireCoordinates(longitude, latitude);
        redis.opsForGeo()
                .add(namespace + ":drivers", new Point(longitude, latitude), driverId.toString());
    }

    public void removeDriver(UUID driverId) {
        redis.opsForGeo().remove(namespace + ":drivers", driverId.toString());
    }

    public List<String> nearbyDrivers(double longitude, double latitude, double radiusKm) {
        requireCoordinates(longitude, latitude);
        if (!Double.isFinite(radiusKm) || radiusKm <= 0 || radiusKm > 50)
            throw new IllegalArgumentException("Radius must be in (0, 50] km");
        var results =
                redis.opsForGeo()
                        .search(
                                namespace + ":drivers",
                                GeoReference.fromCoordinate(longitude, latitude),
                                new Distance(radiusKm, Metrics.KILOMETERS),
                                RedisGeoCommands.GeoSearchCommandArgs.newGeoSearchArgs()
                                        .sortAscending()
                                        .limit(20));
        return results == null
                ? List.of()
                : results.getContent().stream()
                        .map(result -> result.getContent().getName())
                        .toList();
    }

    private String key(String kind, UUID id) {
        return namespace + ":" + kind + ":" + Objects.requireNonNull(id);
    }

    private String leaderboardKey() {
        LocalDate week =
                LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC)
                        .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return namespace + ":leaderboard:" + week;
    }

    private static void requireCoordinates(double longitude, double latitude) {
        if (!Double.isFinite(longitude)
                || !Double.isFinite(latitude)
                || Math.abs(longitude) > 180
                || Math.abs(latitude) > 85.05112878)
            throw new IllegalArgumentException("Coordinates outside Redis GEO bounds");
    }

    public record Lease(UUID productId, UUID owner) {
        public Lease {
            Objects.requireNonNull(productId);
            Objects.requireNonNull(owner);
        }
    }
}
