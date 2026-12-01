package lab.jpahibernate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.LockModeType;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import javax.sql.DataSource;
import lab.jpahibernate.locking.InsufficientStockException;
import lab.jpahibernate.locking.InventoryItem;
import lab.jpahibernate.locking.InventoryService;
import lab.jpahibernate.locking.OptimisticRetryingReserver;
import lab.testsupport.SharedPostgresContainer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;

@DisplayName("Optimistic, pessimistic, and atomic stock reservation on PostgreSQL")
class LockingIntegrationTest {

    private static final int CALLERS = 10;

    private static AnnotationConfigApplicationContext context;
    private static EntityManager em;
    private static JdbcTemplate jdbc;
    private static TransactionTemplate tx;
    private static InventoryService inventory;

    @BeforeAll
    static void start() {
        context = new AnnotationConfigApplicationContext(JpaConfig.class);
        em = context.getBean(EntityManager.class);
        jdbc = new JdbcTemplate(context.getBean(DataSource.class));
        tx = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
        inventory = context.getBean(InventoryService.class);
    }

    @AfterAll
    static void stop() {
        context.close();
    }

    // ---- Optimistic locking ----

    @Test
    void optimistic_secondWriterWithStaleVersion_fails() {
        Long id = newItem("opt-1", 10);

        assertThatThrownBy(
                        () ->
                                inTx(
                                        () -> {
                                            var mine = em.find(InventoryItem.class, id); // v0
                                            runInOtherThread(
                                                    () -> inventory.reserveOptimistic(id, 3));
                                            mine.reserve(2); // still based on stock 10, version 0
                                            return null; // commit: update ... where version = 0
                                        }))
                .isInstanceOf(OptimisticLockingFailureException.class);

        assertThat(stockAndVersion(id)).containsExactly(7L, 1L); // only the first writer applied
    }

    @Test
    void optimistic_concurrentCallersWithoutRetry_someFailButNothingIsLost() throws Exception {
        Long id = newItem("opt-2", CALLERS);

        List<Boolean> results =
                concurrently(
                        () -> {
                            try {
                                inventory.reserveOptimistic(id, 1);
                                return true;
                            } catch (OptimisticLockingFailureException conflict) {
                                return false;
                            }
                        });

        long succeeded = results.stream().filter(ok -> ok).count();
        assertThat(succeeded).isBetween(1L, (long) CALLERS);
        assertThat(stock(id)).isEqualTo(CALLERS - succeeded); // every success is counted
    }

    @Test
    void optimistic_withRetryInNewTransactions_allCallersSucceed() throws Exception {
        Long id = newItem("opt-3", CALLERS);
        var reserver = context.getBean(OptimisticRetryingReserver.class);

        List<Integer> attempts = concurrently(() -> reserver.reserve(id, 1));

        assertThat(stock(id)).isZero();
        assertThat(attempts).allMatch(a -> a >= 1 && a <= CALLERS);
    }

    // ---- Pessimistic locking ----

    @Test
    void pessimistic_secondWriterWaits_thenSeesFirstWritersCommit() throws Exception {
        Long id = newItem("pes-1", 10);
        var executor = Executors.newSingleThreadExecutor();
        Future<?>[] second = new Future<?>[1];

        inTx(
                () -> {
                    em.find(InventoryItem.class, id, LockModeType.PESSIMISTIC_WRITE).reserve(3);
                    em.flush();
                    second[0] = executor.submit(() -> inventory.reservePessimistic(id, 2));
                    await().atMost(Duration.ofSeconds(5))
                            .until(() -> sessionsWaitingForLock() == 1);
                    assertThat(second[0]).isNotDone(); // blocked on FOR UPDATE
                    return null; // commit releases the row lock
                });

        second[0].get(5, TimeUnit.SECONDS);
        executor.shutdown();
        assertThat(stock(id)).isEqualTo(5); // 10 - 3 - 2: the waiter read the committed 7
    }

    @Test
    void pessimisticNoWait_failsImmediatelyWhileRowIsLocked() {
        Long id = newItem("pes-2", 10);

        inTx(
                () -> {
                    em.find(InventoryItem.class, id, LockModeType.PESSIMISTIC_WRITE);
                    assertThatThrownBy(
                                    () ->
                                            runInOtherThread(
                                                    () ->
                                                            inventory.reservePessimisticNoWait(
                                                                    id, 1)))
                            .hasRootCauseMessage(
                                    "ERROR: could not obtain lock on row in relation \"inventory_items\"");
                    return null;
                });

        assertThat(stock(id)).isEqualTo(10);
    }

    @Test
    void pessimistic_concurrentCallers_neverOversell() throws Exception {
        Long id = newItem("pes-3", 5);

        List<Boolean> results =
                concurrently(
                        () -> {
                            try {
                                inventory.reservePessimistic(id, 1);
                                return true;
                            } catch (InsufficientStockException soldOut) {
                                return false;
                            }
                        });

        assertThat(results).filteredOn(ok -> ok).hasSize(5);
        assertThat(stock(id)).isZero();
    }

    // ---- Atomic conditional update ----

    @Test
    void atomicUpdate_concurrentCallers_neverOversell() throws Exception {
        Long id = newItem("atomic-1", 5);

        List<Boolean> results = concurrently(() -> inventory.reserveAtomically(id, 1));

        assertThat(results).filteredOn(ok -> ok).hasSize(5);
        assertThat(stockAndVersion(id)).containsExactly(0L, 5L);
    }

    @Test
    void atomicUpdate_leavesAlreadyLoadedEntityStale() {
        Long id = newItem("atomic-2", 10);

        int seenAfterUpdate =
                inTx(
                        () -> {
                            var loaded = em.find(InventoryItem.class, id);
                            inventory.reserveAtomically(id, 4); // joins this transaction
                            return loaded.getStock();
                        });

        assertThat(seenAfterUpdate).isEqualTo(10); // the managed copy still says 10
        assertThat(stock(id)).isEqualTo(6);
    }

    // ---- helpers ----

    private static <T> List<T> concurrently(Callable<T> call) throws Exception {
        var start = new CountDownLatch(1);
        var futures = new ArrayList<Future<T>>();
        try (var executor = Executors.newFixedThreadPool(CALLERS)) {
            for (int i = 0; i < CALLERS; i++) {
                futures.add(
                        executor.submit(
                                () -> {
                                    start.await();
                                    return call.call();
                                }));
            }
            start.countDown();
            var results = new ArrayList<T>();
            for (var future : futures) {
                results.add(future.get(30, TimeUnit.SECONDS));
            }
            return results;
        }
    }

    private static void runInOtherThread(Runnable work) {
        try (var executor = Executors.newSingleThreadExecutor()) {
            executor.submit(work).get(10, TimeUnit.SECONDS);
        } catch (ExecutionException failure) {
            throw (RuntimeException) failure.getCause();
        } catch (Exception other) {
            throw new IllegalStateException(other);
        }
    }

    private static int sessionsWaitingForLock() {
        return jdbc.queryForObject(
                "select count(*) from pg_stat_activity where wait_event_type = 'Lock'"
                        + " and datname = current_database()",
                Integer.class);
    }

    private static Long newItem(String sku, int stock) {
        return inTx(
                () -> {
                    var item = new InventoryItem(sku, stock);
                    em.persist(item);
                    em.flush();
                    return item.getId();
                });
    }

    private static int stock(Long id) {
        return jdbc.queryForObject(
                "select stock from inventory_items where id = ?", Integer.class, id);
    }

    private static List<Long> stockAndVersion(Long id) {
        return jdbc.queryForObject(
                "select stock, version from inventory_items where id = ?",
                (rs, row) -> List.of(rs.getLong("stock"), rs.getLong("version")),
                id);
    }

    private static <T> T inTx(Supplier<T> work) {
        return tx.execute(status -> work.get());
    }

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement
    @Import({InventoryService.class, OptimisticRetryingReserver.class})
    static class JpaConfig {

        @Bean(destroyMethod = "close")
        HikariDataSource dataSource() {
            var postgres = SharedPostgresContainer.instance();
            var config = new HikariConfig();
            config.setJdbcUrl(postgres.getJdbcUrl());
            config.setUsername(postgres.getUsername());
            config.setPassword(postgres.getPassword());
            config.setMaximumPoolSize(CALLERS + 2);
            return new HikariDataSource(config);
        }

        @Bean
        LocalContainerEntityManagerFactoryBean entityManagerFactory(DataSource dataSource) {
            var factory = new LocalContainerEntityManagerFactoryBean();
            factory.setDataSource(dataSource);
            factory.setPackagesToScan(InventoryItem.class.getPackageName());
            factory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
            factory.getJpaPropertyMap().put("hibernate.hbm2ddl.auto", "create-drop");
            return factory;
        }

        @Bean
        PlatformTransactionManager transactionManager(EntityManagerFactory entityManagerFactory) {
            return new JpaTransactionManager(entityManagerFactory);
        }

        @Bean
        EntityManager entityManager(EntityManagerFactory entityManagerFactory) {
            return SharedEntityManagerCreator.createSharedEntityManager(entityManagerFactory);
        }
    }
}
