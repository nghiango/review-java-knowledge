package lab.springsecurity.questions;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** Q31: What is the difference between hashing, encryption, and encoding? */
public class Q31HashingVsEncryptionVsEncoding {

    public static void main(String[] args) throws Exception {
        String secret = "s3cr3t-payload";

        // 1. Encoding: reversible by ANYONE without a key — transport format, not security
        String base64 = Base64.getEncoder().encodeToString(secret.getBytes(StandardCharsets.UTF_8));
        String decodedBack = new String(Base64.getDecoder().decode(base64), StandardCharsets.UTF_8);
        System.out.println("Base64 decoded without any key: " + decodedBack); // s3cr3t-payload

        // 2. Hashing: one-way, same input -> same digest; there is no "unhash" operation
        MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
        byte[] digest = sha256.digest(secret.getBytes(StandardCharsets.UTF_8));
        boolean sameDigest =
                MessageDigest.isEqual(
                        digest,
                        MessageDigest.getInstance("SHA-256")
                                .digest(secret.getBytes(StandardCharsets.UTF_8)));
        System.out.println("SHA-256 deterministic digest match: " + sameDigest); // true
        // digest cannot be reversed to "s3cr3t-payload" — only brute-forced candidate by candidate

        // 3. Encryption: reversible ONLY with the key (AES-256-GCM, random IV per message)
        byte[] key = new byte[32];
        byte[] iv = new byte[12];
        SecureRandom random = new SecureRandom();
        random.nextBytes(key);
        random.nextBytes(iv);

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
        byte[] ciphertext = cipher.doFinal(secret.getBytes(StandardCharsets.UTF_8));

        cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
        String decrypted = new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
        System.out.println("AES-GCM decrypted with key: " + decrypted); // s3cr3t-payload

        // Without the key or with a tampered ciphertext, GCM throws AEADBadTagException —
        // confidentiality AND integrity, unlike plain Base64 or unauthenticated CBC.
    }
}
