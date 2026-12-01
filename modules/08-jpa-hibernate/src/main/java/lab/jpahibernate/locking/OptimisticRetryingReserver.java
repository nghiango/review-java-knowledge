package lab.jpahibernate.locking;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;

/**
 * Retries outside the transactional proxy, so every attempt is a new transaction that rereads the
 * current stock and version. Retrying inside the failed transaction could not succeed.
 */
@Service
public class OptimisticRetryingReserver {

    // Bounded: under heavy contention, failing fast beats retrying forever. Production code would
    // also add jittered backoff between attempts so competing callers spread out.
    private static final int MAX_ATTEMPTS = 10;

    private final InventoryService inventory;

    public OptimisticRetryingReserver(InventoryService inventory) {
        this.inventory = inventory;
    }

    public int reserve(Long id, int quantity) {
        for (int attempt = 1; ; attempt++) {
            try {
                inventory.reserveOptimistic(id, quantity);
                return attempt;
            } catch (OptimisticLockingFailureException conflict) {
                if (attempt == MAX_ATTEMPTS) {
                    throw conflict;
                }
            }
        }
    }
}
