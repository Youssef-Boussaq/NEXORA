package com.nexora.app.feature.finance.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** Something to save for. The saved amount is what the user has put aside; it does not move any account balance. */
@Entity(tableName = "savings_goal")
public class SavingsGoalEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    public String name = "";

    public long targetMinor;

    public long savedMinor;

    /** Day to reach the goal by, as an epoch day, or null. */
    @Nullable
    public Integer targetDate;

    public long createdAt;

    public long updatedAt;

    @NonNull
    public SavingsGoalEntity copy() {
        SavingsGoalEntity c = new SavingsGoalEntity();
        c.id = id;
        c.name = name;
        c.targetMinor = targetMinor;
        c.savedMinor = savedMinor;
        c.targetDate = targetDate;
        c.createdAt = createdAt;
        c.updatedAt = updatedAt;
        return c;
    }
}
