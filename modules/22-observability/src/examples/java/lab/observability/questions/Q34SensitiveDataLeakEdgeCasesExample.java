package lab.observability.questions;

import java.util.Map;
import java.util.Set;
import org.slf4j.MDC;

/**
 * Q34: How do you prevent sensitive data leaking into logs — beyond regex masking?
 *
 * <p>Regex masking on the message pattern does NOT cover: exception messages embedding user input,
 * entity {@code toString()} dumping lazy-loaded PII, tainted MDC keys, and error paths that log raw
 * arguments. Demonstrates the leaks and the fixes (sanitized exceptions, allowlist DTOs, MDC
 * key allowlist).</p>
 */
public class Q34SensitiveDataLeakEdgeCasesExample {

    /** Anti-pattern: entity whose toString() eagerly serializes a lazy-loaded PII field. */
    static final class UserEntity {
        String email = "alice@example.com"; // PII
        String ssn = "123-45-6789"; // PII loaded lazily => toString() triggers a DB fetch
        Long id = 42L;

        @Override
        public String toString() {
            return "UserEntity{id=" + id + ", email=" + email + ", ssn=" + ssn + "}";
        }
    }

    /** Fix: log an allowlisted view (record/DTO), never the entity. */
    record UserLogView(long id) {}

    /** Fix: sanitize exception messages before logging (strip user-supplied input). */
    static String sanitize(Throwable t) {
        // Real impl maps exception type -> safe template; here we drop the raw detail entirely.
        return t.getClass().getSimpleName();
    }

    static final Set<String> ALLOWED_MDC_KEYS = Set.of("correlationId", "traceId", "tenantId");

    /** Fix: scrub MDC against a key allowlist before events reach appenders. */
    static Map<String, String> sanitizedMdc(Map<String, String> mdc) {
        return mdc.entrySet().stream()
                .filter(e -> ALLOWED_MDC_KEYS.contains(e.getKey()))
                .collect(java.util.stream.Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    public static void main(String[] args) {
        // Leak 1: exception message built from user input lands in the log AND in stack-trace tools.
        IllegalArgumentException raw =
                new IllegalArgumentException("invalid card 4111-1111-1111-1111 entered");
        String unsafe = raw.getMessage(); // contains PAN -> leaked
        String safe = sanitize(raw); // "IllegalArgumentException" -> no payload

        // Leak 2: logging an entity invokes toString() -> dumps lazy PII (and can hit the DB).
        UserEntity entity = new UserEntity();
        String leakyLogLine = "loaded " + entity; // embeds email + ssn
        String safeLogLine = "loaded " + new UserLogView(entity.id); // embeds only the PK

        // Leak 3: a buggy filter puts attacker-controlled values into MDC.
        MDC.put("correlationId", "corr-1");
        MDC.put("password", requestParam()); // tainted key sneaks into every log line
        Map<String, String> scrubbed = sanitizedMdc(MDC.getCopyOfContextMap());
        MDC.clear();

        boolean panInException = unsafe.contains("4111"); // true  -> leak confirmed
        boolean sanitizedSafe = !safe.contains("4111"); // true
        boolean entityLeaksPii = leakyLogLine.contains("alice@example.com"); // true
        boolean dtoSafe = !safeLogLine.contains("alice@example.com"); // true
        boolean mdcTaintedRemoved = !scrubbed.containsKey("password"); // true

        System.out.println("PAN present in raw exception message: " + panInException); // true
        System.out.println("sanitized exception safe: " + sanitizedSafe); // true
        System.out.println("entity toString leaks PII: " + entityLeaksPii); // true
        System.out.println("allowlist DTO safe: " + dtoSafe); // true
        System.out.println("tainted MDC key removed: " + mdcTaintedRemoved); // true
    }

    private static String requestParam() {
        return "hunter2"; // attacker-controlled input bound for MDC
    }
}
