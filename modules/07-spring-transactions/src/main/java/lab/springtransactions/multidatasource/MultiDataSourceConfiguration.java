package lab.springtransactions.multidatasource;

import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * Two independent databases: orders (primary) and billing. Each one needs its own transaction
 * manager and its own JdbcTemplate; a transaction manager only controls connections of its own
 * DataSource. The DataSources themselves are defined elsewhere (Boot properties, or a test).
 */
@Configuration(proxyBeanMethods = false)
@EnableTransactionManagement
public class MultiDataSourceConfiguration {

    // @Primary: a plain @Transactional (no qualifier) uses this manager.
    @Bean
    @Primary
    PlatformTransactionManager ordersTransactionManager(
            @Qualifier("ordersDataSource") DataSource dataSource) {
        return new DataSourceTransactionManager(dataSource);
    }

    @Bean
    PlatformTransactionManager billingTransactionManager(
            @Qualifier("billingDataSource") DataSource dataSource) {
        return new DataSourceTransactionManager(dataSource);
    }

    @Bean
    @Primary
    JdbcTemplate ordersJdbc(@Qualifier("ordersDataSource") DataSource dataSource) {
        return new JdbcTemplate(dataSource);
    }

    @Bean
    JdbcTemplate billingJdbc(@Qualifier("billingDataSource") DataSource dataSource) {
        return new JdbcTemplate(dataSource);
    }
}
