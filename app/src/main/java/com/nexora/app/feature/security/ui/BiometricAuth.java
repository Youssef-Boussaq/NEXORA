package com.nexora.app.feature.security.ui;

import android.app.Activity;
import android.content.Context;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.CancellationSignal;

import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;
import androidx.annotation.Nullable;

import com.nexora.app.R;

/**
 * Fingerprint unlock with the platform's own prompt (no library). It needs Android 10 or newer: Android 9 has no
 * public way to ask whether a finger is enrolled. Older phones simply use the PIN. The fingerprint is a shortcut to the app lock: it is not tied to a key, and the PIN
 * always works too.
 */
public final class BiometricAuth {

    private BiometricAuth() {
    }

    /** True when the phone has a fingerprint (or face) sensor with something enrolled, on Android 10 or newer. */
    public static boolean isAvailable(@NonNull Context context) {
        if (Build.VERSION.SDK_INT < 29) {
            return false;
        }
        BiometricManager manager = context.getSystemService(BiometricManager.class);
        if (manager == null) {
            return false;
        }
        int result = Build.VERSION.SDK_INT >= 30
                ? manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                : manager.canAuthenticate();
        return result == BiometricManager.BIOMETRIC_SUCCESS;
    }

    /**
     * Shows the prompt. {@code onSuccess} runs on the main thread. Cancel the returned signal to close the
     * prompt (for example when the app goes to the background).
     *
     * @return the signal, or null when the prompt cannot be shown
     */
    @RequiresApi(29)
    @Nullable
    public static CancellationSignal authenticate(@NonNull Activity activity, @NonNull Runnable onSuccess) {
        if (!isAvailable(activity)) {
            return null;
        }
        BiometricPrompt.Builder builder = new BiometricPrompt.Builder(activity)
                .setTitle(activity.getString(R.string.biometric_title))
                .setNegativeButton(activity.getString(R.string.biometric_use_pin), activity.getMainExecutor(),
                        (dialog, which) -> { });
        builder.setConfirmationRequired(false); // touching the sensor is enough
        if (Build.VERSION.SDK_INT >= 30) {
            builder.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG);
        }
        CancellationSignal signal = new CancellationSignal();
        builder.build().authenticate(signal, activity.getMainExecutor(), new BiometricPrompt.AuthenticationCallback() {
            @Override
            public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                onSuccess.run();
            }
        });
        return signal;
    }
}
