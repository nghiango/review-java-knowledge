package lab.jpahibernate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.persistence.EntityManagerFactory;
import java.math.BigDecimal;
import java.util.function.Supplier;
import javax.sql.DataSource;
import lab.jpahibernate.nplusone.Order;
import lab.jpahibernate.nplusone.OrderItem;
import lab.jpahibernate.nplusone.OrderRepository;
import lab.jpahibernate.openinview.OrderLookupService;
import lab.jpahibernate.openinview.OrderLookupService.OrderView;
import lab.testsupport.SharedPostgresContainer;
import org.hibernate.LazyInitializationException;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.support.OpenEntityManagerInViewInterceptor;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.web.context.request.ServletWebRequest;

@DisplayName("Open EntityManager in View: lazy loading, held connections, and surprise writes")
class OpenInViewIntegrationTest {

    private static AnnotationConfigApplicationContext context;
    private static OrderLookupService service;
    private static OrderRepository repository;
    private static HikariDataSource pool;

    @BeforeAll
    static void start() {
        context = new AnnotationConfigApplicationContext(JpaConfig.class);
        service = context.getBean(OrderLookupService.class);
        repository = context.getBean(OrderRepository.class);
        pool = context.getBean(HikariDataSource.class);
    }

    @AfterAll
    static void stop() {
        context.close();
    }

    // What Boot does for every request when spring.jpa.open-in-view=true.
    private static <T> T request(boolean openInView, Supplier<T> controller) {
        if (!openInView) {
            return controller.get();
        }
        var interceptor = new OpenEntityManagerInViewInterceptor();
        interceptor.setEntityManagerFactory(context.getBean(EntityManagerFactory.class));
        var webRequest = new ServletWebRequest(new MockHttpServletRequest());
        interceptor.preHandle(webRequest);
        try {
            return controller.get();
        } finally {
            interceptor.afterCompletion(webRequest, null);
        }
    }

    @Test
    void openInViewOff_lazyAccessAfterService_throws() {
        Long id = newOrder();

        assertThatThrownBy(() -> request(false, () -> service.findOrder(id).getItems().size()))
                .isInstanceOf(LazyInitializationException.class);
    }

    @Test
    void openInViewOn_lazyAccessAfterService_runsSqlOutsideTheTransaction() {
        Long id = newOrder();
        var statistics =
                context.getBean(EntityManagerFactory.class)
                        .unwrap(SessionFactory.class)
                        .getStatistics();

        long[] sqlAfterService = new long[1];
        int items =
                request(
                        true,
                        () -> {
                            Order order = service.findOrder(id); // transaction already committed
                            statistics.clear();
                            int size = order.getItems().size(); // lazy load in the "controller"
                            sqlAfterService[0] = statistics.getPrepareStatementCount();
                            return size;
                        });

        assertThat(items).isEqualTo(2);
        assertThat(sqlAfterService[0]).isEqualTo(1);
    }

    @Test
    void openInViewOn_connectionStaysBorrowedAfterServiceReturns() {
        Long id = newOrder();

        int borrowedWithout = request(false, () -> afterService(id));
        int borrowedWith = request(true, () -> afterService(id));

        assertThat(borrowedWithout).isZero();
        assertThat(borrowedWith).isEqualTo(1);
        assertThat(pool.getHikariPoolMXBean().getActiveConnections()).isZero(); // request ended
    }

    // Stands in for slow work after the service: a remote call or JSON serialization.
    private static int afterService(Long id) {
        service.findOrder(id);
        return pool.getHikariPoolMXBean().getActiveConnections();
    }

    @Test
    void openInViewOn_controllerChangeIsFlushedByLaterTransaction() {
        Long id = newOrder();

        request(
                true,
                () -> {
                    service.findOrder(id).rename("changed in controller");
                    return service.countOrders(); // unrelated write transaction commits
                });

        assertThat(customerName(id)).isEqualTo("changed in controller");
    }

    @Test
    void openInViewOff_controllerChangeOnDetachedEntity_isNotWritten() {
        Long id = newOrder();

        request(
                false,
                () -> {
                    service.findOrder(id).rename("changed in controller");
                    return service.countOrders();
                });

        assertThat(customerName(id)).isEqualTo("alice");
    }

    @Test
    void openInViewOn_entityLoadedInReadOnlyTransaction_isStillFlushedLater() {
        Long id = newOrder();

        request(
                true,
                () -> {
                    service.findOrderReadOnly(id).rename("changed in controller");
                    return service.countOrders();
                });

        assertThat(customerName(id)).isEqualTo("changed in controller");
    }

    @Test
    void openInViewOff_dtoMappedInsideTransaction_works() {
        Long id = newOrder();

        OrderView view = request(false, () -> service.findOrderView(id));

        assertThat(view.products()).containsExactly("book", "pen");
    }

    private static Long newOrder() {
        var order = new Order("alice");
        order.addItem(new OrderItem("book", BigDecimal.TEN));
        order.addItem(new OrderItem("pen", BigDecimal.ONE));
        return repository.save(order).getId();
    }

    private static String customerName(Long id) {
        return repository.findById(id).orElseThrow().getCustomerName();
    }

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement
    @EnableJpaRepositories(basePackageClasses = OrderRepository.class)
    @Import(OrderLookupService.class)
    static class JpaConfig {

        @Bean(destroyMethod = "close")
        HikariDataSource dataSource() {
            var postgres = SharedPostgresContainer.instance();
            var config = new HikariConfig();
            config.setJdbcUrl(postgres.getJdbcUrl());
            config.setUsername(postgres.getUsername());
            config.setPassword(postgres.getPassword());
            config.setMaximumPoolSize(4);
            return new HikariDataSource(config);
        }

        @Bean
        LocalContainerEntityManagerFactoryBean entityManagerFactory(DataSource dataSource) {
            var factory = new LocalContainerEntityManagerFactoryBean();
            factory.setDataSource(dataSource);
            factory.setPackagesToScan(Order.class.getPackageName());
            factory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
            factory.getJpaPropertyMap().put("hibernate.hbm2ddl.auto", "create-drop");
            factory.getJpaPropertyMap().put("hibernate.generate_statistics", "true");
            return factory;
        }

        @Bean
        PlatformTransactionManager transactionManager(EntityManagerFactory entityManagerFactory) {
            return new JpaTransactionManager(entityManagerFactory);
        }
    }
}
