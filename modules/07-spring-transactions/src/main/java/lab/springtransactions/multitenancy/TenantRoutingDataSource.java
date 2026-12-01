package lab.springtransactions.multitenancy;

import java.sql.Connection;
import java.sql.SQLException;
import org.springframework.jdbc.datasource.AbstractDataSource;

/**
 * One DataSource for the application; each getConnection() picks the current tenant's pool.
 * AbstractRoutingDataSource fits a fixed set of targets resolved at startup. Here tenants come and
 * go at runtime, so the lookup goes to the registry every time instead.
 */
public class TenantRoutingDataSource extends AbstractDataSource {

    private final TenantDataSourceRegistry registry;

    public TenantRoutingDataSource(TenantDataSourceRegistry registry) {
        this.registry = registry;
    }

    @Override
    public Connection getConnection() throws SQLException {
        return registry.dataSourceFor(TenantContext.require()).getConnection();
    }

    @Override
    public Connection getConnection(String username, String password) throws SQLException {
        return registry.dataSourceFor(TenantContext.require()).getConnection(username, password);
    }
}
