package lab.springtransactions.multitenancy;

import javax.sql.DataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

// One transaction manager and one JdbcTemplate for all tenants, both on the routing DataSource.
// A transaction borrows one connection when it starts, so it stays in one tenant's database.
@Configuration(proxyBeanMethods = false)
@EnableTransactionManagement
public class MultiTenancyConfiguration {

    @Bean
    DataSource tenantRoutingDataSource(TenantDataSourceRegistry registry) {
        return new TenantRoutingDataSource(registry);
    }

    @Bean
    PlatformTransactionManager transactionManager(DataSource tenantRoutingDataSource) {
        return new DataSourceTransactionManager(tenantRoutingDataSource);
    }

    @Bean
    JdbcTemplate jdbcTemplate(DataSource tenantRoutingDataSource) {
        return new JdbcTemplate(tenantRoutingDataSource);
    }
}
