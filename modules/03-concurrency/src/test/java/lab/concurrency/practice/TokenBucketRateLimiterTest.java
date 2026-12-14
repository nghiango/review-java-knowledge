package lab.concurrency.practice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.ArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(10)
class TokenBucketRateLimiterTest {
    @Test
    void tryAcquire_fractionalRefills_preservesCredits() {
        AtomicLong clock = new AtomicLong();
        TokenBucketRateLimiter limiter = new TokenBucketRateLimiter(2, 3, clock::get);
        assertThat(limiter.tryAcquire(2)).isTrue();
        clock.set(200_000_000L);
        assertThat(limiter.tryAcquire(1)).isFalse();
        clock.set(400_000_000L);
        assertThat(limiter.tryAcquire(1)).isTrue();
        clock.set(600_000_000L);
        assertThat(limiter.tryAcquire(1)).isFalse();
        clock.set(700_000_000L);
        assertThat(limiter.tryAcquire(1)).isTrue();
        assertThat(limiter.tryAcquire(1)).isFalse();
    }

    @Test
    void tryAcquire_longIdle_capsWithoutOverflow() {
        AtomicLong clock = new AtomicLong();
        TokenBucketRateLimiter limiter =
                new TokenBucketRateLimiter(2, Integer.MAX_VALUE, clock::get);
        assertThat(limiter.tryAcquire(2)).isTrue();
        clock.set(Long.MAX_VALUE);
        assertThat(limiter.tryAcquire(2)).isTrue();
        assertThat(limiter.tryAcquire(1)).isFalse();
    }

    @Test
    void tryAcquire_contendingCallers_doNotOverspendRefill() throws Exception {
        AtomicLong clock = new AtomicLong();
        TokenBucketRateLimiter limiter = new TokenBucketRateLimiter(1, 1, clock::get);
        assertThat(limiter.tryAcquire(1)).isTrue();
        clock.set(1_000_000_000L);
        CountDownLatch start = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(8);
        try {
            ArrayList<Future<Boolean>> results = new ArrayList<>();
            for (int i = 0; i < 32; i++) {
                results.add(
                        executor.submit(
                                () -> {
                                    if (!start.await(2, TimeUnit.SECONDS)) {
                                        throw new AssertionError("start gate timed out");
                                    }
                                    return limiter.tryAcquire(1);
                                }));
            }
            start.countDown();
            int granted = 0;
            for (Future<Boolean> result : results) {
                if (result.get(3, TimeUnit.SECONDS)) {
                    granted++;
                }
            }
            assertThat(granted).isEqualTo(1);
        } finally {
            start.countDown();
            executor.shutdownNow();
            assertThat(executor.awaitTermination(2, TimeUnit.SECONDS)).isTrue();
        }
    }

    @Test
    void tryAcquire_nanoTimeWrap_preservesElapsedDuration() {
        AtomicLong clock = new AtomicLong(Long.MAX_VALUE - 100);
        TokenBucketRateLimiter limiter = new TokenBucketRateLimiter(1, 1, clock::get);
        assertThat(limiter.tryAcquire(1)).isTrue();
        clock.addAndGet(1_000_000_000L);
        assertThat(limiter.tryAcquire(1)).isTrue();
        assertThat(limiter.tryAcquire(1)).isFalse();
    }

    @Test
    void tryAcquire_invalidRequests_rejectWithoutMintingTokens() {
        TokenBucketRateLimiter limiter = new TokenBucketRateLimiter(2, 1, () -> 0L);
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new TokenBucketRateLimiter(0, 1, () -> 0L));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new TokenBucketRateLimiter(1, 0, () -> 0L));
        assertThatIllegalArgumentException().isThrownBy(() -> limiter.tryAcquire(0));
        assertThatIllegalArgumentException().isThrownBy(() -> limiter.tryAcquire(-1));
        assertThat(limiter.tryAcquire(3)).isFalse();
        assertThat(limiter.tryAcquire(2)).isTrue();
        assertThat(limiter.tryAcquire(1)).isFalse();
    }
}
