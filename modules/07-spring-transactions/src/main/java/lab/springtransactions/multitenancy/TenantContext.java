package lab.springtransactions.multitenancy;

import java.util.Optional;
import java.util.function.Supplier;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * The current tenant for this thread. There is deliberately no public set/clear pair: callers run
 * work inside {@link #callAs}, which always restores the previous value, so a pooled thread never
 * keeps a tenant from an earlier request. The tenant must come from a trusted source such as the
 * authenticated principal, never from a raw request header.
 */
public final class TenantContext {

    private static final ThreadLocal<String> CURRENT = new ThreadLocal<>();

    private TenantContext() {}

    public static <T> T callAs(String tenantId, Supplier<T> work) {
        String previous = CURRENT.get();
        // A transaction has already borrowed a connection from the previous tenant's database.
        // Switching now would only change the label, not the database: fail instead.
        if (previous != null
                && !previous.equals(tenantId)
                && TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException(
                    "Cannot switch tenant from %s to %s inside a transaction"
                            .formatted(previous, tenantId));
        }
        CURRENT.set(tenantId);
        try {
            return work.get();
        } finally {
            if (previous == null) {
                CURRENT.remove();
            } else {
                CURRENT.set(previous);
            }
        }
    }

    public static Optional<String> current() {
        return Optional.ofNullable(CURRENT.get());
    }

    // Fail closed: no tenant means no database, never a default one.
    public static String require() {
        return current().orElseThrow(MissingTenantException::new);
    }

    // ThreadLocals do not follow work to other threads (@Async, executors, virtual threads).
    // Capture the tenant now and reapply it when the task runs.
    public static Runnable propagate(Runnable task) {
        String tenantId = require();
        return () ->
                callAs(
                        tenantId,
                        () -> {
                            task.run();
                            return null;
                        });
    }

    public static class MissingTenantException extends IllegalStateException {
        MissingTenantException() {
            super("No tenant in context");
        }
    }
}
