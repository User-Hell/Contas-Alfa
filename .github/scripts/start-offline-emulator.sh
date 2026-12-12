#!/usr/bin/env bash
# Source in the step that runs the Android tests.
export ANDROID_USER_HOME="$RUNNER_TEMP/sobra-android"
export ANDROID_EMULATOR_HOME="$ANDROID_USER_HOME"
export ANDROID_AVD_HOME="$ANDROID_USER_HOME/avd"
mkdir -p "$ANDROID_AVD_HOME"
echo no | avdmanager create avd --force --name sobra --path "$ANDROID_AVD_HOME/sobra.avd" --package "system-images;android-35;google_apis;x86_64"
printf 'avd.ini.encoding=UTF-8\npath=%s/sobra.avd\ntarget=android-35\n' "$ANDROID_AVD_HOME" > "$ANDROID_AVD_HOME/sobra.ini"
if [[ -n "${ARCANUM_AVD_DATA_SIZE:-}" ]]; then
  config="$ANDROID_AVD_HOME/sobra.avd/config.ini"
  sed -i '/^disk\.dataPartition\.size=/d' "$config"
  printf '\ndisk.dataPartition.size=%s\n' "$ARCANUM_AVD_DATA_SIZE" >> "$config"
fi
# This launcher is shared by CI and the signed-release verification.
gradle --stop
while read -r daemon_pid; do
  [[ -n "$daemon_pid" ]] && kill "$daemon_pid" 2>/dev/null || true
done < <(jps -l | awk '$2 == "org.jetbrains.kotlin.daemon.KotlinCompileDaemon" {print $1}')
free -m

emulator="$ANDROID_HOME/emulator/emulator"
system_image="$ANDROID_HOME/system-images/android-35/google_apis/x86_64/system.img"
ls -lh "$system_image"
adb start-server

boot_emulator() {
  local memory=$1 check
  "$emulator" -avd sobra -port 5554 -no-window -noaudio -no-boot-anim -no-snapshot -gpu swiftshader_indirect -feature -Vulkan -memory "$memory" -cores 2 -camera-back none > emulator.log 2>&1 &
  emulator_pid=$!
  for check in $(seq 1 65); do
    if ! kill -0 "$emulator_pid" 2>/dev/null; then
      emulator_exit=0
      wait "$emulator_pid" || emulator_exit=$?
      return 1
    fi
    if [[ "$(timeout 4 adb -s emulator-5554 shell getprop sys.boot_completed 2>/dev/null | tr -d "\r" || true)" == "1" ]]; then
      return 0
    fi
    sleep 2
  done
  emulator_exit="tempo limite de boot"
  return 1
}

diagnose_emulator() {
  printf 'Emulador PID %s, resultado: %s\n' "$emulator_pid" "$emulator_exit"
  free -m
  "$emulator" -accel-check || true
  ls -l /dev/kvm || true
  if [[ -r /dev/kvm && -w /dev/kvm ]]; then
    echo '/dev/kvm: leitura e escrita disponíveis'
  else
    echo '/dev/kvm: leitura ou escrita indisponível'
  fi
  kernel_log=$(sudo -n dmesg 2>/dev/null || dmesg 2>/dev/null || true)
  if [[ -n "$kernel_log" ]]; then
    printf '%s\n' "$kernel_log" | grep -i -E 'oom|killed' || true
  else
    echo 'dmesg indisponível no runner'
  fi
  cat emulator.log
}

memory=2048
if ! boot_emulator "$memory"; then
  diagnose_emulator
  available=$(awk '/^MemAvailable:/ {print $2}' /proc/meminfo)
  if [[ "$emulator_exit" != 'tempo limite de boot' ]] &&
     { [[ "$available" -lt $((memory * 1024)) ]] ||
       grep -qiE "(out of memory|killed process)[^[:digit:]]+$emulator_pid([^[:digit:]]|$)" <<< "$kernel_log" ||
       grep -qiE 'out of memory|cannot allocate memory' emulator.log; }; then
    echo 'Indício de pressão de memória. Tentando novamente com 1536 MiB.'
    if ! boot_emulator 1536; then
      diagnose_emulator
      exit 1
    fi
  else
    exit 1
  fi
fi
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
