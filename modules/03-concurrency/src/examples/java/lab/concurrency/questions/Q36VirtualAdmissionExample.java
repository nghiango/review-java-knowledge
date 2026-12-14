package lab.concurrency.questions;

import java.util.ArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public final class Q36VirtualAdmissionExample {
    private Q36VirtualAdmissionExample() {}

    public static void main(String[] args) throws Exception {
        Semaphore permits = new Semaphore(2);
        AtomicInteger active = new AtomicInteger();
        AtomicInteger peak = new AtomicInteger();
        var executor = Executors.newVirtualThreadPerTaskExecutor();
        try (AutoCloseable cleanup =
                () -> {
                    executor.shutdownNow();
                    if (!executor.awaitTermination(2, TimeUnit.SECONDS)) {
                        throw new AssertionError("tasks did not stop");
                    }
                }) {
            ArrayList<Future<Boolean>> results = new ArrayList<>();
            for (int i = 0; i < 16; i++) {
                results.add(
                        executor.submit(
                                () -> {
                                    if (!permits.tryAcquire(2, TimeUnit.SECONDS)) {
                                        throw new AssertionError("permit deadline exceeded");
                                    }
                                    try {
                                        peak.accumulateAndGet(active.incrementAndGet(), Math::max);
                                        return Thread.currentThread().isVirtual();
                                    } finally {
                                        active.decrementAndGet();
                                        permits.release();
                                    }
                                }));
            }
            for (Future<Boolean> result : results) {
                if (!result.get(3, TimeUnit.SECONDS)) {
                    throw new AssertionError("expected a virtual thread");
                }
            }
            if (peak.get() > 2 || active.get() != 0 || permits.availablePermits() != 2) {
                throw new AssertionError("capacity invariant violated");
            }
            System.out.println(
                    "completed=" + results.size()); // completed=16; active calls never exceed 2
        }
    }
}
