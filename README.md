# Tasks · Little Worlds

Plan a day on Android, see your week and work through one task at a time. Each completed task moves a star across the illustration on Today. Choose a scene, change it daily or hide the artwork to see a longer list.

[![Download the signed Tasks APK for Android](docs/download-apk.svg)](https://github.com/G-aUr-aV/Tasks/releases/download/v2.0.0/Tasks-2.0.0.apk)

**v2.0.0** · Android 8.0 or later · [SHA-256 checksum](https://github.com/G-aUr-aV/Tasks/releases/download/v2.0.0/Tasks-2.0.0.apk.sha256) · [Latest release](https://github.com/G-aUr-aV/Tasks/releases/latest)

[![Ask DeepWiki](https://img.shields.io/badge/Ask-DeepWiki-4B32C3)](https://deepwiki.com/G-aUr-aV/Tasks)

Your list stays on your phone. You can use every planning feature offline without an account. The Android app and [Todo](https://github.com/G-aUr-aV/ToDo) have separate lists.

[Themes](docs/themes.md) · [Design](DESIGN.md) · [Privacy](docs/privacy.md) · [Development](docs/development.md) · [Changelog](docs/Changelog.md) · [Contributing](.github/CONTRIBUTING.md) · [Security](.github/SECURITY.md)

<p>
  <a href="docs/screenshots/night.png"><img src="docs/screenshots/night.png" width="24%" alt="Skyway at night with three of ten tasks complete" /></a>
  <a href="docs/screenshots/gallery.png"><img src="docs/screenshots/gallery.png" width="24%" alt="Scene gallery with independent display and rotation settings" /></a>
  <a href="docs/screenshots/focus.png"><img src="docs/screenshots/focus.png" width="24%" alt="A project task and checklist in Christmas Focus" /></a>
  <a href="docs/screenshots/planner.png"><img src="docs/screenshots/planner.png" width="24%" alt="Weekly planner with workload and tasks for Monday" /></a>
</p>

Android UI tests supply the fictional tasks. See [Today in daylight](docs/screenshots/today.png), [quick entry](docs/screenshots/suggestion.png), [task details](docs/screenshots/detail.png) and [Upcoming](docs/screenshots/upcoming.png).

## Install

Open the downloaded APK on your Android device. If you have the signed 1.0.1 release, choose **Update** to keep your tasks. If Android reports a signing conflict, save a protected backup before uninstalling.

### Run a debug build

[![Android checks](https://github.com/G-aUr-aV/Tasks/actions/workflows/android.yml/badge.svg?branch=main)](https://github.com/G-aUr-aV/Tasks/actions/workflows/android.yml)

To run the debug version on a test emulator with JDK 21, Android SDK 37.2 and build tools 37.0.0, use the included Gradle wrapper.

```sh
./gradlew :app:installDebug
adb shell am start -n dev.gaurav.tasks/.MainActivity
```

Debug and personal releases share a package name and use different signing keys. Keep debug builds on a separate emulator. Uninstalling removes local tasks and snapshots.

## Using Tasks

1. **Capture.** On a fresh install, try a starter checklist or type in the bottom bar. Press Add or the keyboard action to save. A phrase like `tomorrow`, `on Friday` or `in 3 days` at the end offers a date. Type `#Studio` to use an existing project. Tap a suggestion to apply it, or leave the title as written.
2. **Plan.** Tap the date on Today for the week and month. Upcoming groups work by planned date, falling back to the deadline when no plan is set. Move a selection together. Deadlines stay fixed and the app warns about conflicts.
3. **Work.** Tap a circle to finish, Undo to bring it back, or Focus to work through a queue. Skip puts an item at the end of this session. Open a title to edit its notes and checklist. Use Add step or write `- [ ] A step`. Recent checklists can be reused in a new task.
4. **Find and recover.** Search titles, notes, projects and labels. Open More to filter All tasks, reopen something in Done, recover from Trash or manage projects. Edit history keeps up to 30 prior versions per task.
5. **Set reminders.** Pick a day, a 24-hour time or a preset. Timing depends on Android power management. The planner follows the phone’s time zone unless you choose another.

### Appearance and the launcher

The palette button on Today opens **Appearance**. Choose Skyway, Christmas, Canopy, Reef, Lanterns or Dunes. Choose System, Light, Dark or Pure black separately. **Change scene daily** starts with the current scene. Turn it off to keep the one showing. Adjust text size, switch off artwork or reduce motion independently.

Long-press the launcher icon for **Add a task** and **My week**. In Appearance, open **Today widget** to preview and pin daily counts and quick entry. Some launchers require adding it from the widget picker. The widget omits titles and notes. See [verification and recovery](docs/Verification.md).

## Optional backup

Under More → Settings → Data and recovery, save a password-protected file or choose one to restore. The Android file picker can save to a Drive provider installed on the phone. Google Drive backup uses Google Play services and the app-private Drive API scope. It can also run daily on a changed list using Android JobScheduler. The Wi-Fi option requires unmetered Wi-Fi for automatic runs. A failed transfer retains previous backups. Restore checks the archive and shows counts before making a local safety copy and replacing the database in one transaction.

The portable format uses a versioned header, 16-byte random salt, PBKDF2-HMAC-SHA256 with 600,000 iterations, and AES-256-GCM with a random 12-byte nonce. Automatic backup uses a device Keystore key to wrap the password. Keep your own copy of the password. Signing out of Drive removes the saved secret. The readable JSON export is separate and does not require a password.

See [Google registration](docs/Drive.md) for the package and certificate. For another signing identity, register the new certificate before testing Google authorization. No client secret belongs in the APK.

## Google Calendar

Open **More → Settings → Google Calendar → Connect Google Tasks** on the signed build. Choose the test account and turn on **Tasks** in Google Calendar. The app creates or reuses the **Tasks · Daylight** list. Google shows a checkbox for each scheduled task. No event, invitation or separate calendar is created.

The first sync sends currently open dated tasks. The planned date takes priority over the deadline, then the reminder date in the planner time zone. Timed alerts stay on the phone. Edit titles and dates here, and complete or reopen an existing link in either app. The app syncs after changes, on returning to the app and periodically, subject to Android scheduling. Use **Sync now** to check immediately. Disconnect leaves existing Google copies in place.

Calendar sharing and encrypted backups have independent controls. Google receives titles, dates, checkbox state and a matching code in the Google task’s notes. Your own notes, checklists, labels, history and projects stay out of Calendar. See [account and sync details](docs/Drive.md).

## Build and verify

```sh
./gradlew testReleaseUnitTest lintRelease assembleDebug
```

The native graphics tests use Robolectric Android 15 and write PNG captures to `app/build/reports/daylight`. On ARM Linux, use an x86-64 test runtime if your Robolectric native libraries require it. The Gradle wrapper verifies its distribution. Use the x86-64 Android build tools or an AAPT2 override for your host.

For a signed release, supply the private PKCS12 path in `TASKS_KEYSTORE` and its password in `TASKS_STORE_PASSWORD` in the build environment. The key alias is `tasks`. Run `./gradlew assembleRelease`. Keep the same certificate for updates and increment versionCode. Keys, passwords, build outputs and live lists are excluded from the source archive.

## License

Tasks is available under the [MIT License](LICENSE). See the notices for [Todo](docs/Todo-LICENSE), [Lucide icons](docs/Lucide-LICENSE) and [Geist typeface](docs/OFL-Geist.txt).
