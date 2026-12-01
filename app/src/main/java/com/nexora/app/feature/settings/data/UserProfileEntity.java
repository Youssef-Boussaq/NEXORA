package com.nexora.app.feature.settings.data;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** The single local user profile (row id is always {@link #SINGLE_ROW_ID}). */
@Entity(tableName = "user_profile")
public class UserProfileEntity {

    public static final int SINGLE_ROW_ID = 1;

    public static final String THEME_SYSTEM = "SYSTEM";
    public static final String THEME_LIGHT = "LIGHT";
    public static final String THEME_DARK = "DARK";

    @PrimaryKey
    public int id = SINGLE_ROW_ID;

    @NonNull
    public String displayName = "";

    /** ISO currency code, see {@link com.nexora.app.core.money.CurrencyCode}. */
    @NonNull
    @ColumnInfo(defaultValue = "MAD")
    public String defaultCurrency = "MAD";

    /** Optional starting balance in minor units, added to the computed finance balance. */
    @ColumnInfo(defaultValue = "0")
    public long openingBalanceMinor;

    @NonNull
    @ColumnInfo(defaultValue = THEME_SYSTEM)
    public String themeMode = THEME_SYSTEM;

    public long createdAt;

    public long updatedAt;
}
