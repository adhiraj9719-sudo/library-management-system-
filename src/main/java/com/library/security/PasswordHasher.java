package com.library.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Salted, deliberately slow password hashing with PBKDF2-HMAC-SHA256 from the JDK (no extra library).
 *
 * <p>Stored format: {@code pbkdf2_sha256$<iterations>$<salt>$<hash>}. The iteration count travels with
 * the hash, so it can be raised later without breaking existing accounts; {@link #needsUpgrade} tells
 * the caller when a stored hash should be replaced after a successful sign-in.
 *
 * <p>Review 1 stored plain unsalted SHA-256 hex digests. Those are still <em>accepted</em> so nobody is
 * locked out, and are flagged for upgrade, so the whole table migrates as people sign in.
 */
public final class PasswordHasher {

    /** OWASP's 2023 minimum for PBKDF2-HMAC-SHA256. */
    public static final int DEFAULT_ITERATIONS = 600_000;

    private static final String PREFIX = "pbkdf2_sha256";
    private static final int SALT_BYTES = 16;
    private static final int KEY_BITS = 256;
    private static final int MAX_ACCEPTED_ITERATIONS = 10_000_000;

    private final int iterations;
    private final SecureRandom random = new SecureRandom();

    public PasswordHasher(int iterations) {
        if (iterations < 1) {
            throw new IllegalArgumentException("iterations must be positive");
        }
        this.iterations = iterations;
    }

    public String hash(String password) {
        byte[] salt = new byte[SALT_BYTES];
        random.nextBytes(salt);
        byte[] key = derive(password, salt, iterations, KEY_BITS);
        Base64.Encoder b64 = Base64.getEncoder().withoutPadding();
        return PREFIX + "$" + iterations + "$" + b64.encodeToString(salt) + "$" + b64.encodeToString(key);
    }

    /** Constant-time comparison; false (never an exception) for null or malformed input. */
    public boolean verify(String password, String stored) {
        if (password == null || stored == null) {
            return false;
        }
        if (isLegacySha256(stored)) {
            byte[] expected = stored.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8);
            byte[] actual = legacySha256(password).getBytes(StandardCharsets.UTF_8);
            return MessageDigest.isEqual(expected, actual);
        }
        String[] parts = stored.split("\\$");
        if (parts.length != 4 || !PREFIX.equals(parts[0])) {
            return false;
        }
        try {
            int storedIterations = Integer.parseInt(parts[1]);
            if (storedIterations < 1 || storedIterations > MAX_ACCEPTED_ITERATIONS) {
                return false;
            }
            byte[] salt = Base64.getDecoder().decode(parts[2]);
            byte[] expected = Base64.getDecoder().decode(parts[3]);
            byte[] actual = derive(password, salt, storedIterations, expected.length * 8);
            return MessageDigest.isEqual(expected, actual);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /** True for Review 1's SHA-256 digests and for hashes made with fewer iterations than now. */
    public boolean needsUpgrade(String stored) {
        if (stored == null) {
            return false;
        }
        if (isLegacySha256(stored)) {
            return true;
        }
        String[] parts = stored.split("\\$");
        if (parts.length != 4 || !PREFIX.equals(parts[0])) {
            return false;
        }
        try {
            return Integer.parseInt(parts[1]) < iterations;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public static boolean isLegacySha256(String stored) {
        return stored != null && stored.length() == 64 && stored.matches("[0-9a-fA-F]{64}");
    }

    /** The old Review 1 scheme. Kept only so existing accounts can be verified and migrated. */
    public static String legacySha256(String password) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(password.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required by the Java platform", e);
        }
    }

    private static byte[] derive(String password, byte[] salt, int iterations, int bits) {
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, iterations, bits);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
            throw new IllegalStateException("PBKDF2 is required by the Java platform", e);
        } finally {
            spec.clearPassword();
        }
    }
}
