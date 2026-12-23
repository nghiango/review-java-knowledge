package lab.observability.questions;

import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Q31: Why is parameterized logging ({@code log.info("x={}", v)}) better than string concatenation?
 *
 * <p>Demonstrates lazy evaluation: parameterized arguments are only formatted when the level is
 * enabled, while string concatenation always allocates the message. Also shows the eager-evaluation
 * edge case (argument {@code toString()} still runs, varargs array is still allocated) and how the
 * fluent API with a {@link Supplier} defers even that.</p>
 */
public class Q31ParameterizedLoggingVsConcatenationExample {

    private static final Logger log =
            LoggerFactory.getLogger(Q31ParameterizedLoggingVsConcatenationExample.class);

    /** Argument whose toString() simulates an expensive call (e.g. lazy JPA load hitting the DB). */
    static final class ExpensiveArgument {
        boolean toStringInvoked;

        @Override
        public String toString() {
            toStringInvoked = true; // side effect proves eager evaluation
            return "expensive-db-fetch";
        }
    }

    @SuppressWarnings("UnusedVariable")
    public static void main(String[] args) {
        // Logback default root level is INFO: DEBUG and TRACE statements are disabled.
        boolean debugEnabled = log.isDebugEnabled(); // false

        ExpensiveArgument concatArg = new ExpensiveArgument();
        // String concatenation: the message AND toString() run even though nothing is logged.
        log.debug("result=" + concatArg); // concatArg.toString() invoked eagerly

        ExpensiveArgument paramArg = new ExpensiveArgument();
        // Parameterized logging: message formatting is skipped, BUT the varargs array
        // (new Object[]{paramArg}) is still allocated eagerly on every call.
        log.debug("result={}", paramArg); // paramArg.toString() NOT invoked (lazy formatting)

        boolean concatEvaluatedEagerly = concatArg.toStringInvoked; // true
        boolean paramFormattingSkipped = !paramArg.toStringInvoked; // true

        // Rare edge case: INFO is enabled, so the arg's expensive toString() runs for real.
        ExpensiveArgument infoArg = new ExpensiveArgument();
        log.info("result={}", infoArg); // toString() runs: level enabled

        // Fluent API (SLF4J 2.x): supplier arguments are only resolved when the level is enabled.
        ExpensiveArgument fluentArg = new ExpensiveArgument();
        Supplier<String> lazyValue = fluentArg::toString;
        log.atDebug().addArgument(lazyValue).log("result={}"); // supplier never resolved
        boolean fluentDeferred = !fluentArg.toStringInvoked; // true

        // Pre-SLF4J-2 idiom for expensive args at disabled levels: explicit guard.
        ExpensiveArgument guardedArg = new ExpensiveArgument();
        if (log.isDebugEnabled()) {
            log.debug("result={}", guardedArg.toString());
        }
        boolean guardSkippedWork = !guardedArg.toStringInvoked; // true

        System.out.println("concat evaluated eagerly: " + concatEvaluatedEagerly); // true
        System.out.println("parameterized skipped formatting: " + paramFormattingSkipped); // true
        System.out.println("fluent supplier deferred: " + fluentDeferred); // true
        System.out.println("guard skipped work: " + guardSkippedWork); // true
    }
}
