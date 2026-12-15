#!/usr/bin/env bash
set -euo pipefail
dir=$(mktemp -d)
trap 'rm -rf "$dir"' EXIT
export TASKS_KEYSTORE="$dir/ci.p12"
TASKS_STORE_PASSWORD=$(openssl rand -hex 32)
export TASKS_STORE_PASSWORD
keytool -genkeypair -keystore "$TASKS_KEYSTORE" -storepass:env TASKS_STORE_PASSWORD \
  -keypass:env TASKS_STORE_PASSWORD -alias tasks -keyalg RSA -keysize 3072 -validity 2 \
  -storetype PKCS12 -dname "CN=Disposable Tasks CI"
./gradlew --console=plain :app:assembleRelease :app:assembleReleaseAndroidTest
apk=app/build/outputs/apk/release/app-release.apk
tools="$ANDROID_HOME/build-tools/37.0.0"
"$tools/apksigner" verify "$apk"
"$tools/zipalign" -c -P 16 4 "$apk"
"$tools/aapt2" dump badging "$apk" | python3 tools/apk_policy.py
