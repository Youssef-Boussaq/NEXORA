# NEXORA

Offline-first Android app for personal life management. MVP modules: Dashboard, Tasks & Daily Planner, Habits Tracker, Finance Tracker (MAD currency). Future (not now): Learning Tracker, AI assistant, cloud sync, backend.

## Hard rules
- **Java only, XML Views only.** No Kotlin sources, no Compose, no `-ktx` artifacts. `android.builtInKotlin=false` in `gradle.properties` (AGP prints a deprecation warning; the option is removed in AGP 10 — revisit then).
- MVVM + Repository + Room. No business logic or DB access in Activities/Fragments.
- Money = `long` minor units (centimes) via `core/money/Money`. Never float/double.
- "Now"/"today" only from the injected `Clock` / `TodayLiveData` — never `System.currentTimeMillis()` or `LocalDate.now()` in app logic.
- No new dependency without a stated reason. No `INTERNET` permission in the MVP.
- Every Room schema change: bump version (`NexoraDatabase.VERSION`), add a `Migration` (SQL copied from the exported `app/schemas/.../N.json`), add a migration test. A **new table** (like `subtask`; `habit_completion` got `note`) must also be added to `BackupSnapshot.TABLES` (parents first) and to `BackupRestoreTest.fillSampleData`; a renamed or removed column needs a backup upgrade step for older backups.

## Stack
AGP 9.5.2 · Gradle 9.6.0 · compileSdk/targetSdk 37 · minSdk 26 · Java 17 source level (built with JDK 21) · Material 3 · Room 2.8 (javac annotation processor + Room Gradle plugin, schemas in `app/schemas/`) · Lifecycle 2.11 · Navigation 2.10 · WorkManager 2.12 · ViewBinding on. Versions live in `gradle/libs.versions.toml`.

## Layout (`app/src/main/java/com/nexora/app`)
- `NexoraApp` — Application; creates notification channels and `di/AppContainer` (manual DI: Clock, AppExecutors, NexoraDatabase, TodayLiveData, ReminderScheduler, TaskRepository, HabitRepository, FinanceRepository, ProfileRepository, ThemeStore); applies the saved theme before the first screen. Access via `NexoraApp.container(context)`. `di/ViewModelFactory` builds every ViewModel.
- `MainActivity` — single activity: NavHost + bottom nav (Dashboard, Tasks, Habits, Finance); opens the task editor from a reminder notification (`EXTRA_TASK_ID`) and the Finance tab from a budget alert (`EXTRA_OPEN_FINANCE`). Shows onboarding while no `user_profile` row exists.
- `core/` — `time` (Clock, DeviceClock, TodayLiveData, DateFormats), `money`, `concurrency` (AppExecutors), `common` (Result, ResultCallback, Event), `database` (NexoraDatabase v7, Migrations, TransactionRunner), `notification` (channels, AlarmReminderScheduler, receivers, BudgetNotifications, permissions), `work` (RescheduleRemindersWorker), `ui` (ChipUtils, ThemeStore, `components/`: EmptyStateView, StatTileView, BarChartView, ProgressRingView, WeekStripView, AmountTextView).
- `feature/tasks/{data,domain,ui}` — **done** (Phase 3): entities, DAOs, repository; rules, validator, list builder, stats, reminder planner; planner, filter sheet, editor, insights.
- `feature/tasks` Phase 12 (**Tasks+**): repeating tasks (`RecurrenceType`/`RecurrenceRules`/`TaskRules.spawnNext`), checklist (`SubtaskEntity`/`SubtaskDao`, progress via `SubtaskProgress`), tags (`TaskTags`), search (`TaskSearch`, `TaskQuery.search`), and the home-screen widget in `feature/tasks/widget` (`TodayTasksWidgetProvider`, `TodayTasksWidgetService`, `TaskWidgetActionReceiver`).
- `feature/finance` Phase 14 (**Finance+**): `FinancePlusRepository`/`DefaultFinancePlusRepository` (accounts, transfers, goals, repeating transactions, custom categories), `FinancePlusDao`; domain `AccountBalance`, `GoalProgress`, `RecurringPlanner`, `TransactionFilter`; `RecurringWorker` (app start + every 12 h) posts due repeats and sends bill reminders through `BillNotifications`; UI: `FinanceListFragment` base + `AccountsFragment`, `GoalsFragment`, `RecurringFragment`, `CategoriesFragment` (rows via `FinanceRowAdapter`, edit dialogs), search dialog in `FinanceFragment`.
- `feature/habits` Phase 13 (**Habits+**): per-habit reminder (`HabitReminderPlanner`, `HabitReminderScheduler`/`AlarmHabitReminderScheduler`, `HabitReminderReceiver`), check-in notes, year view (`YearHeatmap` + `YearHeatmapView`), press-and-hold amounts, and the habits widget in `feature/habits/widget`.
- `feature/habits/{data,domain,ui}` — **done** (Phase 4): habit + completion tables (unique habit/day), `HabitSchedule`/`StreakCalculator`/`HabitStatsCalculator` (pure, due-day streaks), list, editor, detail with month calendar, archive/delete.
- `feature/finance/{data,domain,ui}` — **done** (Phase 5): categories (seeded, 13), transactions (RESTRICT on category), budgets (unique month+category, `lastAlertLevel`); `FinanceCalculator` (balance, periods, trend, category totals, budget rows), `BudgetEvaluator` (80/100%), `AmountInput` parsing; one `FinanceFragment` with Activity/Budgets/Reports panes, transaction and budget editor fragments, opening-balance dialog.
- `feature/dashboard/{domain,ui}` — greeting with the user's name, productivity ring (`ProductivityCalculator`), tasks, habits and finance cards, quick actions.
- `core/json/Json` — a small JSON reader/writer in plain Java (no library, works in unit tests).
- `feature/backup/{data,domain,ui}` — **done** (Phase 11): `BackupRepository` reads and writes **every table generically** (names and columns come from the schema, so new columns need no change here); `BackupCodec` (file format v1: `{"format":"nexora-backup","formatVersion":1,"dbVersion":4,...,"tables":{...}}`), `BackupCrypto` (optional password: PBKDF2 + AES-256-GCM envelope), `CsvWriter`/`CsvExports` (semicolons, BOM, formula-safe); `DataFragment` + `DataViewModel` (Settings → Backup and export; Android file picker, no permission).
- `feature/security/{data,domain,ui}` — **done** (Phase 10): app lock. `AppLock` (domain, lives in `AppContainer`) holds locked/unlocked state, checks PINs on the disk thread, applies `LockoutPolicy` pauses and `AutoLockTimeout`; `PinPolicy`, `PinHasher` (PBKDF2); `PrefsLockSettings` (preferences file `nexora_lock`, no DB change); `DefaultDataEraser` ("Forgot PIN"); `LockScreenView` (PIN pad cover over the whole activity) + `LockViewModel`; `SecurityFragment` + `SecurityViewModel` (reached from Settings); `BiometricAuth` (platform prompt, Android 10+).
- `feature/settings/{data,domain,ui}` — profile repository, name rules, onboarding and settings (name, theme, opening balance, notification settings).
- `domain` has no `android.*` imports. Features never import another feature's `ui` (the Dashboard may use `TaskUi` helpers and Tasks domain classes).
- Room entities use public fields (Room convention); other classes prefer final fields + constructor injection.
- Derived values (streaks, balance, budget progress) are never stored: they are computed from the observed lists, so Dashboard and feature screens cannot disagree.
- Task rules live once in `feature/tasks/domain` (`TaskRules`, `TaskListBuilder`, `TaskStatsCalculator`); stats are computed from the observed task list, not by separate SQL, so Dashboard and Tasks can never disagree.

## Commands (PowerShell, project root; JAVA_HOME = Temurin JDK 21)
- Build: `.\gradlew.bat :app:assembleDebug -q`
- Unit tests: `.\gradlew.bat :app:testDebugUnitTest --console=plain -q`
- Instrumented tests: `.\gradlew.bat :app:connectedDebugAndroidTest` (AVD `Medium_Phone_API_37.0`; SDK `D:\Sdk`; AVDs in `D:\Android\avd` via `ANDROID_AVD_HOME`)
- Headless emulator: `D:\Sdk\emulator\emulator.exe -avd Medium_Phone_API_37.0 -no-window -no-audio -no-snapshot-save`; stop with `adb emu kill`
- Flaky network: dependency downloads sometimes fail with TLS `bad_record_mac`; retry with `-Djdk.tls.client.protocols=TLSv1.2`.
- Read only error lines from Gradle output; never read `build/`, `.gradle/`, `.idea/`.

## Testing gotchas (learned the hard way)
- **Espresso on a headless emulator:** run `adb shell input keyevent KEYCODE_WAKEUP` and `adb shell wm dismiss-keyguard` first, and turn animations off (`settings put global window_animation_scale 0`, same for `transition_animation_scale` and `animator_duration_scale`). A System UI "not responding" dialog blocks window focus — dismiss it. "Waited for the root … window focus" means exactly this.
- **Emulator on this low-memory PC:** it starts from a clean disk each time (reinstall both APKs after a restart), and "System UI / Pixel Launcher / Process system isn't responding" dialogs block Espresso. `adb shell settings put global hide_error_dialogs 1` helps for apps but not always for `system`; tap "Wait" (`node ui.js tap:Wait`) until `dumpsys window | grep mCurrentFocus` shows the launcher or the app.
- **Widget on the emulator:** long-press the home screen → Widgets → search "NEXORA" → tap the chevron → `adb shell input draganddrop 540 980 540 1000 2500`. `uiautomator dump` shows the widget rows.
- Use `replaceText`, not `typeText`, in Espresso: the emulator keyboard can double the first letter. Real typing is fine.
- Repository writes finish on a background thread, so UI tests poll (`waitFor` helper in `TaskFlowTest`) instead of asserting immediately.
- **Migration tests** use `SchemaDatabaseFactory` (builds a real old-version DB from the exported JSON, then Room opens it with the migration and validates the schema). Do **not** use `MigrationTestHelper`/`room-testing`: AGP's consistent resolution pins `kotlinx-serialization` to 1.7.3 and it crashes with `AbstractMethodError`.
- `goAsync()` returns null unless the system dispatched the broadcast, so receiver tests send a real broadcast (`ReminderPipelineTest`).
- Screenshots: `adb shell screencap -p /sdcard/x.png` then `adb pull` (PowerShell `>` corrupts binary output).
- Do not write Gradle/TOML files with PowerShell `Set-Content -Encoding utf8`: it adds a BOM and Gradle rejects the file.

## Finance rules (decided in Phase 5)
- Budget alert levels use integer maths: `spent >= limit` → exceeded; `spent*100 >= limit*80` → warning. `budget.lastAlertLevel` de-duplicates: a higher level notifies once; a lower level just resets the remembered level (so deleting an overspend, raising a limit or moving a transaction out of the month re-arms the alert).
- A budget with `categoryId = 0` (`BudgetEntity.OVERALL`) covers all expenses. One budget per category per month.
- Transaction dates cannot be in the future; amounts are > 0 and ≤ 999 999 999,99; the opening balance may be 0 but not negative. Categories in use cannot be deleted (RESTRICT).
- Dashboard "balance" = opening balance + all income − all expenses (not just this month).

## Profile rules
- Onboarding is "done" when the `user_profile` row exists (skipping creates it). UI tests that are not about first launch must call `TestProfile.markOnboarded` or onboarding covers the app.
- Name is optional, whitespace-normalised, max 40 characters. Theme is stored in the profile and mirrored in preferences (`ThemeStore`) so it applies without waiting for the database.
- The week strip lives on the Tasks "Today" tab: `TaskQuery.day` (null = follow today); changing tab resets it.

## Finance+ rules (Phase 14)
- **Accounts**: table `account`; id 1 "Main account" always exists (`isDefault`, cannot be deleted; seeded by the create callback, the 6→7 migration, restore and "Forgot PIN" via `AccountSeed`). **The main account's opening balance still lives in `user_profile.openingBalanceMinor`** (Settings, onboarding and the Finance menu edit it); only the other accounts store theirs in `account`. `observeOpeningBalanceMinor()` is the **total** opening balance, so the Dashboard and the Finance balance (opening + income − expenses) are unchanged and equal the sum of all account balances.
- `transactions.accountId` is `NOT NULL DEFAULT 1` **without a foreign key** (SQLite cannot add a column with a foreign key and a default). Deleting an account is refused while a transaction, transfer or repeat uses it.
- **Transfers** (`transfer` table) change two balances only: never income, expenses, budgets or reports. Two different accounts, amount > 0, date not in the future.
- **Savings goals** (`savings_goal`) are money "put aside", not an account balance. Saved amount never goes below 0; editing a goal never overwrites the saved amount. Monthly amount = remaining ÷ whole months left, rounded up.
- **Repeating transactions** (`recurring_transaction`, types: daily, weekly, monthly): `RecurringWorker` runs at every app start and every 12 hours; each due date (oldest first, at most 60 per run) is posted through `FinanceRepository.saveTransactionBlocking` so budgets are checked, then `nextDate` moves on (monthly keeps the start day, the 31st stays the 31st). Pausing then resuming skips what was missed. The reminder (1/3/7 days before, notification id 3 000 000 + id, channel `bill_reminders`) is sent once per due date (`lastRemindedFor`); changing the date re-arms it.
- **Categories**: built-in ones can be restyled but not deleted; custom ones are deleted only when no transaction, budget or repeat uses them. A category's type never changes. Names are unique per type, ignoring case. Icon and colour keys are in `FinanceUi`.
- **Search**: `TransactionFilter` (every word must match note, category or account name, ignoring accents and case; amount and date ranges are inclusive). While active the list shows matches from **all months**, grouped by day.
- A new table must be in `BackupSnapshot.TABLES`; `account`, `transfer`, `savings_goal` and `recurring_transaction` are. An older backup without `account` gets the main account re-seeded, and its transactions get `accountId = 1` from the column default.

## Habits+ rules (Phase 13)
- **Reminders are a chain, one alarm per habit.** `DefaultHabitRepository` schedules the next due moment (`HabitReminderPlanner.nextReminderAt`: only days the habit is due, strictly after now) whenever a habit is saved, archived or restored, and cancels it on archive/delete. When an alarm fires, `HabitReminderReceiver` re-reads the habit, notifies only if it is active, due today and **not yet done**, then schedules the following one (a minute of margin so an early alarm cannot repeat). A deleted, archived or reminder-less habit ends its chain. `RescheduleRemindersWorker` restarts every chain after boot, update, app start and backup restore.
- Habit alarms use request code `habitId + 1 000 000` and notification id `habitId + 2 000 000` so they never clash with task alarms (`taskId`) or budget notifications (1 000 000 + budget id).
- A check-in has an optional `note` (max 200). `upsertCompletion` REPLACES the row, so `setCompletionCount` copies the old note first; clearing progress (count 0) deletes the row and its note. `setNote` needs an existing check-in.
- Number goals (`targetCount` > 1) already existed since Phase 4; Phase 13 adds press-and-hold on the check button to add several at once (capped at the target). On a simple habit a hold is just a tap.
- Year view: `YearHeatmap.build` gives 53 weeks (Monday first) using the same `HabitStatsCalculator.dayState` as the calendar and streaks.
- **Habits widget**: due-today habits not yet done; the check box adds **one** and never undoes; lock-aware like the tasks widget (locked message only, receiver ignores taps); the action receiver is not exported.
- **Widget layouts may only use classes RemoteViews allows** (no plain `View`; use a `TextView` with a background). This applies to `previewLayout` too. `TaskWidgetTest.everyWidgetLayout_inflatesAsRemoteViews` checks every widget layout.

## Tasks+ rules (Phase 12)
- **Repeating tasks are not a series object.** Completing a repeating task (from the list, the editor or the widget) creates the next task in the same transaction (`DefaultTaskRepository.afterStatusChange`): same fields, next due date, reminder moved by the same offset, checklist copied and reset. The next date is the first one in the pattern after both the old due date and today (`RecurrenceRules.nextAfterCompletion`), so a late task leaves no pile of missed copies. Monthly keeps `recurrenceAnchorDay` (31st stays the 31st after a short month).
- Every copy carries `recurrenceSeries` (uuid of the first one). Only one open task per series is kept (`countOpenInSeries`), and **reopening a completed repeating task deletes the untouched copy its completion made** (`findPristineCopies`), so tick-and-untick never duplicates. Deleting a task deletes only that one: that stops the repeat.
- A repeating task needs a due date (`TaskValidator`); "every N days" takes 2 to 365. Clearing the date in the editor clears the repeat.
- Checklist: table `subtask` (cascade). The list shows "done/total" from `observeSubtaskProgress` (derived, never stored). Saving a task with a list replaces its checklist; `save(task, cb)` leaves it alone.
- Tags: one comma-separated column, max 5 of 20 characters, case-insensitive duplicates. Search ignores accents and case, every word must match, `#tag` looks only at tags (prefix), and a search covers all tasks whatever the tab (cancelled included).
- **Widget**: lists open tasks due today or overdue (`TaskDao.getOpenDueUpTo`, 30 max); the check box sends a broadcast to a **non-exported** receiver. While the **app lock is on the widget shows only a lock message** and the receiver ignores completions. Refreshed by `TodayTasksWidgetProvider.keepUpToDate` (task and lock changes), the date-change broadcasts, and every 30 minutes. Widgets use plain colours (`nx_widget_*`), not theme attributes.

## Backup rules (Phase 11)
- A backup holds all thirteen tables and **never** the app lock (PIN hash, lock settings) or the backup password. It is plain JSON unless the user sets a password (min 8 characters, no recovery).
- Restore is **all or nothing**: the whole file is checked against the real columns first (missing/wrong-typed values = `CORRUPT`), then one transaction deletes and inserts, then `PRAGMA foreign_key_check`; any failure rolls back and the current data stays. Afterwards old alarms are cancelled, new ones set, notifications cleared, the theme applied, and the app restarts.
- A backup from a newer `dbVersion`/`formatVersion` is refused. Missing tables are empty, unknown tables/columns are ignored; empty category tables are re-seeded.
- CSV: separator `;`, UTF-8 with BOM (opens correctly in Excel with a French/Arabic setup), dates `yyyy-MM-dd`, amounts plain decimals, and any text starting with `= + - @` gets a leading apostrophe (spreadsheet formula injection).
- Streams passed to the repository are closed by it. The file picker (`CreateDocument`/`OpenDocument`) cannot be driven by Espresso, so UI tests stop before it; the file logic is tested in `BackupRestoreTest`.

## Security rules (Phase 10)
- The PIN is never stored, only a salted PBKDF2 hash; wrong PINs pause every 5th try (30 s, then doubling to 15 min). A process starts locked when a PIN exists. Fingerprint is a shortcut with no key behind it; the PIN always works.
- `MainActivity` owns the lock: it records background/foreground (not rotations), shows `LockScreenView`, turns Back into "move to back" while locked, sets `FLAG_SECURE` when the lock and "hide content" are on, and `recreate()`s when the lock engages so no dialog stays open above the cover. After "Forgot PIN" it restarts the task.
- Time goes backwards = locked. Use `AppLock.lockNow()` to lock from code.
- No recovery by design: Forgot PIN erases everything (`DataEraser`) and reseeds the default categories.
- Tests: UI tests that are not about the lock leave it off; `LockFlowTest` uses `TestLock` and resets it in `@After`. With the lock on, `FLAG_SECURE` makes `adb screencap` black. PIN checks run PBKDF2 in the background, so UI tests wait for each try's answer before typing the next.

## Repository & docs
- GitHub: `https://github.com/Youssef-Boussaq/NEXORA` (remote `origin`, branch `main`). `README.md` is the public overview — keep its roadmap/test status in sync when a phase finishes.
- UML design: `docs/NEXORA-UML-Diagrams.pdf`; regenerate with `node docs/uml/src/generate-diagrams.js` then `powershell -File docs/uml/src/build-pdf.ps1`. Screenshots: `docs/screenshots/`.

## Project skills (`.claude/skills/`)
Load only what the task needs: `nexora-phase-workflow` (how to run a phase), `nexora-android-conventions`, `nexora-room-database`, `nexora-design-system`, `nexora-notifications`, `nexora-testing`, `nexora-accessibility-review`.

## Roadmap status
- [x] Phase 0 — environment (project folder, git, JDK 21)
- [x] Phase 1 — foundation (deps, core classes, DB v1 with `user_profile`)
- [x] Phase 2 — design system & navigation: theme tokens (light/dark), nav shell, shared components, onboarding, settings
- [x] Phase 3 — Tasks & Daily Planner (3a–3e), DB v2 + migration, reminders, insights, Dashboard task card
- [x] Phase 4 — Habits Tracker (DB v3 + migration, streaks, calendar, stats)
- [x] Phase 5 — Finance Tracker (DB v4 + migration, budgets with 80/100% alerts, reports)
- [x] Phase 6 — Dashboard integration: habits and finance cards, quick actions, productivity score
- [x] Phase 7 — QA: full test run on the emulator, code review fixes (alarms restored on app start and on exact-alarm grant)
- [x] Phase 8 — performance & security: no cloud backup (device transfer only), boot receiver not exported, R8 on all packages (re-test the release build on a device after adding reflection or a library)
- [x] Phase 9 — release preparation: app icon, optional signing from `keystore.properties` (never committed), `docs/RELEASE.md`, `docs/PRIVACY.md`. Not published; the user creates and keeps the signing key
- [x] Phase 14 — Finance+: accounts and transfers, repeating transactions and bills with reminders, savings goals, custom categories, search (DB v7 + migration).
- [x] Phase 13 — Habits+: per-habit reminders, check-in notes, year view, press-and-hold amounts, habits widget (DB v6 + migration).
- [x] Phase 12 — Tasks+: repeating tasks, checklist, tags, search, home-screen widget (DB v5 + migration).
- [x] Phase 11 — backup & export: encrypted/plain JSON backup, restore (all or nothing), CSV export of transactions and tasks.
- [x] Phase 10 — app lock: PIN + fingerprint (Android 10+), auto-lock, hide content, Forgot PIN. Decision: fingerprint uses the platform prompt, no library; no DB change.
- Proposed after v1.0 (not approved): `docs/ROADMAP-v2.md` — 11 backup, 12–14 Tasks/Habits/Finance+, 15 Learning, 16 insights, 17 online account & sync, 18 AI. Decided: login = offline PIN + fingerprint first (Phase 10).

## Approved decisions
minSdk 26 · Java 17 · `activity` instead of `activity-ktx` · exact alarms with inexact fallback for reminders · custom Canvas charts (no chart library) · manual DI · backups: device-to-device only (`res/xml*/backup_rules.xml`, `data_extraction_rules.xml`; Android 8 backs up nothing) · "custom" habit schedule = every N days · productivity = 50% tasks + 50% habits today (if one has nothing planned, the other counts alone; nothing planned = no score) · optional opening balance · Room 2.x.
Task rules: overdue = open task whose due date is before today (date-based, not time-based); cancelled tasks are hidden except in "All" or when filtered for; a reminder is checked for "in the past" only when new or changed.
