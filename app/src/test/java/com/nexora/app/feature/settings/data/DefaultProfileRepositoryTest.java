package com.nexora.app.feature.settings.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.nexora.app.core.common.Result;
import com.nexora.app.core.concurrency.AppExecutors;
import com.nexora.app.core.time.FakeClock;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.TimeUnit;

public class DefaultProfileRepositoryTest {

    private static final class DirectExecutorService extends AbstractExecutorService {
        @Override public void shutdown() { }
        @Override public List<Runnable> shutdownNow() { return new ArrayList<>(); }
        @Override public boolean isShutdown() { return false; }
        @Override public boolean isTerminated() { return false; }
        @Override public boolean awaitTermination(long timeout, TimeUnit unit) { return true; }
        @Override public void execute(Runnable command) { command.run(); }
    }

    private static final class InMemoryDao implements UserProfileDao {
        UserProfileEntity row;
        @Override public LiveData<UserProfileEntity> observe() { return new MutableLiveData<>(row); }
        @Override public UserProfileEntity get() { return row; }
        @Override public void upsert(UserProfileEntity profile) { row = profile; }
    }

    private final InMemoryDao dao = new InMemoryDao();
    private final FakeClock clock = FakeClock.mondayMorning();
    private final List<String> applied = new ArrayList<>();
    private DefaultProfileRepository repository;
    private Result<Void> last;

    @Before
    public void setUp() {
        repository = new DefaultProfileRepository(dao,
                new AppExecutors(new DirectExecutorService(), Runnable::run), clock, applied::add);
    }

    @Test
    public void onboarding_createsTheRow_withATidiedNameAndBalance() {
        repository.completeOnboarding("  Youssef   B  ", 12_300, r -> last = r);
        assertTrue(last.isSuccess());
        assertEquals("Youssef B", dao.row.displayName);
        assertEquals(12_300, dao.row.openingBalanceMinor);
        assertEquals(clock.nowMillis(), dao.row.createdAt);
    }

    @Test
    public void skippingOnboarding_stillCreatesTheRow() {
        repository.completeOnboarding("", 0, r -> last = r);
        assertEquals("", dao.row.displayName);
    }

    @Test
    public void invalidOnboarding_writesNothing() {
        repository.completeOnboarding("x", -1, r -> last = r);
        assertTrue(!last.isSuccess());
        repository.completeOnboarding(new String(new char[41]).replace('\0', 'a'), 0, r -> last = r);
        assertTrue(!last.isSuccess());
        assertNull(dao.row);
    }

    @Test
    public void saveName_keepsTheOtherFields() {
        repository.completeOnboarding("A", 500, r -> last = r);
        repository.saveName("Sara", r -> last = r);
        assertEquals("Sara", dao.row.displayName);
        assertEquals(500, dao.row.openingBalanceMinor);
    }

    @Test
    public void theme_isStoredAndApplied() {
        repository.setThemeMode(UserProfileEntity.THEME_DARK, r -> last = r);
        assertEquals(UserProfileEntity.THEME_DARK, dao.row.themeMode);
        assertEquals(UserProfileEntity.THEME_DARK, applied.get(0));
    }

    @Test
    public void anUnknownTheme_isRejected_andNotApplied() {
        repository.setThemeMode("PURPLE", r -> last = r);
        assertTrue(!last.isSuccess());
        assertTrue(applied.isEmpty());
    }
}
