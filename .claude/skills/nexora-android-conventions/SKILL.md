---
name: nexora-android-conventions
description: Architecture and coding rules for the NEXORA Android app (Java, XML Views, MVVM, Room, Repository). Use before writing or changing any Java class, package, ViewModel, repository, fragment, Gradle dependency, or when adding a new feature/module to NEXORA.
---

# NEXORA Android Conventions

## Hard constraints (never break)
- **Java only.** No Kotlin files, no Kotlin-only libraries (`-ktx` artifacts), no Jetpack Compose.
- **XML Views only** with Material Components 3 (`com.google.android.material`).
- **MVVM + Repository.** No business logic or database access in Activities/Fragments.
- **Room** is the only persistence for domain data. SharedPreferences only for trivial UI flags.
- Avoid new dependencies. Any new library needs a one-line justification in the commit message.
- Offline-first: no `INTERNET` permission in the MVP.

## Package layout (`com.nexora.app`)
```
NexoraApp            Application: builds AppContainer, creates notification channels
MainActivity         Single activity: NavHostFragment + BottomNavigationView
di/AppContainer      Manual DI: database, repositories, executors, Clock (no Hilt)
core/database        NexoraDatabase, Converters, Migrations, seed callback
core/time            Clock interface, SystemClock impl, TodayLiveData, DateFormats
core/money           Money (long minor units), MoneyParser, MoneyFormatter, CurrencyCode
core/concurrency     AppExecutors (single-thread diskIO executor)
core/notification    Channels, NotificationHelper, ReminderScheduler
core/work            Workers + BootReceiver
core/common          Result<T>, Event<T>, ValidationResult
core/ui              components/ (custom views), adapters, view helpers
feature/<name>/data    Entity, Dao, Repository (interface) + DefaultRepository
feature/<name>/domain  Pure Java rules/calculators/validators (NO android.* imports)
feature/<name>/ui      Fragments, ViewModels, UiState, adapters
```
Features: `dashboard`, `tasks`, `habits`, `finance`, `settings`. A feature may depend on `core` and on another feature's **repository interface or domain class** only — never on another feature's `ui` package.

## Layer responsibilities
| Layer | Does | Never does |
|---|---|---|
| Fragment | Inflate ViewBinding, observe `UiState` with `getViewLifecycleOwner()`, forward user intents to ViewModel | Queries, calculations, validation, formatting money |
| ViewModel | Hold `LiveData<UiState>` + `LiveData<Event<…>>`, call repositories/domain, map to UI models | Hold `Context`/View references, touch Room directly |
| Domain | Pure rules: streaks, overdue, budgets, validation, productivity | Android APIs, I/O, `System.currentTimeMillis()` (use `Clock`) |
| Repository | Expose DAO `LiveData` reads; run writes on `AppExecutors.diskIO()`; return `Result<T>` via callback/LiveData | UI logic |
| DAO | SQL, aggregates (`COUNT`, `SUM(CASE…)`) returning small POJOs | Business rules beyond filtering |

## State pattern
- One immutable `XxxUiState` class per screen (final fields, built via constructor or small builder).
- ViewModel exposes `LiveData<XxxUiState> getState()` and `LiveData<Event<UiEffect>> getEffects()` for one-shot actions (snackbar, navigate, close).
- Combine sources with `MediatorLiveData`; transform with `Transformations.map/switchMap`.
- ViewModels are created through a `ViewModelProvider.Factory` that pulls dependencies from `AppContainer`.

## Data conventions
- Money: `long amountMinor` (centimes) + `String currency` (default `"MAD"`). Parse/format with `BigDecimal` in `core/money`. **Never `float`/`double` for money.**
- Dates: `int` epochDay (`LocalDate.toEpochDay()`); times: `int` minutes of day; instants: `long` epoch millis.
- Enums stored as their `name()` via TypeConverters.
- Every syncable entity has `String uuid` (unique), `long createdAt`, `long updatedAt`.
- "Today" always comes from the injected `Clock` / `TodayLiveData` (handles midnight rollover).

## Java style
- Java 17 language level (switch expressions, `var` in locals OK; records only for simple value types).
- `final` fields by default; constructor injection; no static mutable state except `AppContainer` holder.
- Class names: `TaskEntity`, `TaskDao`, `TaskRepository`, `DefaultTaskRepository`, `TasksViewModel`, `TasksUiState`, `TaskListAdapter`, `TasksFragment`.
- Layout names: `fragment_tasks.xml`, `item_task.xml`, `view_stat_tile.xml`, `sheet_add_transaction.xml`, `dialog_*.xml`.
- IDs in snake_case (`@+id/task_title`); ViewBinding is enabled — do not use `findViewById`.
- All user-visible text in `strings.xml` (plurals in `plurals`), never hard-coded.

## Adding a new feature (checklist)
1. Entity + DAO in `feature/x/data`, register in `NexoraDatabase` (bump version + Migration if schema exists in a release).
2. Repository interface + Default impl, wire in `AppContainer`.
3. Domain rules + unit tests (see `nexora-testing`).
4. ViewModel + UiState + Factory.
5. Fragment + layouts using design-system components (see `nexora-design-system`).
6. Nav graph destination; strings; accessibility pass (see `nexora-accessibility-review`).
7. Build + tests green, then commit.

## Build commands (Windows, from project root)
- `./gradlew :app:assembleDebug -q`
- `./gradlew :app:testDebugUnitTest --console=plain`
- `./gradlew :app:connectedDebugAndroidTest` (needs emulator/device)
Read only error lines from build output. Never read `build/` or `.gradle/` directories.

## Decisions
Approved: minSdk 26, Java 17, manual DI, custom Canvas charts, Room 2.x (full list in `CLAUDE.md`). If a decision changes, update this file and `CLAUDE.md` first.
Room entities are the one exception to "final fields": they use public mutable fields (Room convention).
