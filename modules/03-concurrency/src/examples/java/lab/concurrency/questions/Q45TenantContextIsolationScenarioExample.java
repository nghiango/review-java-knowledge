package lab.concurrency.questions;

import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/** Q45: Same-worker requests remain isolated after failures and nested trusted tenant scopes. */
public class Q45TenantContextIsolationScenarioExample {
    private record AuthorizedContext(String tenant, String principal) {}

    private static final ThreadLocal<AuthorizedContext> CONTEXT = new ThreadLocal<>();

    private static <T> T within(AuthorizedContext authorized, Supplier<T> action) {
        Objects.requireNonNull(authorized, "Reject missing authorized identity");
        AuthorizedContext previous = CONTEXT.get();
        CONTEXT.set(authorized);
        try {
            return action.get();
        } finally {
            if (previous == null) {
                CONTEXT.remove();
            } else {
                CONTEXT.set(previous);
            }
        }
    }

    private static String invoicePartition() {
        AuthorizedContext context = CONTEXT.get();
        if (context == null) {
            throw new SecurityException("No authorized tenant");
        }
        return context.tenant();
    }

    public static void main(String[] args) throws Exception {
        // Contexts model identities already verified and authorized by the request boundary.
        var alice = new AuthorizedContext("tenant-a", "alice");
        var bob = new AuthorizedContext("tenant-b", "bob");
        try (var servletWorker = Executors.newSingleThreadExecutor()) {
            var failed = servletWorker.submit(() -> {
                try {
                    within(alice, () -> {
                        throw new IllegalStateException("Invoice rendering failed");
                    });
                } catch (IllegalStateException expected) {
                    return CONTEXT.get() == null;
                }
                return false;
            });
            System.out.println(failed.get(5, TimeUnit.SECONDS)); // true (exception cleaned up)
            var nextRequest = servletWorker.submit(() -> within(bob, () -> {
                String nested = within(alice, Q45TenantContextIsolationScenarioExample::invoicePartition);
                return nested + " -> " + invoicePartition();
            }));
            System.out.println(nextRequest.get(5, TimeUnit.SECONDS)); // tenant-a -> tenant-b
            var anonymous = servletWorker.submit(() -> {
                try {
                    invoicePartition();
                    return false;
                } catch (SecurityException expected) {
                    return true;
                } finally {
                    CONTEXT.remove();
                }
            });
            System.out.println(anonymous.get(5, TimeUnit.SECONDS)); // true (fails closed)
        }
    }
}
