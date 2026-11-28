package lab.concurrency.examples;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.PriorityBlockingQueue;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public final class BlockingQueueDemo {

    private BlockingQueueDemo() {}

    private static void task() {}

    // LinkedBlockingQueue (unbounded): queue absorbs everything -> maxPoolSize=8 is DEAD CODE.
    // The pool never grows past core (2) and never rejects; tasks just pile into heap.
    static ExecutorService unboundedQueuePool() {
        return new ThreadPoolExecutor(
                2, 8, 30, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>()); // effectively unbounded
    }

    // ArrayBlockingQueue (bounded): once 100 tasks are queued AND all 8 workers busy,
    // the rejection policy finally engages — you get a real backpressure signal.
    static ExecutorService boundedQueuePool() {
        return new ThreadPoolExecutor(
                2, 8, 30, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(100),
                new ThreadPoolExecutor.CallerRunsPolicy());
    }

    // SynchronousQueue: ZERO capacity — the producer must hand the task directly to a worker.
    // No queue to hide in: if all workers are busy, offer() fails / put() blocks immediately.
    // newCachedThreadPool uses this deliberately (it relies on unbounded maxPoolSize instead).
    static void synchronousQueue() throws InterruptedException {
        SynchronousQueue<Runnable> queue = new SynchronousQueue<>();
        boolean offered = queue.offer(BlockingQueueDemo::task); // false: no consumer waiting
        Thread consumer =
                new Thread(
                        () -> {
                            try {
                                queue.take(); // waits for a producer to hand over
                            } catch (InterruptedException e) {
                                Thread.currentThread().interrupt();
                            }
                        });
        consumer.start();
        queue.put(BlockingQueueDemo::task); // direct handoff succeeds now
        consumer.join();
    }

    // PriorityBlockingQueue: unbounded, but reorders — tasks come out by priority, not FIFO.
    // Cheap tasks jump ahead; expensive ones can wait arbitrarily long (priority inversion risk).
    static void priorityQueue() {
        PriorityBlockingQueue<Runnable> queue = new PriorityBlockingQueue<>();
        // executor drains in priority order: low-valued Comparable tasks first
        queue.offer(new PrioritizedTask(5));
        queue.offer(new PrioritizedTask(1)); // runs before the priority-5 task
        queue.offer(new PrioritizedTask(9)); // runs last
    }

    record PrioritizedTask(int priority)
            implements Runnable, Comparable<PrioritizedTask> {
        @Override
        public void run() {}

        @Override
        public int compareTo(PrioritizedTask other) {
            return Integer.compare(priority, other.priority);
        }
    }

    // DelayedWorkQueue (inside ScheduledThreadPoolExecutor): head of the queue is always
    // the task whose delay expires soonest — a time-ordered heap, not a FIFO.
    static ExecutorService scheduledPool() {
        var pool = new ScheduledThreadPoolExecutor(2);
        pool.schedule(BlockingQueueDemo::task, 500, TimeUnit.MILLISECONDS); // runs ~500ms later
        return pool;
    }

    public static void main(String[] args) throws InterruptedException {
        unboundedQueuePool().close();
        boundedQueuePool().close();
        synchronousQueue();
        priorityQueue();
        scheduledPool().close();
    }
}
