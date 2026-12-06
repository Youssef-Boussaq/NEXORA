package com.nexora.app.feature.tasks.domain;

public enum TaskSort {
    /** Earliest due date first; the list is grouped by date. */
    DEADLINE,
    /** Most urgent first; the list is grouped by priority. */
    PRIORITY
}
