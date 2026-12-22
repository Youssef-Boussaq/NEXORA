# NEXORA — Roadmap v2 (after Phases 7–9)

Status: **proposal, not approved yet.** Phases 7 (QA), 8 (performance & security) and 9 (release) come first.
Each phase below follows the same workflow as Phases 0–6: plan, build, unit + instrumented tests, docs and screenshots, then commit.

Guiding rules that stay in force: Java + XML only, MVVM + Room, offline-first, money in centimes, every schema change has a migration and a migration test.
Anything that needs the `INTERNET` permission or a new dependency is marked and needs your approval before it starts.

---

## Phase 10 — Login & app lock (offline) — DONE
The "login" that fits an offline app: only the owner of the phone can open NEXORA.

- Set a 4–6 digit **PIN** in Settings. Stored only as a salted hash (PBKDF2 from `javax.crypto`, no new library), never as plain text.
- **Fingerprint / face unlock** as a shortcut to the PIN. *New dependency: `androidx.biometric` (official AndroidX, needed for one API across Android 8–16).*
- **Lock screen** on app start and after N minutes in the background (Immediately / 1 / 5 / 15 min).
- Wrong-PIN back-off (30 s after 5 tries), "Forgot PIN" = wipe data and start over (no server to recover from — said clearly in the UI).
> Built as planned, with two changes: fingerprint uses the platform prompt (no library, Android 10+), and the lock settings live in a private preferences file, so there was no database change.

- Option to **hide app content** in the recent-apps screen and block screenshots (`FLAG_SECURE`).
- DB change: `user_profile` gets lock settings (v5 + migration). The hash and salt live in the Android Keystore-protected preferences.

## Phase 11 — Backup, restore & export — DONE
- **Export / import a backup file** (JSON, optionally encrypted with a password) through the system file picker — works with Google Drive or USB without the app needing internet.
- **CSV export** of transactions and tasks for Excel.
- Restore checks the backup version and refuses a newer one; older backups are read table by table (see `CLAUDE.md`).

> Built as planned. CSV uses semicolons so Excel opens it correctly with a French or Arabic setup; habits are not exported to CSV (they are in the backup).

## Phase 12 — Tasks+ — DONE
- **Recurring tasks** (daily, weekdays, weekly, monthly, every N days).
- **Subtasks / checklist** inside a task, with progress in the list.
- **Tags** and **search** across all tasks.
- **Home-screen widget**: today's tasks with a check box.

> Built as planned. Repeating tasks create the next copy when completed (see `CLAUDE.md`); the widget is lock-aware (shows only a lock message while the app lock is on); tapping a widget row does nothing, the check box completes it.

## Phase 13 — Habits+ — DONE
- **Reminder per habit** (time of day, on due days only).
- **Measurable habits** ("drink 8 glasses", "read 20 pages") with a target and partial progress.
- Note on a check-in; **year heatmap** on the habit detail.
- Widget: tick today's habits from the home screen.

> Built as planned. "Measurable habits" with a target already existed from Phase 4, so this phase added the missing piece: press and hold to add several at once. Notes are limited to 200 characters; the habits widget adds one per tap and never undoes.

## Phase 14 — Finance+ — DONE
- **Several accounts** (cash, bank, card) with transfers between them; balance per account and total.
- **Recurring transactions & bills** (salary, rent, subscriptions) with a reminder before the due date.
- **Savings goals** with a progress ring and target date.
- Custom categories (icon + colour); search and filter by amount/date.

> Built as planned. Transfers move money between accounts but are never income or expenses (so budgets and reports are unchanged). Savings goals are a separate pot of "money put aside": they do not move any account balance. Repeating transactions are checked at every app start and twice a day; a long absence catches up (up to 60 missed dates); the reminder is sent once per due date.

## Phase 15 — Learning Tracker (module already listed as "future")
- Courses / books / skills with progress, study sessions and notes.
- **Focus timer (Pomodoro)** linked to a task or course; focus minutes feed the productivity score.

## Phase 16 — Insights & motivation
- **Weekly review** screen (Sunday): tasks done, habit rate, money spent vs last week.
- **Achievements / badges** (7-day streak, first budget kept, 100 tasks done).
- Productivity history chart (last 30 days).

## Phase 17 — Online account & sync (optional, large)
Real login with an account (email + password, Google sign-in) and the same data on several phones.

- **Needs `INTERNET` + a backend** — choose one: Firebase (Auth + Firestore, fastest) or your own API server (full control, more work).
- Sync design: each row gets a `uuid`, `updatedAt` and `deleted` flag; last-write-wins per row; works offline and syncs when online.
- Requirements that come with it: privacy policy, "delete my account" in the app (Google Play rule), encrypted transport, Play data-safety form.
- The app stays fully usable without an account.

## Phase 18 — AI assistant (optional, after sync)
- Quick add in plain language ("pay rent 3000 MAD tomorrow" → transaction / task).
- Weekly summary and suggestions. Needs internet and an AI API key kept on a server, never in the app.

---

## Suggested order
1. Phases 7 → 8 → 9 (finish and publish v1.0).
2. **10 Login & app lock** → 11 Backup (protects user data before adding more of it).
3. 12 → 13 → 14 (make the existing modules stronger).
4. 15 → 16 (new module and motivation).
5. 17 → 18 only if you want an online product (decision on backend and cost first).

## Decided
- Login: **offline PIN + fingerprint first (Phase 10)**; online account (Phase 17) only later, if wanted.

## Decisions needed from you
- Fingerprint library: `androidx.biometric` (fingerprint on every supported Android version) or the built-in Android API (no new library, but fingerprint only on Android 9+; Android 8 users get PIN only).
- Which phases from 12–16 you want, and in what order.
