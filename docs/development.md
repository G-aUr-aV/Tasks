# Develop and verify Tasks

Use JDK 21, an Android SDK with platform 37.2 and build tools 37.0.0, and the checked-in Gradle wrapper. Set `ANDROID_HOME` to the SDK directory. GitHub runs the full suite on Ubuntu x86-64. The minimum supported Android API is 26.

## Local checks

Run from the repository root with Python 3 and the Android toolchain installed.

```sh
sha256sum --check gradle/wrapper/gradle-wrapper.jar.sha256
python3 -m unittest discover -s tools -p 'test_*.py'
./gradlew --no-daemon --console=plain :app:testReleaseUnitTest :app:lintRelease :app:assembleDebug
```

Unit tests use synthetic data and simulated Google responses. Robolectric captures screens in `app/build/reports/daylight`. Use an x86-64 environment for native graphics tests if your host lacks compatible libraries. No Google login or signing key is needed for these checks.

## Where a change belongs

The source files below live under [dev.gaurav.tasks](../app/src/main/java/dev/gaurav/tasks). Android UI tests use a shared fixture under the [test source set](../app/src/test/java/dev/gaurav/tasks).

| Change | Implementation | Checks |
| --- | --- | --- |
| Add a scene or adjust colors | `ThemeCatalog.kt` and [the scene recipe](themes.md) | `ThemeTest`, `SceneLegibilityTest`, `AppearanceTest`, `tools/test_themes.py` |
| Change an image crop, animation or typography | `SceneImage.kt`, `Scenery.kt`, `TasksTheme.kt` | Light, dark, compact, 200%, landscape, tablet and completion captures |
| Add a screen or sheet | `Navigation.kt`, then the exhaustive hosts in `Pages.kt` or `Sheets.kt` | Open, dismiss, navigate back and check list position |
| Edit capture and suggestions | `CaptureDraft.kt`, `CaptureHint.kt`, `Composer.kt` | `CaptureTest` covers accept, undo, ignore, multiple adds and retained drafts |
| Change scheduling or search | `Agenda.kt`, `Recurrence.kt`, `Search.kt` | `AgendaTest`, `PlannerTest`, `PlanningFlowTest` and the widget |
| Persist or undo a change | `Session.kt`, `Store.kt`, `RecordChanges.kt` | `RecordChangesTest`, `StoreTest`, archive tests, reinstall and upgrade |
| Change backup screens | `RecoveryPages.kt`, `DrivePages.kt`, `PasswordForm.kt` | Restore preview, cancellation, safety copy, undo and file round trip |
| Change launcher behavior | `TodayWidget.kt`, `WidgetPreview.kt`, XML resources and `Session.open` | Widget views, app actions and a launcher on an emulator |

Keep data operations on the immutable `Book`. Whole-list edits compare the saved snapshot with the one used for the action. A rebased edit must check its target or safely transform the most recent value. Store validates the result, writes the row changes in one Room transaction, and publishes only after commit. The database is still schema 1. Preferences and project symbols use defaults so existing JSON rows can load. Keep serialized names, record keys and old archive fixtures compatible.

For a visual regression test, use the fixed planning date from `WorkspaceFixture`. Name captures for the state being checked, wait for the data and scene to settle, then assert the saved data after navigation or reload. `TASKS_CAPTURE_MOTION=1 ./gradlew :app:testReleaseUnitTest --rerun --tests '*AppearanceTest.completionMotion*'` exports each scene’s light and dark completion frames under `app/build/reports/daylight/motion`. Leave that variable unset for ordinary runs.

## Pull requests

[Android checks](https://github.com/G-aUr-aV/Tasks/actions/workflows/android.yml) verifies the wrapper, lint, release tests, APK policy, disposable signature, alignment and bundle assembly. Hosted emulators run the [reinstall and reminder checks](Verification.md#automated-checks) on APIs 35, 36 and 37. The emulator script is intended for isolated CI instances.

[CodeQL](https://github.com/G-aUr-aV/Tasks/actions/workflows/codeql.yml) analyzes Kotlin, Python and Actions. Update its initialization and analysis steps together. Keep the Compose and serialization plugins aligned and confirm the compiler works with CodeQL. Pin workflow actions to full commit hashes.

## Preparing a release

1. Update the version name and increment the version code. Record changes in the [changelog](Changelog.md).
2. Check the merged commit’s CI and security results. Verify upgrades with an existing synthetic list and the same signing identity.
3. Follow the [signing instructions](../README.md#build-and-verify) outside CI. Verify the certificate, APK signature and alignment. Keep private keys and passwords outside the checkout.
4. Provide a checksum alongside any distributed APK. CI keys are disposable. Never distribute a CI test build as an update.
