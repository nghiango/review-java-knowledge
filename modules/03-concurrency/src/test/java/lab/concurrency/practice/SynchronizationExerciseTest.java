package lab.concurrency.practice;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicStampedReference;
import java.util.concurrent.locks.ReentrantLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.concurrent.locks.StampedLock;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(10)
class SynchronizationExerciseTest {
    @Test
    void monitor_guardedPredicate_publishesPayload() throws Exception {
        Object monitor = new Object();
        int[] value = {0};
        CountDownLatch waiting = new CountDownLatch(1);
        var executor = Executors.newSingleThreadExecutor();
        try {
            var reader =
                    executor.submit(
                            () -> {
                                synchronized (monitor) {
                                    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
                                    while (value[0] == 0) {
                                        long remaining = deadline - System.nanoTime();
                                        if (remaining <= 0) {
                                            throw new AssertionError("publication timed out");
                                        }
                                        waiting.countDown();
                                        TimeUnit.NANOSECONDS.timedWait(monitor, remaining);
                                    }
                                    return value[0];
                                }
                            });
            assertThat(waiting.await(2, TimeUnit.SECONDS)).isTrue();
            synchronized (monitor) {
                value[0] = 42;
                monitor.notifyAll();
            }
            assertThat(reader.get(3, TimeUnit.SECONDS)).isEqualTo(42);
        } finally {
            executor.shutdownNow();
            assertThat(executor.awaitTermination(2, TimeUnit.SECONDS)).isTrue();
        }
    }

    @Test
    void condition_guardedPredicate_releasesAndReacquiresLock() throws Exception {
        ReentrantLock lock = new ReentrantLock(true);
        var ready = lock.newCondition();
        boolean[] available = {false};
        CountDownLatch waiting = new CountDownLatch(1);
        var executor = Executors.newSingleThreadExecutor();
        try {
            var reader =
                    executor.submit(
                            () -> {
                                lock.lockInterruptibly();
                                try {
                                    long remaining = TimeUnit.SECONDS.toNanos(2);
                                    while (!available[0]) {
                                        if (remaining <= 0) {
                                            throw new AssertionError("condition timed out");
                                        }
                                        waiting.countDown();
                                        remaining = ready.awaitNanos(remaining);
                                    }
                                    return lock.isHeldByCurrentThread();
                                } finally {
                                    lock.unlock();
                                }
                            });
            assertThat(waiting.await(2, TimeUnit.SECONDS)).isTrue();
            lock.lock();
            try {
                available[0] = true;
                ready.signalAll();
            } finally {
                lock.unlock();
            }
            assertThat(reader.get(3, TimeUnit.SECONDS)).isTrue();
            assertThat(lock.isFair()).isTrue();
        } finally {
            executor.shutdownNow();
            assertThat(executor.awaitTermination(2, TimeUnit.SECONDS)).isTrue();
        }
    }

    @Test
    void tryLock_contendedResource_returnsWithinBudgetAndReleases() throws Exception {
        ReentrantLock lock = new ReentrantLock(true);
        var executor = Executors.newSingleThreadExecutor();
        lock.lock();
        try {
            var contender =
                    executor.submit(
                            () -> {
                                boolean acquired = lock.tryLock(20, TimeUnit.MILLISECONDS);
                                if (acquired) {
                                    lock.unlock();
                                }
                                return acquired;
                            });
            assertThat(contender.get(2, TimeUnit.SECONDS)).isFalse();
        } finally {
            lock.unlock();
            executor.shutdownNow();
            assertThat(executor.awaitTermination(2, TimeUnit.SECONDS)).isTrue();
        }
        assertThat(lock.tryLock()).isTrue();
        lock.unlock();
    }

    @Test
    void readWriteLock_writeThenRead_preservesSnapshot() {
        ReentrantReadWriteLock lock = new ReentrantReadWriteLock();
        int value;
        lock.writeLock().lock();
        try {
            value = 73;
            lock.readLock().lock();
        } finally {
            lock.writeLock().unlock();
        }
        try {
            assertThat(value).isEqualTo(73);
            assertThat(lock.getReadHoldCount()).isEqualTo(1);
        } finally {
            lock.readLock().unlock();
        }
    }

    @Test
    void optimisticRead_interveningWriter_invalidatesStamp() {
        StampedLock lock = new StampedLock();
        long optimistic = lock.tryOptimisticRead();
        long writer = lock.writeLock();
        int value;
        try {
            value = 23;
        } finally {
            lock.unlockWrite(writer);
        }
        assertThat(lock.validate(optimistic)).isFalse();
        long reader = lock.readLock();
        try {
            assertThat(value).isEqualTo(23);
        } finally {
            lock.unlockRead(reader);
        }
    }

    @Test
    void stampedCas_sameReferenceAfterInterveningChanges_rejectsStaleVersion() {
        Object original = new Object();
        Object replacement = new Object();
        AtomicStampedReference<Object> head = new AtomicStampedReference<>(original, 0);
        int[] stamp = new int[1];
        Object observed = head.get(stamp);
        assertThat(head.compareAndSet(original, replacement, 0, 1)).isTrue();
        assertThat(head.compareAndSet(replacement, original, 1, 2)).isTrue();
        assertThat(head.compareAndSet(observed, replacement, stamp[0], stamp[0] + 1)).isFalse();
        assertThat(head.getReference()).isSameAs(original);
        assertThat(head.getStamp()).isEqualTo(2);
    }
}
