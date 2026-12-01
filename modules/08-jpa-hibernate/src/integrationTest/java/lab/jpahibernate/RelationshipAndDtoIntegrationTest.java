package lab.jpahibernate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.util.function.Supplier;
import javax.sql.DataSource;
import lab.jpahibernate.dtomapping.UpdateUserProfileRequest;
import lab.jpahibernate.dtomapping.UserProfile;
import lab.jpahibernate.dtomapping.UserProfileService;
import lab.jpahibernate.jsonrecursion.Author;
import lab.jpahibernate.jsonrecursion.Book;
import lab.jpahibernate.jsonrecursion.BookCatalogService;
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
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;

@DisplayName("Relationship ownership and DTO boundaries on PostgreSQL")
class RelationshipAndDtoIntegrationTest {

    private static AnnotationConfigApplicationContext context;
    private static EntityManager em;
    private static JdbcTemplate jdbc;
    private static TransactionTemplate tx;

    // Spring Boot's auto-configured ObjectMapper ignores unknown JSON properties the same way.
    private static final ObjectMapper BOOT_LIKE_MAPPER =
            new ObjectMapper().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

    @BeforeAll
    static void start() {
        context = new AnnotationConfigApplicationContext(JpaConfig.class);
        em = context.getBean(EntityManager.class);
        jdbc = new JdbcTemplate(context.getBean(DataSource.class));
        tx = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
    }

    @AfterAll
    static void stop() {
        context.close();
    }

    // ---- Relationship ownership: Book.author (@ManyToOne) owns books.author_id ----

    @Test
    void inverseSideOnly_savesBookWithoutForeignKey() {
        Long bookId =
                inTx(
                        () -> {
                            var author = new Author("Ann");
                            var book = new Book("Inverse only", "isbn-1");
                            author.getBooks().add(book); // book.author is never set
                            em.persist(author); // cascade persists the book
                            em.flush();
                            return book.getId();
                        });

        assertThat(authorIdOfBook(bookId)).isNull();
    }

    @Test
    void owningSideOnly_writesForeignKeyButLoadedCollectionIsStale() {
        long[] ids = new long[2];
        int booksSeenInSameContext =
                inTx(
                        () -> {
                            var author = new Author("Ben");
                            em.persist(author);
                            var book = new Book("Owning only", "isbn-2");
                            book.setAuthor(author); // author.books is not updated
                            em.persist(book);
                            em.flush();
                            ids[0] = author.getId();
                            ids[1] = book.getId();
                            return author.getBooks().size();
                        });

        assertThat(authorIdOfBook(ids[1])).isEqualTo(ids[0]);
        assertThat(booksSeenInSameContext).isZero();
        assertThat(inTx(() -> em.find(Author.class, ids[0]).getBooks().size())).isEqualTo(1);
    }

    @Test
    void helperMethod_updatesForeignKeyAndCollection() {
        long[] ids = new long[2];
        int booksSeenInSameContext =
                inTx(
                        () -> {
                            var author = new Author("Cat");
                            var book = new Book("Helper", "isbn-3");
                            author.addBook(book);
                            em.persist(author);
                            em.flush();
                            ids[0] = author.getId();
                            ids[1] = book.getId();
                            return author.getBooks().size();
                        });

        assertThat(authorIdOfBook(ids[1])).isEqualTo(ids[0]);
        assertThat(booksSeenInSameContext).isEqualTo(1);
    }

    @Test
    void removingFromInverseCollectionOnly_keepsForeignKey_helperClearsIt() {
        long[] ids = persistAuthorWithBook("Dan");

        inTx(
                () -> {
                    var author = em.find(Author.class, ids[0]);
                    author.getBooks().remove(em.find(Book.class, ids[1])); // inverse side only
                    return null;
                });
        assertThat(authorIdOfBook(ids[1])).isEqualTo(ids[0]); // still linked

        inTx(
                () -> {
                    var author = em.find(Author.class, ids[0]);
                    author.removeBook(em.find(Book.class, ids[1])); // also clears book.author
                    return null;
                });
        assertThat(authorIdOfBook(ids[1])).isNull();
    }

    // ---- DTO boundaries ----

    @Test
    void serializingBidirectionalEntities_recursesForever() {
        var author = new Author("Eve");
        author.addBook(new Book("Cycle", "isbn-5"));

        assertThatThrownBy(() -> new ObjectMapper().writeValueAsString(author))
                .isInstanceOf(JsonMappingException.class)
                .hasMessageContaining("Document nesting depth (1001) exceeds the maximum allowed");
    }

    @Test
    void authorDto_serializesWithoutCycle() throws Exception {
        long[] ids = persistAuthorWithBook("Fay");
        var catalog = context.getBean(BookCatalogService.class);

        String json = new ObjectMapper().writeValueAsString(catalog.getAuthorWithBooks(ids[0]));

        assertThat(json)
                .isEqualTo(
                        "{\"id\":%d,\"name\":\"Fay\",\"books\":[{\"id\":%d,\"title\":\"Book of Fay\",\"isbn\":\"isbn-Fay\"}]}"
                                .formatted(ids[0], ids[1]));
    }

    @Test
    void serializingEntity_leaksPasswordHash_dtoDoesNot() throws Exception {
        Long id = persistUser("gus");
        var users = context.getBean(UserProfileService.class);

        String entityJson =
                new ObjectMapper().writeValueAsString(inTx(() -> em.find(UserProfile.class, id)));
        String dtoJson =
                new ObjectMapper().writeValueAsString(users.findUserProfileById(id).orElseThrow());

        assertThat(entityJson).contains("\"passwordHash\":\"$2a$10$secret\"");
        assertThat(dtoJson)
                .isEqualTo(
                        "{\"id\":%d,\"username\":\"gus\",\"email\":\"gus@example.com\",\"admin\":false}"
                                .formatted(id));
    }

    @Test
    void attackerJson_bindsAdminOnEntity_butIsIgnoredByRequestDto() throws Exception {
        Long id = persistUser("hal");
        String attackerJson = "{\"username\":\"hal\",\"email\":\"hal@example.com\",\"admin\":true}";
        var users = context.getBean(UserProfileService.class);

        UserProfile boundEntity = BOOT_LIKE_MAPPER.readValue(attackerJson, UserProfile.class);
        UpdateUserProfileRequest boundRequest =
                BOOT_LIKE_MAPPER.readValue(attackerJson, UpdateUserProfileRequest.class);
        users.updateUserProfile(id, boundRequest);

        assertThat(boundEntity.isAdmin()).isTrue(); // what an entity-bound controller would copy
        assertThat(
                        jdbc.queryForObject(
                                "select admin from user_profiles where id = ?", Boolean.class, id))
                .isFalse();
    }

    private static long[] persistAuthorWithBook(String name) {
        return inTx(
                () -> {
                    var author = new Author(name);
                    var book = new Book("Book of " + name, "isbn-" + name);
                    author.addBook(book);
                    em.persist(author);
                    em.flush();
                    return new long[] {author.getId(), book.getId()};
                });
    }

    private static Long persistUser(String username) {
        return inTx(
                () -> {
                    var user =
                            new UserProfile(
                                    username, username + "@example.com", "$2a$10$secret", false);
                    em.persist(user);
                    em.flush();
                    return user.getId();
                });
    }

    private static Long authorIdOfBook(Long bookId) {
        return jdbc.queryForObject("select author_id from books where id = ?", Long.class, bookId);
    }

    private static <T> T inTx(Supplier<T> work) {
        return tx.execute(status -> work.get());
    }

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement
    @Import({BookCatalogService.class, UserProfileService.class})
    static class JpaConfig {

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
                    Author.class.getPackageName(), UserProfile.class.getPackageName());
            factory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
            factory.getJpaPropertyMap().put("hibernate.hbm2ddl.auto", "create-drop");
            return factory;
        }

        @Bean
        PlatformTransactionManager transactionManager(EntityManagerFactory entityManagerFactory) {
            return new JpaTransactionManager(entityManagerFactory);
        }

        // Shared, transaction-bound EntityManager for the test and the services.
        @Bean
        EntityManager entityManager(EntityManagerFactory entityManagerFactory) {
            return SharedEntityManagerCreator.createSharedEntityManager(entityManagerFactory);
        }
    }
}
