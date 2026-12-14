package lab.concurrency.questions;

import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

public final class Q35BoundedLockAttemptExample {
    private Q35BoundedLockAttemptExample() {}

    public static void main(String[] args) throws Exception {
        ReentrantLock lock = new ReentrantLock(true);
        var executor = Executors.newSingleThreadExecutor();
        lock.lock();
        try (AutoCloseable cleanup =
                () -> {
                    lock.unlock();
                    executor.shutdownNow();
                    if (!executor.awaitTermination(2, TimeUnit.SECONDS)) {
                        throw new AssertionError("contender did not stop");
                    }
                }) {
            var attempt =
                    executor.submit(
                            () -> {
                                boolean acquired = lock.tryLock(20, TimeUnit.MILLISECONDS);
                                if (acquired) {
                                    lock.unlock();
                                }
                                return acquired;
                            });
            boolean acquired = attempt.get(2, TimeUnit.SECONDS);
            if (acquired || !lock.isFair()) {
                throw new AssertionError("contention or fairness setup violated");
            }
            System.out.println(acquired); // false; failed acquisition is a bounded outcome
        }
    }
}
