#!/usr/bin/env bash
set -euo pipefail
apk=Preview-Arcanum.apk
pkg=br.com.contasalfa.preview
build="$ANDROID_HOME/build-tools/35.0.0"
export ARCANUM_KEYSTORE="$RUNNER_TEMP/preview.p12"
keytool -genkeypair -storetype PKCS12 -keystore "$ARCANUM_KEYSTORE" -storepass "$ARCANUM_KEYSTORE_PASSWORD" -alias arcanum -keyalg RSA -keysize 2048 -validity 365 -dname 'CN=Preview Arcanum'
gradle -Parcanum.ciTestSigning=true -Parcanum.preview=true -Parcanum.versionName="preview-${GITHUB_SHA:0:8}" :app:assembleRelease
cp app/build/outputs/apk/release/app-release.apk "$apk"
"$build/aapt" dump badging "$apk" > "$RUNNER_TEMP/badging"
grep -F "package: name='$pkg'" "$RUNNER_TEMP/badging"
grep -Fx "application-label:'Preview Arcanum'" "$RUNNER_TEMP/badging"
"$build/apksigner" verify --print-certs "$apk" | tee "$RUNNER_TEMP/signer"
cert=$(keytool -exportcert -keystore "$ARCANUM_KEYSTORE" -alias arcanum -storepass "$ARCANUM_KEYSTORE_PASSWORD" | sha256sum | cut -d' ' -f1)
grep -Fx "Signer #1 certificate SHA-256 digest: $cert" "$RUNNER_TEMP/signer"
source .github/scripts/start-offline-emulator.sh
adb install "$apk"
adb shell am start -W -n "$pkg/br.com.contasalfa.MainActivity" | tee "$RUNNER_TEMP/start"
grep -F 'Status: ok' "$RUNNER_TEMP/start"
sleep 5
adb shell dumpsys activity activities > "$RUNNER_TEMP/activities"
grep -E '(mResumedActivity|topResumedActivity|ResumedActivity:).*br\.com\.contasalfa\.preview/br\.com\.contasalfa\.MainActivity' "$RUNNER_TEMP/activities"
adb shell pidof "$pkg"
sha256sum "$apk" | tee "$RUNNER_TEMP/checksum"
