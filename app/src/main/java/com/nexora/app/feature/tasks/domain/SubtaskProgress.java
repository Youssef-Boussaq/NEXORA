package com.nexora.app.feature.tasks.domain;

/** How many checklist items of a task are done. */
public final class SubtaskProgress {

    public final int done;
    public final int total;

    public SubtaskProgress(int done, int total) {
        this.done = done;
        this.total = total;
    }

    public boolean isEmpty() {
        return total <= 0;
    }

    public boolean isComplete() {
        return total > 0 && done >= total;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SubtaskProgress)) return false;
        SubtaskProgress p = (SubtaskProgress) o;
        return done == p.done && total == p.total;
    }

    @Override
    public int hashCode() {
        return 31 * done + total;
    }
}
