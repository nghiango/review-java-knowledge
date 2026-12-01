package lab.springtransactions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;
import lab.springtransactions.multitenancy.MultiTenancyConfiguration;
import lab.springtransactions.multitenancy.TenantContext;
import lab.springtransactions.multitenancy.TenantContext.MissingTenantException;
import lab.springtransactions.multitenancy.TenantDataSourceRegistry;
import lab.springtransactions.multitenancy.TenantDataSourceRegistry.TenantDatabase;
import lab.springtransactions.multitenancy.TenantDataSourceRegistry.UnknownTenantException;
import lab.springtransactions.multitenancy.TenantNoteService;
import lab.testsupport.SharedPostgresContainer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@DisplayName("Database-per-tenant with data sources registered at runtime (PostgreSQL)")
class MultiTenantDataSourceIntegrationTest {

    private static AnnotationConfigApplicationContext context;
    private static TenantDataSourceRegistry registry;
    private static TenantNoteService notes;
    private static JdbcTemplate admin;

    @BeforeAll
    static void start() {
        admin = new JdbcTemplate(direct("test"));
        context = new AnnotationConfigApplicationContext(Config.class);
        registry = context.getBean(TenantDataSourceRegistry.class);
        notes = context.getBean(TenantNoteService.class);
        onboard("acme");
        onboard("globex");
    }

    @AfterAll
    static void stop() {
        context.close();
    }

    @Test
    void eachTenantReadsAndWritesOnlyItsOwnDatabase() {
        TenantContext.callAs("acme", () -> run(() -> notes.addNote("acme secret")));
        TenantContext.callAs("globex", () -> run(() -> notes.addNote("globex plan")));

        assertThat(TenantContext.callAs("acme", notes::notes)).containsExactly("acme secret");
        assertThat(TenantContext.callAs("globex", notes::notes)).containsExactly("globex plan");
        // Physically separate: checked directly in each database, bypassing the application.
        assertThat(rowsIn("tenant_acme")).containsExactly("acme secret");
        assertThat(rowsIn("tenant_globex")).containsExactly("globex plan");
    }

    @Test
    void tenantRegisteredAtRuntime_worksWithoutRestart() {
        assertThat(registry.tenants()).doesNotContain("initech");

        onboard("initech"); // the application context is already running
        TenantContext.callAs("initech", () -> run(() -> notes.addNote("hello from initech")));

        assertThat(TenantContext.callAs("initech", notes::notes))
                .containsExactly("hello from initech");
    }

    @Test
    void missingTenant_failsClosed() {
        assertThatThrownBy(notes::notes)
                .isInstanceOf(CannotCreateTransactionException.class) // no connection was opened
                .hasCauseInstanceOf(MissingTenantException.class);
    }

    @Test
    void unknownTenant_isRejected() {
        assertThatThrownBy(() -> TenantContext.callAs("evil-corp", notes::notes))
                .isInstanceOf(CannotCreateTransactionException.class)
                .cause()
                .isInstanceOf(UnknownTenantException.class)
                .hasMessage("Unknown tenant: evil-corp");
    }

    @Test
    void removedTenant_poolIsClosed_andTenantIsRejected() {
        onboard("umbrella");
        TenantContext.callAs("umbrella", () -> run(() -> notes.addNote("before offboarding")));
        assertThat(connectionsTo("tenant_umbrella")).isPositive();

        registry.remove("umbrella");

        await().atMost(Duration.ofSeconds(5)).until(() -> connectionsTo("tenant_umbrella") == 0);
        assertThatThrownBy(() -> TenantContext.callAs("umbrella", notes::notes))
                .hasCauseInstanceOf(UnknownTenantException.class);
    }

    @Test
    void failedMigration_doesNotRegisterTenant() {
        createDatabase("tenant_broken");
        var strictRegistry =
                new TenantDataSourceRegistry(
                        ds -> {
                            throw new IllegalStateException("migration V2 failed");
                        },
                        2);

        assertThatThrownBy(() -> strictRegistry.register("broken", database("tenant_broken")))
                .hasMessage("migration V2 failed");
        assertThat(strictRegistry.tenants()).isEmpty();
    }

    @Test
    void contextIsRestored_evenWhenWorkThrows() {
        assertThatThrownBy(
                        () ->
                                TenantContext.callAs(
                                        "acme",
                                        () -> {
                                            throw new IllegalArgumentException("request failed");
                                        }))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(TenantContext.current()).isEmpty(); // nothing left on this pooled thread
    }

    @Test
    void switchingTenantInsideTransaction_isRejected() {
        var tx = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));

        assertThatThrownBy(
                        () ->
                                TenantContext.callAs(
                                        "acme",
                                        () ->
                                                tx.execute(
                                                        status -> {
                                                            notes.notes(); // borrows acme's
                                                            // connection
                                                            return TenantContext.callAs(
                                                                    "globex", notes::notes);
                                                        })))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Cannot switch tenant from acme to globex inside a transaction");
    }

    @Test
    void executorTask_seesNoTenant_unlessPropagated() throws Exception {
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var unpropagated =
                    TenantContext.callAs("acme", () -> executor.submit(() -> notes.notes()));
            assertThatThrownBy(() -> unpropagated.get(5, TimeUnit.SECONDS))
                    .isInstanceOf(ExecutionException.class)
                    .hasRootCauseInstanceOf(MissingTenantException.class);

            List<List<String>> seen = new CopyOnWriteArrayList<>();
            var propagated =
                    TenantContext.callAs(
                            "acme",
                            () ->
                                    executor.submit(
                                            TenantContext.propagate(
                                                    () -> seen.add(notes.notes()))));
            propagated.get(5, TimeUnit.SECONDS);
            assertThat(seen).hasSize(1);
        }
    }

    // ---- helpers ----

    // Stands in for Flyway: bring a new tenant database to the current schema.
    private static void migrate(DataSource dataSource) {
        new JdbcTemplate(dataSource)
                .execute(
                        "create table if not exists notes (id serial primary key, text text not null)");
    }

    private static void onboard(String tenant) {
        createDatabase("tenant_" + tenant);
        registry.register(tenant, database("tenant_" + tenant));
    }

    private static void createDatabase(String name) {
        Integer exists =
                admin.queryForObject(
                        "select count(*) from pg_database where datname = ?", Integer.class, name);
        if (exists == 0) {
            admin.execute("create database " + name);
        }
    }

    private static TenantDatabase database(String name) {
        var postgres = SharedPostgresContainer.instance();
        return new TenantDatabase(
                "jdbc:postgresql://%s:%d/%s"
                        .formatted(postgres.getHost(), postgres.getMappedPort(5432), name),
                postgres.getUsername(),
                postgres.getPassword());
    }

    private static DataSource direct(String name) {
        var db = database(name);
        return new DriverManagerDataSource(db.jdbcUrl(), db.username(), db.password());
    }

    private static List<String> rowsIn(String databaseName) {
        return new JdbcTemplate(direct(databaseName))
                .queryForList("select text from notes order by id", String.class);
    }

    private static int connectionsTo(String databaseName) {
        return admin.queryForObject(
                "select count(*) from pg_stat_activity where datname = ?",
                Integer.class,
                databaseName);
    }

    private static Void run(Runnable work) {
        work.run();
        return null;
    }

    @Configuration(proxyBeanMethods = false)
    @Import({MultiTenancyConfiguration.class, TenantNoteService.class})
    static class Config {
        @Bean
        TenantDataSourceRegistry tenantDataSourceRegistry() {
            return new TenantDataSourceRegistry(MultiTenantDataSourceIntegrationTest::migrate, 2);
        }
    }
}
