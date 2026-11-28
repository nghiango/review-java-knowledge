package lab.concurrency.examples;

import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Exchanger;
import java.util.concurrent.Phaser;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

public final class CoordinationDemo {

    private CoordinationDemo() {}

    // CountDownLatch: ONE side waits for N events to happen. One-shot — count never resets.
    // Use case: main must not proceed until all services report "ready".
    static void countDownLatch() throws InterruptedException {
        CountDownLatch ready = new CountDownLatch(3); // wait for 3 services
        for (int i = 0; i < 3; i++) {
            Thread.startVirtualThread(
                    () -> {
                        // ... service startup work ...
                        ready.countDown(); // "I'm ready" — each call decrements
                    });
        }
        ready.await(5, TimeUnit.SECONDS); // blocks main until count hits 0
        // Latch is spent: reusing it later does nothing. For repeated phases -> CyclicBarrier/Phaser.
    }

    // CyclicBarrier: ALL parties wait for EACH OTHER at the same point, then all proceed
    // together — and the barrier resets for the next round.
    // Use case: 4 simulation threads must sync at the end of every iteration.
    static void cyclicBarrier() {
        CyclicBarrier barrier =
                new CyclicBarrier(
                        4, () -> System.out.println("iteration boundary reached by all"));
        Runnable worker =
                () -> {
                    try {
                        while (true) {
                            // ... compute one iteration ...
                            barrier.await(); // pause until all 4 arrive; then barrier resets
                        }
                    } catch (InterruptedException | BrokenBarrierException e) {
                        // BrokenBarrierException: a party failed/cancelled — barrier is broken,
                        // all waiters are released with this exception (fail-fast across parties).
                    }
                };
    }

    // Phaser: barrier where parties can REGISTER and DEREGISTER dynamically, and phases advance
    // in numbered steps. The general form — latch and barrier are special cases of it.
    // Use case: a tournament where players join/leave between rounds.
    static void phaser() {
        Phaser phaser = new Phaser(1); // register the coordinating thread (party = 1)
        // each player thread:
        phaser.register();       // join the game
        // ... play round 0 ...
        phaser.arriveAndAwaitAdvance(); // wait for all current parties to finish this phase
        // ... play round 1 ...
        phaser.arriveAndDeregister();   // leave the game; phase continues without this party
        // main thread can observe: phaser.getPhase(), phaser.getRegisteredParties()
    }

    // Semaphore: N permits gate a bounded resource; acquire blocks when exhausted.
    // NOT a barrier — threads don't wait for each other, they wait for a free slot.
    // Use case: max 10 concurrent DB queries regardless of how many threads ask.
    private static final Semaphore DB_PERMITS = new Semaphore(10);

    static void semaphore() throws InterruptedException {
        DB_PERMITS.acquire();   // take a permit — blocks (or unmounts a VT) if 10 are in use
        try {
            // ... query the database ...
        } finally {
            DB_PERMITS.release(); // return the permit so a waiting thread can proceed
        }
    }

    // Exchanger: exactly TWO threads meet and swap buffers — a rendezvous for
    // double-buffered producer/consumer pipelines.
    // Use case: producer fills buffer A while consumer drains buffer B, then they swap.
    static void exchanger() throws InterruptedException {
        Exchanger<StringBuilder> exchanger = new Exchanger<>();
        StringBuilder buffer = new StringBuilder(); // producer's empty buffer
        // producer thread:
        buffer.append("chunk"); // fill
        buffer = exchanger.exchange(buffer); // hand full buffer to consumer, receive their empty one
        // consumer thread does the symmetric exchange from the other side.
    }

    public static void main(String[] args) throws InterruptedException {
        countDownLatch();
        semaphore();
    }
}
