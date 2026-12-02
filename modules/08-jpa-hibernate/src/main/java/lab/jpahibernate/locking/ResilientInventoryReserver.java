package lab.jpahibernate.locking;

import io.github.resilience4j.core.IntervalFunction;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import java.time.Duration;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;

/**
 * Retries optimistic conflicts with Resilience4j: bounded attempts, jittered exponential backoff,
 * and only for OptimisticLockingFailureException. The retry wraps the call to the transactional
 * proxy, so each attempt is a fresh transaction. With Spring Boot the same policy can be declared
 * in configuration and applied with resilience4j's @Retry(name = "inventory").
 */
@Service
public class ResilientInventoryReserver {

    private final SpringDataInventoryService inventory;
    private final Retry retry =
            Retry.of(
                    "inventory",
                    RetryConfig.custom()
                            .maxAttempts(10)
                            .intervalFunction(
                                    IntervalFunction.ofExponentialRandomBackoff(
                                            Duration.ofMillis(5), 2.0, Duration.ofMillis(200)))
                            .retryExceptions(OptimisticLockingFailureException.class)
                            .build());

    public ResilientInventoryReserver(SpringDataInventoryService inventory) {
        this.inventory = inventory;
    }

    public void reserve(Long id, int quantity) {
        retry.executeRunnable(() -> inventory.reserveOptimistic(id, quantity));
    }

    public long retriedCalls() {
        return retry.getMetrics().getNumberOfSuccessfulCallsWithRetryAttempt();
    }
}
