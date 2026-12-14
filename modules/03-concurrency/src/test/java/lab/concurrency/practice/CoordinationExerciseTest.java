package lab.concurrency.practice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Exchanger;
import java.util.concurrent.Executors;
import java.util.concurrent.Phaser;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(10)
class CoordinationExerciseTest {
    @Test
    void latch_oneShotCompletion_publishesWorkerResult() throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        int[] result = {0};
        var executor = Executors.newSingleThreadExecutor();
        try {
            var worker =
                    executor.submit(
                            () -> {
                                result[0] = 41;
                                done.countDown();
                            });
            assertThat(done.await(2, TimeUnit.SECONDS)).isTrue();
            assertThat(result[0]).isEqualTo(41);
            assertThat(done.getCount()).isZero();
            worker.get(2, TimeUnit.SECONDS);
        } finally {
            executor.shutdownNow();
            assertThat(executor.awaitTermination(2, TimeUnit.SECONDS)).isTrue();
        }
    }

    @Test
    void barrier_twoRounds_runsActionOncePerRound() throws Exception {
        AtomicInteger rounds = new AtomicInteger();
        CyclicBarrier barrier = new CyclicBarrier(2, rounds::incrementAndGet);
        var executor = Executors.newSingleThreadExecutor();
        try {
            var worker =
                    executor.submit(
                            () -> {
                                for (int i = 0; i < 2; i++) {
                                    barrier.await(2, TimeUnit.SECONDS);
                                }
                                return true;
                            });
            for (int i = 0; i < 2; i++) {
                barrier.await(2, TimeUnit.SECONDS);
            }
            assertThat(worker.get(2, TimeUnit.SECONDS)).isTrue();
            assertThat(rounds.get()).isEqualTo(2);
        } finally {
            barrier.reset();
            executor.shutdownNow();
            assertThat(executor.awaitTermination(2, TimeUnit.SECONDS)).isTrue();
        }
    }

    @Test
    void phaser_dynamicWorker_deregistersAndAllowsAdvance() throws Exception {
        Phaser phaser = new Phaser(1);
        var executor = Executors.newSingleThreadExecutor();
        phaser.register();
        try {
            var worker = executor.submit(phaser::arriveAndDeregister);
            int phase = phaser.arrive();
            phaser.awaitAdvanceInterruptibly(phase, 2, TimeUnit.SECONDS);
            worker.get(2, TimeUnit.SECONDS);
            assertThat(phaser.getRegisteredParties()).isEqualTo(1);
            assertThat(phaser.getPhase()).isEqualTo(1);
        } finally {
            phaser.forceTermination();
            executor.shutdownNow();
            assertThat(executor.awaitTermination(2, TimeUnit.SECONDS)).isTrue();
        }
    }

    @Test
    void coordination_missingParty_timesOutOrTerminatesExplicitly() throws Exception {
        assertThat(new CountDownLatch(1).await(0, TimeUnit.NANOSECONDS)).isFalse();
        CyclicBarrier barrier = new CyclicBarrier(2);
        assertThatExceptionOfType(java.util.concurrent.TimeoutException.class)
                .isThrownBy(() -> barrier.await(0, TimeUnit.NANOSECONDS));
        assertThat(barrier.isBroken()).isTrue();
        barrier.reset();
        assertThat(barrier.isBroken()).isFalse();
        Phaser phaser = new Phaser(1);
        assertThatExceptionOfType(java.util.concurrent.TimeoutException.class)
                .isThrownBy(() -> phaser.awaitAdvanceInterruptibly(0, 0, TimeUnit.NANOSECONDS));
        phaser.forceTermination();
        assertThat(phaser.awaitAdvance(0)).isNegative();
        Exchanger<String> exchanger = new Exchanger<>();
        assertThatExceptionOfType(java.util.concurrent.TimeoutException.class)
                .isThrownBy(() -> exchanger.exchange("unmatched", 0, TimeUnit.NANOSECONDS));
    }

    @Test
    void exchanger_twoOwners_swapBuffers() throws Exception {
        Exchanger<String> exchanger = new Exchanger<>();
        var executor = Executors.newSingleThreadExecutor();
        try {
            var consumer = executor.submit(() -> exchanger.exchange("empty", 2, TimeUnit.SECONDS));
            assertThat(exchanger.exchange("full", 2, TimeUnit.SECONDS)).isEqualTo("empty");
            assertThat(consumer.get(2, TimeUnit.SECONDS)).isEqualTo("full");
        } finally {
            executor.shutdownNow();
            assertThat(executor.awaitTermination(2, TimeUnit.SECONDS)).isTrue();
        }
    }
}
