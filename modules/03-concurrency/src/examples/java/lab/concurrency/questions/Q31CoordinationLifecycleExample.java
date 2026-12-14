package lab.concurrency.questions;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Exchanger;
import java.util.concurrent.Executors;
import java.util.concurrent.Phaser;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

public final class Q31CoordinationLifecycleExample {
    private Q31CoordinationLifecycleExample() {}

    public static void main(String[] args) throws Exception {
        var executor = Executors.newSingleThreadExecutor();
        try (AutoCloseable cleanup =
                () -> {
                    executor.shutdownNow();
                    if (!executor.awaitTermination(2, TimeUnit.SECONDS)) {
                        throw new AssertionError("worker did not stop");
                    }
                }) {
            AtomicInteger rounds = new AtomicInteger();
            CyclicBarrier barrier = new CyclicBarrier(2, rounds::incrementAndGet);
            var peer =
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
            if (!peer.get(2, TimeUnit.SECONDS) || rounds.get() != 2) {
                throw new AssertionError("barrier rounds");
            }
            Phaser phaser = new Phaser(1);
            phaser.register();
            var worker = executor.submit(phaser::arriveAndDeregister);
            int phase = phaser.arrive();
            phaser.awaitAdvanceInterruptibly(phase, 2, TimeUnit.SECONDS);
            worker.get(2, TimeUnit.SECONDS);
            if (phaser.getRegisteredParties() != 1) {
                throw new AssertionError("worker did not deregister");
            }
            phaser.arriveAndDeregister();
            Exchanger<String> exchanger = new Exchanger<>();
            var exchanged = executor.submit(() -> exchanger.exchange("empty", 2, TimeUnit.SECONDS));
            String received = exchanger.exchange("full", 2, TimeUnit.SECONDS);
            if (!received.equals("empty") || !exchanged.get(2, TimeUnit.SECONDS).equals("full")) {
                throw new AssertionError("exchange mismatch");
            }
            CountDownLatch latch = new CountDownLatch(1);
            if (latch.await(0, TimeUnit.NANOSECONDS)) {
                throw new AssertionError("latch opened early");
            }
            CyclicBarrier incomplete = new CyclicBarrier(2);
            try {
                incomplete.await(0, TimeUnit.NANOSECONDS);
                throw new AssertionError("missing party accepted");
            } catch (TimeoutException expected) {
                if (!incomplete.isBroken()) {
                    throw new AssertionError("barrier should be broken");
                }
            }
            System.out.println(rounds.get() + ":" + received); // 2:empty
        }
    }
}
