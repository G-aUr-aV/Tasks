# Tasks · Daylight

[![Android checks](https://github.com/G-aUr-aV/Tasks/actions/workflows/android.yml/badge.svg?branch=main)](https://github.com/G-aUr-aV/Tasks/actions/workflows/android.yml)

A phone-first Android planner based on [Todo](https://github.com/G-aUr-aV/ToDo) and the [approved Daylight frames](https://www.figma.com/design/wDV3wRSmxRiW2QElcv5Ry5). Built with Kotlin, Jetpack Compose and Room. Requires Android 8.0 or later. The phone owns the list. No Todo account, web server or Google sign-in is required to plan your day.

[Privacy](docs/privacy.md) · [Development](docs/development.md) · [Changelog](docs/Changelog.md) · [Contributing](.github/CONTRIBUTING.md) · [Security](.github/SECURITY.md)

## Screenshots

<p>
  <a href="docs/screenshots/today.png"><img src="docs/screenshots/today.png" width="23%" alt="Today with three of ten tasks complete" /></a>
  <a href="docs/screenshots/detail.png"><img src="docs/screenshots/detail.png" width="23%" alt="Task details with notes and a checklist" /></a>
  <a href="docs/screenshots/upcoming.png"><img src="docs/screenshots/upcoming.png" width="23%" alt="Upcoming tasks grouped by date" /></a>
  <a href="docs/screenshots/night.png"><img src="docs/screenshots/night.png" width="23%" alt="Today in the dark theme" /></a>
</p>

Screenshots use fictional tasks from the Android UI tests.

## Install

Build a signed APK using the release instructions below and open it on Android. CI uses temporary keys and does not publish installable builds. To run the debug version on a test emulator with JDK 21, Android SDK 37.2 and build tools 37.0.0, use the included Gradle wrapper.

```sh
./gradlew :app:installDebug
adb shell am start -n dev.gaurav.tasks/.MainActivity
```

Debug and personal releases share a package name and use different signing keys. Keep debug builds on a separate emulator. Uninstalling removes local tasks and snapshots.

## Using Tasks

- Type in Today and press Add or the keyboard action. Choose a project and date first if useful. Tap the title to edit, the coloured circle to complete, and the three dots for actions. A plan controls where an item appears. The deadline stays fixed when the plan moves.
- In notes, use the checklist button or type `- [ ] A step`. Tap a checkbox to save its state. Bold, italic and web links use basic Markdown. Earlier versions retain up to 30 edits per task.
- Upcoming groups future plans. Select tasks to reschedule together. A date after a deadline prompts before saving.
- Search covers titles, labels, notes and projects. Open More for all tasks, Done, Trash, project management and settings.
- Reminders use local Android notifications. Timing may vary with battery and background restrictions. The default time zone follows the phone.
- See [verification and recovery](docs/Verification.md) and [design notes](docs/Design.md).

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
