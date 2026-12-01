package com.nexora.app.feature.settings.data;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Query;
import androidx.room.Upsert;

@Dao
public interface UserProfileDao {

    /** Emits the profile, or {@code null} before onboarding has created it. */
    @Query("SELECT * FROM user_profile WHERE id = 1")
    LiveData<UserProfileEntity> observe();

    /** Blocking read; call off the main thread. */
    @Query("SELECT * FROM user_profile WHERE id = 1")
    UserProfileEntity get();

    @Upsert
    void upsert(UserProfileEntity profile);
}
