package lab.testing.questions;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Q33: Testing race conditions — force the interleaving, assert the invariant.
 *
 * <p>A plain "two threads hammer a counter" test is ambient: the OS scheduler decides whether the
 * unlucky interleave ever happens, so a green run is weak evidence. A {@link CountDownLatch} start
 * gate at least releases the contenders together; two latches let the test <em>script</em> the
 * interleave (A reads, B reads, A writes, B writes) so the lost update is deterministic. The
 * assertion target is never the schedule — it is the invariant that must hold under every schedule
 * ("the sum is conserved", "exactly one thread wins the key"). For JVM memory-model questions
 * (visibility, reordering) unit tests cannot observe the defect at all: {@code jcstress} (OpenJDK)
 * enumerates interleavings under real JIT compilation; for state machines, property-based tests
 * assert invariants over generated command sequences.
 *
 * <p>The rare case worth remembering: a test that <em>masks</em> the race because its own setup
 * serialises access — a single-thread executor, one JDBC connection, or a test-wide transaction —
 * stays green forever while production races on shared rows. When a suspected race is a deadlock,
 * {@code jstack <pid>} thread dumps name the blocked threads and the monitors they hold.
 */
public class Q33TestingRaceConditions {

    /** Not thread-safe: {@code n++} is read-modify-write, so two threads can lose an update. */
    static final class UnsafeCounter {

        private int n;

        void increment() {
            n++;
        }

        int value() {
            return n;
        }
    }

    /** The same counter split into steps so a test can choreograph the interleaving. */
    static final class SplittableCounter {

        private int n;

        int read() {
            return n;
        }

        void write(int value) {
            n = value;
        }
    }

    /** One worker that increments {@code iterations} times, released by a shared start gate. */
    static Runnable gatedIncrement(UnsafeCounter counter, CountDownLatch start, int iterations) {
        return () -> {
            try {
                start.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
            for (int i = 0; i < iterations; i++) {
                counter.increment();
            }
        };
    }

    public static void main(String[] args) throws InterruptedException {
        // --- 1. Barrier-released race: contenders start together, the scheduler picks the order. ---
        UnsafeCounter raced = new UnsafeCounter();
        CountDownLatch start = new CountDownLatch(1);
        Thread a = new Thread(gatedIncrement(raced, start, 10_000));
        Thread b = new Thread(gatedIncrement(raced, start, 10_000));
        a.start();
        b.start();
        start.countDown(); // both threads are now runnable — the race window is open
        a.join();
        b.join();
        int afterRace = raced.value(); // <= 20_000, and usually less: updates were lost
        boolean invariantHeld = afterRace == 20_000; // the invariant, not the schedule

        // --- 2. Scripted interleaving: the lost update is made deterministic. ---
        SplittableCounter scripted = new SplittableCounter();
        CountDownLatch aRead = new CountDownLatch(1);
        CountDownLatch bRead = new CountDownLatch(1);
        CountDownLatch bWrote = new CountDownLatch(1);
        AtomicInteger aReadValue = new AtomicInteger();
        Thread scriptedA =
                new Thread(
                        () -> {
                            aReadValue.set(scripted.read()); // A reads 0
                            aRead.countDown();
                            await(bWrote); // wait until B has written
                            scripted.write(aReadValue.get() + 1); // A writes 1 — over B's 1
                        });
        Thread scriptedB =
                new Thread(
                        () -> {
                            await(aRead); // wait until A has read
                            int bValue = scripted.read(); // B also reads 0
                            bRead.countDown();
                            scripted.write(bValue + 1); // B writes 1
                            bWrote.countDown();
                        });
        scriptedA.start();
        scriptedB.start();
        scriptedA.join();
        scriptedB.join();
        int afterScript = scripted.read(); // 1 — deterministically lost one of two increments

        // --- 3. The masked race: serialised contenders make the test permanently green. ---
        UnsafeCounter masked = new UnsafeCounter();
        try (ExecutorService serial = Executors.newSingleThreadExecutor()) {
            serial.execute(gatedIncrement(masked, new CountDownLatch(0), 10_000));
            serial.execute(gatedIncrement(masked, new CountDownLatch(0), 10_000));
            serial.shutdown();
            serial.awaitTermination(10, TimeUnit.SECONDS);
        }
        int afterSerial = masked.value(); // 20_000 always — the executor serialised the "race"

        // --- 4. Repetition explores, it does not prove. ---
        // Running (1) in a 500-iteration loop still relies on the scheduler hitting the bad
        // interleave on *this* machine, *this* load, *this* JIT state. Scripted interleavings
        // (2) target known hazards deterministically; jcstress enumerates the JMM space;
        // Awaitility handles the *observation* side (await the durable effect, then assert the
        // invariant) — see Q13AwaitilityPollingMechanics.

        System.out.println("Raced value: " + afterRace); // e.g. 17_311 — schedule-dependent
        System.out.println("Invariant held: " + invariantHeld); // usually false
        System.out.println("Scripted lost update: " + afterScript); // 1
        System.out.println("Masked (serial) value: " + afterSerial); // 20000
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
