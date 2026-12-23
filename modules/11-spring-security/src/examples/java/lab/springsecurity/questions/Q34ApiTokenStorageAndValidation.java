package lab.springsecurity.questions;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Q34: How do you securely store and validate API tokens / API keys?
 * Demonstrates the keyId.secret lookup pattern with SHA-256 hash-at-rest and
 * constant-time verification.
 */
public class Q34ApiTokenStorageAndValidation {

    // Stored record: hash of the secret, never the secret itself, plus metadata.
    record StoredKey(String secretSha256Hex, String scopes, long expiresAtMillis) {}

    // Production: this map is a database table indexed on keyId.
    private final Map<String, StoredKey> keyStore = new ConcurrentHashMap<>();

    // Issue a high-entropy token: "keyId.secret" — the keyId is the public lookup
    // handle, the secret is 256 bits of randomness shown to the client exactly once.
    String issueToken(String scopes, long ttlMillis, SecureRandom random, long now) {
        String keyId = "key_" + Long.toHexString(random.nextLong());
        byte[] secretBytes = new byte[32];
        random.nextBytes(secretBytes);
        String secret = Base64.getUrlEncoder().withoutPadding().encodeToString(secretBytes);

        // High-entropy secrets only need SHA-256: a 256-bit random value cannot be
        // brute-forced, so bcrypt's slowness buys nothing — and its ~100ms cost plus
        // non-indexable salted output would break per-request O(1) lookup anyway.
        keyStore.put(keyId, new StoredKey(sha256Hex(secret), scopes, now + ttlMillis));
        return keyId + "." + secret; // client sees this once; server stores only the hash
    }

    Optional<StoredKey> validate(String presentedToken, long now) {
        int dot = presentedToken.indexOf('.');
        if (dot < 0) {
            return Optional.empty(); // malformed token
        }
        String keyId = presentedToken.substring(0, dot);
        String secret = presentedToken.substring(dot + 1);

        StoredKey stored = keyStore.get(keyId); // O(1) lookup by the non-secret prefix
        if (stored == null || now > stored.expiresAtMillis()) {
            return Optional.empty(); // unknown key or expired — rotation revokes by deleting the row
        }
        // Constant-time compare of the stored hash vs the presented secret's hash.
        byte[] presentedHash =
                sha256Hex(secret).getBytes(StandardCharsets.UTF_8);
        byte[] storedHash = stored.secretSha256Hex().getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(presentedHash, storedHash)
                ? Optional.of(stored)
                : Optional.empty();
    }

    private static String sha256Hex(String input) {
        try {
            byte[] digest =
                    MessageDigest.getInstance("SHA-256")
                            .digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                hex.append(Character.forDigit((b >> 4) & 0xF, 16));
                hex.append(Character.forDigit(b & 0xF, 16));
            }
            return hex.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public static void main(String[] args) {
        Q34ApiTokenStorageAndValidation service = new Q34ApiTokenStorageAndValidation();
        long now = 1_800_000_000_000L;

        String token = service.issueToken("orders:read orders:write", 3_600_000, new SecureRandom(), now);
        String keyId = token.substring(0, token.indexOf('.'));

        boolean valid =
                service.validate(token, now).isPresent(); // true — hash matches, in window
        boolean tampered =
                service.validate(token.substring(0, token.length() - 2) + "AA", now)
                        .isPresent(); // false — wrong secret, constant-time reject
        boolean unknown =
                service.validate("key_unknown.dGVzdA", now).isPresent(); // false — no such keyId
        boolean expired =
                service.validate(token, now + 7_200_000).isPresent(); // false — past expiry

        // A leaked database dump exposes only SHA-256 hashes of 256-bit secrets — useless
        // to an attacker. A leaked access log line "/api/orders?api_key=key_1.xyz" exposes
        // the live secret itself — which is why keys travel in headers, never query params.

        System.out.println("valid token accepted: " + valid); // true
        System.out.println("tampered secret rejected: " + tampered); // false
        System.out.println("unknown keyId rejected: " + unknown); // false
        System.out.println("expired token rejected: " + expired); // false
        System.out.println("stored under keyId: " + keyId); // key_<hex> — safe to log
    }
}
