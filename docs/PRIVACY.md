# NEXORA privacy policy

_Draft for version 1.0. Add a contact address and a date before publishing it._

NEXORA is a personal organiser that works fully offline.

## What the app stores
Only what you type: an optional name, your tasks, habits, transactions, budgets, an optional opening balance and your theme choice. It is kept in the app's private storage on your phone.

## What leaves your phone
Nothing is sent by the app. It has no internet permission, no account, no advertising and no analytics. Your data is excluded from Android cloud backup. If you move to a new phone with Android's device-to-device transfer (Android 9 or newer), your data is copied directly to that phone.

## App lock
You can protect NEXORA with a PIN (4 to 6 digits). The PIN is never stored: only a salted hash of it stays on the phone. If you also turn on fingerprint unlock, Android checks your finger itself; NEXORA never receives or stores fingerprint data. There is no way to recover a forgotten PIN: the only way back in is to erase all NEXORA data on the phone.

## Reminders and widgets
Habit and task reminders are local notifications; they show the habit or task name. A bill reminder shows the name and amount of the repeating bill (for example "Rent, 3,500.00 MAD"). If you add the optional "Today's tasks" or "Today's habits" widget, the names of today's open tasks and habits appear on your home screen. When the app lock is on, the widget shows only a locked message.

## Backups and exports
You can save a backup file or a spreadsheet (CSV) of your transactions and tasks. You choose where the file goes with Android's own file picker; NEXORA never uploads it anywhere. A backup contains all your data and is readable by anyone who has the file, unless you protect it with a password (a lost password cannot be recovered). Backups never contain your app lock PIN.

## Permissions
| Permission | Why |
|---|---|
| Notifications | Task reminders, habit reminders, budget alerts and bill reminders |
| Alarms and reminders (exact alarms) | Remind you at the chosen minute |
| Run at startup | Restore reminders after a restart |
| Use biometric | Fingerprint unlock for the app lock (Android 10 and newer) |
| Wake lock, network state, foreground service | Added by Android's WorkManager library, used to restore reminders. Network state only reads whether a connection exists; it cannot send data. |

## Deleting your data
Delete items inside the app, or remove everything by clearing the app's storage or uninstalling it.
