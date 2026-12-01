package com.nexora.app.feature.settings.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import android.content.Context;

import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.nexora.app.core.database.NexoraDatabase;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class UserProfileDaoTest {

    private NexoraDatabase db;
    private UserProfileDao dao;

    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        db = Room.inMemoryDatabaseBuilder(context, NexoraDatabase.class).build();
        dao = db.userProfileDao();
    }

    @After
    public void tearDown() {
        db.close();
    }

    @Test
    public void get_beforeOnboarding_returnsNull() {
        assertNull(dao.get());
    }

    @Test
    public void upsert_insertsThenUpdatesSingleRow() {
        UserProfileEntity profile = new UserProfileEntity();
        profile.displayName = "Youssef";
        profile.createdAt = 1L;
        profile.updatedAt = 1L;
        dao.upsert(profile);

        profile.displayName = "Yousef";
        profile.updatedAt = 2L;
        dao.upsert(profile);

        UserProfileEntity stored = dao.get();
        assertEquals("Yousef", stored.displayName);
        assertEquals("MAD", stored.defaultCurrency);
        assertEquals(UserProfileEntity.THEME_SYSTEM, stored.themeMode);
        assertEquals(2L, stored.updatedAt);
    }
}
