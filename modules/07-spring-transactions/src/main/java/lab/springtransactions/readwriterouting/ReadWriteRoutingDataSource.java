package lab.springtransactions.readwriterouting;

import java.util.Map;
import javax.sql.DataSource;
import org.springframework.jdbc.datasource.LazyConnectionDataSourceProxy;
import org.springframework.jdbc.datasource.lookup.AbstractRoutingDataSource;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Sends read-only transactions to a replica and everything else to the primary. */
public class ReadWriteRoutingDataSource extends AbstractRoutingDataSource {

    public enum Target {
        PRIMARY,
        REPLICA
    }

    public ReadWriteRoutingDataSource(DataSource primary, DataSource replica) {
        setTargetDataSources(Map.of(Target.PRIMARY, primary, Target.REPLICA, replica));
        setDefaultTargetDataSource(primary);
        afterPropertiesSet();
    }

    public static Target currentTarget() {
        return TransactionSynchronizationManager.isCurrentTransactionReadOnly()
                ? Target.REPLICA
                : Target.PRIMARY;
    }

    @Override
    protected Object determineCurrentLookupKey() {
        return currentTarget();
    }

    /**
     * The transaction manager asks for a connection before it publishes the read-only flag, so the
     * router alone would always pick the primary. The lazy proxy delays the real getConnection()
     * until the first statement, when the flag is set.
     */
    public static DataSource lazy(DataSource primary, DataSource replica) {
        return new LazyConnectionDataSourceProxy(new ReadWriteRoutingDataSource(primary, replica));
    }
}
