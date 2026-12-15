# Verify the app on Android

Use a spare Android profile for restore testing. The app starts empty. An APK update signed by the same key keeps the local database. Before uninstalling, save an encrypted file outside the app and check that it unlocks.

1. Add “Pick up the framed print” in Today. Quit, reopen and check it appears. Tap its circle and then Undo. The task should return and the sun should move back.
2. Tap the title and edit its notes. Put `- [ ] Check the frame` on a new line. Save, tick it, return and check for 1/1. Try restoring the previous version from task actions.
3. Use Upcoming to create two tasks for tomorrow. Give one a deadline tomorrow. Select both and move them to a later day. Review the warning, confirm and check the old deadline, then Undo.
4. Set a future reminder and allow notifications. Check Done and Snooze on a test task. Timing depends on Android power management. Verify the alert after reboot on the intended phone.
5. In More → Settings → Data and recovery, save an encrypted backup file. Choose Drive in the Android file picker if installed, or choose a private local location. Change a task, open the file, try a wrong password and then the correct one. Compare counts and cancel to leave the phone unchanged. On a test list, restore and use Undo restore. A pre-restore copy also appears in Local backups.
6. On a device with Google Play services, go to More → Settings → Google Drive backup. Choose the authorised Google account, set a separate password and create a backup. Open Restore a backup and verify that the newest copy unlocks. Daily backup checks for changes and follows Android scheduling. Test on Wi-Fi after a change with the app closed. Disconnect to stop scheduled backups and clear the saved password. To revoke Google’s permission as well, use your Google Account connections.
7. With an empty test list, create one task for tomorrow and one without a date. Go to More → Settings → Google Calendar → Connect Google Tasks. Choose the test account. In Google Calendar turn on Tasks and check tomorrow for one checkable item in Tasks · Daylight. Use Sync now twice to check that it appears only once. Check it off in Calendar, press Sync now in the app and look in Done. Reopen it, change its date on the phone and repeat the check. Clear all dates and confirm it disappears from the calendar. Disconnect and confirm that Drive settings remain unchanged.

The app’s local database and snapshots live in Android private storage. A readable JSON export is unencrypted and omits history, settings and Trash. A .daylight file includes them. It excludes Google credentials, the backup schedule and the backup password. The password cannot be recovered from a portable backup.

## Release checks on 14 and 15 December 2026

All 32 distinct tests passed across two runs. On 14 December the local 1.0.0 build passed 29 tests. Twelve Android 15 Robolectric tests used native graphics and SQLite. They cover consecutive adds, draft recovery between tabs, activity recreation, completion and Undo, checklist editing, search, projects, Trash, edit history, bulk moves, restore safety, text scaling and separate Calendar controls. A simulated account exercised the persistent Android job queue and disconnect path. Nine Calendar tests exercised synthetic Google Tasks replies. Eight additional tests covered planning, encrypted archives and Drive rotation.

On 15 December, the 17 planning, backup and Calendar tests passed again with three new Android 15 Robolectric notification tests. The new tests cover rescheduling and cancelling individual alarms, targeting the right task from notification actions, and respecting the notification preference when rebuilding the alarm schedule. They use local Android service doubles. The production source and signed APK are unchanged.

Release lint found zero errors and 15 warnings for SDK or dependency versions, the adaptive icon folder qualifier and SharedPreferences API style. The release passed APK signature v2 verification, certificate matching, ZIP integrity and 16 KB alignment checks. The SHA-256 digest is beside the APK. From its directory, verify the download with the following command.

```sh
sha256sum -c Tasks-1.0.0.apk.sha256
```

Live phone testing was excluded. The Android 11 emulator restarted during boot. A fresh Android 15 emulator was stopped before its package service became available. APK installation, live Google sign-in, Drive transfers, Calendar propagation, job timing and notification delivery remain unverified. No personal tasks were used in the tests. The preview screenshots show synthetic data.
