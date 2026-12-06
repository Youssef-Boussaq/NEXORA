package com.nexora.app.feature.tasks.domain;

/** Task urgency. Stored in the database by {@link #name()}. */
public enum TaskPriority {
    LOW(0),
    MEDIUM(1),
    HIGH(2),
    URGENT(3);

    private final int rank;

    TaskPriority(int rank) {
        this.rank = rank;
    }

    /** Higher means more urgent; used for sorting. */
    public int rank() {
        return rank;
    }
}
