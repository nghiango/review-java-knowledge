package lab.jpahibernate;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import javax.sql.DataSource;
import lab.jpahibernate.auditing.AuditingConfiguration;
import lab.jpahibernate.auditing.Comment;
import lab.jpahibernate.auditing.CommentRepository;
import lab.jpahibernate.auditing.Document;
import lab.jpahibernate.auditing.DocumentRepository;
import lab.jpahibernate.auditing.Invoice;
import lab.jpahibernate.auditing.InvoiceRepository;
import lab.jpahibernate.auditing.NoteWithoutListener;
import lab.jpahibernate.auditing.NoteWithoutListenerRepository;
import lab.jpahibernate.batching.BatchImporter;
import lab.jpahibernate.batching.IdentityImportedRow;
import lab.jpahibernate.batching.ImportedRow;
import lab.testsupport.SharedPostgresContainer;
import org.hibernate.SessionFactory;
import org.hibernate.engine.spi.SessionImplementor;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;

@DisplayName("Auditing, bulk operations, and large batches on PostgreSQL")
class AuditingBulkBatchIntegrationTest {

    private static final Instant T0 = Instant.parse("2026-01-01T09:00:00Z");
    private static final MutableClock CLOCK = new MutableClock(T0);
    private static final AtomicReference<String> CURRENT_USER = new AtomicReference<>("alice");

    private static AnnotationConfigApplicationContext context;
    private static EntityManager em;
    private static JdbcTemplate jdbc;
    private static TransactionTemplate tx;
    private static DocumentRepository documents;
    private static Statistics statistics;

    @BeforeAll
    static void start() {
        context = new AnnotationConfigApplicationContext(JpaConfig.class);
        em = context.getBean(EntityManager.class);
        jdbc = new JdbcTemplate(context.getBean(DataSource.class));
        tx = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
        documents = context.getBean(DocumentRepository.class);
        statistics =
                context.getBean(EntityManagerFactory.class)
                        .unwrap(SessionFactory.class)
                        .getStatistics();
    }

    @AfterAll
    static void stop() {
        context.close();
    }

    @BeforeEach
    void reset() {
        CLOCK.set(T0);
        CURRENT_USER.set("alice");
        jdbc.update("update documents set status = 'ARCHIVED'"); // isolate DRAFT-based bulk tests
    }

    // ---- Auditing ----

    @Test
    void auditing_fillsCreatedAndModifiedOnInsert() {
        Document saved = documents.save(new Document("Q1 report"));

        assertThat(saved.getCreatedAt()).isEqualTo(T0);
        assertThat(saved.getUpdatedAt()).isEqualTo(T0);
        assertThat(saved.getCreatedBy()).isEqualTo("alice");
        assertThat(saved.getUpdatedBy()).isEqualTo("alice");
    }

    @Test
    void auditing_updateChangesOnlyLastModified_andKeepsNoHistory() {
        Long id = documents.save(new Document("Q1 report")).getId();

        CLOCK.set(T0.plus(Duration.ofHours(1)));
        CURRENT_USER.set("bob");
        inTx(
                () -> {
                    em.find(Document.class, id).retitle("Q1 report (final)");
                    return null;
                });

        Document after = documents.findById(id).orElseThrow();
        assertThat(after.getCreatedAt()).isEqualTo(T0);
        assertThat(after.getCreatedBy()).isEqualTo("alice");
        assertThat(after.getUpdatedAt()).isEqualTo(T0.plus(Duration.ofHours(1)));
        assertThat(after.getUpdatedBy()).isEqualTo("bob");
        assertThat(after.getTitle()).isEqualTo("Q1 report (final)"); // the old title is gone
    }

    @Test
    void bulkUpdate_bypassesAuditing() {
        Long id = documents.save(new Document("Draft")).getId();

        CLOCK.set(T0.plus(Duration.ofDays(1)));
        CURRENT_USER.set("batch-job");
        inTx(documents::archiveDrafts);

        Document after = documents.findById(id).orElseThrow();
        assertThat(after.getStatus()).isEqualTo("ARCHIVED");
        assertThat(after.getUpdatedAt()).isEqualTo(T0); // not touched by the bulk statement
        assertThat(after.getUpdatedBy()).isEqualTo("alice");
    }

    @Test
    void mappedSuperclass_auditsEveryEntityThatExtendsIt() {
        Invoice invoice = context.getBean(InvoiceRepository.class).save(new Invoice(1200));
        Comment comment = context.getBean(CommentRepository.class).save(new Comment("Looks good"));

        CLOCK.set(T0.plus(Duration.ofHours(1)));
        CURRENT_USER.set("bob");
        inTx(
                () -> {
                    em.find(Invoice.class, invoice.getId()).adjust(1500);
                    return null;
                });

        Invoice adjusted =
                context.getBean(InvoiceRepository.class).findById(invoice.getId()).orElseThrow();
        assertThat(comment.getCreatedBy()).isEqualTo("alice");
        assertThat(comment.getCreatedAt()).isEqualTo(T0);
        assertThat(adjusted.getCreatedBy()).isEqualTo("alice");
        assertThat(adjusted.getUpdatedBy()).isEqualTo("bob");
        assertThat(adjusted.getUpdatedAt()).isEqualTo(T0.plus(Duration.ofHours(1)));
    }

    @Test
    void auditAnnotationsWithoutListener_stayNull() {
        var notes = context.getBean(NoteWithoutListenerRepository.class);
        Long id = notes.save(new NoteWithoutListener("not audited")).getId();

        NoteWithoutListener stored = notes.findById(id).orElseThrow(); // fresh read from the table
        assertThat(stored.getCreatedAt()).isNull();
        assertThat(stored.getCreatedBy()).isNull(); // no error, just missing data
    }

    // ---- Bulk operations and the persistence context ----

    @Test
    void bulkUpdate_withoutClear_leavesLoadedEntityStale() {
        Long id = documents.save(new Document("Draft")).getId();

        String[] seen =
                inTx(
                        () -> {
                            Document loaded = em.find(Document.class, id);
                            int updated = documents.archiveDrafts();
                            return new String[] {
                                String.valueOf(updated),
                                loaded.getStatus(),
                                em.find(Document.class, id).getStatus()
                            };
                        });

        assertThat(seen).containsExactly("1", "DRAFT", "DRAFT"); // even find() returns the cache
        assertThat(statusInDatabase(id)).isEqualTo("ARCHIVED");
    }

    @Test
    void bulkUpdate_withFlushAndClear_reloadsFreshState_andKeepsPendingChanges() {
        Long id = documents.save(new Document("Draft")).getId();

        String[] seen =
                inTx(
                        () -> {
                            Document loaded = em.find(Document.class, id);
                            loaded.retitle("Draft v2"); // pending, not yet flushed
                            documents.archiveDraftsAndClear();
                            Document reloaded = em.find(Document.class, id);
                            return new String[] {
                                String.valueOf(em.contains(loaded)),
                                reloaded.getStatus(),
                                reloaded.getTitle()
                            };
                        });

        assertThat(seen).containsExactly("false", "ARCHIVED", "Draft v2");
    }

    @Test
    void staleEntityChangedAfterBulkUpdate_silentlyUndoesIt() {
        Long id = documents.save(new Document("Draft")).getId();

        inTx(
                () -> {
                    Document loaded = em.find(Document.class, id); // status DRAFT in memory
                    documents.archiveDrafts(); // database: ARCHIVED, loaded: still DRAFT
                    loaded.retitle("Draft renamed"); // dirty: the flush writes every column
                    return null;
                });

        assertThat(statusInDatabase(id)).isEqualTo("DRAFT"); // the archive was overwritten
    }

    @Test
    void afterClearingBulkUpdate_staleReferenceIsDetached_soBulkChangeSurvives() {
        Long id = documents.save(new Document("Draft")).getId();

        inTx(
                () -> {
                    Document loaded = em.find(Document.class, id);
                    documents.archiveDraftsAndClear();
                    loaded.retitle("Draft renamed"); // detached: not tracked, not written
                    return null;
                });

        Document after = documents.findById(id).orElseThrow();
        assertThat(after.getStatus()).isEqualTo("ARCHIVED");
        assertThat(after.getTitle()).isEqualTo("Draft"); // reload first, then change
    }

    // ---- Large batches ----

    @Test
    void persistWithoutClear_keepsEveryRowInMemory() {
        int managed =
                inTx(
                        () -> {
                            IntStream.range(0, 200)
                                    .forEach(i -> em.persist(new ImportedRow("row-" + i)));
                            em.flush();
                            return managedEntities();
                        });

        assertThat(managed).isEqualTo(200);
    }

    @Test
    void chunkedImport_flushAndClear_boundsMemory_andBatchesInserts() {
        var importer = context.getBean(BatchImporter.class);
        List<String> payloads = IntStream.range(0, 200).mapToObj(i -> "chunk-" + i).toList();

        statistics.clear();
        int managedAfter =
                inTx(
                        () -> {
                            importer.importRows(payloads);
                            return managedEntities();
                        });

        assertThat(managedAfter).isZero();
        assertThat(statistics.getEntityInsertCount()).isEqualTo(200);
        // 4 INSERT batches of 50, plus 4 or 5 sequence calls (50 IDs each) depending on where the
        // pooled sequence stands after earlier tests: 8 or 9 statements instead of 200+.
        assertThat(statistics.getPrepareStatementCount()).isBetween(8L, 9L);
    }

    @Test
    void identityIds_disableInsertBatching() {
        statistics.clear();
        inTx(
                () -> {
                    IntStream.range(0, 200)
                            .forEach(i -> em.persist(new IdentityImportedRow("identity-" + i)));
                    return null;
                });

        assertThat(statistics.getEntityInsertCount()).isEqualTo(200);
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(200); // one INSERT per row
    }

    // ---- helpers ----

    private static int managedEntities() {
        return em.unwrap(SessionImplementor.class)
                .getPersistenceContextInternal()
                .getNumberOfManagedEntities();
    }

    private static String statusInDatabase(Long id) {
        return jdbc.queryForObject("select status from documents where id = ?", String.class, id);
    }

    private static <T> T inTx(Supplier<T> work) {
        return tx.execute(status -> work.get());
    }

    static final class MutableClock extends Clock {
        private volatile Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void set(Instant instant) {
            now = instant;
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement
    @EnableJpaRepositories(basePackageClasses = DocumentRepository.class)
    @Import({AuditingConfiguration.class, BatchImporter.class})
    static class JpaConfig {

        @Bean
        Clock clock() {
            return CLOCK;
        }

        // In an application this returns the authenticated user, e.g. from Spring Security.
        @Bean
        AuditorAware<String> auditorAware() {
            return () -> Optional.ofNullable(CURRENT_USER.get());
        }

        @Bean
        DataSource dataSource() {
            var postgres = SharedPostgresContainer.instance();
            return new DriverManagerDataSource(
                    postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        }

        @Bean
        LocalContainerEntityManagerFactoryBean entityManagerFactory(DataSource dataSource) {
            var factory = new LocalContainerEntityManagerFactoryBean();
            factory.setDataSource(dataSource);
            factory.setPackagesToScan(
                    Document.class.getPackageName(), ImportedRow.class.getPackageName());
            factory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
            factory.getJpaPropertyMap().put("hibernate.hbm2ddl.auto", "create-drop");
            factory.getJpaPropertyMap().put("hibernate.generate_statistics", "true");
            factory.getJpaPropertyMap().put("hibernate.jdbc.batch_size", "50");
            return factory;
        }

        @Bean
        PlatformTransactionManager transactionManager(EntityManagerFactory entityManagerFactory) {
            return new JpaTransactionManager(entityManagerFactory);
        }
    }
}
