# Verify the app on Android

Use a spare Android profile for restore testing. The app starts empty. An APK update signed by the same key keeps the local database. Before uninstalling, save an encrypted file outside the app and check that it unlocks.

1. Add “Pick up the framed print” in Today. Quit, reopen and check it appears. Tap its circle and then Undo. The task and previous count should return. With artwork visible, the star should move back.
2. Tap the title and edit its notes. Put `- [ ] Check the frame` on a new line. Save, tick it, return and check for 1/1. Try restoring the previous version from task actions.
3. Use Upcoming to create two tasks for tomorrow. Give one a deadline tomorrow. Select both and move them to a later day. Review the warning, confirm and check the old deadline, then Undo.
4. Set a future reminder and allow notifications. Check Done and Snooze on a test task. Timing depends on Android power management. Verify the alert after reboot on the intended phone.
5. In More → Settings → Data and recovery, save an encrypted backup file. Choose Drive in the Android file picker if installed, or choose a private local location. Change a task, open the file, try a wrong password and then the correct one. Compare counts and cancel to leave the phone unchanged. On a test list, restore and use Undo restore. A pre-restore copy also appears in Local backups.
6. On a device with Google Play services, go to More → Settings → Google Drive backup. Choose the authorised Google account, set a separate password and create a backup. Open Restore a backup and verify that the newest copy unlocks. Daily backup checks for changes and follows Android scheduling. Test on Wi-Fi after a change with the app closed. Disconnect to stop scheduled backups and clear the saved password. To revoke Google’s permission as well, use your Google Account connections.
7. With an empty test list, create one task for tomorrow and one without a date. Go to More → Settings → Google Calendar → Connect Google Tasks. Choose the test account. In Google Calendar turn on Tasks and check tomorrow for one checkable item in Tasks · Daylight. Use Sync now twice to check that it appears only once. Check it off in Calendar, press Sync now in the app and look in Done. Reopen it, change its date on the phone and repeat the check. Clear all dates and confirm it disappears from the calendar. Disconnect and confirm that Drive settings remain unchanged.

The app’s local database and snapshots live in Android private storage. A readable JSON export is unencrypted and omits history, settings and Trash. A .daylight file includes them. It excludes Google credentials, the backup schedule and the backup password. The password cannot be recovered from a portable backup.

## Little Worlds

- **First use.** Start on a fresh profile. The list should be empty. Preview a starter, close it and verify nothing was saved. Use a checklist and change its title before pressing Add. Confirm the new steps in task details.
- **Capture.** Type “Send files tomorrow”. Add without tapping the date offer. The literal title stays in Today. Repeat, accept the offer, undo the suggestion, then accept it again. The shortened title should appear in Upcoming after saving. Repeat with an existing project name after a space and `#`.
- **Position.** Start a draft and visit another tab, then come back. From Search choose Notes, open a result and go back. Check the scope, query and scroll position. A pending draft only lasts for the running session.
- **Plan.** Open the date, select another day, add a task there and check its plan. Switch between month and week. In Focus, skip once, check a step, complete the task and use Undo.
- **Appearance.** Try Skyway, Christmas and one other scene in Light, Dark and Pure black. Reopen after a cold start. Check the settings, task sheet, notes and widget preview. Disable artwork, increase text size and reduce motion. The editor, controls and title remain usable. At 200% on a narrow device, swipe the calendar horizontally to reach the weekend.
- **Rotation.** Enable Change scene daily. The next planning date should show the named scene. Check again after time away. Turning rotation off keeps the current scene.
- **Launcher.** Check Add a task and My week from the launcher icon. Pin Today, then confirm counts and artwork respond to a task and a scene change without exposing task names. Tap the plus to focus the editor. Tap the date to return to Today. Some launchers require adding from the widget picker and can delay updates.
- **Upgrade.** In a spare profile install signed 1.0.1, save a dated task and a checklist, choose Dark and reopen. Install 2.0.0 over it using the same signing certificate. Check the task, original checklist and dark mode. Select Christmas, check a step, then force-stop and reopen. Confirm both changes persisted. Never uninstall to fix a signing mismatch on a profile with unexported data.

## Automated checks

[Android checks](https://github.com/G-aUr-aV/Tasks/actions/workflows/android.yml) runs release unit tests, lint with warnings treated as errors, APK policy tests and bundle assembly. CI generates a temporary signing key and verifies the APK signature, ZIP alignment, package, SDK levels, launcher and permissions. The key is discarded after each build.

On hosted API 35, 36 and 37 emulators the suite saves a synthetic task, tests encrypted archive recovery and tamper detection, reinstalls the same build over the existing app, verifies persistence, then checks notification delivery with the screen off and completes the task from the notification. Each job retains evidence for seven days. This exercises the same build twice. Use the upgrade procedure above for a transition between releases.

CodeQL checks Kotlin, Python and GitHub Actions. Changes to Gradle on main trigger dependency submission for Dependabot. Live Google sign-in, Drive transfers, Calendar propagation and physical phone behaviour are outside the automated checks.
