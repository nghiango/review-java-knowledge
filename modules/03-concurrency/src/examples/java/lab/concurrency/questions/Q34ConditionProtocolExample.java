package lab.concurrency.questions;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

public final class Q34ConditionProtocolExample {
    private Q34ConditionProtocolExample() {}

    public static void main(String[] args) throws Exception {
        ReentrantLock lock = new ReentrantLock();
        var changed = lock.newCondition();
        CountDownLatch waiting = new CountDownLatch(1);
        int[] payload = {0};
        var executor = Executors.newSingleThreadExecutor();
        try (AutoCloseable cleanup =
                () -> {
                    executor.shutdownNow();
                    if (!executor.awaitTermination(2, TimeUnit.SECONDS)) {
                        throw new AssertionError("reader did not stop");
                    }
                }) {
            var reader =
                    executor.submit(
                            () -> {
                                lock.lockInterruptibly();
                                try {
                                    long remaining = TimeUnit.SECONDS.toNanos(2);
                                    while (payload[0] == 0) {
                                        if (remaining <= 0) {
                                            throw new AssertionError("condition timed out");
                                        }
                                        waiting.countDown();
                                        remaining = changed.awaitNanos(remaining);
                                    }
                                    if (!lock.isHeldByCurrentThread()) {
                                        throw new AssertionError("reader did not reacquire lock");
                                    }
                                    return payload[0];
                                } finally {
                                    lock.unlock();
                                }
                            });
            if (!waiting.await(2, TimeUnit.SECONDS)) {
                throw new AssertionError("reader did not wait");
            }
            lock.lock();
            try {
                payload[0] = 42;
                changed.signalAll();
            } finally {
                lock.unlock();
            }
            int result = reader.get(3, TimeUnit.SECONDS);
            if (result != 42) {
                throw new AssertionError("payload not published");
            }
            System.out.println(result); // 42; predicate rechecked with lock reacquired
        }
    }
}
