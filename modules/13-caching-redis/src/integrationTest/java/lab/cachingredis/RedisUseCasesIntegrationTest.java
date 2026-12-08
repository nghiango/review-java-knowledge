package lab.cachingredis.patterns;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import lab.testsupport.SharedRedisContainer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceClientConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

class RedisUseCasesIntegrationTest {
    private LettuceConnectionFactory factory;
    private StringRedisTemplate redis;
    private RedisUseCases examples;
    private String namespace;

    @BeforeEach
    void setUp() {
        var container = SharedRedisContainer.instance();
        factory =
                new LettuceConnectionFactory(
                        new RedisStandaloneConfiguration(
                                container.getHost(), container.getFirstMappedPort()),
                        LettuceClientConfiguration.builder()
                                .commandTimeout(Duration.ofSeconds(2))
                                .shutdownTimeout(Duration.ofMillis(100))
                                .build());
        factory.afterPropertiesSet();
        redis = new StringRedisTemplate(factory);
        namespace = "use-cases:" + UUID.randomUUID();
        examples =
                new RedisUseCases(
                        redis,
                        Clock.fixed(Instant.parse("2025-01-06T12:00:00Z"), ZoneOffset.UTC),
                        namespace);
    }

    @AfterEach
    void close() {
        if (factory != null) factory.destroy();
    }

    @Test
    void cart_updatesFieldsAndAssignsExpiry() {
        UUID cart = UUID.randomUUID();
        UUID product = UUID.randomUUID();
        examples.putCartItem(cart, product, 2);
        examples.putCartItem(cart, product, 3);
        assertThat(examples.cart(cart)).containsEntry(product.toString(), "3");
        assertThat(redis.getExpire(namespace + ":cart:" + cart)).isBetween(1L, 1800L);
        assertThatThrownBy(() -> examples.putCartItem(cart, product, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void allowRequest_enforcesOneSharedFixedWindow() {
        UUID client = UUID.randomUUID();
        var otherReplica =
                new RedisUseCases(
                        redis,
                        Clock.fixed(Instant.parse("2025-01-06T12:00:00Z"), ZoneOffset.UTC),
                        namespace);
        for (int i = 0; i < 100; i++) {
            assertThat((i % 2 == 0 ? examples : otherReplica).allowRequest(client)).isTrue();
        }
        assertThat(examples.allowRequest(client)).isFalse();
        assertThat(examples.allowRequest(UUID.randomUUID())).isTrue();
        assertThat(redis.getExpire(namespace + ":limit:" + client + ":28936080"))
                .isBetween(1L, 120L);
    }

    @Test
    void receipt_cacheStoresCompletedResultsWithoutClaimingBusinessAtomicity() {
        UUID operation = UUID.randomUUID();
        assertThat(examples.cachedReceipt(operation)).isEmpty();
        examples.rememberReceipt(operation, "order-42");
        assertThat(examples.cachedReceipt(operation)).contains("order-42");
        assertThat(redis.getExpire(namespace + ":receipt:" + operation)).isBetween(1L, 3600L);
    }

    @Test
    void lease_cannotBeReleasedByAnOldOwner() {
        UUID product = UUID.randomUUID();
        var lease = examples.tryAcquireRefresh(product).orElseThrow();
        assertThat(examples.tryAcquireRefresh(product)).isEmpty();
        String key = namespace + ":refresh:" + product;
        String replacement = UUID.randomUUID().toString();
        redis.opsForValue().set(key, replacement, Duration.ofSeconds(10));
        assertThat(examples.releaseRefresh(lease)).isFalse();
        assertThat(redis.opsForValue().get(key)).isEqualTo(replacement);
        assertThat(
                        examples.releaseRefresh(
                                new RedisUseCases.Lease(product, UUID.fromString(replacement))))
                .isTrue();
        assertThat(redis.hasKey(key)).isFalse();
    }

    @Test
    void leaderboard_ranksHighestFirstAndExpires() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        examples.recordScore(first, 10);
        examples.recordScore(second, 20);
        assertThat(examples.topPlayers()).containsExactly(second.toString(), first.toString());
        assertThat(redis.getExpire(namespace + ":leaderboard:2025-01-06")).isPositive();
        assertThatThrownBy(() -> examples.recordScore(first, Long.MAX_VALUE))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void counter_incrementsOneDayBucketWithExpiry() {
        UUID page = UUID.randomUUID();
        assertThat(examples.countPageView(page)).isEqualTo(1);
        assertThat(examples.countPageView(page)).isEqualTo(2);
        assertThat(redis.getExpire(namespace + ":views:2025-01-06:" + page)).isBetween(1L, 172800L);
    }

    @Test
    void heartbeat_isSharedAndTemporary() {
        UUID user = UUID.randomUUID();
        assertThat(examples.online(user)).isFalse();
        examples.heartbeat(user);
        assertThat(examples.online(user)).isTrue();
        assertThat(redis.getExpire(namespace + ":online:" + user)).isBetween(1L, 60L);
    }

    @Test
    void checkThenAct_twoMissingChecksCanBothLeadToSuccessfulWrites() {
        String key = namespace + ":refresh:" + UUID.randomUUID();
        boolean firstCanAcquire = !Boolean.TRUE.equals(redis.hasKey(key));
        boolean secondCanAcquire = !Boolean.TRUE.equals(redis.hasKey(key));
        assertThat(firstCanAcquire).isTrue();
        assertThat(secondCanAcquire).isTrue();
        redis.opsForValue().set(key, "owner-a", Duration.ofSeconds(10));
        assertThat(redis.opsForValue().get(key)).isEqualTo("owner-a");
        redis.opsForValue().set(key, "owner-b", Duration.ofSeconds(10));
        assertThat(redis.opsForValue().get(key)).isEqualTo("owner-b");
    }

    @Test
    void separateExpiry_keyHasNoDeadlineUntilTheSecondCommand() {
        String key = namespace + ":refresh:" + UUID.randomUUID();
        redis.opsForValue().set(key, "owner-a");
        assertThat(redis.getExpire(key)).isEqualTo(-1);
        redis.expire(key, Duration.ofSeconds(10));
        assertThat(redis.getExpire(key)).isBetween(1L, 10L);
    }

    @Test
    void conditionalSet_concurrentContendersProduceOneOwnerWithATtl() throws Exception {
        UUID product = UUID.randomUUID();
        var ready = new CountDownLatch(8);
        var start = new CountDownLatch(1);
        var winners = new ArrayList<RedisUseCases.Lease>();
        try (var pool = Executors.newFixedThreadPool(8)) {
            var attempts = new ArrayList<Future<Optional<RedisUseCases.Lease>>>();
            for (int i = 0; i < 8; i++) {
                attempts.add(
                        pool.submit(
                                () -> {
                                    ready.countDown();
                                    if (!start.await(3, TimeUnit.SECONDS))
                                        throw new IllegalStateException("Start deadline exceeded");
                                    return examples.tryAcquireRefresh(product);
                                }));
            }
            try {
                assertThat(ready.await(3, TimeUnit.SECONDS)).isTrue();
            } finally {
                start.countDown();
            }
            for (var attempt : attempts) attempt.get(3, TimeUnit.SECONDS).ifPresent(winners::add);
        }
        assertThat(winners).hasSize(1);
        assertThat(redis.getExpire(namespace + ":refresh:" + product)).isBetween(1L, 10L);
        assertThat(examples.releaseRefresh(winners.getFirst())).isTrue();
    }

    @Test
    void pubSub_springContainerReceivesPublishedDashboardChanges() {
        var changes = new ConcurrentLinkedQueue<UUID>();
        try (var context = new AnnotationConfigApplicationContext()) {
            context.getEnvironment()
                    .getPropertySources()
                    .addFirst(
                            new MapPropertySource(
                                    "test", Map.of("lab.redis.namespace", namespace)));
            context.getBeanFactory().registerSingleton("connectionFactory", factory);
            context.getBeanFactory()
                    .registerSingleton(
                            "listener", (RedisUseCaseConfiguration.DashboardListener) changes::add);
            context.register(RedisUseCaseConfiguration.class);
            context.refresh();
            UUID product = UUID.randomUUID();
            assertThat(context.getBean(RedisUseCases.class).publishDashboardChange(product))
                    .isPositive();
            await().atMost(Duration.ofSeconds(3))
                    .untilAsserted(() -> assertThat(changes).contains(product));
        }
    }

    @Test
    void geo_returnsBoundedNearbyCandidatesAndSupportsRemoval() {
        UUID near = UUID.randomUUID();
        UUID far = UUID.randomUUID();
        examples.locateDriver(near, 13.405, 52.52);
        examples.locateDriver(far, 2.35, 48.86);
        assertThat(examples.nearbyDrivers(13.405, 52.52, 5)).containsExactly(near.toString());
        examples.removeDriver(near);
        assertThat(examples.nearbyDrivers(13.405, 52.52, 5)).isEmpty();
        assertThatThrownBy(() -> examples.locateDriver(near, Double.NaN, 52))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> examples.nearbyDrivers(13, 52, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
