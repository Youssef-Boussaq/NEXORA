package com.nexora.app.feature.tasks.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.nexora.app.feature.tasks.data.TaskEntity;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Search over a task's title, description and tags. Every word must match; accents and capitals are ignored
 * (so "reunion" finds "Réunion"). A word starting with # looks only at tags ("#work" finds the tag "work").
 */
public final class TaskSearch {

    private TaskSearch() {
    }

    public static boolean matches(@NonNull TaskEntity task, @Nullable String query) {
        if (query == null || query.trim().isEmpty()) {
            return true;
        }
        String haystack = fold(task.title + "\n" + task.description + "\n" + task.tags.replace(',', ' '));
        for (String word : query.trim().split("\\s+")) {
            if (word.startsWith("#")) {
                String tag = fold(word.substring(1));
                if (!tag.isEmpty() && !hasTag(task, tag)) {
                    return false;
                }
            } else if (!haystack.contains(fold(word))) {
                return false;
            }
        }
        return true;
    }

    private static boolean hasTag(TaskEntity task, String foldedPrefix) {
        for (String tag : TaskTags.parse(task.tags)) {
            if (fold(tag).startsWith(foldedPrefix)) {
                return true;
            }
        }
        return false;
    }

    /** Lower case without accents. */
    @NonNull
    public static String fold(@NonNull String text) {
        String decomposed = Normalizer.normalize(text, Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
    }
}
