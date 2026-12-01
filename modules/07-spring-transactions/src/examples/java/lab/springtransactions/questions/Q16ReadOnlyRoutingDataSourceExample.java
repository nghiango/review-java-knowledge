package lab.springtransactions.questions;

import lab.springtransactions.readwriterouting.ReadWriteRoutingDataSource;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Uses the real routing decision from {@link ReadWriteRoutingDataSource}. Inside a transaction the
 * transaction manager sets the read-only flag; here it is set by hand to show both outcomes. The
 * PostgreSQL behavior (including why a LazyConnectionDataSourceProxy is required) is verified in
 * MultipleDataSourcesIntegrationTest.
 */
public class Q16ReadOnlyRoutingDataSourceExample {

    public static void main(String[] args) {
        System.out.println(ReadWriteRoutingDataSource.currentTarget()); // PRIMARY

        TransactionSynchronizationManager.setCurrentTransactionReadOnly(true); // readOnly = true
        try {
            System.out.println(ReadWriteRoutingDataSource.currentTarget()); // REPLICA
        } finally {
            TransactionSynchronizationManager.setCurrentTransactionReadOnly(false);
        }
    }
}
