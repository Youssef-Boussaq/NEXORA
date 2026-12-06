package com.nexora.app.feature.tasks.domain;

/** Lifecycle status of a task. "Overdue" is deliberately not a status: it is derived by {@link TaskRules}. */
public enum TaskStatus {
    PENDING,
    IN_PROGRESS,
    COMPLETED,
    CANCELLED;

    /** True while the task still needs to be done (pending or in progress). */
    public boolean isOpen() {
        return this == PENDING || this == IN_PROGRESS;
    }
}
