---
name: nexora-notifications
description: Reminders, notifications and background work in NEXORA — task reminder alarms, notification channels, POST_NOTIFICATIONS permission, exact-alarm fallback, boot rescheduling, and WorkManager jobs such as budget alerts. Use when touching reminders, notifications, receivers, workers, or AndroidManifest permissions in NEXORA.
---

# NEXORA Notifications & Background Work

## Status
Implemented and tested (Phase 3): channel `task_reminders`, `ReminderScheduler` + `AlarmReminderScheduler` (exact alarm, 10-minute window fallback), `TaskReminderReceiver` (re-reads the task, silent for completed/deleted), `BootReceiver` → `RescheduleRemindersWorker`, `NotificationHelper`, `ReminderPermissions`, permission request when the reminder switch is turned on, notification tap → task editor. `DefaultTaskRepository` keeps alarms in sync on save, status change and delete.
Implemented and tested (Phase 5): channel `budget_alerts`, `BudgetNotifications` (implements `BudgetAlertNotifier`, id = 1 000 000 + budgetId so a 100% alert replaces the 80% one), alert evaluation inside `DefaultFinanceRepository.checkBudgets` after every transaction/budget write, permission requested when a budget is saved, notification tap → Finance tab. No periodic `BudgetCheckWorker`: spending only changes when the user edits data, so evaluating on write is exact and cheaper.

## Channels (created in `NexoraApp.onCreate`, idempotent)
| ID | Name | Importance | Used for |
|---|---|---|---|
| `task_reminders` | Task reminders | HIGH | Task reminder at a set time |
| `budget_alerts` | Budget alerts | DEFAULT | 80% / 100% budget warnings |
(Add `habit_reminders` only when habit reminders are approved.)

## Task reminders — exact time matters
- Use `AlarmManager.setExactAndAllowWhileIdle(RTC_WAKEUP, reminderAt, pendingIntent)` when `canScheduleExactAlarms()` (API 31+) is true.
- Otherwise fall back to `setWindow(…, 10 min)` and tell the user in settings that reminders may be slightly late, with a button to the exact-alarm settings screen (`ACTION_REQUEST_SCHEDULE_EXACT_ALARM`).
- Manifest: `SCHEDULE_EXACT_ALARM` (not `USE_EXACT_ALARM` — Play restricts that to alarm/calendar apps), `RECEIVE_BOOT_COMPLETED`, `POST_NOTIFICATIONS`.
- `ReminderScheduler` (core/notification) is the **only** class that talks to AlarmManager: `schedule(task)`, `cancel(taskId)`, `rescheduleAll()`.
- PendingIntent: request code = task id, `FLAG_IMMUTABLE | FLAG_UPDATE_CURRENT`, explicit intent to `TaskReminderReceiver` (`exported=false`).
- Repository calls the scheduler after insert/update/delete/complete (cancel when completed/cancelled/deleted or reminder cleared).
- `BootReceiver` (exported, `BOOT_COMPLETED` + `MY_PACKAGE_REPLACED`) enqueues `RescheduleRemindersWorker` (one-time) — no DB work inside `onReceive`.
- Receiver re-reads the task before posting (it may have been completed/deleted since scheduling).
- Notification tap opens the task editor via deep link / PendingIntent to MainActivity with task id extra. Optional action: "Mark done".

## POST_NOTIFICATIONS (API 33+)
- Request **in context**: the first time the user enables a reminder or budget alerts — never at app start.
- Show a short rationale if `shouldShowRequestPermissionRationale` is true.
- If denied: keep the reminder saved, show inline hint "Notifications are off" with a link to app settings. Never crash or silently drop data.
- Always check `NotificationManagerCompat.areNotificationsEnabled()` before posting.

## WorkManager jobs
| Worker | Type | Purpose |
|---|---|---|
| `BudgetCheckWorker` | Periodic, 24 h, unique `budget_check` (KEEP) | Evaluate current-month budgets, post alert when level rises |
| `RescheduleRemindersWorker` | One-time, unique `reschedule_reminders` (REPLACE) | After boot/update/timezone change |
Budget evaluation also runs right after any expense insert/edit (repository → `BudgetEvaluator`), with `budget.lastAlertLevel` preventing duplicate alerts. Workers get dependencies from `AppContainer` via `((NexoraApp) getApplicationContext())`.

Do **not** use WorkManager for exact-time reminders (it is deferrable). Do not add a foreground service.

## Testing
- Unit-test `BudgetEvaluator` and reminder-time computation with `FakeClock`.
- Worker tests: `androidx.work:work-testing` (`TestListenableWorkerBuilder`).
- Manual checklist: reminder fires with screen off (Doze: `adb shell dumpsys deviceidle force-idle`), after reboot, with permission denied, after timezone change.
