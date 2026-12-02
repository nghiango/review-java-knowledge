package lab.jpahibernate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.persistence.EntityManagerFactory;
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
import lab.jpahibernate.locking.InventoryConflictAdvice;
import lab.jpahibernate.locking.InventoryItem;
import lab.jpahibernate.locking.InventoryItemRepository;
import lab.jpahibernate.locking.ResilientInventoryReserver;
import lab.jpahibernate.locking.SpringDataInventoryService;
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
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.http.ProblemDetail;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;

@DisplayName("Optimistic and pessimistic locking with Spring Data JPA on PostgreSQL")
class SpringDataLockingIntegrationTest {

    private static final int CALLERS = 10;

    private static AnnotationConfigApplicationContext context;
    private static InventoryItemRepository items;
    private static SpringDataInventoryService inventory;
    private static JdbcTemplate jdbc;
    private static TransactionTemplate tx;

    @BeforeAll
    static void start() {
        context = new AnnotationConfigApplicationContext(JpaConfig.class);
        items = context.getBean(InventoryItemRepository.class);
        inventory = context.getBean(SpringDataInventoryService.class);
        jdbc = new JdbcTemplate(context.getBean(DataSource.class));
        tx = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
    }

    @AfterAll
    static void stop() {
        context.close();
    }

    // ---- Optimistic ----

    @Test
    void optimistic_staleWriterFails_withObjectOptimisticLockingFailureException() {
        Long id = items.save(new InventoryItem("sd-opt-1", 10)).getId();

        assertThatThrownBy(
                        () ->
                                inTx(
                                        () -> {
                                            InventoryItem mine = items.findById(id).orElseThrow();
                                            inOtherThread(() -> inventory.reserveOptimistic(id, 3));
                                            mine.reserve(2); // based on stock 10, version 0
                                            return null;
                                        }))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);

        assertThat(stockAndVersion(id)).containsExactly(7L, 1L);
    }

    @Test
    void optimistic_clientVersionCheck_rejectsStaleEdit() {
        Long id = items.save(new InventoryItem("sd-opt-2", 10)).getId();
        long versionClientSaw = 0;

        inventory.reserveOptimistic(id, 1); // another request: version 0 -> 1

        assertThatThrownBy(() -> inventory.restock(id, versionClientSaw, 50))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);
        assertThat(stockAndVersion(id)).containsExactly(9L, 1L); // stale edit not applied

        assertThat(inventory.restock(id, 1, 50)).isEqualTo(2); // current version: applied
        assertThat(stockAndVersion(id)).containsExactly(50L, 2L);
    }

    @Test
    void optimistic_withResilience4jRetry_allConcurrentCallersSucceed() throws Exception {
        Long id = items.save(new InventoryItem("sd-opt-3", CALLERS)).getId();
        var reserver = context.getBean(ResilientInventoryReserver.class);

        concurrently(
                () -> {
                    reserver.reserve(id, 1);
                    return null;
                });

        assertThat(stockAndVersion(id)).containsExactly(0L, (long) CALLERS);
    }

    // ---- Pessimistic ----

    @Test
    void pessimisticLockAnnotation_concurrentCallers_neverOversell() throws Exception {
        Long id = items.save(new InventoryItem("sd-pes-1", 5)).getId();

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
        assertThat(stockAndVersion(id).get(0)).isZero();
    }

    @Test
    void lockTimeoutHintZero_failsAtOnce_withPessimisticLockingFailureException() {
        Long id = items.save(new InventoryItem("sd-pes-2", 10)).getId();

        inTx(
                () -> {
                    items.findByIdForUpdate(id); // this transaction holds the row lock
                    assertThatThrownBy(
                                    () ->
                                            inOtherThread(
                                                    () ->
                                                            inventory.reservePessimisticNoWait(
                                                                    id, 1)))
                            .isInstanceOf(PessimisticLockingFailureException.class);
                    return null;
                });

        assertThat(stockAndVersion(id).get(0)).isEqualTo(10L);
    }

    // ---- Atomic ----

    @Test
    void modifyingQuery_concurrentCallers_neverOversell() throws Exception {
        Long id = items.save(new InventoryItem("sd-atomic-1", 5)).getId();

        List<Boolean> results = concurrently(() -> inventory.reserveAtomically(id, 1));

        assertThat(results).filteredOn(ok -> ok).hasSize(5);
        assertThat(stockAndVersion(id)).containsExactly(0L, 5L);
    }

    // ---- HTTP mapping ----

    @Test
    void lockFailures_mapToHttp409ProblemDetails() {
        var advice = new InventoryConflictAdvice();

        ProblemDetail stale =
                advice.staleVersion(
                        new ObjectOptimisticLockingFailureException(InventoryItem.class, 1L));
        ProblemDetail busy = advice.rowBusy(new PessimisticLockingFailureException("locked"));

        assertThat(stale.getStatus()).isEqualTo(409);
        assertThat(stale.getTitle()).isEqualTo("Stale version");
        assertThat(busy.getStatus()).isEqualTo(409);
        assertThat(busy.getTitle()).isEqualTo("Item busy");
        assertThat(OptimisticLockingFailureException.class)
                .isAssignableFrom(ObjectOptimisticLockingFailureException.class);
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

    private static void inOtherThread(Runnable work) {
        try (var executor = Executors.newSingleThreadExecutor()) {
            executor.submit(work).get(10, TimeUnit.SECONDS);
        } catch (ExecutionException failure) {
            throw (RuntimeException) failure.getCause();
        } catch (Exception other) {
            throw new IllegalStateException(other);
        }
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
    @EnableJpaRepositories(basePackageClasses = InventoryItemRepository.class)
    @Import({SpringDataInventoryService.class, ResilientInventoryReserver.class})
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
    }
}
