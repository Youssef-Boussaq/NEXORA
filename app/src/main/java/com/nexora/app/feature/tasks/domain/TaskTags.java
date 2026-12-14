package com.nexora.app.feature.tasks.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Tags are short labels on a task, stored as one comma-separated text. At most five, 20 characters each. */
public final class TaskTags {

    public static final int MAX_TAGS = 5;
    public static final int MAX_LENGTH = 20;

    public enum Problem { EMPTY, TOO_LONG, DUPLICATE, TOO_MANY }

    private TaskTags() {
    }

    /** Cleans what the user typed: no leading #, no commas, spaces become hyphens. May return an empty text. */
    @NonNull
    public static String normalize(@Nullable String raw) {
        if (raw == null) {
            return "";
        }
        String text = raw.replace(",", " ").trim();
        while (text.startsWith("#")) {
            text = text.substring(1).trim();
        }
        return text.replaceAll("\\s+", "-");
    }

    /** @return why a cleaned tag cannot be added to these tags, or null when it can */
    @Nullable
    public static Problem problem(@NonNull List<String> current, @NonNull String normalized) {
        if (normalized.isEmpty()) return Problem.EMPTY;
        if (normalized.length() > MAX_LENGTH) return Problem.TOO_LONG;
        for (String tag : current) {
            if (tag.equalsIgnoreCase(normalized)) return Problem.DUPLICATE;
        }
        if (current.size() >= MAX_TAGS) return Problem.TOO_MANY;
        return null;
    }

    @NonNull
    public static List<String> parse(@Nullable String stored) {
        List<String> tags = new ArrayList<>();
        if (stored == null || stored.isEmpty()) {
            return tags;
        }
        for (String part : stored.split(",")) {
            String tag = part.trim();
            if (!tag.isEmpty() && problem(tags, tag) == null) {
                tags.add(tag);
            }
        }
        return tags;
    }

    @NonNull
    public static String join(@NonNull List<String> tags) {
        return String.join(",", tags);
    }

    /** True when the stored tags contain a tag starting with {@code prefix} (ignoring case). */
    public static boolean hasTagStartingWith(@Nullable String stored, @NonNull String prefix) {
        String wanted = prefix.toLowerCase(Locale.ROOT);
        for (String tag : parse(stored)) {
            if (tag.toLowerCase(Locale.ROOT).startsWith(wanted)) {
                return true;
            }
        }
        return false;
    }
}
