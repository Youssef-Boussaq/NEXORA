# Releasing NEXORA

## 1. Create your signing key (once)
Do this yourself and keep the file and passwords somewhere safe and backed up. Anyone who has them can sign updates as you.

```powershell
New-Item -ItemType Directory -Force D:\keys
```
```powershell
& "$env:JAVA_HOME\bin\keytool.exe" -genkeypair -v -keystore D:\keys\nexora-upload.jks -alias nexora -keyalg RSA -keysize 2048 -validity 10000
```

Then create `keystore.properties` in the project root (git ignores it):

```properties
storeFile=D:/keys/nexora-upload.jks
storePassword=your-store-password
keyAlias=nexora
keyPassword=your-key-password
```

## 2. Before every release
1. Raise `versionCode` (always) and `versionName` in `app/build.gradle.kts`.
2. Run unit tests, instrumented tests and lint.
3. Build:
   ```powershell
   .\gradlew.bat :app:bundleRelease :app:assembleRelease
   ```
   - Google Play: `app/build/outputs/bundle/release/app-release.aab`
   - Direct install: `app/build/outputs/apk/release/app-release.apk`
4. Install the release APK on a real phone and try every screen. Code shrinking only runs in release builds.
5. Keep `app/build/outputs/mapping/release/mapping.txt` with the version, to read crash reports.

Without `keystore.properties` the build still works but the output is unsigned and cannot be installed.

## 3. Google Play checklist
- [ ] Developer account
- [ ] Privacy policy published at a public web address (draft: [PRIVACY.md](PRIVACY.md))
- [ ] Data safety form: no data collected or shared
- [ ] Declare the exact alarm permission use (task reminders), or remove `SCHEDULE_EXACT_ALARM` if Play rejects it (reminders then arrive within 10 minutes)
- [ ] Store listing: name, descriptions, 512×512 icon, 1024×500 feature graphic, screenshots (`docs/screenshots/`)
- [ ] Content rating and target audience
- [ ] Internal testing track before production (new personal accounts also need a closed test period)
- [ ] After the first release: database changes need a migration and a migration test, never a reset

## Version 1.0 notes
App lock (PIN and fingerprint), tasks and daily planner with reminders, habit tracker with streaks, finance tracker in MAD with budgets and alerts, dashboard with a productivity score, onboarding, settings, light and dark themes. Fully offline.

## Known limitations
- If Android closes the app in the background while an editor is open, unsaved text in that editor is lost.
- The opening balance dialog closes when the screen rotates.
- A repeating task creates its next copy when you complete it; deleting one copy stops the repeat. Tasks that are never completed do not create future copies.
- A habit reminder rings only on due days and not once the habit is done; archiving or deleting the habit stops it. The habits widget adds one to a habit per tap and never undoes (undo in the app).
- Notes on a habit check-in are limited to 200 characters.
- The home-screen widget completes tasks with its check boxes; tapping a row does nothing, tapping the header opens the app.
- Restoring a backup replaces everything and restarts the app; it asks for confirmation first. A backup from a newer version of NEXORA is refused.
- Spreadsheet exports use semicolons between columns (right for Excel with a French or Arabic setup).
- Fingerprint unlock needs Android 10 or newer; Android 8 and 9 use the PIN only.
- A forgotten PIN cannot be recovered (the data is erased on purpose).
- English only.
