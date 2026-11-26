#!/usr/bin/env bash
set -euo pipefail

previous=$1
candidate=$2
tests=$3
tag=$4
tools="$ANDROID_HOME/build-tools/35.0.0"
expected_certificate=ebd9917f49d9dec5780d09c083c852f34680fe58034b4e7620942c836970be91

for apk in "$previous" "$candidate" "$tests"; do
    "$tools/apksigner" verify --print-certs "$apk" |
        grep -Fx "Signer #1 certificate SHA-256 digest: $expected_certificate"
done

apk_info() {
    "$tools/aapt" dump badging "$1" |
        sed -n "s/^package: name='\([^']*\)' versionCode='\([^']*\)' versionName='\([^']*\)'.*/\1 \2 \3/p"
}
read -r old_id old_code old_name < <(apk_info "$previous")
read -r new_id new_code new_name < <(apk_info "$candidate")
[[ "$old_id" == br.com.contasalfa && "$new_id" == "$old_id" ]]
[[ "$old_code" =~ ^[0-9]+$ && "$new_code" =~ ^[0-9]+$ && "$new_code" -gt "$old_code" ]]
[[ "$tag" == "v$new_name" ]]
sha256sum "$candidate"
printf 'Pacote %s, código %s → %s, versão %s → %s\n' "$new_id" "$old_code" "$new_code" "$old_name" "$new_name"

source .github/scripts/start-offline-emulator.sh
runner=br.com.contasalfa.test/androidx.test.runner.AndroidJUnitRunner
scenario=br.com.contasalfa.data.BackupDeviceScenario

run_phase() {
    adb shell am instrument -w -e class "$scenario" -e arcanum_restore_phase "$1" "$runner" | tee "$1.txt"
    grep -Fx 'OK (1 test)' "$1.txt"
}

adb install "$previous"
adb install "$tests"
run_phase seed
adb install -r "$candidate"
run_phase verify
echo "Atualização com os APKs oficiais, dados e preferências preservados: PASS"

adb shell pm clear "$new_id" | grep -F Success
adb shell am instrument -w -r "$runner" | tee results.txt
grep -E '^OK \([1-9][0-9]* tests?\)' results.txt
