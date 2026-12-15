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

## Pull requests

[Android checks](https://github.com/G-aUr-aV/Tasks/actions/workflows/android.yml) verifies the wrapper, lint, release tests, APK policy, disposable signature, alignment and bundle assembly. Hosted emulators run the [reinstall and reminder checks](Verification.md#automated-checks) on APIs 35, 36 and 37. The emulator script is intended for isolated CI instances.

[CodeQL](https://github.com/G-aUr-aV/Tasks/actions/workflows/codeql.yml) analyzes Kotlin, Python and Actions. Update its initialization and analysis steps together. Keep the Compose and serialization plugins aligned and confirm the compiler works with CodeQL. Pin workflow actions to full commit hashes.

## Preparing a release

1. Update the version name and increment the version code. Record changes in the [changelog](Changelog.md).
2. Check the merged commit’s CI and security results. Verify upgrades with an existing synthetic list and the same signing identity.
3. Follow the [signing instructions](../README.md#build-and-verify) outside CI. Verify the certificate, APK signature and alignment. Keep private keys and passwords outside the checkout.
4. Provide a checksum alongside any distributed APK. CI keys are disposable. Never distribute a CI test build as an update.
