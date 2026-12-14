package lab.concurrency.practice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.PriorityBlockingQueue;
import java.util.concurrent.RecursiveTask;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.Semaphore;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(10)
class ExecutionPolicyExerciseTest {
    @Test
    void executor_saturatedQueue_rejectsOrRunsOnCallerExplicitly() throws Exception {
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch started = new CountDownLatch(1);
        ThreadPoolExecutor executor =
                new ThreadPoolExecutor(
                        1,
                        1,
                        0,
                        TimeUnit.SECONDS,
                        new ArrayBlockingQueue<>(1),
                        new ThreadPoolExecutor.AbortPolicy());
        try {
            Future<?> running =
                    executor.submit(
                            () -> {
                                started.countDown();
                                try {
                                    if (!release.await(3, TimeUnit.SECONDS)) {
                                        throw new AssertionError("release timed out");
                                    }
                                } catch (InterruptedException exception) {
                                    Thread.currentThread().interrupt();
                                    throw new IllegalStateException(exception);
                                }
                            });
            assertThat(started.await(2, TimeUnit.SECONDS)).isTrue();
            Future<Integer> queued = executor.submit(() -> 7);
            assertThatExceptionOfType(RejectedExecutionException.class)
                    .isThrownBy(() -> executor.execute(() -> {}));
            executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
            List<Thread> executedBy = new ArrayList<>();
            executor.execute(() -> executedBy.add(Thread.currentThread()));
            assertThat(executedBy).containsExactly(Thread.currentThread());
            release.countDown();
            running.get(2, TimeUnit.SECONDS);
            assertThat(queued.get(2, TimeUnit.SECONDS)).isEqualTo(7);
        } finally {
            release.countDown();
            executor.shutdownNow();
            assertThat(executor.awaitTermination(2, TimeUnit.SECONDS)).isTrue();
        }
    }

    @Test
    void queues_capacityAndOrdering_matchTheirContracts() throws Exception {
        assertThat(new LinkedBlockingQueue<>().remainingCapacity()).isEqualTo(Integer.MAX_VALUE);
        assertThat(new SynchronousQueue<>().offer("no-waiting-consumer")).isFalse();
        PriorityBlockingQueue<Integer> priority = new PriorityBlockingQueue<>();
        priority.addAll(List.of(3, 1, 2));
        assertThat(priority.poll()).isEqualTo(1);
        assertThat(priority.poll()).isEqualTo(2);
        ScheduledThreadPoolExecutor scheduled = new ScheduledThreadPoolExecutor(1);
        scheduled.setRemoveOnCancelPolicy(true);
        try {
            var delayed = scheduled.schedule(() -> {}, 1, TimeUnit.DAYS);
            assertThat(scheduled.getQueue()).hasSize(1);
            assertThat(delayed.cancel(false)).isTrue();
            assertThat(scheduled.getQueue()).isEmpty();
        } finally {
            scheduled.shutdownNow();
            assertThat(scheduled.awaitTermination(2, TimeUnit.SECONDS)).isTrue();
        }
    }

    @Test
    void future_compositionAndFailure_observeExplicitOutcomes() throws Exception {
        CompletableFuture<Integer> price = new CompletableFuture<>();
        CompletableFuture<Integer> stock = new CompletableFuture<>();
        CompletableFuture<Integer> result =
                price.thenCompose(value -> CompletableFuture.completedFuture(value * 2))
                        .thenCombine(stock, Integer::sum)
                        .thenApply(value -> value + 1);
        price.complete(10);
        assertThat(result.isDone()).isFalse();
        stock.complete(3);
        assertThat(result.get(2, TimeUnit.SECONDS)).isEqualTo(24);
        var failure =
                CompletableFuture.<Integer>failedFuture(new IllegalStateException("unavailable"));
        assertThat(failure.exceptionally(exception -> 5).get(2, TimeUnit.SECONDS)).isEqualTo(5);
        assertThat(
                        failure.handle((value, exception) -> exception == null ? value : 6)
                                .get(2, TimeUnit.SECONDS))
                .isEqualTo(6);
        AtomicInteger observations = new AtomicInteger();
        var observed = failure.whenComplete((value, exception) -> observations.incrementAndGet());
        assertThatExceptionOfType(CompletionException.class)
                .isThrownBy(observed::join)
                .withCauseInstanceOf(IllegalStateException.class);
        assertThat(observations.get()).isEqualTo(1);
        assertThat(
                        new CompletableFuture<Integer>()
                                .completeOnTimeout(9, 10, TimeUnit.MILLISECONDS)
                                .get(2, TimeUnit.SECONDS))
                .isEqualTo(9);
    }

    @Test
    void virtualThreads_permitsBoundResourceAndReleaseAfterCompletion() throws Exception {
        Semaphore permits = new Semaphore(2);
        AtomicInteger active = new AtomicInteger();
        AtomicInteger peak = new AtomicInteger();
        var executor = Executors.newVirtualThreadPerTaskExecutor();
        try {
            ArrayList<Future<Boolean>> results = new ArrayList<>();
            for (int i = 0; i < 32; i++) {
                results.add(
                        executor.submit(
                                () -> {
                                    if (!permits.tryAcquire(2, TimeUnit.SECONDS)) {
                                        throw new AssertionError("permit timed out");
                                    }
                                    try {
                                        int inFlight = active.incrementAndGet();
                                        peak.accumulateAndGet(inFlight, Math::max);
                                        return Thread.currentThread().isVirtual();
                                    } finally {
                                        active.decrementAndGet();
                                        permits.release();
                                    }
                                }));
            }
            for (Future<Boolean> result : results) {
                assertThat(result.get(3, TimeUnit.SECONDS)).isTrue();
            }
            assertThat(peak.get()).isBetween(1, 2);
            assertThat(active.get()).isZero();
            assertThat(permits.availablePermits()).isEqualTo(2);
        } finally {
            executor.shutdownNow();
            assertThat(executor.awaitTermination(2, TimeUnit.SECONDS)).isTrue();
        }
    }

    @Test
    void ownedTasks_failure_cancelsInterruptibleSibling() throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch interrupted = new CountDownLatch(1);
        CountDownLatch neverReleased = new CountDownLatch(1);
        var executor = Executors.newVirtualThreadPerTaskExecutor();
        Future<?> sibling =
                executor.submit(
                        () -> {
                            try {
                                started.countDown();
                                neverReleased.await();
                            } catch (InterruptedException exception) {
                                Thread.currentThread().interrupt();
                                interrupted.countDown();
                            }
                        });
        try {
            assertThat(started.await(2, TimeUnit.SECONDS)).isTrue();
            var failed =
                    executor.submit(
                            () -> {
                                throw new IllegalStateException("dependency failed");
                            });
            assertThatExceptionOfType(java.util.concurrent.ExecutionException.class)
                    .isThrownBy(() -> failed.get(2, TimeUnit.SECONDS))
                    .withCauseInstanceOf(IllegalStateException.class);
            assertThat(sibling.cancel(true)).isTrue();
            assertThat(interrupted.await(2, TimeUnit.SECONDS)).isTrue();
        } finally {
            sibling.cancel(true);
            executor.shutdownNow();
            assertThat(executor.awaitTermination(2, TimeUnit.SECONDS)).isTrue();
        }
    }

    @Test
    void requestContext_exception_clearsReusedWorker() throws Exception {
        ThreadLocal<String> context = new ThreadLocal<>();
        var executor = Executors.newSingleThreadExecutor();
        try {
            var failed =
                    executor.submit(
                            () -> {
                                context.set("tenant-17");
                                try {
                                    throw new IllegalStateException("request aborted");
                                } finally {
                                    context.remove();
                                }
                            });
            assertThatExceptionOfType(java.util.concurrent.ExecutionException.class)
                    .isThrownBy(() -> failed.get(2, TimeUnit.SECONDS))
                    .withCauseInstanceOf(IllegalStateException.class);
            assertThat(executor.submit(context::get).get(2, TimeUnit.SECONDS)).isNull();
        } finally {
            executor.shutdownNow();
            assertThat(executor.awaitTermination(2, TimeUnit.SECONDS)).isTrue();
        }
    }

    @Test
    void permit_taskThrows_restoresCapacity() {
        Semaphore permits = new Semaphore(1);
        assertThatExceptionOfType(IllegalStateException.class)
                .isThrownBy(
                        () -> {
                            if (!permits.tryAcquire()) {
                                throw new AssertionError("expected permit");
                            }
                            try {
                                throw new IllegalStateException("downstream failed");
                            } finally {
                                permits.release();
                            }
                        });
        assertThat(permits.availablePermits()).isEqualTo(1);
    }

    @Test
    void forkJoin_partitionedRange_matchesSequentialSum() throws Exception {
        ForkJoinPool pool = new ForkJoinPool(2);
        try {
            assertThat(pool.submit(new RangeSum(1, 10_000)).get(2, TimeUnit.SECONDS))
                    .isEqualTo(50_005_000L);
        } finally {
            pool.shutdownNow();
            assertThat(pool.awaitTermination(2, TimeUnit.SECONDS)).isTrue();
        }
    }

    private static final class RangeSum extends RecursiveTask<Long> {
        private static final long serialVersionUID = 1L;
        private final int from;
        private final int to;

        private RangeSum(int from, int to) {
            this.from = from;
            this.to = to;
        }

        @Override
        protected Long compute() {
            if (to - from <= 256) {
                long sum = 0;
                for (int value = from; value <= to; value++) {
                    sum += value;
                }
                return sum;
            }
            int middle = (from + to) >>> 1;
            RangeSum left = new RangeSum(from, middle);
            left.fork();
            long right = new RangeSum(middle + 1, to).compute();
            return left.join() + right;
        }
    }
}
