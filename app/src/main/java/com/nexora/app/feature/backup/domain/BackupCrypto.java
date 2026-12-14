package com.nexora.app.feature.backup.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.nexora.app.core.json.Json;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Password protection for a backup: the key comes from the password with PBKDF2, the text is encrypted with
 * AES-256-GCM, so a wrong password or any change to the file is detected. The result is a small JSON envelope.
 */
public final class BackupCrypto {

    public static final String ENCRYPTED_FORMAT = "nexora-backup-encrypted";
    public static final int DEFAULT_ITERATIONS = 200_000;
    /** The file names its own iteration count; refuse absurd values that would freeze the phone. */
    static final int MAX_ITERATIONS = 2_000_000;
    private static final int SALT_BYTES = 16;
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final byte[] AAD = (ENCRYPTED_FORMAT + ":1").getBytes(StandardCharsets.US_ASCII);

    private final int iterations;
    private final SecureRandom random = new SecureRandom();

    public BackupCrypto() {
        this(DEFAULT_ITERATIONS);
    }

    /** Tests pass a small count to stay fast. */
    public BackupCrypto(int iterations) {
        this.iterations = iterations;
    }

    /** True when the file text is a password-protected envelope rather than a plain backup. */
    public static boolean isEncrypted(@NonNull String fileText) {
        String text = ByteOrderMark.strip(fileText);
        if (!text.trim().startsWith("{")) {
            return false;
        }
        try {
            Object parsed = Json.parse(text);
            return parsed instanceof Map && ENCRYPTED_FORMAT.equals(((Map<?, ?>) parsed).get("format"));
        } catch (Json.JsonException notJson) {
            return false;
        }
    }

    @NonNull
    public String encrypt(@NonNull String plainText, @NonNull char[] password) {
        byte[] salt = new byte[SALT_BYTES];
        byte[] iv = new byte[IV_BYTES];
        random.nextBytes(salt);
        random.nextBytes(iv);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key(password, salt, iterations), new GCMParameterSpec(TAG_BITS, iv));
            cipher.updateAAD(AAD);
            byte[] data = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
            Map<String, Object> envelope = new LinkedHashMap<>();
            envelope.put("format", ENCRYPTED_FORMAT);
            envelope.put("formatVersion", 1L);
            envelope.put("kdf", "PBKDF2WithHmacSHA256");
            envelope.put("iterations", (long) iterations);
            envelope.put("salt", Base64.getEncoder().encodeToString(salt));
            envelope.put("iv", Base64.getEncoder().encodeToString(iv));
            envelope.put("data", Base64.getEncoder().encodeToString(data));
            return Json.write(envelope);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Encryption is not available", e);
        }
    }

    /**
     * @param password null or empty when the user gave none
     * @throws BackupException {@code PASSWORD_REQUIRED}, {@code WRONG_PASSWORD} (also for a changed file) or
     *                         {@code NOT_A_BACKUP}
     */
    @NonNull
    public String decrypt(@NonNull String fileText, @Nullable char[] password) {
        String text = ByteOrderMark.strip(fileText);
        Map<?, ?> envelope;
        try {
            Object parsed = Json.parse(text);
            if (!(parsed instanceof Map) || !ENCRYPTED_FORMAT.equals(((Map<?, ?>) parsed).get("format"))) {
                throw new BackupException(BackupException.Reason.NOT_A_BACKUP, "This is not a NEXORA backup");
            }
            envelope = (Map<?, ?>) parsed;
        } catch (Json.JsonException e) {
            throw new BackupException(BackupException.Reason.NOT_A_BACKUP, "This is not a NEXORA backup");
        }
        if (password == null || password.length == 0) {
            throw new BackupException(BackupException.Reason.PASSWORD_REQUIRED, "This backup needs its password");
        }
        Object formatVersion = envelope.get("formatVersion");
        if (!(formatVersion instanceof Long) || (Long) formatVersion != 1L) {
            throw new BackupException(BackupException.Reason.NEWER_VERSION, "Unsupported backup format");
        }
        Object iterationValue = envelope.get("iterations");
        if (!(iterationValue instanceof Long) || (Long) iterationValue < 1 || (Long) iterationValue > MAX_ITERATIONS) {
            throw new BackupException(BackupException.Reason.CORRUPT, "Bad key settings in the backup");
        }
        try {
            byte[] salt = Base64.getDecoder().decode(String.valueOf(envelope.get("salt")));
            byte[] iv = Base64.getDecoder().decode(String.valueOf(envelope.get("iv")));
            byte[] data = Base64.getDecoder().decode(String.valueOf(envelope.get("data")));
            if (iv.length != IV_BYTES) {
                throw new BackupException(BackupException.Reason.CORRUPT, "Bad backup");
            }
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(password, salt, ((Long) iterationValue).intValue()),
                    new GCMParameterSpec(TAG_BITS, iv));
            cipher.updateAAD(AAD);
            return new String(cipher.doFinal(data), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException badBase64) {
            throw new BackupException(BackupException.Reason.CORRUPT, "Bad backup");
        } catch (GeneralSecurityException wrong) {
            throw new BackupException(BackupException.Reason.WRONG_PASSWORD,
                    "Wrong password, or the backup was changed");
        }
    }

    private static SecretKey key(char[] password, byte[] salt, int iterations) throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, 256);
        try {
            byte[] raw = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            return new SecretKeySpec(raw, "AES");
        } finally {
            spec.clearPassword();
        }
    }
}
