package com.nexora.app.feature.security.data;

import androidx.annotation.NonNull;

import com.nexora.app.core.common.ResultCallback;

/**
 * "Forgot PIN": there is no server and no recovery, so the only way back in is to erase everything on this
 * phone and start again.
 */
public interface DataEraser {

    /** Removes all data, pending reminders and notifications, the PIN and the theme. */
    void eraseEverything(@NonNull ResultCallback<Void> callback);
}
