package lab.springtransactions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import lab.springtransactions.multidatasource.CheckoutService;
import lab.springtransactions.multidatasource.InvoiceStore;
import lab.springtransactions.multidatasource.MultiDataSourceConfiguration;
import lab.springtransactions.multidatasource.OrderStore;
import lab.springtransactions.readwriterouting.ProductCatalog;
import lab.springtransactions.readwriterouting.ReadWriteRoutingDataSource;
import lab.testsupport.SharedPostgresContainer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@DisplayName("Multiple data sources and read/write routing on real PostgreSQL databases")
class MultipleDataSourcesIntegrationTest {

    private static final List<HikariDataSource> POOLS = new ArrayList<>();
    private static final List<AnnotationConfigApplicationContext> CONTEXTS = new ArrayList<>();
    private static AnnotationConfigApplicationContext context;
    private static JdbcTemplate ordersDb;
    private static JdbcTemplate billingDb;

    @BeforeAll
    static void start() {
        var admin = new JdbcTemplate(pool("test"));
        for (String db : List.of("orders_db", "billing_db", "replica_db")) {
            Integer exists =
                    admin.queryForObject(
                            "select count(*) from pg_database where datname = ?",
                            Integer.class,
                            db);
            if (exists == 0) {
                admin.execute("create database " + db);
            }
        }
        var ordersSetup = new JdbcTemplate(pool("orders_db"));
        var billingSetup = new JdbcTemplate(pool("billing_db"));
        ordersSetup.execute(
                "create table if not exists orders (id varchar(50) primary key, status varchar(20))");
        // Deferred: the duplicate check runs at COMMIT, so we can make a commit itself fail.
        ordersSetup.execute(
                "create table if not exists order_numbers (number int,"
                        + " constraint order_number_unique unique (number)"
                        + " deferrable initially deferred)");
        billingSetup.execute(
                "create table if not exists invoices (order_id varchar(50), amount_cents int)");

        context = new AnnotationConfigApplicationContext();
        context.registerBean("ordersDataSource", DataSource.class, () -> pool("orders_db"));
        context.registerBean("billingDataSource", DataSource.class, () -> pool("billing_db"));
        context.register(Config.class);
        context.refresh();
        // Must be the templates bound to the same DataSource beans as the transaction managers:
        // a second pool to the same database is a different DataSource, outside the transaction.
        ordersDb = context.getBean("ordersJdbc", JdbcTemplate.class);
        billingDb = context.getBean("billingJdbc", JdbcTemplate.class);
    }

    @AfterAll
    static void stop() {
        CONTEXTS.forEach(AnnotationConfigApplicationContext::close);
        context.close();
        POOLS.forEach(HikariDataSource::close);
    }

    // ---- Which transaction manager does @Transactional use? ----

    @Test
    void unqualifiedTransactional_usesPrimaryManager_soBillingWriteIsNotRolledBack() {
        var service = context.getBean(WrongManagerService.class);

        assertThatThrownBy(() -> service.issueInvoiceThenFail("wrong-1"))
                .isInstanceOf(IllegalStateException.class);

        assertThat(invoiceCount("wrong-1")).isEqualTo(1); // autocommitted on billing
    }

    @Test
    void qualifiedTransactional_usesBillingManager_soBillingWriteIsRolledBack() {
        var service = context.getBean(WrongManagerService.class);

        assertThatThrownBy(() -> service.issueInvoiceThenFailWithBillingManager("right-1"))
                .isInstanceOf(IllegalStateException.class);

        assertThat(invoiceCount("right-1")).isZero();
    }

    // ---- No atomic commit across two databases ----

    @Test
    void outerOrdersRollback_cannotUndoInnerBillingCommit() {
        var orders = transaction("ordersTransactionManager");
        var billing = transaction("billingTransactionManager");

        assertThatThrownBy(
                        () ->
                                orders.executeWithoutResult(
                                        o -> {
                                            ordersDb.update(
                                                    "insert into orders values ('nested-1', 'PLACED')");
                                            billing.executeWithoutResult(
                                                    b ->
                                                            billingDb.update(
                                                                    "insert into invoices values ('nested-1', 500)"));
                                            throw new IllegalStateException("order step failed");
                                        }))
                .isInstanceOf(IllegalStateException.class);

        assertThat(orderStatus("nested-1")).isNull(); // rolled back
        assertThat(invoiceCount("nested-1")).isEqualTo(1); // already committed
    }

    @Test
    void secondCommitFails_afterFirstCommitSucceeded_leavesDatabasesInconsistent() {
        ordersDb.update("insert into order_numbers values (42)");
        var orders = transaction("ordersTransactionManager");
        var billing = transaction("billingTransactionManager");

        assertThatThrownBy(
                        () ->
                                orders.executeWithoutResult(
                                        o -> {
                                            ordersDb.update(
                                                    "insert into orders values ('commit-1', 'PLACED')");
                                            ordersDb.update(
                                                    "insert into order_numbers values (42)"); // dup
                                            billing.executeWithoutResult(
                                                    b ->
                                                            billingDb.update(
                                                                    "insert into invoices values ('commit-1', 700)"));
                                        })) // orders COMMIT runs the deferred check and fails
                .isInstanceOf(TransactionSystemException.class)
                .hasMessage("JDBC commit failed")
                .rootCause()
                .hasMessageContaining(
                        "duplicate key value violates unique constraint \"order_number_unique\"");

        assertThat(orderStatus("commit-1")).isNull();
        assertThat(invoiceCount("commit-1"))
                .isEqualTo(1); // an invoice for an order that doesn't exist
    }

    @Test
    void checkout_compensatesFirstDatabase_whenSecondStepFails() {
        var checkout = context.getBean(CheckoutService.class);

        checkout.checkout("ok-1", 1200);
        assertThatThrownBy(() -> checkout.checkout("bad-1", 0))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(orderStatus("ok-1")).isEqualTo("PLACED");
        assertThat(invoiceCount("ok-1")).isEqualTo(1);
        assertThat(orderStatus("bad-1")).isEqualTo("CANCELLED"); // compensated, not rolled back
        assertThat(invoiceCount("bad-1")).isZero();
    }

    // ---- Read/write routing ----

    @Test
    void routingWithoutLazyProxy_alwaysReadsFromPrimary() {
        var catalog = catalog(new ReadWriteRoutingDataSource(primaryCatalog(), replicaCatalog()));

        assertThat(catalog.productName(1)).isEqualTo("from primary"); // readOnly ignored
    }

    @Test
    void routingWithLazyProxy_sendsReadOnlyToReplica_andWritesToPrimary() {
        var catalog = catalog(ReadWriteRoutingDataSource.lazy(primaryCatalog(), replicaCatalog()));

        assertThat(catalog.productName(1)).isEqualTo("from replica");
        assertThat(catalog.renameAndRead(1, "renamed on primary")).isEqualTo("renamed on primary");
        // Replica lag: the replica has not received the write (here it never will).
        assertThat(catalog.productName(1)).isEqualTo("from replica");
    }

    // ---- helpers ----

    private static ProductCatalog catalog(DataSource routing) {
        var catalogContext = new AnnotationConfigApplicationContext();
        catalogContext.registerBean(DataSource.class, () -> routing);
        catalogContext.register(CatalogConfig.class);
        catalogContext.refresh();
        CONTEXTS.add(catalogContext);
        return catalogContext.getBean(ProductCatalog.class);
    }

    private static DataSource primaryCatalog() {
        return seededCatalog("orders_db", "from primary");
    }

    private static DataSource replicaCatalog() {
        return seededCatalog("replica_db", "from replica");
    }

    private static DataSource seededCatalog(String db, String name) {
        DataSource dataSource = pool(db);
        var jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("create table if not exists products (id bigint primary key, name text)");
        jdbc.update("delete from products");
        jdbc.update("insert into products values (1, ?)", name);
        return dataSource;
    }

    private static TransactionTemplate transaction(String manager) {
        return new TransactionTemplate(context.getBean(manager, PlatformTransactionManager.class));
    }

    private static String orderStatus(String id) {
        return ordersDb
                .query("select status from orders where id = ?", (rs, row) -> rs.getString(1), id)
                .stream()
                .findFirst()
                .orElse(null);
    }

    private static int invoiceCount(String orderId) {
        return billingDb.queryForObject(
                "select count(*) from invoices where order_id = ?", Integer.class, orderId);
    }

    private static HikariDataSource pool(String database) {
        var postgres = SharedPostgresContainer.instance();
        var config = new HikariConfig();
        config.setJdbcUrl(
                "jdbc:postgresql://%s:%d/%s"
                        .formatted(postgres.getHost(), postgres.getMappedPort(5432), database));
        config.setUsername(postgres.getUsername());
        config.setPassword(postgres.getPassword());
        config.setMaximumPoolSize(3);
        var pool = new HikariDataSource(config);
        POOLS.add(pool);
        return pool;
    }

    /** Test-only service showing the wrong and the right transaction manager for billing. */
    @Service
    static class WrongManagerService {
        private final JdbcTemplate billingJdbc;

        WrongManagerService(@Qualifier("billingJdbc") JdbcTemplate billingJdbc) {
            this.billingJdbc = billingJdbc;
        }

        @Transactional // primary = orders manager: billing statements are not part of it
        public void issueInvoiceThenFail(String orderId) {
            billingJdbc.update("insert into invoices values (?, 100)", orderId);
            throw new IllegalStateException("fail after billing insert");
        }

        @Transactional(transactionManager = "billingTransactionManager")
        public void issueInvoiceThenFailWithBillingManager(String orderId) {
            billingJdbc.update("insert into invoices values (?, 100)", orderId);
            throw new IllegalStateException("fail after billing insert");
        }
    }

    @Configuration(proxyBeanMethods = false)
    @Import({
        MultiDataSourceConfiguration.class,
        OrderStore.class,
        InvoiceStore.class,
        CheckoutService.class,
        WrongManagerService.class
    })
    static class Config {}

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement
    @Import(ProductCatalog.class)
    static class CatalogConfig {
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
