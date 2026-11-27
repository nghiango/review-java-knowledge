package lab.concurrency.examples;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionHandler;
import java.util.concurrent.Semaphore;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public final class BoundedConcurrencyDemo {

    private BoundedConcurrencyDemo() {}

    // BAD (row 1): fixed workers but unbounded queue — tasks accumulate in heap until OOM.
    static void unboundedQueue() {
        var executor = Executors.newFixedThreadPool(4); // unbounded LinkedBlockingQueue
        executor.submit(() -> {});
        executor.close();
    }

    // BAD (row 2): unbounded platform threads — one OS thread per task until
    // OutOfMemoryError: unable to create native thread.
    static void unboundedThreads() {
        var executor = Executors.newCachedThreadPool();
        executor.submit(() -> {});
        executor.close();
    }

    // GOOD (row 3): explicit bounds — workers, queue depth, and a rejection policy
    // that converts overload into backpressure on the caller.
    static ThreadPoolExecutor boundedPool() {
        return new ThreadPoolExecutor(
                4, 8,
                30, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(100),            // bounded queue
                new ThreadPoolExecutor.CallerRunsPolicy() // backpressure, not data loss
        );
    }

    // BAD (row 4): unbounded VTs — cheap threads, but all tasks hit the scarce
    // downstream resource (a DB pool of 10) simultaneously.
    static void virtualThreadExecutor() {
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            executor.submit(() -> dbCall());
        }
    }

    // GOOD (row 5): bound the scarce resource, not the thread.
    // permits = downstream capacity; blocked VTs unmount and wait cheaply.
    private static final Semaphore DB_PERMITS = new Semaphore(10); // = HikariCP pool size

    static void boundedVirtualThreads() {
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            executor.submit(
                    () -> {
                        DB_PERMITS.acquire(); // backpressure: VT parks, carrier stays free
                        try {
                            dbCall();
                        } finally {
                            DB_PERMITS.release();
                        }
                        return null;
                    });
        }
    }

    private static void dbCall() {}

    public static void main(String[] args) {
        boundedPool().close();
        virtualThreadExecutor();
        boundedVirtualThreads();
    }
}
