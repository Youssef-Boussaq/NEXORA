package com.nexora.app.feature.security.domain;

import androidx.annotation.NonNull;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Turns a PIN into a salted PBKDF2 hash. The PIN itself is never stored. A PIN has few combinations, so the
 * hash only slows down someone who has copied the file; the wrong-PIN pauses protect the running app.
 */
public final class PinHasher {

    public static final int DEFAULT_ITERATIONS = 100_000;
    private static final int KEY_BITS = 256;
    private static final int SALT_BYTES = 16;

    private final int iterations;
    private final SecureRandom random = new SecureRandom();

    public PinHasher() {
        this(DEFAULT_ITERATIONS);
    }

    /** Tests pass a small count so they stay fast. */
    public PinHasher(int iterations) {
        this.iterations = iterations;
    }

    @NonNull
    public String newSalt() {
        byte[] salt = new byte[SALT_BYTES];
        random.nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt);
    }

    @NonNull
    public String hash(@NonNull String pin, @NonNull String saltBase64) {
        byte[] salt = Base64.getDecoder().decode(saltBase64);
        PBEKeySpec spec = new PBEKeySpec(pin.toCharArray(), salt, iterations, KEY_BITS);
        try {
            byte[] key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            return Base64.getEncoder().encodeToString(key);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("PBKDF2 is not available", e);
        } finally {
            spec.clearPassword();
        }
    }

    /** Compares in constant time so the answer does not leak through timing. */
    public boolean matches(@NonNull String pin, @NonNull String saltBase64, @NonNull String expectedHash) {
        byte[] actual = hash(pin, saltBase64).getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        byte[] wanted = expectedHash.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        return MessageDigest.isEqual(actual, wanted);
    }
}
