package lab.springsecurity.questions;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Q33: How do you prevent replay attacks on signed requests and tokens?
 * Demonstrates a jti/nonce cache plus a timestamp window with bounded clock skew.
 */
public class Q33ReplayAttackPrevention {

    // Each signed request carries a unique jti; seen jtis are rejected within their TTL.
    // In production this is a Redis SETNX with TTL so all replicas share the seen-set.
    private final Set<String> seenJtis = ConcurrentHashMap.newKeySet();

    private static final long MAX_SKEW_MILLIS = 30_000; // +/-30s tolerated clock drift

    boolean accept(String jti, long requestTimestampMillis, long nowMillis) {
        // 1. Timestamp window: reject stale or future-dated requests.
        //    Trade-off: larger skew tolerates bad client clocks but widens the replay window;
        //    skew is why a nonce cache is still required — a timestamp alone cannot dedupe.
        if (Math.abs(nowMillis - requestTimestampMillis) > MAX_SKEW_MILLIS) {
            return false; // outside the +/-30s window
        }
        // 2. Nonce: first use wins; an identical replayed request is rejected.
        return seenJtis.add(jti); // false if the jti was already consumed
    }

    public static void main(String[] args) {
        Q33ReplayAttackPrevention guard = new Q33ReplayAttackPrevention();
        long now = 1_800_000_000_000L;

        // A captured, still-valid signed request arrives twice (e.g. sniffed HTTPS log
        // replay, or a retried webhook from an attacker).
        boolean firstUse = guard.accept("jti-abc-123", now - 5_000, now); // true — fresh nonce
        boolean replayed = guard.accept("jti-abc-123", now - 5_000, now); // false — replay blocked

        // Same signature, but the attacker backdates/forwards the timestamp beyond the skew.
        boolean stale = guard.accept("jti-def-456", now - 120_000, now); // false — expired window
        boolean future = guard.accept("jti-ghi-789", now + 120_000, now); // false — clock too far ahead

        // OAuth2 one-time authorization codes work the same way: the AS consumes the code
        // on first /token exchange; a second presentation is rejected (RFC 6749 §4.1.2).
        // For stolen Bearer tokens, replay prevention escalates to sender-constraining:
        // DPoP or mTLS binds the token to a key only the real client holds (RFC 9449).

        System.out.println("first use accepted: " + firstUse); // true
        System.out.println("replay rejected: " + !replayed); // true
        System.out.println("stale rejected: " + !stale); // true
        System.out.println("future rejected: " + !future); // true
    }
}
