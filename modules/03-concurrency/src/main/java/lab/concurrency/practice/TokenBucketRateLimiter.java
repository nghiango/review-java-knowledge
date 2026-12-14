package lab.concurrency.practice;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.LongSupplier;

public final class TokenBucketRateLimiter {
    private static final long CREDITS_PER_TOKEN = 1_000_000_000L;
    private final long capacityCredits;
    private final int refillTokensPerSecond;
    private final LongSupplier nanoTime;
    private final AtomicReference<State> state;

    private record State(long credits, long sampledAt) {}

    public TokenBucketRateLimiter(int capacity, int refillTokensPerSecond, LongSupplier nanoTime) {
        if (capacity <= 0 || refillTokensPerSecond <= 0) {
            throw new IllegalArgumentException("capacity and refill rate must be positive");
        }
        this.capacityCredits = capacity * CREDITS_PER_TOKEN;
        this.refillTokensPerSecond = refillTokensPerSecond;
        this.nanoTime = Objects.requireNonNull(nanoTime, "nanoTime");
        this.state = new AtomicReference<>(new State(capacityCredits, nanoTime.getAsLong()));
    }

    public boolean tryAcquire(int tokens) {
        if (tokens <= 0) {
            throw new IllegalArgumentException("tokens must be positive");
        }
        long requested = tokens * CREDITS_PER_TOKEN;
        if (requested > capacityCredits) {
            return false;
        }
        while (true) {
            State previous = state.get();
            long now = nanoTime.getAsLong();
            long elapsed = now - previous.sampledAt();
            long credits = previous.credits();
            if (elapsed > 0) {
                long deficit = capacityCredits - credits;
                long nanosToFill = (deficit + refillTokensPerSecond - 1) / refillTokensPerSecond;
                credits =
                        elapsed >= nanosToFill
                                ? capacityCredits
                                : credits + elapsed * refillTokensPerSecond;
            }
            boolean granted = credits >= requested;
            State updated =
                    new State(
                            granted ? credits - requested : credits,
                            elapsed > 0 ? now : previous.sampledAt());
            if (state.compareAndSet(previous, updated)) {
                return granted;
            }
        }
    }
}
