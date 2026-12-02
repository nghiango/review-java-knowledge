package lab.jpahibernate;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityManagerFactory;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import lab.jpahibernate.batchfetch.CatalogReportService;
import lab.jpahibernate.batchfetch.Category;
import lab.jpahibernate.batchfetch.CategoryRepository;
import lab.jpahibernate.batchfetch.Product;
import lab.jpahibernate.batchfetch.ProductRepository;
import lab.jpahibernate.batchfetch.Store;
import lab.jpahibernate.batchfetch.StoreRepository;
import lab.jpahibernate.batchfetch.Supplier;
import lab.jpahibernate.batchfetch.SupplierRepository;
import lab.testsupport.SharedPostgresContainer;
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
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

@DisplayName("Batch fetching styles, measured as SQL statements on PostgreSQL")
class BatchFetchingIntegrationTest {

    private static final int PARENTS = 10;
    private static final int PRODUCTS = 30;

    private static AnnotationConfigApplicationContext context;
    private static CatalogReportService reports;
    private static Statistics statistics;

    @BeforeAll
    static void start() {
        context = new AnnotationConfigApplicationContext(JpaConfig.class);
        reports = context.getBean(CatalogReportService.class);
        statistics =
                context.getBean(EntityManagerFactory.class)
                        .unwrap(SessionFactory.class)
                        .getStatistics();
        seed();
    }

    @AfterAll
    static void stop() {
        context.close();
    }

    @Test
    void batchSizeOnCollection_loadsFiveCollectionsPerQuery() {
        long statements = countStatements(() -> reports.productCountByCategory());

        assertThat(reports.productCountByCategory()).hasSize(PARENTS).containsValue(3);
        assertThat(statements).isEqualTo(1 + 2); // categories + ceil(10 / 5) product batches
    }

    @Test
    void batchSizeOnEntityClass_loadsFiveLazyProxiesPerQuery() {
        long statements = countStatements(() -> reports.supplierNames());

        assertThat(reports.supplierNames()).hasSize(PARENTS);
        assertThat(statements).isEqualTo(1 + 2); // products + ceil(10 / 5) supplier batches
    }

    @Test
    void subselectFetch_loadsAllCollectionsInOneExtraQuery() {
        long statements = countStatements(() -> reports.productCountByStore());

        assertThat(reports.productCountByStore()).hasSize(PARENTS).containsValue(3);
        assertThat(statements).isEqualTo(1 + 1); // stores + one subselect for all products
    }

    private static long countStatements(Runnable work) {
        statistics.clear();
        work.run();
        return statistics.getPrepareStatementCount();
    }

    private static void seed() {
        var categories = context.getBean(CategoryRepository.class);
        var stores = context.getBean(StoreRepository.class);
        var suppliers = context.getBean(SupplierRepository.class);
        List<Category> savedCategories = new ArrayList<>();
        List<Store> savedStores = new ArrayList<>();
        List<Supplier> savedSuppliers = new ArrayList<>();
        for (int i = 0; i < PARENTS; i++) {
            savedCategories.add(categories.save(new Category("category-" + i)));
            savedStores.add(stores.save(new Store("store-" + i)));
            savedSuppliers.add(suppliers.save(new Supplier("supplier-" + i)));
        }
        var products = context.getBean(ProductRepository.class);
        for (int i = 0; i < PRODUCTS; i++) {
            products.save(
                    new Product(
                            "product-" + i,
                            savedCategories.get(i % PARENTS),
                            savedStores.get(i % PARENTS),
                            savedSuppliers.get(i % PARENTS)));
        }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement
    @EnableJpaRepositories(basePackageClasses = CategoryRepository.class)
    @Import(CatalogReportService.class)
    static class JpaConfig {

        @Bean
        DataSource dataSource() {
            var postgres = SharedPostgresContainer.instance();
            return new DriverManagerDataSource(
                    postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        }

        // No global batch setting here: every batching effect below comes from the mappings.
        @Bean
        LocalContainerEntityManagerFactoryBean entityManagerFactory(DataSource dataSource) {
            var factory = new LocalContainerEntityManagerFactoryBean();
            factory.setDataSource(dataSource);
            factory.setPackagesToScan(Category.class.getPackageName());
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
