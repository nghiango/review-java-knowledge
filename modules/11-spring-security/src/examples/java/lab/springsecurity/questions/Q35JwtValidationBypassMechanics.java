package lab.springsecurity.questions;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Map;
import java.util.Set;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Q35: JWT validation beyond the signature — the rare bypasses. Demonstrates the
 * RS256→HS256 algorithm-confusion downgrade (public key reused as HMAC secret) and
 * an unvalidated `kid` header pointing at an attacker-controlled key.
 */
public class Q35JwtValidationBypassMechanics {

    private static final Base64.Decoder B64 = Base64.getUrlDecoder();

    // The published JWKS content is PUBLIC — anyone can fetch it.
    static final String PUBLIC_JWKS_MATERIAL = "rsa-public-key-bytes-everyone-can-read";

    static String signHmac(String signingInput, String secret) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(mac.doFinal(signingInput.getBytes(StandardCharsets.UTF_8)));
    }

    /** Vulnerable: trusts the attacker-controlled "alg" header to pick the algorithm. */
    static boolean naiveVerify(String headerB64, String payloadB64, String signatureB64) throws Exception {
        String header = new String(B64.decode(headerB64), StandardCharsets.UTF_8);
        String signingInput = headerB64 + "." + payloadB64;
        if (header.contains("\"HS256\"")) {
            // Bug: verifies HMAC with the PUBLIC key — which the attacker also has!
            String expected = signHmac(signingInput, PUBLIC_JWKS_MATERIAL);
            return MessageDigest.isEqual(
                    B64.decode(signatureB64), B64.decode(expected));
        }
        return false; // RS256 path would verify with RSA public key here
    }

    /** Hardened: the server pins the expected algorithm; the header cannot downgrade it. */
    static boolean pinnedAlgVerify(
            String headerB64, String payloadB64, String signatureB64, String expectedAlg) {
        String header = new String(B64.decode(headerB64), StandardCharsets.UTF_8);
        // Reject before verifying if the token's alg differs from what this endpoint was
        // configured to accept — an "HS256" token can never reach the HMAC code path.
        return header.contains("\"" + expectedAlg + "\"");
        // plus: RS256 signature check, iss/aud/exp checks, kid allowlist, JWKS cache TTL
    }

    /** Hardened: `kid` resolves only against a fixed allowlist, never a URL or file path. */
    static String resolveKey(String kid, Map<String, String> jwksByKid, Set<String> allowedKids) {
        if (!allowedKids.contains(kid)) {
            return null; // blocks "../../etc/passwd", "http://evil/jwks", SQL fragments
        }
        return jwksByKid.get(kid);
    }

    public static void main(String[] args) throws Exception {
        // Attacker forges a token: alg=HS256, signed with the publicly known key material.
        String evilHeader =
                Base64.getUrlEncoder()
                        .withoutPadding()
                        .encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        String evilPayload =
                Base64.getUrlEncoder()
                        .withoutPadding()
                        .encodeToString("{\"sub\":\"attacker\",\"role\":\"ROLE_ADMIN\"}".getBytes(StandardCharsets.UTF_8));
        String evilSignature = signHmac(evilHeader + "." + evilPayload, PUBLIC_JWKS_MATERIAL);

        boolean naiveAccepts = naiveVerify(evilHeader, evilPayload, evilSignature); // true — BYPASS!
        boolean pinnedRejects =
                pinnedAlgVerify(evilHeader, evilPayload, evilSignature, "RS256"); // false — blocked

        // kid injection: a resolvable-looking kid that escapes the allowlist gets no key.
        Map<String, String> jwks = Map.of("2024-key-a", PUBLIC_JWKS_MATERIAL);
        Set<String> allowed = Set.of("2024-key-a", "2024-key-b");
        String traversal = resolveKey("../../../etc/passwd", jwks, allowed); // null — blocked
        String legit = resolveKey("2024-key-a", jwks, allowed); // resolves

        // Remaining self-checks even on a correct resource server: aud must name THIS API,
        // iss must be the expected issuer, exp/nbf checked within a small skew, token type
        // must match (an id_token is not an access token), JWKS cache must refresh after
        // rotation, and zip/jku/x5u headers must be ignored — never fetched.

        System.out.println("naive verifier accepts forgery: " + naiveAccepts); // true
        System.out.println("pinned-alg verifier rejects: " + !pinnedRejects); // true
        System.out.println("traversal kid resolved to: " + traversal); // null
        System.out.println("legit kid resolved: " + (legit != null)); // true
    }
}
