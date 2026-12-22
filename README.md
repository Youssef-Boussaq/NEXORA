# NEXORA

**NEXORA** is a native Android app that helps you organise your daily life from one place — your day at a glance, your tasks, your habits and your money. It is **offline-first**: everything is stored on the device, nothing is sent to a server.

> **Status:** Foundation, **Tasks & Daily Planner, Habits Tracker and Finance Tracker are complete and tested**, with a Dashboard that brings them together, first-launch onboarding, settings, light and dark themes, task reminders and budget alerts. Version 1.0 has passed QA and a security review and is ready to be signed and released (see [Roadmap](#roadmap)).

<p align="center">
  <img src="docs/screenshots/01-dashboard.png" width="23%" alt="Dashboard">
  <img src="docs/screenshots/02-tasks-today.png" width="23%" alt="Today's tasks">
  <img src="docs/screenshots/04-tasks-overdue.png" width="23%" alt="Overdue tasks">
  <img src="docs/screenshots/07-insights.png" width="23%" alt="Task insights">
</p>
<p align="center">
  <img src="docs/screenshots/11-habits-list.png" width="23%" alt="Habits">
  <img src="docs/screenshots/12-habit-detail.png" width="23%" alt="Habit detail and streaks">
  <img src="docs/screenshots/16-finance-transactions.png" width="23%" alt="Finance: activity">
  <img src="docs/screenshots/17-finance-budgets.png" width="23%" alt="Finance: budgets">
</p>
<p align="center">
  <img src="docs/screenshots/20-onboarding.png" width="23%" alt="First launch">
  <img src="docs/screenshots/21-dashboard-productivity.png" width="23%" alt="Dashboard with productivity score">
  <img src="docs/screenshots/22-tasks-week-strip.png" width="23%" alt="Tasks week strip">
  <img src="docs/screenshots/23-settings.png" width="23%" alt="Settings">
</p>
<p align="center">
  <img src="docs/screenshots/24-lock-screen.png" width="23%" alt="App lock screen">
  <img src="docs/screenshots/25-security-settings.png" width="23%" alt="Security settings">
  <img src="docs/screenshots/26-backup-and-export.png" width="23%" alt="Backup and export">
  <img src="docs/screenshots/27-backup-password.png" width="23%" alt="Create a password-protected backup">
</p>
<p align="center">
  <img src="docs/screenshots/28-tasks-checklist-repeat.png" width="23%" alt="Tasks with repeat, tags and checklist progress">
  <img src="docs/screenshots/29-tasks-search.png" width="23%" alt="Searching tasks by tag">
  <img src="docs/screenshots/30-task-editor-repeat-checklist-tags.png" width="23%" alt="Task editor: repeat, checklist and tags">
  <img src="docs/screenshots/31-home-screen-widget.png" width="23%" alt="Home-screen widget">
</p>
<p align="center">
  <img src="docs/screenshots/36-finance-accounts.png" width="23%" alt="Accounts and transfers">
  <img src="docs/screenshots/37-finance-goals.png" width="23%" alt="Savings goals">
  <img src="docs/screenshots/38-finance-recurring.png" width="23%" alt="Repeating transactions and bills">
  <img src="docs/screenshots/39-finance-categories.png" width="23%" alt="Custom categories">
</p>
<p align="center">
  <img src="docs/screenshots/35-habits-list-plus.png" width="23%" alt="Habits">
  <img src="docs/screenshots/32-habit-year-notes.png" width="23%" alt="Habit year view and notes">
  <img src="docs/screenshots/33-habit-reminder.png" width="23%" alt="Habit reminder">
  <img src="docs/screenshots/34-habits-widget.png" width="23%" alt="Habits widget">
</p>

---

## Features

| Module | What it does | Status |
|---|---|---|
| **Tasks & Daily Planner** | Create, edit, complete, reopen and delete (with confirmation) tasks with priority (Low → Urgent), category, status, due date, start time and optional reminder. **Today / Upcoming / Overdue / All** views grouped by date, a week strip to look at any day, filters by category and status, sorting by deadline or priority, and an Insights screen (totals, completion rate, last 7 days). | ✅ Done |
| **Tasks+** | **Repeating tasks** (every day, weekdays, every week, every month, every N days: completing one creates the next, and unticking it takes that copy away), a **checklist** inside each task with "2/5" progress in the list, **tags** (`#work`), and **search** across all tasks by words or tag (accents and capitals ignored). | ✅ Done |
| **Habits+** | A **daily reminder** per habit (rings only on due days and not once the habit is done), a **note** on any check-in, a **year view** of the past 53 weeks, **press and hold** to add several at once for habits with a number goal, and a **habits widget** whose check box adds one. | ✅ Done |
| **Finance+** | **Several accounts** (cash, bank, card, savings) with a balance each and a total; **transfers** between them that never count as income or expenses; **repeating transactions and bills** (salary, rent, subscriptions) that are added on their date and can remind you 1, 3 or 7 days before; **savings goals** with a progress ring, target date and the monthly amount needed; **your own categories** with an icon and a colour; **search** by words, amount, date and account across every month. | ✅ Done |
| **Home-screen widgets** | "Today's tasks": open tasks due today or overdue, each with a check box that completes it. While the app lock is on it shows only a lock message. | ✅ Done |
| **Dashboard** | Greets you by name and shows today's productivity score (half tasks, half habits), task summary, habit progress, balance with the month's income and expenses, the next three tasks and quick actions. | ✅ Done |
| **Onboarding & Settings** | Optional name and starting balance on first launch; later change the name, theme (system, light, dark) and opening balance, and open notification settings. | ✅ Done |
| **App lock** | Protect NEXORA with a 4 to 6 digit PIN (stored only as a salted hash) and, on Android 10+, your fingerprint. Locks when the app opens and after the time you choose (immediately, 1, 5 or 15 minutes), pauses after repeated wrong PINs, hides the app in recent apps and blocks screenshots. A forgotten PIN cannot be recovered: "Forgot PIN" erases all data on the phone. | ✅ Done |
| **Backup & export** | Save all your data to a file you choose (optionally protected by a password: AES-256), restore it later (all or nothing, with a confirmation that shows what the backup contains), and export transactions and tasks to CSV for Excel or Google Sheets. Works through Android's file picker, so there is no extra permission and nothing is uploaded. | ✅ Done |
| **Habits Tracker** | Daily, weekday-based or every-N-days habits with optional daily targets (e.g. 8 glasses). One-tap completion with undo, weekly dots, a month calendar with per-day editing, current and best streaks, 30-day and monthly completion rates, archive (history kept) and delete (with confirmation). A streak counts only the days a habit is due, and today never breaks it while pending. | ✅ Done |
| **Finance Tracker** | Manual income and expense tracking in **MAD (Moroccan Dirham)**: balance with an optional opening balance, month navigation, transactions grouped by day, 13 default categories, monthly overall and per-category budgets with 80% and 100% alerts (each raised once, as a notification), and reports (6-month income/expense chart, expenses by category). Amounts are exact integers (centimes) — never floating point. | ✅ Done |

Budget alerts fire once when spending reaches 80% and once when it passes 100% of a budget; they fire again only if spending later falls back below and rises again. Reminders use exact alarms when the user allows them (otherwise a short window), survive reboots and app updates, and never fire for tasks that are already completed or deleted. Light and dark themes follow the system setting.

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
├── NexoraApp.java            Application: notification channels, AppContainer, saved theme
├── MainActivity.java         Single activity: navigation host + bottom bar
├── di/                       AppContainer (manual DI), ViewModelFactory
├── core/
│   ├── common/               Result, ResultCallback, Event
│   ├── concurrency/          AppExecutors
│   ├── database/             NexoraDatabase (v4), Migrations
│   ├── money/                Money, CurrencyCode, MoneyParser, MoneyFormatter
│   ├── notification/         Channels, alarm scheduler, receivers, budget notifications
│   ├── time/                 Clock, TodayLiveData, DateFormats
│   ├── ui/                   ThemeStore, chip helpers and shared custom views
│   └── work/                 RescheduleRemindersWorker
└── feature/
    ├── tasks/                data (Room) · domain (rules, repeats, tags, search) · ui · widget
    ├── habits/               data · domain (schedules, streaks, reminders, year grid) · ui · widget
    ├── finance/              data · domain (balances, budgets, goals, repeats, search) · ui
    ├── dashboard/            domain (productivity score) · ui
    ├── backup/               data (generic table backup/restore) · domain (format, encryption, CSV) · ui
    ├── security/             data · domain (PIN rules, lock state) · ui (lock screen, settings)
    └── settings/             data · domain · ui (onboarding, settings)
app/schemas/                  Exported Room schemas (used by migration tests)
docs/                         UML, screenshots, release guide, privacy policy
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
- **533 unit tests** — money arithmetic and parsing, clock and midnight rollover, task rules, habit schedules and streaks (including edge cases), finance maths (balance, periods, budgets, alert levels, reports, balance per account, goal progress, repeat planning and catch-up, search filter), validators, list building, statistics, reminder planning, ViewModels and repositories with fakes (including repeating tasks and their undo, tags, search, habit reminder planning, the year grid, budget-alert de-duplication, PIN rules, the wrong-PIN pauses, the auto-lock, the JSON reader, the backup format, encryption and CSV)
- **150 instrumented tests** on an API 37 emulator — Room DAOs and constraints, every migration (1→2, 2→3, 3→4, 4→5, 5→6, 6→7 and the full chain) on real databases, the reminder chain (alarm → notification → restore after reboot), the budget-alert chain (80% warning replaced by a 100% alert) and UI flows for onboarding, settings, the app lock (PIN pad, wrong PINs, pauses, setting it up, turning it off, Forgot PIN), backup and restore on the real database (plain, password-protected, damaged files that must change nothing, CSV), repeating tasks, checklist, tags, search and the home-screen widget, habit reminders, notes, the year view and the habits widget, Tasks, Habits and Finance (add, edit, complete/undo, delete with confirmation, validation, budgets, reports, month navigation), and Finance+ (accounts and transfers, goals, categories, repeating bills posted and reminded exactly once, search)
- Lint: 0 errors; the release build (R8 on all code, about 2.7 MB) was smoke-tested on the emulator, including reminders restored after a reboot

## Roadmap

| Phase | Scope | Status |
|---|---|---|
| 0 | Environment, repository, build verification | ✅ Done |
| 1 | Foundation: dependencies, core classes, Room database, tests | ✅ Done |
| 2 | Design system, navigation, onboarding and settings | ✅ Done |
| 3 | Tasks & Daily Planner, reminders, insights | ✅ Done |
| 4 | Habits Tracker, streaks | ✅ Done |
| 5 | Finance Tracker, budgets, budget alerts, reports | ✅ Done |
| 6 | Dashboard integration (habits, finance, productivity, quick actions) | ✅ Done |
| 7 | Testing & quality assurance | ✅ Done |
| 8 | Performance & security review | ✅ Done |
| 9 | Release preparation (not published; needs a signing key) | ✅ Done |
| 10 | App lock: PIN, fingerprint, auto-lock, Forgot PIN | ✅ Done |
| 11 | Backup, restore and CSV export | ✅ Done |
| 12 | Tasks+: repeating tasks, checklist, tags, search, home-screen widget | ✅ Done |
| 13 | Habits+: reminders, notes, year view, amounts, habits widget | ✅ Done |
| 14 | Finance+: accounts and transfers, repeating bills, savings goals, custom categories, search | ✅ Done |

Fingerprint unlock needs Android 10 or newer; Android 8 and 9 use the PIN only.

Releasing: see [docs/RELEASE.md](docs/RELEASE.md). Next features: [docs/ROADMAP-v2.md](docs/ROADMAP-v2.md) (proposal).

## Development conventions

- Java only, XML layouts only; no business logic in Activities or Fragments.
- Money is stored as `long` minor units (centimes); dates as epoch days; "today" always comes from the injected `Clock`.
- Every Room schema change after a release needs a version bump, a migration and a migration test.
- Detailed rules live in [`CLAUDE.md`](CLAUDE.md) and [`.claude/skills/`](.claude/skills/).

## Privacy

NEXORA works fully offline. The MVP requests no internet permission and keeps all personal, task, habit and financial data on the device. Nothing goes to cloud backup; Android device-to-device transfer (Android 9+) can copy it to your new phone. See [docs/PRIVACY.md](docs/PRIVACY.md).
