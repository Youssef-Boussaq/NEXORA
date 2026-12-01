# NEXORA

**NEXORA** is a native Android app that helps you organise your daily life from one place — your day at a glance, your tasks, your habits and your money. It is **offline-first**: everything is stored on the device, nothing is sent to a server.

> **Status:** Phase 1 (foundation) complete — the core architecture, database and shared building blocks are in place and tested. The four feature modules are built next (see [Roadmap](#roadmap)).

---

## Features (MVP)

| Module | What it does |
|---|---|
| **Dashboard** | Today's overview: task and habit progress, finance summary, upcoming tasks, productivity indicator and quick actions. Updates automatically when data changes. |
| **Tasks & Daily Planner** | Create, edit, complete and reopen tasks with priority (Low → Urgent), category, status, due date, start time and reminders. Today / upcoming / overdue views, filters, sorting and weekly statistics. |
| **Habits Tracker** | Daily, weekday-based or every-N-days habits with optional daily targets. One-tap completion with undo, weekly calendar, monthly progress, current and best streaks. |
| **Finance Tracker** | Manual income and expense tracking in **MAD (Moroccan Dirham)**, monthly and per-category budgets with alerts, balance, savings and reports. Amounts use exact integer arithmetic — never floating point. |

Planned after the MVP: Learning Tracker, AI assistant, cloud sync and multi-device support.

## Tech stack

| | |
|---|---|
| Language | **Java 17** (no Kotlin) |
| UI | **XML Views** + Material Design 3 (no Jetpack Compose) |
| Architecture | MVVM + Repository pattern, single-activity navigation |
| Persistence | Room (SQLite), exported schemas and versioned migrations |
| Background work | WorkManager + AlarmManager (exact reminders with fallback) |
| Testing | JUnit 4, AndroidX Test, Espresso |
| Build | Android Gradle Plugin 9.5, Gradle 9.6, compileSdk / targetSdk 37, minSdk 26 |

## Architecture

```
UI (Fragment + XML)  ──observes──▶  ViewModel (LiveData UiState)
                                        │
                     Domain rules (pure Java, unit-tested)
                                        │
                     Repository  ──▶  Room DAO  ──▶  SQLite
```

- **Feature packages** (`feature/tasks`, `habits`, `finance`, `dashboard`, `settings`) each split into `ui`, `domain` and `data`.
- **`core/`** holds shared infrastructure: database, an injectable `Clock` and a `TodayLiveData` that rolls over at midnight, exact `Money` handling, executors and common result types.
- The **Dashboard reuses** the other modules' repositories and rules — no duplicated business logic.
- **Manual dependency injection** through `AppContainer`; no DI framework.

The full design — use cases, package, class, database, sequence, state and activity diagrams with explanations — is in **[docs/NEXORA-UML-Diagrams.pdf](docs/NEXORA-UML-Diagrams.pdf)**.

## Project structure

```
app/src/main/java/com/nexora/app/
├── NexoraApp.java            Application; creates the AppContainer
├── MainActivity.java
├── di/                       AppContainer (manual DI)
├── core/
│   ├── common/               Result, Event
│   ├── concurrency/          AppExecutors
│   ├── database/             NexoraDatabase (Room)
│   ├── money/                Money, CurrencyCode, MoneyParser, MoneyFormatter
│   └── time/                 Clock, DeviceClock, TodayLiveData
└── feature/
    └── settings/data/        UserProfileEntity, UserProfileDao
app/schemas/                  Exported Room schemas (used by migration tests)
docs/                         UML diagrams (PDF, PNG, SVG and generator)
.claude/skills/               Project conventions for AI-assisted development
```

## Getting started

### Requirements
- **JDK 21** (e.g. Eclipse Temurin) — set `JAVA_HOME`
- **Android SDK** with platform **API 37** and build-tools 37
- Android Studio (latest) or the command line

### Setup
1. Clone the repository:
   ```bash
   git clone https://github.com/Youssef-Boussaq/NEXORA.git
   ```
2. Create `local.properties` in the project root (it is not committed) pointing to your SDK:
   ```properties
   sdk.dir=C\:\\path\\to\\Android\\Sdk
   ```
   Android Studio creates this file automatically when you open the project.
3. Open the project in Android Studio and let Gradle sync, or build from the command line.

### Build and test

```bash
# Debug APK  →  app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleDebug

# Unit tests (domain and core logic)
./gradlew :app:testDebugUnitTest

# Instrumented tests (Room DAO) — needs a running emulator or device
./gradlew :app:connectedDebugAndroidTest
```

On Windows use `gradlew.bat` instead of `./gradlew`.

### Current test status
- 25 unit tests — Money arithmetic, parsing and formatting, Clock and date rollover, Event/Result
- 2 instrumented tests — Room `UserProfileDao` on an API 37 emulator

## Roadmap

| Phase | Scope | Status |
|---|---|---|
| 0 | Environment, repository, build verification | ✅ Done |
| 1 | Foundation: dependencies, core classes, Room database v1, tests | ✅ Done |
| 2 | Design system (Material 3 tokens, components) and navigation shell | ⏳ Next |
| 3 | Tasks & Daily Planner, reminders | Planned |
| 4 | Habits Tracker, streaks | Planned |
| 5 | Finance Tracker, budgets, reports | Planned |
| 6 | Dashboard integration | Planned |
| 7 | Testing & quality assurance | Planned |
| 8 | Performance & security review | Planned |
| 9 | Release preparation | Planned |

## Development conventions

- Java only, XML layouts only; no business logic in Activities or Fragments.
- Money is stored as `long` minor units (centimes); dates as epoch days; "today" always comes from the injected `Clock`.
- Every Room schema change after a release needs a version bump, a migration and a migration test.
- Detailed rules live in [`CLAUDE.md`](CLAUDE.md) and [`.claude/skills/`](.claude/skills/).

## Privacy

NEXORA works fully offline. The MVP requests no internet permission and keeps all personal, habit and financial data on the device.
