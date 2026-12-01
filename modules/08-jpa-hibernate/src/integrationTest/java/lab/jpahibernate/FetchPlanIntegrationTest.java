package lab.jpahibernate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import javax.sql.DataSource;
import lab.jpahibernate.nplusone.LazyItemReport;
import lab.jpahibernate.nplusone.Order;
import lab.jpahibernate.nplusone.OrderItem;
import lab.jpahibernate.nplusone.OrderPageService;
import lab.jpahibernate.nplusone.OrderRepository;
import lab.jpahibernate.nplusone.OrderService;
import lab.jpahibernate.nplusone.OrderSummaryDto;
import lab.testsupport.SharedPostgresContainer;
import org.hibernate.Hibernate;
import org.hibernate.HibernateException;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;

@DisplayName("Fetch plans, N+1 and pagination measured as SQL statements on PostgreSQL")
class FetchPlanIntegrationTest {

    private static final int ORDERS = 10;
    private static final int ITEMS_PER_ORDER = 3;

    private static AnnotationConfigApplicationContext plain;
    private static AnnotationConfigApplicationContext batched;

    @BeforeAll
    static void start() {
        // Same tables and data, two Hibernate configurations: without and with batch fetching.
        plain = context(Map.of("hibernate.hbm2ddl.auto", "create-drop"));
        batched =
                context(
                        Map.of(
                                "hibernate.hbm2ddl.auto", "none",
                                "hibernate.default_batch_fetch_size", "5"));
        seed();
    }

    @AfterAll
    static void stop() {
        batched.close();
        plain.close();
    }

    @Test
    void lazyTraversal_withoutBatchFetching_isNPlusOne() {
        var report = plain.getBean(LazyItemReport.class);

        long statements = countStatements(plain, report::countItemsByWalkingLazyCollections);

        assertThat(statements).isEqualTo(1 + ORDERS); // 1 for orders + 10 for items = 11
    }

    @Test
    void lazyTraversal_withBatchFetchSize5_needsOneQueryPerFiveOrders() {
        var report = batched.getBean(LazyItemReport.class);

        long statements = countStatements(batched, report::countItemsByWalkingLazyCollections);

        assertThat(statements).isEqualTo(1 + 2); // 1 for orders + ceil(10 / 5) for items = 3
    }

    @Test
    void joinFetch_loadsOrdersAndItemsInOneQuery() {
        var service = plain.getBean(OrderService.class);

        long statements =
                countStatements(
                        plain,
                        () -> totalItems(inTransaction(service::findAllOrdersWithItemsJoinFetch)));

        assertThat(statements).isEqualTo(1);
    }

    @Test
    void entityGraph_loadsOrdersAndItemsInOneQuery() {
        var repository = plain.getBean(OrderRepository.class);

        long statements =
                countStatements(
                        plain,
                        () ->
                                totalItems(
                                        inTransaction(
                                                () -> repository.findByCustomerName("alice"))));

        assertThat(statements).isEqualTo(1);
    }

    @Test
    void dtoProjection_returnsAggregatesInOneQuery() {
        var service = plain.getBean(OrderService.class);

        List<OrderSummaryDto> summaries = inTransaction(service::findOrderSummariesDtoProjection);
        long statements = countStatements(plain, service::findOrderSummariesDtoProjection);

        assertThat(statements).isEqualTo(1);
        assertThat(summaries).hasSize(ORDERS).allMatch(s -> s.itemCount() == ITEMS_PER_ORDER);
    }

    @Test
    void sqlLimitOnJoinedRows_countsItemRowsNotOrders() {
        var jdbc = new JdbcTemplate(plain.getBean(DataSource.class));

        List<Long> orderIds =
                jdbc.queryForList(
                        "select o.id from orders o join order_items i on i.order_id = o.id"
                                + " order by o.id limit 3",
                        Long.class);

        assertThat(orderIds).hasSize(3).containsOnly(orderIds.get(0)); // 3 rows, 1 order
    }

    @Test
    void collectionFetchWithMaxResults_isRejectedWhenFailFlagIsOn() {
        var entityManager = plain.getBean(EntityManager.class);

        assertThatThrownBy(
                        () ->
                                entityManager
                                        .createQuery(
                                                "select o from Order o left join fetch o.items order by o.id",
                                                Order.class)
                                        .setMaxResults(3)
                                        .getResultList())
                .isInstanceOf(HibernateException.class)
                .hasMessageContaining("in-memory pagination was about to be applied");
    }

    @Test
    void twoStepPagination_returnsWholeOrdersInPageOrder() {
        var pages = plain.getBean(OrderPageService.class);
        var firstId =
                plain.getBean(OrderRepository.class).findAll().stream()
                        .mapToLong(Order::getId)
                        .min()
                        .orElseThrow();

        Page<Order> page = inTransaction(() -> withItems(pages.pageWithItems(1, 3)));
        long statements =
                countStatements(
                        plain, () -> inTransaction(() -> withItems(pages.pageWithItems(1, 3))));

        assertThat(page.getContent())
                .extracting(Order::getId)
                .containsExactly(firstId + 3, firstId + 4, firstId + 5);
        assertThat(page.getContent()).allMatch(o -> o.getItems().size() == ITEMS_PER_ORDER);
        assertThat(page.getTotalElements()).isEqualTo(ORDERS);
        assertThat(statements).isEqualTo(3); // page IDs + count + fetch details
    }

    private static Page<Order> withItems(Page<Order> page) {
        page.forEach(order -> Hibernate.initialize(order.getItems()));
        return page;
    }

    private static int totalItems(List<Order> orders) {
        return orders.stream().mapToInt(order -> order.getItems().size()).sum();
    }

    private static <T> T inTransaction(Supplier<T> work) {
        var template = new TransactionTemplate(plain.getBean(PlatformTransactionManager.class));
        return template.execute(status -> work.get());
    }

    private static long countStatements(AnnotationConfigApplicationContext context, Runnable work) {
        Statistics statistics =
                context.getBean(EntityManagerFactory.class)
                        .unwrap(SessionFactory.class)
                        .getStatistics();
        statistics.clear();
        work.run();
        return statistics.getPrepareStatementCount();
    }

    private static void seed() {
        var repository = plain.getBean(OrderRepository.class);
        for (int i = 0; i < ORDERS; i++) {
            var order = new Order(i < 4 ? "alice" : "bob");
            for (int j = 0; j < ITEMS_PER_ORDER; j++) {
                order.addItem(new OrderItem("product-" + j, BigDecimal.TEN));
            }
            repository.save(order);
        }
    }

    private static AnnotationConfigApplicationContext context(Map<String, String> properties) {
        var context = new AnnotationConfigApplicationContext();
        context.registerBean(HibernateSettings.class, () -> new HibernateSettings(properties));
        context.register(JpaConfig.class);
        context.refresh();
        return context;
    }

    record HibernateSettings(Map<String, String> properties) {}

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement
    @EnableJpaRepositories(basePackageClasses = OrderRepository.class)
    @Import({OrderService.class, OrderPageService.class, LazyItemReport.class})
    static class JpaConfig {

        @Bean
        DataSource dataSource() {
            var postgres = SharedPostgresContainer.instance();
            return new DriverManagerDataSource(
                    postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        }

        @Bean
        LocalContainerEntityManagerFactoryBean entityManagerFactory(
                DataSource dataSource, HibernateSettings settings) {
            var factory = new LocalContainerEntityManagerFactoryBean();
            factory.setDataSource(dataSource);
            factory.setPackagesToScan(Order.class.getPackageName());
            factory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
            factory.getJpaPropertyMap().put("hibernate.generate_statistics", "true");
            factory.getJpaPropertyMap()
                    .put("hibernate.query.fail_on_pagination_over_collection_fetch", "true");
            factory.getJpaPropertyMap().putAll(settings.properties());
            return factory;
        }

        @Bean
        PlatformTransactionManager transactionManager(EntityManagerFactory entityManagerFactory) {
            return new JpaTransactionManager(entityManagerFactory);
        }
    }
}
