package lab.concurrency.questions;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.PriorityBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public final class Q32QueueAdmissionExample {
    private Q32QueueAdmissionExample() {}

    public static void main(String[] args) throws Exception {
        if (new LinkedBlockingQueue<>().remainingCapacity() != Integer.MAX_VALUE
                || new SynchronousQueue<>().offer("no consumer")) {
            throw new AssertionError("unexpected queue capacity");
        }
        PriorityBlockingQueue<Integer> priority = new PriorityBlockingQueue<>();
        priority.add(9);
        priority.add(1);
        if (priority.remove() != 1) {
            throw new AssertionError("priority order");
        }
        CountDownLatch release = new CountDownLatch(1);
        ThreadPoolExecutor pool =
                new ThreadPoolExecutor(
                        1,
                        1,
                        0,
                        TimeUnit.SECONDS,
                        new ArrayBlockingQueue<>(1),
                        new ThreadPoolExecutor.AbortPolicy());
        try (AutoCloseable cleanup =
                () -> {
                    release.countDown();
                    pool.shutdownNow();
                    if (!pool.awaitTermination(2, TimeUnit.SECONDS)) {
                        throw new AssertionError("pool did not stop");
                    }
                }) {
            var running = pool.submit(() -> release.await(2, TimeUnit.SECONDS));
            var queued = pool.submit(() -> 7);
            try {
                pool.execute(() -> {});
                throw new AssertionError("saturated pool accepted work");
            } catch (RejectedExecutionException expected) {
                System.out.println("rejected"); // rejected
            }
            release.countDown();
            if (!running.get(2, TimeUnit.SECONDS) || queued.get(2, TimeUnit.SECONDS) != 7) {
                throw new AssertionError("admitted work lost");
            }
        }
        ScheduledThreadPoolExecutor scheduled = new ScheduledThreadPoolExecutor(1);
        scheduled.setRemoveOnCancelPolicy(true);
        try (AutoCloseable cleanup =
                () -> {
                    scheduled.shutdownNow();
                    if (!scheduled.awaitTermination(2, TimeUnit.SECONDS)) {
                        throw new AssertionError("scheduler did not stop");
                    }
                }) {
            var future = scheduled.schedule(() -> {}, 1, TimeUnit.DAYS);
            future.cancel(false);
            if (!scheduled.getQueue().isEmpty()) {
                throw new AssertionError("cancelled delayed task retained");
            }
        }
    }
}
