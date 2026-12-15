#!/usr/bin/env bash
set -euo pipefail
[[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]
apk=app/build/outputs/apk/release/app-release.apk
out="$RUNNER_TEMP/tasks-evidence"
mkdir -p "$out"
trap 'adb logcat -b crash -d > "$out/crashes.txt"' EXIT
test_case() {
  adb shell am instrument -w -e class "dev.gaurav.tasks.DeviceTest#$1" \
    dev.gaurav.tasks.test/androidx.test.runner.AndroidJUnitRunner | tee "$out/$1.txt"
  grep -Fq 'OK (1 test)' "$out/$1.txt"
}
adb install -g "$apk"
adb install app/build/outputs/apk/androidTest/release/app-release-androidTest.apk
test_case seed
adb install -r -g "$apk"
adb shell am start -W -n dev.gaurav.tasks/.MainActivity
sleep 3
adb exec-out screencap -p > "$out/today.png"
adb shell pidof dev.gaurav.tasks
test_case afterReinstall
adb shell input keyevent KEYCODE_WAKEUP
