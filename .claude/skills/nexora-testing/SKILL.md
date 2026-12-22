---
name: nexora-testing
description: Testing patterns for NEXORA — JUnit domain tests with a fake Clock, Room DAO tests with in-memory databases, migration tests, ViewModel tests with fake repositories, and Espresso flows. Use when writing, fixing or running tests, or when finishing any NEXORA feature.
---

# NEXORA Testing

## Pyramid and targets
| Layer | Location | Tooling | Target |
|---|---|---|---|
| Domain (pure Java) | `app/src/test` | JUnit 4 | ≥ 90% lines; every rule edge case |
| ViewModel | `app/src/test` | JUnit 4 + `InstantTaskExecutorRule` (androidx.arch.core:core-testing) + fake repositories | Each state transition & validation error |
| DAO | `app/src/androidTest` | `Room.inMemoryDatabaseBuilder` + AndroidJUnit4 | Every DAO method, constraints, FK behavior |
| Migration | `app/src/androidTest` | `SchemaDatabaseFactory` (builds a real old DB from `app/schemas/.../N.json`) + `Room.databaseBuilder(...).addMigrations(...)` | Every version step (see `MigrationTest`). **Not** `MigrationTestHelper`: it crashes here (kotlinx-serialization 1.7.3 pinned by AGP consistent resolution). Room validates the migrated schema when the DB opens. |
| Reminders | `app/src/androidTest` | Real broadcasts + `NotificationManager` + `TestListenableWorkerBuilder` | `ReminderPipelineTest` (a receiver's `goAsync()` is null unless the system dispatched the broadcast) |
| UI flows | `app/src/androidTest` | Espresso (+ espresso-contrib for RecyclerView) | 6–8 critical flows |

## Rules
- **Never call `System.currentTimeMillis()` / `LocalDate.now()` in tested code** — inject `Clock`; tests use `FakeClock` with a fixed date (e.g. 2026-03-15, and a Monday case).
- Test names: `methodOrBehavior_condition_expectedResult` (e.g. `currentStreak_missedScheduledDay_resetsToZero`).
- One behavior per test; Arrange / Act / Assert blocks.
- Fakes over mocks (no Mockito unless clearly needed). Fakes live in `app/src/test/.../fakes/`.
- Observe LiveData in tests with a small `LiveDataTestUtil.getOrAwaitValue()` helper.
- DAO tests close the DB in `@After`; executor for Room set to direct (`setQueryExecutor`/`setTransactionExecutor` with `Runnable::run`) where synchronous behavior is needed.

## Must-have domain cases
**StreakCalculator / HabitSchedule**
- Daily habit: consecutive days; gap resets; today not yet done does not break streak; best streak preserved.
- Weekly-days habit: unscheduled days don't break streak.
- Interval habit (every N days) anchored to startDate.
- Completions before startDate ignored; duplicate dates impossible.
- Target count: completed only when count ≥ target.

**TaskRules**
- Overdue: pending/in-progress with dueDate < today; due today with startTime passed (if time rule enabled); completed/cancelled never overdue.
- Completion rate with 0 tasks = 0, not NaN.

**Money / Finance**
- `MoneyParser`: "12", "12.5", "12,50", "0.01", rejects "", "-1", "1.234", overflow.
- `MoneyFormatter`: `123456` minor → "1 234,56 MAD" (match chosen locale format).
- Balance/summary after insert, edit, delete.
- `BudgetEvaluator`: 79% none, 80% warning, 100% exceeded; alert only when level increases.

**Productivity**: 0 tasks + 0 habits → empty state, not 0%.

## Espresso critical flows
1. Add task (validation error on empty title, then success) → appears in Today.
2. Complete task → moves to completed; reopen → back.
3. Delete task → confirmation dialog → removed.
4. Create habit → mark complete → streak 1 → undo → streak 0.
5. Add expense → Finance totals update → Dashboard finance card updates.
6. Budget at 80% shows warning color.
Use a test `AppContainer` with in-memory DB and `FakeClock`; disable animations on the test device.

## Espresso on this machine
- Headless emulator: send `KEYCODE_WAKEUP` and `wm dismiss-keyguard` first; dismiss any System UI ANR dialog; turn animations off. "Waited for the root … window focus" = one of these.
- Prefer `replaceText` over `typeText` (the emulator keyboard can double the first letter).
- Writes complete on a background thread: poll with a `waitFor(matcher)` helper (see `TaskFlowTest`).
- After deleting, the hidden RecyclerView still holds its detached row, so assert `not(isDisplayed())` on the list and check the database, not `doesNotExist()`.

## Finance and notification tests
- Room `LiveData` from a DAO has no value without an observer: use an `await(liveData)` helper (observeForever on the main thread + latch) in instrumented DAO tests.
- Budget alerts: `DefaultFinanceRepositoryTest` (in-memory DAO + recording notifier) covers de-duplication; `BudgetAlertPipelineTest` checks the real notification (grant `POST_NOTIFICATIONS` through UiAutomation).
- Amounts shown on screen are locale-dependent: build the expected text with `FinanceUi.money(...)` instead of hard-coding "85.50".
- If a text appears in several views (a day header net, a row and a tile), match with `allOf(withId(...), withText(...))`.
- On Windows Git Bash set `MSYS_NO_PATHCONV=1` before `adb shell ... /sdcard/...`, otherwise the path is rewritten.
- Run the whole instrumented suite directly: `gradlew :app:assembleDebug :app:assembleDebugAndroidTest`, `gradlew --stop`, install both APKs, then `adb shell am instrument -w com.nexora.app.test/androidx.test.runner.AndroidJUnitRunner`.

## First launch and low-memory emulator
- Flow tests call `TestProfile.markOnboarded(container)` in `@Before`.
- After a cold boot this 8 GB host may report "failed to complete startup" or a System UI ANR: run `adb shell cmd package compile -m speed -f com.nexora.app` (and `.test`), wait a minute, and tap "Wait" on the dialog before running.
- A `cat > file` without a heredoc waits on stdin and hangs the shell; write files with the Write tool.

## Commands
- Unit: `./gradlew :app:testDebugUnitTest --console=plain`
- Single class: `./gradlew :app:testDebugUnitTest --tests "com.nexora.app.feature.habits.domain.StreakCalculatorTest"`
- Instrumented: `./gradlew :app:connectedDebugAndroidTest`
Report failures with the test name and assertion message only; read the full report only if needed.

## App lock in tests (Phase 10)
- The lock is global state. Tests that are not about it leave it off; `LockFlowTest` uses `TestLock.enable/lockNow/reset` and resets it in `@After`.
- PIN checks run PBKDF2 on the disk thread: wait for each try's answer before typing the next, or keys typed while "busy" are ignored.
- `FLAG_SECURE` is on while the lock and "hide content" are on, so `adb screencap` is black; take lock screenshots with the lock on but "hide content" off.
- Unit tests use `FakeLockSettings` + `PinHasher(5)` (few iterations) + `FakeLockSettings.directExecutors()`.

## Backup tests (Phase 11)
- `BackupRestoreTest` uses the real database with a recording `ReminderScheduler` and `BackupCrypto(10)` (few iterations). It cleans every table in `@After`, so other tests start empty.
- The Android file picker cannot be driven by Espresso: UI tests (`DataFlowTest`) stop before it.
- Unit tests: `JsonTest`, `BackupFormatTest`, `BackupCryptoTest`, `CsvExportsTest`, `DataViewModelTest` with `FakeBackupRepository`.

## Tasks+ and widget tests (Phase 12)
- `TasksPlusFlowTest` drives the editor (repeat, checklist, tags), search and the list; editor parts below the fold are checked with `waitForVisible` (visibility only) then `scrollTo`.
- `TaskWidgetTest` builds the widget with `TodayTasksWidgetProvider.build`, reads rows through `TodayTasksWidgetService.Factory`, inflates them with `RemoteViews.apply`, and sends the real broadcast to the action receiver. A widget with no adapter shows its empty view, not the list.
- Repository rules for repeats use `DefaultTaskRepositoryTest` (in-memory DAOs, `TransactionRunner.direct()`).

## Habits+ tests (Phase 13)
- `HabitReminderPipelineTest`: sends the real broadcast to `HabitReminderReceiver` and checks notification, quiet cases (done today, archived, not due, deleted) and that the next alarm exists (PendingIntent with `FLAG_NO_CREATE`, request code `habitId + 1_000_000`).
- `HabitWidgetTest` / `TaskWidgetTest`: rows via the service `Factory`, `RemoteViews.apply` for inflation, real broadcasts for the check boxes. `everyWidgetLayout_inflatesAsRemoteViews` catches layouts a launcher would refuse ("Couldn't add widget").
- On a simple habit `longClick()` still counts as a tap (Android behaviour without a hold action).
