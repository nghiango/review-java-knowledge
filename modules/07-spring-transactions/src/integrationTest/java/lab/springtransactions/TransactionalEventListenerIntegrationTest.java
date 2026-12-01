package lab.springtransactions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.util.List;
import javax.sql.DataSource;
import lab.springtransactions.transactionalevents.OrderPlacedListener;
import lab.springtransactions.transactionalevents.OrderPlacementService;
import lab.testsupport.SharedPostgresContainer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

@DisplayName("@TransactionalEventListener runs only for published events, at the chosen phase")
class TransactionalEventListenerIntegrationTest {

    private static HikariDataSource dataSource;
    private static AnnotationConfigApplicationContext context;
    private static OrderPlacementService orders;
    private static OrderPlacedListener listener;

    @BeforeAll
    static void start() {
        var postgres = SharedPostgresContainer.instance();
        var config = new HikariConfig();
        config.setJdbcUrl(postgres.getJdbcUrl());
        config.setUsername(postgres.getUsername());
        config.setPassword(postgres.getPassword());
        config.setMaximumPoolSize(2);
        dataSource = new HikariDataSource(config);
        new JdbcTemplate(dataSource)
                .execute("create table if not exists event_orders (id varchar(50) primary key)");

        context = new AnnotationConfigApplicationContext();
        context.registerBean(DataSource.class, () -> dataSource);
        context.register(EventConfig.class);
        context.refresh();
        orders = context.getBean(OrderPlacementService.class);
        listener = context.getBean(OrderPlacedListener.class);
    }

    @AfterAll
    static void stop() {
        context.close();
        dataSource.close();
    }

    @BeforeEach
    void resetCalls() {
        listener.clear();
    }

    @Test
    void sqlWithoutPublishEvent_triggersNothing() {
        orders.insertOnly("sql-only");

        assertThat(listener.calls()).isEmpty();
    }

    @Test
    void publishedEvent_runsBeforeAndAfterCommit() {
        orders.placeOrder("ord-1");

        assertThat(listener.calls())
                .containsExactlyInAnyOrder(
                        "BEFORE_COMMIT ord-1", "AFTER_COMMIT ord-1 saved=true", "FALLBACK ord-1");
        assertThat(listener.calls().get(0)).isEqualTo("BEFORE_COMMIT ord-1");
    }

    @Test
    void publishedEvent_thenRollback_runsOnlyAfterRollback() {
        assertThatThrownBy(() -> orders.placeOrderThenFail("ord-2"))
                .isInstanceOf(IllegalStateException.class);

        assertThat(listener.calls()).containsExactly("AFTER_ROLLBACK ord-2 saved=false");
    }

    @Test
    void eachPublishedEvent_isDeliveredOnceAfterTheSingleCommit() {
        orders.placeOrders(List.of("ord-3", "ord-4"));

        assertThat(listener.calls())
                .containsExactlyInAnyOrder(
                        "BEFORE_COMMIT ord-3",
                        "BEFORE_COMMIT ord-4",
                        "AFTER_COMMIT ord-3 saved=true",
                        "AFTER_COMMIT ord-4 saved=true",
                        "FALLBACK ord-3",
                        "FALLBACK ord-4");
    }

    @Test
    void eventWithoutTransaction_runsOnlyFallbackListener() {
        orders.placeOrderWithoutTransaction("ord-5");

        assertThat(listener.calls()).containsExactly("FALLBACK ord-5");
    }

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement
    @Import({OrderPlacementService.class, OrderPlacedListener.class})
    static class EventConfig {
        @Bean
        PlatformTransactionManager transactionManager(DataSource dataSource) {
            return new DataSourceTransactionManager(dataSource);
        }

        @Bean
        JdbcTemplate jdbcTemplate(DataSource dataSource) {
            return new JdbcTemplate(dataSource);
        }
    }
}
