package lab.testing.questions;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Q34: Green alone, red under parallel CI — a test leaked process-global state.
 *
 * <p>The incident: a {@code PriceFormatterTest} passes on every laptop and fails only on CI, only
 * when the suite runs in parallel, producing {@code "1.234,56"} where the assertion expected
 * {@code "1,234.56"}. The cause is not the formatter — it is {@link Locale#setDefault}, a static
 * JVM-global mutable that one test class set in {@code @BeforeAll} and never restored. Sequential
 * runs were saved by alphabetical ordering; parallel forks let the two classes overlap. The same
 * leak family covers {@link java.util.TimeZone#setDefault}, {@link System#setProperty}, the logging
 * MDC, a static cache or {@code ObjectMapper}, and JUnit test-order dependence that alphabetical
 * execution hides. Rare relatives an interviewer probes: {@code Instant.now()} reads that flake at
 * midnight or DST boundaries, randomised data whose seed was never recorded (unreproducible), and
 * bean-creation order that reflection or classpath scanning leaves unstable.
 *
 * <p>The fix is to stop touching the global: take the locale as a parameter (or inject it),
 * restore mutated globals in {@code @AfterEach}, and give genuinely shared resources a
 * {@code @ResourceLock}.
 */
public class Q34ParallelCiSharedStateIncident {

    /** The production method under test: formats through the *default* locale — a hidden input. */
    static String formatAmount(double amount) {
        return NumberFormat.getNumberInstance().format(amount);
    }

    /** The corrected version: the locale is an explicit input, not ambient process state. */
    static String formatAmount(double amount, Locale locale) {
        return NumberFormat.getNumberInstance(locale).format(amount);
    }

    public static void main(String[] args) throws InterruptedException {
        Locale original = Locale.getDefault();
        try {
            String expected = formatAmount(1234.56, Locale.US); // "1,234.56"

            // "I18nSmokeTest": sets the JVM-global locale and forgets to restore it.
            CountDownLatch polluting = new CountDownLatch(1);
            CountDownLatch polluted = new CountDownLatch(1);
            Thread polluter =
                    new Thread(
                            () -> {
                                Locale.setDefault(Locale.GERMANY);
                                polluting.countDown();
                                await(polluted); // hold the leak open while the victim asserts
                            });

            // "PriceFormatterTest" on a parallel fork: asserts the implicit US expectation.
            AtomicReference<String> observed = new AtomicReference<>();
            Thread victim =
                    new Thread(
                            () -> {
                                await(polluting);
                                observed.set(formatAmount(1234.56)); // reads the leaked default
                                polluted.countDown();
                            });
            polluter.start();
            victim.start();
            polluter.join();
            victim.join();

            String leaked = observed.get(); // "1.234,56" under Locale.GERMANY
            boolean failed = !expected.equals(leaked); // true — an ambient assumption, exposed
            // A rerun alone is green: no other class overlaps the leak window. That is why the
            // diagnosis is "which fork ran concurrently", never "the formatter is flaky".

            // The same shapes, different statics:
            //   TimeZone.setDefault(...)      → a test parsing a date shifts every other parse
            //   System.setProperty("x", ...)  → a config read sees the neighbour's value
            //   MDC.put("tenant", ...)        → log assertions (or tenant-scoped filters) cross-talk
            //   a static cache/registry       → the second test observes the first test's entries
            //   Instant.now() at a boundary   → flaky at midnight/DST, independent of parallelism
            //   an unrecorded random seed     → red run that no one can replay

            String explicit = formatAmount(1234.56, Locale.US); // "1,234.56" — immune to the leak

            System.out.println("Expected: " + expected); // 1,234.56
            System.out.println("Observed under leak: " + leaked); // 1.234,56
            System.out.println("Test failed: " + failed); // true
            System.out.println("Explicit locale: " + explicit); // 1,234.56
        } finally {
            Locale.setDefault(original); // the missing @AfterEach, shown for completeness
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
