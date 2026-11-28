package lab.concurrency.examples;

import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.locks.ReentrantLock;

public final class LivenessFailuresDemo {

    private LivenessFailuresDemo() {}

    private static final ReentrantLock A = new ReentrantLock();
    private static final ReentrantLock B = new ReentrantLock();
    private static final ReentrantLock FAIR = new ReentrantLock(true); // FIFO wait queue
    private static final Object UNFAIR = new Object();

    // LIVELOCK — bad: both workers back off and retry in deterministic lockstep.
    // Each releases and immediately retries at the same cadence, so they collide forever:
    // CPU burns, no progress, and (unlike deadlock) jcmd shows RUNNABLE threads.
    static void livelockStep() throws InterruptedException {
        while (true) {
            if (!A.tryLock()) {
                continue;
            }
            try {
                if (!B.tryLock()) {
                    Thread.sleep(1); // both threads sleep the same fixed amount -> re-collide
                    continue;
                }
                return; // both locks held: work done
            } finally {
                if (A.isHeldByCurrentThread()) {
                    A.unlock();
                }
            }
        }
    }

    // LIVELOCK — fix: randomized jitter breaks the lockstep; retries desynchronize.
    static void livelockFix() throws InterruptedException {
        while (true) {
            if (!A.tryLock()) {
                continue;
            }
            try {
                if (!B.tryLock()) {
                    Thread.sleep(ThreadLocalRandom.current().nextInt(10)); // jitter
                    continue;
                }
                return;
            } finally {
                if (A.isHeldByCurrentThread()) {
                    A.unlock();
                }
            }
        }
    }

    // STARVATION — bad: a synchronized monitor gives no FIFO guarantee; a freshly-woken
    // contender can lose to new arrivals indefinitely (HotSpot barging favors recent waiters).
    static void starvationUnfair() {
        synchronized (UNFAIR) {
            // A hot loop re-entering this monitor can out-compete long-waiting threads forever.
        }
    }

    // STARVATION — fix: fair mode queues contenders in arrival order; every waiter
    // is guaranteed to eventually acquire the lock (at the cost of throughput).
    static void starvationFair() {
        FAIR.lock();
        try {
            // Critical section: longest-waiting thread acquires next.
        } finally {
            FAIR.unlock();
        }
    }

    public static void main(String[] args) throws InterruptedException {
        starvationFair();
        livelockFix();
    }
}
