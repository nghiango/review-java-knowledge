package lab.springtransactions.multitenancy;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import javax.sql.DataSource;
import org.springframework.beans.factory.DisposableBean;

/**
 * Tenant databases known at runtime: onboarding registers a pool, offboarding closes it. No restart
 * and no Spring bean per tenant. Provisioning the database itself (CREATE DATABASE, credentials)
 * happens elsewhere; the registry only connects to it.
 */
public class TenantDataSourceRegistry implements DisposableBean {

    public record TenantDatabase(String jdbcUrl, String username, String password) {}

    private final Map<String, HikariDataSource> pools = new ConcurrentHashMap<>();
    private final Consumer<DataSource> schemaMigrator;
    private final int maxPoolSizePerTenant;

    /**
     * @param schemaMigrator brings a new tenant's schema up to date before it serves traffic, for
     *     example {@code ds -> Flyway.configure().dataSource(ds).load().migrate()}
     */
    public TenantDataSourceRegistry(Consumer<DataSource> schemaMigrator, int maxPoolSizePerTenant) {
        this.schemaMigrator = schemaMigrator;
        this.maxPoolSizePerTenant = maxPoolSizePerTenant;
    }

    public void register(String tenantId, TenantDatabase database) {
        HikariDataSource pool = createPool(tenantId, database);
        try {
            schemaMigrator.accept(pool); // migrate before the tenant becomes visible
        } catch (RuntimeException migrationFailed) {
            pool.close();
            throw migrationFailed;
        }
        HikariDataSource previous = pools.putIfAbsent(tenantId, pool);
        if (previous != null) {
            pool.close();
            throw new IllegalStateException("Tenant already registered: " + tenantId);
        }
    }

    public void remove(String tenantId) {
        HikariDataSource pool = pools.remove(tenantId);
        if (pool != null) {
            pool.close(); // returns its connections to PostgreSQL
        }
    }

    public DataSource dataSourceFor(String tenantId) {
        HikariDataSource pool = pools.get(tenantId);
        if (pool == null) {
            throw new UnknownTenantException(tenantId);
        }
        return pool;
    }

    public Set<String> tenants() {
        return Set.copyOf(pools.keySet());
    }

    @Override
    public void destroy() {
        pools.values().forEach(HikariDataSource::close);
        pools.clear();
    }

    private HikariDataSource createPool(String tenantId, TenantDatabase database) {
        var config = new HikariConfig();
        config.setPoolName("tenant-" + tenantId);
        config.setJdbcUrl(database.jdbcUrl());
        config.setUsername(database.username());
        config.setPassword(database.password());
        // Every tenant pool holds real PostgreSQL connections: keep each one small and let idle
        // connections go, or 100 tenants x 10 connections exhausts max_connections.
        config.setMaximumPoolSize(maxPoolSizePerTenant);
        config.setMinimumIdle(0);
        config.setIdleTimeout(60_000);
        config.setConnectionTimeout(5_000);
        return new HikariDataSource(config);
    }

    public static class UnknownTenantException extends IllegalStateException {
        UnknownTenantException(String tenantId) {
            super("Unknown tenant: " + tenantId);
        }
    }
}
