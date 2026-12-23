package lab.springsecurity.questions;

import java.security.MessageDigest;
import java.security.SecureRandom;

/**
 * Q32: How do timing attacks work, and how do you prevent them in Java?
 * Demonstrates the mechanism: an early-exit compare inspects a number of bytes
 * proportional to the matched prefix (the leak), while MessageDigest.isEqual
 * always inspects every byte.
 */
public class Q32TimingAttackConstantTimeComparison {

    // Same loop shape as String.equals / Arrays.equals: returns at the first
    // differing byte. We return the count of inspected bytes — that count IS the
    // information a timing attacker measures.
    static int earlyExitCompare(byte[] a, byte[] b) {
        int n = Math.min(a.length, b.length);
        for (int i = 0; i < n; i++) {
            if (a[i] != b[i]) {
                return i + 1; // inspected i+1 bytes before bailing out
            }
        }
        return n;
    }

    public static void main(String[] args) {
        SecureRandom random = new SecureRandom();
        byte[] expected = new byte[32];
        random.nextBytes(expected); // e.g. an HMAC signature or stored token hash

        byte[] wrongFromFirstByte = expected.clone();
        wrongFromFirstByte[0] ^= 0xFF;

        byte[] wrongAtLastByte = expected.clone();
        wrongAtLastByte[31] ^= 0xFF; // attacker already guessed a 31-byte prefix

        int inspectedReject = earlyExitCompare(expected, wrongFromFirstByte); // 1 byte
        int inspectedNearMatch = earlyExitCompare(expected, wrongAtLastByte); // 32 bytes
        // The 32x work difference between "all wrong" and "almost right" is the oracle:
        // longer response => more of the guess was correct => recover the secret
        // byte-by-byte over many samples.

        boolean ctReject = MessageDigest.isEqual(expected, wrongFromFirstByte); // false
        boolean ctNearMatch = MessageDigest.isEqual(expected, wrongAtLastByte); // false
        // MessageDigest.isEqual XOR-folds all 32 bytes in both cases — identical work
        // regardless of where (or whether) inputs differ.

        // Remaining limits: isEqual still reveals LENGTH (fast false on unequal lengths —
        // fine for fixed-size HMACs), JIT inlining can distort micro-benchmarks, and
        // remote network jitter drowns nanosecond deltas — remote attacks need millions
        // of requests; local/shared-host side-channels are practical. The same class of
        // leak lets "unknown user" vs "wrong password" differ in response time →
        // user enumeration; hash a dummy password to equalize the work.

        System.out.println("earlyExit bytes on wrong-first-byte: " + inspectedReject); // 1
        System.out.println("earlyExit bytes on wrong-last-byte: " + inspectedNearMatch); // 32
        System.out.println("constantTime wrong-first-byte: " + ctReject); // false
        System.out.println("constantTime wrong-last-byte: " + ctNearMatch); // false
    }
}
