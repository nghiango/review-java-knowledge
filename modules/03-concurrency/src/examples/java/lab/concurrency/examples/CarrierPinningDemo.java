package lab.concurrency.examples;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.locks.ReentrantLock;

public final class CarrierPinningDemo {

    private CarrierPinningDemo() {}

    private static final Object MONITOR = new Object();
    private static final ReentrantLock LOCK = new ReentrantLock();
    private static int completed;

    private static void blockingIo() throws InterruptedException {
        Thread.sleep(50); // stands in for a blocking socket/JDBC call
    }

    // PROBLEM: blocking inside synchronized pins the carrier platform thread.
    // The JVM cannot unmount the VT; every pinned VT holds a real OS thread hostage.
    // Worse, this monitor also serializes all callers.
    static void pinnedCall() throws InterruptedException {
        synchronized (MONITOR) {
            blockingIo(); // carrier pinned AND callers serialized
            completed++;
        }
    }

    // FIX 1: move blocking I/O outside the critical section.
    // The VT unmounts while blocked; the monitor only guards the tiny state mutation.
    static void unpinnedCall() throws InterruptedException {
        blockingIo(); // outside any monitor -> VT parks and unmounts
        synchronized (MONITOR) {
            completed++; // short critical section, no blocking
        }
    }

    // FIX 2 (Java 21): if the lock must span blocking work, use ReentrantLock.
    // The VT can still unmount on park — but note the lock still serializes callers,
    // so prefer Fix 1 (narrow the critical section) whenever the I/O need not be guarded.
    static void lockGuardingCall() throws InterruptedException {
        LOCK.lock();
        try {
            blockingIo(); // no pinning, but still serialized one-at-a-time
        } finally {
            LOCK.unlock();
        }
    }

    static long runAll(int vThreads, CheckedCall call) throws InterruptedException {
        CountDownLatch done = new CountDownLatch(vThreads);
        long start = System.nanoTime();
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < vThreads; i++) {
                executor.submit(
                        () -> {
                            try {
                                call.run();
                            } catch (InterruptedException e) {
                                Thread.currentThread().interrupt();
                            } finally {
                                done.countDown();
                            }
                        });
            }
            done.await();
        }
        return (System.nanoTime() - start) / 1_000_000;
    }

    @FunctionalInterface
    interface CheckedCall {
        void run() throws InterruptedException;
    }

    public static void main(String[] args) throws InterruptedException {
        int vThreads = Runtime.getRuntime().availableProcessors() * 8;
        completed = 0;

        long pinnedMs = runAll(vThreads, CarrierPinningDemo::pinnedCall); // serialized: ~N*50ms
        long unpinnedMs = runAll(vThreads, CarrierPinningDemo::unpinnedCall); // overlapped: ~50ms

        System.out.printf("vt=%d pinned=%dms unpinned=%dms completed=%d%n",
                vThreads, pinnedMs, unpinnedMs, completed);
        // Observe real pinning at runtime: -Djdk.tracePinnedThreads=full
        // or JFR event jdk.VirtualThreadPinned.
    }
}
