# NEXORA

Offline-first Android app for personal life management. MVP modules: Dashboard, Tasks & Daily Planner, Habits Tracker, Finance Tracker (MAD currency). Future (not now): Learning Tracker, AI assistant, cloud sync, backend.

## Hard rules
- **Java only, XML Views only.** No Kotlin sources, no Compose, no `-ktx` artifacts. `android.builtInKotlin=false` in `gradle.properties` (AGP prints a deprecation warning; the option is removed in AGP 10 — revisit then).
- MVVM + Repository + Room. No business logic or DB access in Activities/Fragments.
- Money = `long` minor units (centimes) via `core/money/Money`. Never float/double.
- "Now"/"today" only from the injected `Clock` / `TodayLiveData` — never `System.currentTimeMillis()` or `LocalDate.now()` in app logic.
- No new dependency without a stated reason. No `INTERNET` permission in the MVP.

## Stack
AGP 9.5.2 · Gradle 9.6.0 · compileSdk/targetSdk 37 · minSdk 26 · Java 17 source level (built with JDK 21) · Material 3 · Room 2.8 (javac annotation processor + Room Gradle plugin, schemas in `app/schemas/`) · Lifecycle 2.11 · Navigation 2.10 · WorkManager 2.12 · ViewBinding on. Versions live in `gradle/libs.versions.toml`.

## Layout (`app/src/main/java/com/nexora/app`)
- `NexoraApp` — Application; owns `di/AppContainer` (manual DI: Clock, AppExecutors, NexoraDatabase, TodayLiveData). Access via `NexoraApp.container(context)`.
- `core/` — `time` (Clock, DeviceClock, TodayLiveData), `money` (Money, CurrencyCode, MoneyParser, MoneyFormatter), `concurrency` (AppExecutors: single-thread diskIO), `common` (Result, Event), `database` (NexoraDatabase).
- `feature/<name>/{data,domain,ui}` — `dashboard`, `tasks`, `habits`, `finance`, `settings`. `domain` has no `android.*` imports. Features never import another feature's `ui`.
- Room entities use public fields (Room convention); other classes prefer final fields + constructor injection.

## Commands (PowerShell, project root; JAVA_HOME = Temurin JDK 21)
- Build: `.\gradlew.bat :app:assembleDebug -q`
- Unit tests: `.\gradlew.bat :app:testDebugUnitTest --console=plain -q`
- Instrumented tests: `.\gradlew.bat :app:connectedDebugAndroidTest` (AVD `Medium_Phone_API_37.0`; SDK `D:\Sdk`; AVDs in `D:\Android\avd` via `ANDROID_AVD_HOME`)
- Headless emulator: `D:\Sdk\emulator\emulator.exe -avd Medium_Phone_API_37.0 -no-window -no-audio -no-snapshot-save`; stop with `adb emu kill`
- Flaky network: dependency downloads sometimes fail with TLS `bad_record_mac`; retry with `-Djdk.tls.client.protocols=TLSv1.2`.
- Read only error lines from Gradle output; never read `build/`, `.gradle/`, `.idea/`.

## Repository & docs
- GitHub: `https://github.com/Youssef-Boussaq/NEXORA` (remote `origin`, branch `main`). `README.md` is the public overview — keep its roadmap/test status in sync when a phase finishes.
- UML design: `docs/NEXORA-UML-Diagrams.pdf`; regenerate with `node docs/uml/src/generate-diagrams.js` then `powershell -File docs/uml/src/build-pdf.ps1`.

## Project skills (`.claude/skills/`)
Load only what the task needs: `nexora-phase-workflow` (how to run a phase), `nexora-android-conventions`, `nexora-room-database`, `nexora-design-system`, `nexora-notifications`, `nexora-testing`, `nexora-accessibility-review`.

## Roadmap status
- [x] Phase 0 — environment (project folder, git, JDK 21)
- [x] Phase 1 — foundation (deps, core classes, DB v1 with `user_profile`)
- [ ] Phase 2 — design system & navigation shell
- [ ] Phase 3 — Tasks · [ ] 4 — Habits · [ ] 5 — Finance · [ ] 6 — Dashboard · [ ] 7 — QA · [ ] 8 — Perf/security · [ ] 9 — Release

## Approved decisions
minSdk 26 · Java 17 · `activity` instead of `activity-ktx` · exact alarms with inexact fallback for reminders · custom Canvas charts (no chart library) · manual DI · backups: device-to-device only (configure in Phase 8) · "custom" habit schedule = every N days · productivity = 50% tasks + 50% habits today · optional opening balance · Room 2.x.
