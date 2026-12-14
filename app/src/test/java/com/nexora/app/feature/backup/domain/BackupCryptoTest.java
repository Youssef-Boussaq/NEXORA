package com.nexora.app.feature.backup.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

/** Password protection of a backup, and the password rule. */
public class BackupCryptoTest {

    private final BackupCrypto crypto = new BackupCrypto(10); // few iterations: fast tests

    private static void assertReason(BackupException.Reason reason, Runnable action) {
        try {
            action.run();
            fail("expected " + reason);
        } catch (BackupException e) {
            assertEquals(reason, e.getReason());
        }
    }

    @Test
    public void encryptedText_decryptsWithTheSamePassword() {
        String plain = "{\"format\":\"nexora-backup\",\"note\":\"café ☕ — accents\"}";
        String file = crypto.encrypt(plain, "correct horse".toCharArray());
        assertEquals(plain, crypto.decrypt(file, "correct horse".toCharArray()));
    }

    @Test
    public void theFileDoesNotContainThePlainText() {
        String file = crypto.encrypt("super secret groceries", "password1".toCharArray());
        assertFalse(file.contains("secret"));
        assertFalse(file.contains("groceries"));
    }

    @Test
    public void everyEncryptionIsDifferent() {
        String a = crypto.encrypt("same", "password1".toCharArray());
        String b = crypto.encrypt("same", "password1".toCharArray());
        assertNotEquals(a, b);
    }

    @Test
    public void wrongPassword_isRefused() {
        String file = crypto.encrypt("data", "password1".toCharArray());
        assertReason(BackupException.Reason.WRONG_PASSWORD, () -> crypto.decrypt(file, "password2".toCharArray()));
        assertReason(BackupException.Reason.WRONG_PASSWORD, () -> crypto.decrypt(file, "Password1".toCharArray()));
    }

    @Test
    public void noPassword_isReportedAsMissing() {
        String file = crypto.encrypt("data", "password1".toCharArray());
        assertReason(BackupException.Reason.PASSWORD_REQUIRED, () -> crypto.decrypt(file, null));
        assertReason(BackupException.Reason.PASSWORD_REQUIRED, () -> crypto.decrypt(file, new char[0]));
    }

    @Test
    public void aChangedFile_isDetected() {
        String file = crypto.encrypt("data to protect", "password1".toCharArray());
        int at = file.indexOf("\"data\":\"") + 8;
        char original = file.charAt(at);
        char other = original == 'A' ? 'B' : 'A';
        String tampered = file.substring(0, at) + other + file.substring(at + 1);
        assertReason(BackupException.Reason.WRONG_PASSWORD, () -> crypto.decrypt(tampered, "password1".toCharArray()));
    }

    @Test
    public void detectsAnEncryptedFile() {
        assertTrue(BackupCrypto.isEncrypted(crypto.encrypt("x", "password1".toCharArray())));
        assertTrue(BackupCrypto.isEncrypted("﻿" + crypto.encrypt("x", "password1".toCharArray())));
        assertFalse(BackupCrypto.isEncrypted("{\"format\":\"nexora-backup\"}"));
        assertFalse(BackupCrypto.isEncrypted("hello"));
        assertFalse(BackupCrypto.isEncrypted(""));
        assertFalse(BackupCrypto.isEncrypted("[1]"));
    }

    @Test
    public void somethingElse_isNotABackup() {
        assertReason(BackupException.Reason.NOT_A_BACKUP, () -> crypto.decrypt("nonsense", "password1".toCharArray()));
        assertReason(BackupException.Reason.NOT_A_BACKUP,
                () -> crypto.decrypt("{\"format\":\"nexora-backup\"}", "password1".toCharArray()));
    }

    @Test
    public void aFileCannotAskForAnAbsurdAmountOfWork() {
        String file = crypto.encrypt("data", "password1".toCharArray())
                .replace("\"iterations\":10", "\"iterations\":99999999");
        assertReason(BackupException.Reason.CORRUPT, () -> crypto.decrypt(file, "password1".toCharArray()));
        String zero = crypto.encrypt("data", "password1".toCharArray())
                .replace("\"iterations\":10", "\"iterations\":0");
        assertReason(BackupException.Reason.CORRUPT, () -> crypto.decrypt(zero, "password1".toCharArray()));
    }

    @Test
    public void aDamagedEnvelope_isReportedAsCorrupt() {
        String file = crypto.encrypt("data", "password1".toCharArray()).replace("\"iv\":\"", "\"iv\":\"AAAA");
        assertReason(BackupException.Reason.CORRUPT, () -> crypto.decrypt(file, "password1".toCharArray()));
        String notBase64 = crypto.encrypt("data", "password1".toCharArray())
                .replaceAll("\"salt\":\"[^\"]*\"", "\"salt\":\"***\"");
        assertReason(BackupException.Reason.CORRUPT, () -> crypto.decrypt(notBase64, "password1".toCharArray()));
    }

    @Test
    public void thereIsARealDefaultIterationCount() {
        assertEquals(200_000, BackupCrypto.DEFAULT_ITERATIONS);
    }

    // ---- password rule ----

    @Test
    public void passwordRule() {
        assertNull(BackupPasswordPolicy.validate("longenough", "longenough"));
        assertNull(BackupPasswordPolicy.validate("12345678", "12345678"));
        assertEquals(BackupPasswordPolicy.Error.TOO_SHORT, BackupPasswordPolicy.validate("short", "short"));
        assertEquals(BackupPasswordPolicy.Error.TOO_SHORT, BackupPasswordPolicy.validate("", ""));
        assertEquals(BackupPasswordPolicy.Error.TOO_SHORT, BackupPasswordPolicy.validate(null, null));
        assertEquals(BackupPasswordPolicy.Error.MISMATCH, BackupPasswordPolicy.validate("longenough", "longenougH"));
        assertEquals(BackupPasswordPolicy.Error.MISMATCH, BackupPasswordPolicy.validate("longenough", null));
    }
}
