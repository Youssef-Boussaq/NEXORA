# NEXORA

**NEXORA** is a native Android app that helps you organise your daily life from one place — your day at a glance, your tasks, your habits and your money. It is **offline-first**: everything is stored on the device, nothing is sent to a server.

> **Status:** Foundation and **Tasks & Daily Planner are complete and tested**, with a Dashboard task summary, light and dark themes, and task reminders. Habits and Finance are built next (see [Roadmap](#roadmap)).

<p align="center">
  <img src="docs/screenshots/01-dashboard.png" width="23%" alt="Dashboard">
  <img src="docs/screenshots/02-tasks-today.png" width="23%" alt="Today's tasks">
  <img src="docs/screenshots/04-tasks-overdue.png" width="23%" alt="Overdue tasks">
  <img src="docs/screenshots/07-insights.png" width="23%" alt="Task insights">
</p>

---

## Features

| Module | What it does | Status |
|---|---|---|
| **Tasks & Daily Planner** | Create, edit, complete, reopen and delete (with confirmation) tasks with priority (Low → Urgent), category, status, due date, start time and optional reminder. **Today / Upcoming / Overdue / All** views grouped by date, filters by category and status, sorting by deadline or priority, and an Insights screen (totals, completion rate, last 7 days). | ✅ Done |
| **Dashboard** | Welcome screen with today's task summary (total, completed, pending, overdue), progress and the next three tasks. Updates automatically when tasks change. Habit and finance cards arrive with those modules. | 🟡 Tasks part |
| **Habits Tracker** | Daily, weekday-based or every-N-days habits with optional daily targets. One-tap completion with undo, weekly calendar, monthly progress, current and best streaks. | ⏳ Planned |
| **Finance Tracker** | Manual income and expense tracking in **MAD (Moroccan Dirham)**, monthly and per-category budgets with alerts, balance, savings and reports. Amounts use exact integer arithmetic — never floating point. | ⏳ Planned |

Reminders use exact alarms when the user allows them (otherwise a short window), survive reboots and app updates, and never fire for tasks that are already completed or deleted. Light and dark themes follow the system setting.

Planned after the MVP: Learning Tracker, AI assistant, cloud sync and multi-device support.

## Tech stack

| | |
|---|---|
| Language | **Java 17** (no Kotlin) |
| UI | **XML Views** + Material Design 3 (no Jetpack Compose) |
| Architecture | MVVM + Repository pattern, single-activity navigation |
| Persistence | Room (SQLite), exported schemas and tested migrations |
| Background work | AlarmManager (reminders) + WorkManager (restore after reboot) |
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
- **`core/`** holds shared infrastructure: database, an injectable `Clock` and a `TodayLiveData` that rolls over at midnight, exact `Money` handling, executors, notifications and reusable UI components.
- The **Dashboard reuses** the Tasks rules and calculators — the numbers on the Dashboard and in Tasks can never disagree.
- **Manual dependency injection** through `AppContainer`; no DI framework.

The full design — use cases, package, class, database, sequence, state and activity diagrams with explanations — is in **[docs/NEXORA-UML-Diagrams.pdf](docs/NEXORA-UML-Diagrams.pdf)**.

## Project structure

```
app/src/main/java/com/nexora/app/
├── NexoraApp.java            Application: notification channels, AppContainer
├── MainActivity.java         Single activity: navigation host + bottom bar
├── di/                       AppContainer (manual DI), ViewModelFactory
├── core/
│   ├── common/               Result, ResultCallback, Event
│   ├── concurrency/          AppExecutors
│   ├── database/             NexoraDatabase (v2), Migrations
│   ├── money/                Money, CurrencyCode, MoneyParser, MoneyFormatter
│   ├── notification/         Channels, alarm scheduler, reminder and boot receivers
│   ├── time/                 Clock, TodayLiveData, DateFormats
│   ├── ui/                   Shared views: EmptyState, StatTile, BarChart, chip helpers
│   └── work/                 RescheduleRemindersWorker
└── feature/
    ├── tasks/                data (Room) · domain (rules, validation, stats) · ui
    ├── dashboard/ui/         Dashboard
    └── settings/data/        User profile row
app/schemas/                  Exported Room schemas (used by migration tests)
docs/                         UML diagrams (PDF, PNG, SVG, generator) and screenshots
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

# Unit tests (domain rules, ViewModels, repository)
./gradlew :app:testDebugUnitTest

# Instrumented tests — needs a running emulator or device with animations turned off
./gradlew :app:connectedDebugAndroidTest
```

On Windows use `gradlew.bat` instead of `./gradlew`.

### Current test status
- **113 unit tests** — money arithmetic and parsing, clock and midnight rollover, task rules (overdue, status changes), validation, list building (tabs, filters, sorting, grouping), statistics, reminder planning, ViewModels and repository behaviour
- **25 instrumented tests** on an API 37 emulator — Room DAOs and constraints, the v1 → v2 migration on a real database, the reminder chain (alarm → notification → restore after reboot) and UI flows (add, complete, reopen, delete with confirmation, validation, overdue view, Dashboard)
- Lint: 0 errors; release build with R8 shrinking succeeds

## Roadmap

| Phase | Scope | Status |
|---|---|---|
| 0 | Environment, repository, build verification | ✅ Done |
| 1 | Foundation: dependencies, core classes, Room database, tests | ✅ Done |
| 2 | Design system and navigation shell | 🟡 Theme, navigation and components done; onboarding (user name) and settings screen remaining |
| 3 | Tasks & Daily Planner, reminders, insights | ✅ Done |
| 4 | Habits Tracker, streaks | ⏳ Next |
| 5 | Finance Tracker, budgets, reports | Planned |
| 6 | Dashboard integration (habits, finance, productivity, quick actions) | Planned |
| 7 | Testing & quality assurance | Planned |
| 8 | Performance & security review | Planned |
| 9 | Release preparation | Planned |

## Development conventions

- Java only, XML layouts only; no business logic in Activities or Fragments.
- Money is stored as `long` minor units (centimes); dates as epoch days; "today" always comes from the injected `Clock`.
- Every Room schema change after a release needs a version bump, a migration and a migration test.
- Detailed rules live in [`CLAUDE.md`](CLAUDE.md) and [`.claude/skills/`](.claude/skills/).

## Privacy

NEXORA works fully offline. The MVP requests no internet permission and keeps all personal, task and (later) habit and financial data on the device.
