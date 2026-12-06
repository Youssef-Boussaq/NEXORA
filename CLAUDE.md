# NEXORA

Offline-first Android app for personal life management. MVP modules: Dashboard, Tasks & Daily Planner, Habits Tracker, Finance Tracker (MAD currency). Future (not now): Learning Tracker, AI assistant, cloud sync, backend.

## Hard rules
- **Java only, XML Views only.** No Kotlin sources, no Compose, no `-ktx` artifacts. `android.builtInKotlin=false` in `gradle.properties` (AGP prints a deprecation warning; the option is removed in AGP 10 — revisit then).
- MVVM + Repository + Room. No business logic or DB access in Activities/Fragments.
- Money = `long` minor units (centimes) via `core/money/Money`. Never float/double.
- "Now"/"today" only from the injected `Clock` / `TodayLiveData` — never `System.currentTimeMillis()` or `LocalDate.now()` in app logic.
- No new dependency without a stated reason. No `INTERNET` permission in the MVP.
- Every Room schema change: bump version, add a `Migration` (SQL copied from the exported `app/schemas/.../N.json`), add a migration test.

## Stack
AGP 9.5.2 · Gradle 9.6.0 · compileSdk/targetSdk 37 · minSdk 26 · Java 17 source level (built with JDK 21) · Material 3 · Room 2.8 (javac annotation processor + Room Gradle plugin, schemas in `app/schemas/`) · Lifecycle 2.11 · Navigation 2.10 · WorkManager 2.12 · ViewBinding on. Versions live in `gradle/libs.versions.toml`.

## Layout (`app/src/main/java/com/nexora/app`)
- `NexoraApp` — Application; creates notification channels and `di/AppContainer` (manual DI: Clock, AppExecutors, NexoraDatabase, TodayLiveData, ReminderScheduler, TaskRepository). Access via `NexoraApp.container(context)`. `di/ViewModelFactory` builds every ViewModel.
- `MainActivity` — single activity: NavHost + bottom nav (Dashboard, Tasks, Habits, Finance); opens the task editor from a reminder notification (`EXTRA_TASK_ID`).
- `core/` — `time` (Clock, DeviceClock, TodayLiveData, DateFormats), `money`, `concurrency` (AppExecutors), `common` (Result, ResultCallback, Event), `database` (NexoraDatabase v2, Migrations), `notification` (channels, AlarmReminderScheduler, receivers, permissions), `work` (RescheduleRemindersWorker), `ui` (ChipUtils, ComingSoonFragment, `components/`: EmptyStateView, StatTileView, BarChartView).
- `feature/tasks/{data,domain,ui}` — **done**: entities, DAOs, repository; rules, validator, list builder, stats, reminder planner; planner, filter sheet, editor, insights. `feature/dashboard/ui` — tasks card only so far. `feature/settings/data` — user profile row (no UI yet). `habits`, `finance` — not started.
- `domain` has no `android.*` imports. Features never import another feature's `ui` (the Dashboard may use `TaskUi` helpers and Tasks domain classes).
- Room entities use public fields (Room convention); other classes prefer final fields + constructor injection.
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
- Use `replaceText`, not `typeText`, in Espresso: the emulator keyboard can double the first letter. Real typing is fine.
- Repository writes finish on a background thread, so UI tests poll (`waitFor` helper in `TaskFlowTest`) instead of asserting immediately.
- **Migration tests** use `SchemaDatabaseFactory` (builds a real old-version DB from the exported JSON, then Room opens it with the migration and validates the schema). Do **not** use `MigrationTestHelper`/`room-testing`: AGP's consistent resolution pins `kotlinx-serialization` to 1.7.3 and it crashes with `AbstractMethodError`.
- `goAsync()` returns null unless the system dispatched the broadcast, so receiver tests send a real broadcast (`ReminderPipelineTest`).
- Screenshots: `adb shell screencap -p /sdcard/x.png` then `adb pull` (PowerShell `>` corrupts binary output).
- Do not write Gradle/TOML files with PowerShell `Set-Content -Encoding utf8`: it adds a BOM and Gradle rejects the file.

## Repository & docs
- GitHub: `https://github.com/Youssef-Boussaq/NEXORA` (remote `origin`, branch `main`). `README.md` is the public overview — keep its roadmap/test status in sync when a phase finishes.
- UML design: `docs/NEXORA-UML-Diagrams.pdf`; regenerate with `node docs/uml/src/generate-diagrams.js` then `powershell -File docs/uml/src/build-pdf.ps1`. Screenshots: `docs/screenshots/`.

## Project skills (`.claude/skills/`)
Load only what the task needs: `nexora-phase-workflow` (how to run a phase), `nexora-android-conventions`, `nexora-room-database`, `nexora-design-system`, `nexora-notifications`, `nexora-testing`, `nexora-accessibility-review`.

## Roadmap status
- [x] Phase 0 — environment (project folder, git, JDK 21)
- [x] Phase 1 — foundation (deps, core classes, DB v1 with `user_profile`)
- [~] Phase 2 — design system & navigation: **done** theme tokens (light/dark), nav shell, EmptyState/StatTile/BarChart, chip helpers. **Left:** onboarding (ask the user's name for the Dashboard greeting), settings screen, week strip, progress ring, amount text view.
- [x] Phase 3 — Tasks & Daily Planner (3a–3e), DB v2 + migration, reminders, insights, Dashboard task card
- [ ] 4 — Habits · [ ] 5 — Finance · [ ] 6 — Dashboard integration (habits/finance cards, productivity, quick actions) · [ ] 7 — QA · [ ] 8 — Perf/security · [ ] 9 — Release

## Approved decisions
minSdk 26 · Java 17 · `activity` instead of `activity-ktx` · exact alarms with inexact fallback for reminders · custom Canvas charts (no chart library) · manual DI · backups: device-to-device only (configure in Phase 8) · "custom" habit schedule = every N days · productivity = 50% tasks + 50% habits today · optional opening balance · Room 2.x.
Task rules: overdue = open task whose due date is before today (date-based, not time-based); cancelled tasks are hidden except in "All" or when filtered for; a reminder is checked for "in the past" only when new or changed.
