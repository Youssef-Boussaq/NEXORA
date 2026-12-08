package com.nexora.app.feature.finance.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

import com.nexora.app.feature.finance.domain.TransactionType;

/** An income or expense category. The thirteen defaults are seeded when the database is created. */
@Entity(
        tableName = "finance_category",
        indices = @Index(value = {"type", "name"}, unique = true))
public class FinanceCategoryEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    public String name = "";

    @NonNull
    public TransactionType type = TransactionType.EXPENSE;

    @NonNull
    public String iconKey = "";

    @NonNull
    public String colorKey = "";

    public boolean isDefault;
}
