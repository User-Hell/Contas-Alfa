#!/usr/bin/env bash
# Source in the step that runs the Android tests.
export ANDROID_USER_HOME="$RUNNER_TEMP/sobra-android"
export ANDROID_EMULATOR_HOME="$ANDROID_USER_HOME"
export ANDROID_AVD_HOME="$ANDROID_USER_HOME/avd"
mkdir -p "$ANDROID_AVD_HOME"
echo no | avdmanager create avd --force --name sobra --path "$ANDROID_AVD_HOME/sobra.avd" --package "system-images;android-35;google_apis;x86_64"
printf 'avd.ini.encoding=UTF-8\npath=%s/sobra.avd\ntarget=android-35\n' "$ANDROID_AVD_HOME" > "$ANDROID_AVD_HOME/sobra.ini"
adb start-server
"$ANDROID_HOME/emulator/emulator" -avd sobra -port 5554 -no-window -noaudio -no-boot-anim -no-snapshot -gpu swiftshader_indirect -feature -Vulkan -memory 2048 -cores 2 -camera-back none > emulator.log 2>&1 &
emulator_pid=$!
trap 'tail -n 12 emulator.log' EXIT
for check in $(seq 1 65); do
  kill -0 "$emulator_pid" || exit 1
  if [[ "$(timeout 4 adb shell getprop sys.boot_completed 2>/dev/null | tr -d "\r" || true)" == "1" ]]; then break; fi
  sleep 2
done
test "$(adb shell getprop sys.boot_completed | tr -d "\r")" = 1
adb shell settings put global device_provisioned 1
adb shell settings put secure user_setup_complete 1
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
for check in $(seq 1 20); do
  if adb shell cmd -l | grep -Eq '^[[:space:]]+phone[[:space:]]*$'; then break; fi
  sleep 2
done
adb shell cmd connectivity airplane-mode enable
adb shell svc wifi disable
adb shell svc data disable || echo 'Mobile service not available on the offline emulator'
