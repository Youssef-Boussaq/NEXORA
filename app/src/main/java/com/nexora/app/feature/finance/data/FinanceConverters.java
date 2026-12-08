package com.nexora.app.feature.finance.data;

import androidx.annotation.NonNull;
import androidx.room.TypeConverter;

import com.nexora.app.feature.finance.domain.TransactionType;

/** Stores the transaction type as its name, so reordering the enum never corrupts saved data. */
public final class FinanceConverters {

    @TypeConverter
    @NonNull
    public static String typeToString(@NonNull TransactionType type) {
        return type.name();
    }

    @TypeConverter
    @NonNull
    public static TransactionType typeFromString(@NonNull String value) {
        return TransactionType.valueOf(value);
    }
}
