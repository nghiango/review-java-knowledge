package lab.concurrency.practice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(10)
class SpscRingBufferTest {
    @Test
    void offerPoll_fullEmptyAndWrap_preservesOrder() {
        SpscRingBuffer<Integer> buffer = new SpscRingBuffer<>(2);
        assertThat(buffer.poll()).isNull();
        assertThat(buffer.offer(1)).isTrue();
        assertThat(buffer.offer(2)).isTrue();
        assertThat(buffer.offer(3)).isFalse();
        assertThat(buffer.poll()).isEqualTo(1);
        assertThat(buffer.offer(3)).isTrue();
        assertThat(buffer.poll()).isEqualTo(2);
        assertThat(buffer.poll()).isEqualTo(3);
        assertThat(buffer.poll()).isNull();
    }

    @Test
    void constructorAndOffer_invalidArguments_reject() {
        assertThatIllegalArgumentException().isThrownBy(() -> new SpscRingBuffer<>(0));
        assertThatIllegalArgumentException().isThrownBy(() -> new SpscRingBuffer<>(3));
        assertThatNullPointerException().isThrownBy(() -> new SpscRingBuffer<>(2).offer(null));
    }

    @Test
    void offerPoll_twoThreads_publishesPayloadWithoutLoss() throws Exception {
        SpscRingBuffer<Integer> buffer = new SpscRingBuffer<>(16);
        var executor = Executors.newFixedThreadPool(2);
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        try {
            var producer =
                    executor.submit(
                            () -> {
                                for (int value = 0; value < 20_000; value++) {
                                    while (!buffer.offer(value)) {
                                        checkDeadline(deadline);
                                    }
                                }
                            });
            var consumer =
                    executor.submit(
                            () -> {
                                for (int expected = 0; expected < 20_000; expected++) {
                                    Integer value;
                                    while ((value = buffer.poll()) == null) {
                                        checkDeadline(deadline);
                                    }
                                    assertThat(value).isEqualTo(expected);
                                }
                            });
            producer.get(6, TimeUnit.SECONDS);
            consumer.get(6, TimeUnit.SECONDS);
            assertThat(buffer.poll()).isNull();
        } finally {
            executor.shutdownNow();
            assertThat(executor.awaitTermination(2, TimeUnit.SECONDS)).isTrue();
        }
    }

    private static void checkDeadline(long deadline) {
        if (Thread.currentThread().isInterrupted() || System.nanoTime() - deadline >= 0) {
            throw new AssertionError("ring buffer made no progress before deadline");
        }
        Thread.onSpinWait();
    }
}
