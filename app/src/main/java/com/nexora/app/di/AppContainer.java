package com.nexora.app.di;

import android.content.Context;

import androidx.annotation.NonNull;

import com.nexora.app.core.concurrency.AppExecutors;
import com.nexora.app.core.database.NexoraDatabase;
import com.nexora.app.core.database.TransactionRunner;
import com.nexora.app.core.notification.AlarmHabitReminderScheduler;
import com.nexora.app.core.notification.AlarmReminderScheduler;
import com.nexora.app.core.notification.HabitReminderScheduler;
import com.nexora.app.core.notification.BudgetNotifications;
import com.nexora.app.core.notification.ReminderScheduler;
import com.nexora.app.core.time.Clock;
import com.nexora.app.core.time.DeviceClock;
import com.nexora.app.core.time.TodayLiveData;
import com.nexora.app.core.ui.ThemeStore;
import com.nexora.app.feature.backup.data.BackupPrefs;
import com.nexora.app.feature.backup.data.BackupRepository;
import com.nexora.app.feature.backup.data.DefaultBackupRepository;
import com.nexora.app.feature.backup.domain.BackupCrypto;
import com.nexora.app.feature.security.data.DataEraser;
import com.nexora.app.feature.security.data.DefaultDataEraser;
import com.nexora.app.feature.security.data.PrefsLockSettings;
import com.nexora.app.feature.security.domain.AppLock;
import com.nexora.app.feature.security.domain.PinHasher;
import com.nexora.app.feature.settings.data.DefaultProfileRepository;
import com.nexora.app.feature.settings.data.ProfileRepository;
import com.nexora.app.core.notification.BillNotifications;
import com.nexora.app.feature.finance.data.DefaultFinancePlusRepository;
import com.nexora.app.feature.finance.data.DefaultFinanceRepository;
import com.nexora.app.feature.finance.data.FinancePlusRepository;
import com.nexora.app.feature.finance.data.FinanceRepository;
import com.nexora.app.feature.habits.data.DefaultHabitRepository;
import com.nexora.app.feature.habits.data.HabitRepository;
import com.nexora.app.feature.tasks.data.DefaultTaskRepository;
import com.nexora.app.feature.tasks.data.TaskRepository;

/**
 * Manual dependency container, created once in {@link com.nexora.app.NexoraApp}.
 * Repositories are added here as each feature is built; ViewModel factories read from it.
 */
public final class AppContainer {

    private final Clock clock;
    private final AppExecutors executors;
    private final NexoraDatabase database;
    private final TodayLiveData today;
    private final ReminderScheduler reminderScheduler;
    private final HabitReminderScheduler habitReminderScheduler;
    private final TaskRepository taskRepository;
    private final HabitRepository habitRepository;
    private final FinanceRepository financeRepository;
    private final FinancePlusRepository financePlusRepository;
    private final ProfileRepository profileRepository;
    private final ThemeStore themeStore;
    private final AppLock appLock;
    private final DataEraser dataEraser;
    private final BackupRepository backupRepository;

    public AppContainer(@NonNull Context context) {
        Context app = context.getApplicationContext();
        this.clock = new DeviceClock();
        this.executors = new AppExecutors();
        this.database = NexoraDatabase.create(app);
        this.today = new TodayLiveData(app, clock);
        this.reminderScheduler = new AlarmReminderScheduler(app);
        this.habitReminderScheduler = new AlarmHabitReminderScheduler(app);
        this.taskRepository = new DefaultTaskRepository(
                database.taskDao(), database.taskCategoryDao(), database.subtaskDao(), executors, clock,
                reminderScheduler, TransactionRunner.of(database));
        this.habitRepository = new DefaultHabitRepository(database.habitDao(), executors, clock, habitReminderScheduler);
        this.financeRepository = new DefaultFinanceRepository(database.financeDao(), database.userProfileDao(),
                executors, clock, new BudgetNotifications(app));
        this.financePlusRepository = new DefaultFinancePlusRepository(database.financePlusDao(), database.userProfileDao(),
                financeRepository, executors, clock, new BillNotifications(app));
        this.themeStore = new ThemeStore(app);
        this.profileRepository = new DefaultProfileRepository(database.userProfileDao(), executors, clock,
                themeStore::apply);
        this.appLock = new AppLock(new PrefsLockSettings(app), new PinHasher(), clock, executors);
        this.dataEraser = new DefaultDataEraser(app, database, reminderScheduler, executors, themeStore, appLock);
        this.backupRepository = new DefaultBackupRepository(app, database, reminderScheduler, executors, clock,
                themeStore, new BackupPrefs(app), new BackupCrypto());
    }

    @NonNull
    public BackupRepository backupRepository() {
        return backupRepository;
    }

    /** The PIN lock of this process; starts locked when a PIN is set. */
    @NonNull
    public AppLock appLock() {
        return appLock;
    }

    @NonNull
    public DataEraser dataEraser() {
        return dataEraser;
    }

    @NonNull
    public Clock clock() {
        return clock;
    }

    @NonNull
    public AppExecutors executors() {
        return executors;
    }

    @NonNull
    public NexoraDatabase database() {
        return database;
    }

    /** Shared "today" stream that rolls over at midnight and on time/time-zone changes. */
    @NonNull
    public TodayLiveData today() {
        return today;
    }

    @NonNull
    public ReminderScheduler reminderScheduler() {
        return reminderScheduler;
    }

    @NonNull
    public HabitReminderScheduler habitReminderScheduler() {
        return habitReminderScheduler;
    }

    @NonNull
    public TaskRepository taskRepository() {
        return taskRepository;
    }

    @NonNull
    public HabitRepository habitRepository() {
        return habitRepository;
    }

    @NonNull
    public ProfileRepository profileRepository() {
        return profileRepository;
    }

    @NonNull
    public ThemeStore themeStore() {
        return themeStore;
    }

    @NonNull
    public FinancePlusRepository financePlusRepository() {
        return financePlusRepository;
    }

    @NonNull
    public FinanceRepository financeRepository() {
        return financeRepository;
    }
}
