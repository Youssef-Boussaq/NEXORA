---
name: nexora-room-database
description: NEXORA Room database schema, entity/DAO/migration rules, money and date storage, and aggregate queries for the Dashboard. Use when creating or changing any Room entity, DAO, TypeConverter, migration, seed data, or SQL query in NEXORA.
---

# NEXORA Room Database

## Setup rules
- Single `NexoraDatabase` (`core/database`), `exportSchema = true`, schemas in `app/schemas/` (committed to git).
- Room **2.x** with Java `annotationProcessor` (verify latest 2.x via context7 before adding; do not use a Kotlin/KSP-only version).
- Never `allowMainThreadQueries()`. Never `fallbackToDestructiveMigration()` in release.
- Current version: **4** (`task_*`, `habit*`, `finance_category`, `transactions`, `budget`, `user_profile`). `Migrations.ALL` must be declared after the individual migrations (static initialisation order).
- Once a version has shipped, every schema change = version bump + `Migration` + migration test.
- Seed default categories in `RoomDatabase.Callback.onCreate`.

## Storage conventions
| Kind | Column type | Java |
|---|---|---|
| Money | INTEGER minor units (centimes) + TEXT currency | `long amountMinor`, `String currency` |
| Date | INTEGER epochDay | `int` (`LocalDate.toEpochDay()`) |
| Time of day | INTEGER minutes | `int` |
| Instant | INTEGER epoch millis | `long` |
| Enum | TEXT `name()` | TypeConverter |
| Weekdays | INTEGER bitmask (Mon=1 … Sun=64) | `int daysOfWeekMask` |
Syncable tables include `uuid TEXT UNIQUE NOT NULL`, `createdAt`, `updatedAt`.

## Schema v1
| Table (class) | Fields | Keys / FKs | Indexes |
|---|---|---|---|
| `user_profile` (UserProfileEntity) | id=1, displayName, defaultCurrency, openingBalanceMinor, themeMode, createdAt | PK id | — |
| `task_category` | id, name, iconKey, colorKey, isDefault, sortOrder | PK id | unique(name) |
| `task` (TaskEntity) | id, uuid, title, description, priority, status, categoryId, dueDate?, startTime?, reminderAt?, completedAt?, createdAt, updatedAt | FK categoryId → task_category RESTRICT | (dueDate), (status,dueDate), (categoryId), unique(uuid) |
| `habit` (HabitEntity) | id, uuid, name, description, category, iconKey, colorKey, frequencyType, daysOfWeekMask, intervalDays, targetCount, targetUnit, startDate, isArchived, archivedAt?, createdAt, updatedAt | PK id | (isArchived), unique(uuid) |
| `habit_completion` | id, habitId, date, count, completedAt | FK habitId → habit CASCADE | **unique(habitId,date)** |
| `finance_category` | id, name, type, iconKey, colorKey, isDefault | PK id | unique(type,name) |
| `transactions` (**FinanceTransaction** — avoid `Transaction` name clash with `@Transaction` and SQL keyword) | id, uuid, type, amountMinor, currency, categoryId, date, note, createdAt, updatedAt | FK categoryId → finance_category RESTRICT | (date), (type,date), (categoryId,date), unique(uuid) |
| `budget` | id, month (yyyymm), categoryId (**0 = overall**, avoids NULL-unique gap), limitMinor, lastAlertLevel | — | unique(month,categoryId) |

Seeds — task categories: Personal, Work, Study, Health, Other. Income: Salary, Freelance, Business, Investments, Other. Expense: Food, Transportation, Shopping, Education, Health, Entertainment, Bills, Other.

## DAO rules
- Reads that the UI observes return `LiveData<…>`; one-shot reads used by workers are synchronous and called off the main thread.
- Tasks: the DAO exposes the full ordered list and the **domain layer** filters, groups and counts it (`TaskListBuilder`, `TaskStatsCalculator`), so the "overdue" rule exists once and Dashboard/Tasks cannot disagree. The `SELECT COUNT(*)` example below is a pattern for data that grows large (Finance), not how Tasks works.
- Finance-style aggregates are computed in SQL and returned as small POJOs (e.g. `MonthFinanceSummary`, `CategoryTotal`), not by loading all rows.
- Migrations: copy the `CREATE TABLE`/`CREATE INDEX` statements from the exported `app/schemas/.../N.json` (replace `${TABLE_NAME}`), call `TaskCategorySeed`-style helpers for seed data, and add a `MigrationTest` case. New databases are seeded in `NexoraDatabase.seedCallback()`.
- Habit completion upsert: `@Insert(onConflict = REPLACE)` keyed on the unique (habitId,date) index, or explicit check inside `@Transaction`.
- Pass "today"/month as query parameters — never use SQLite `date('now')` (breaks testability and timezone handling).

Examples:
```sql
-- Task summary for a day
SELECT COUNT(*) AS total,
       SUM(CASE WHEN status='COMPLETED' THEN 1 ELSE 0 END) AS completed,
       SUM(CASE WHEN status IN ('PENDING','IN_PROGRESS') AND dueDate = :today THEN 1 ELSE 0 END) AS pending,
       SUM(CASE WHEN status IN ('PENDING','IN_PROGRESS') AND dueDate < :today THEN 1 ELSE 0 END) AS overdue
FROM task WHERE dueDate <= :today AND status != 'CANCELLED'

-- Balance (opening balance added in repository)
SELECT COALESCE(SUM(CASE WHEN type='INCOME' THEN amountMinor ELSE -amountMinor END),0) FROM transactions

-- Expenses by category for a month (dates as epochDay range)
SELECT categoryId, SUM(amountMinor) AS total FROM transactions
WHERE type='EXPENSE' AND date BETWEEN :start AND :end GROUP BY categoryId ORDER BY total DESC

-- Habits scheduled on a weekday bit
SELECT * FROM habit WHERE isArchived = 0 AND startDate <= :today
  AND (frequencyType='DAILY' OR (frequencyType='WEEKLY_DAYS' AND (daysOfWeekMask & :dayBit) != 0)
       OR (frequencyType='INTERVAL' AND ((:today - startDate) % intervalDays) = 0))
```
The authoritative "is scheduled" rule lives in `habits/domain/HabitSchedule`; keep SQL and Java versions consistent and covered by tests.

## Validation (in domain validators, before insert/update)
- Task: title 1–100 chars; reminder requires dueDate and must be in the future; `completedAt` only when COMPLETED.
- Habit: name 1–60; WEEKLY_DAYS needs mask ≠ 0; intervalDays ≥ 1; targetCount ≥ 1.
- Completion: date ≥ habit.startDate and ≤ today.
- Transaction: amountMinor > 0 and ≤ 999_999_999_99; category.type == transaction.type.
- Budget: limitMinor > 0; category must be EXPENSE (or 0 for overall).

Derived values (balance, totals, streaks, budget usage) are **never stored** — always computed — so edits/deletes stay consistent. Exception: `budget.lastAlertLevel` (alert de-duplication only).

## Backups (Phase 11)
Backup and restore read and write **every table by name and column**, so most schema changes need no backup code. But: a **new table** goes into `BackupSnapshot.TABLES` (parents before children) and into `BackupRestoreTest.fillSampleData`; a **renamed or removed column** needs an upgrade step for older backup files (keep reading them); bump `NexoraDatabase.VERSION` (the backup records it and refuses newer ones). Nothing about the app lock is ever stored in the database or in a backup.

## Tasks+ (Phase 12, DB v5)
`task` gained `tags`, `recurrenceType`, `recurrenceInterval`, `recurrenceAnchorDay`, `recurrenceSeries` (all NOT NULL with defaults, declared with `@ColumnInfo(defaultValue)` so the ALTER TABLE migration matches); new table `subtask` (cascade on task). Use `TransactionRunner` for repository writes that touch several rows (`TransactionRunner.direct()` in unit tests). Older backups lack the new columns: restore keeps the column default.

## Habits+ (Phase 13, DB v6)
`habit.reminderTime` (nullable minutes since midnight) and `habit_completion.note` (NOT NULL default ''). `upsertCompletion` is `OnConflictStrategy.REPLACE`: any new column on `habit_completion` is wiped by it unless the repository copies it from the existing row first (see `setCompletionCount`).

## Finance+ (Phase 14, DB v7)
New tables `account` (id 1 = main account, seeded by `AccountSeed`), `transfer`, `savings_goal`, `recurring_transaction`; `transactions.accountId INTEGER NOT NULL DEFAULT 1` with no foreign key. The main account's opening balance stays in `user_profile`. All four tables are in `BackupSnapshot.TABLES`; tests that wipe finance data must also delete `transfer`, `savings_goal`, `recurring_transaction` and non-default accounts. Migration 6→7 is tested in `MigrationTest`.
