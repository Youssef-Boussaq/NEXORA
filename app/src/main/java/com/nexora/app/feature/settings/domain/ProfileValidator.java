package com.nexora.app.feature.settings.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** Rules for the user's display name. The name is optional: it is only used to greet the user. */
public final class ProfileValidator {

    public static final int MAX_NAME_LENGTH = 40;

    private ProfileValidator() {
    }

    /** Trims the ends and turns any run of whitespace (including line breaks) into one space. */
    @NonNull
    public static String normalizeName(@Nullable String name) {
        return name == null ? "" : name.trim().replaceAll("\\s+", " ");
    }

    public static boolean isNameTooLong(@Nullable String name) {
        return normalizeName(name).length() > MAX_NAME_LENGTH;
    }
}
