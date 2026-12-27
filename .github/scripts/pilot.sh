#!/usr/bin/env bash
set -euo pipefail
source .github/scripts/start-offline-emulator.sh
adb shell wm size 390x844
adb shell wm density 160
adb shell settings put system font_scale 1.0
for setting in window_animation_scale transition_animation_scale animator_duration_scale; do
  adb shell settings put global "$setting" 0
done
pkg=br.com.contasalfa.cadastros.test
feature=br.com.contasalfa.feature
suite="$feature.FinancialScreensTest#rendersSeparateSettingsBackupAndStorageCompositions,$feature.VisualPortReviewTest#referencePlan,$feature.VisualPortReviewTest#largePlan,$feature.VisualPortReviewTest#referenceHome,$feature.VisualPortReviewTest#referenceAnalysis,$feature.VisualPortReviewTest#reserveAndItsEditors,$feature.VisualPortReviewTest#referenceShopping,$feature.VisualPortReviewTest#referenceGoals,$feature.VisualPortReviewTest#cardTabsWithInstallments,$feature.FinancialScreensTest#capturesLedgerAndItsSheetsThroughRealNavigation"
for phase in before after; do
  mkdir -p "review/$phase"
  adb install -r "$RUNNER_TEMP/$phase.apk"
  adb install -r "$RUNNER_TEMP/$phase-test.apk"
  adb shell pm clear "$pkg"
  adb shell am instrument -w -r -e pilot "$phase" -e class "$suite" "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee "$phase.log" | grep -v ARC_ROUTE
  grep -F 'OK (10 tests)' "$phase.log"
  mapfile -t scenes < .github/scripts/pilot-scenes.txt
  # Save the first suite before resetting the disposable database for real navigation.
  for name in "${scenes[@]}"; do
    case "$name" in reserva-menu|calendario|simulador|aquisicoes) continue ;; esac
    adb exec-out run-as "$pkg" cat "cache/$name.png" > "review/$phase/$name.png"
  done
  adb shell pm clear "$pkg"
  adb shell am instrument -w -r -e visualFixture disposable -e pilot "$phase" -e class "$feature.VisualPortReviewTest#pilotDestinations" "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee "$phase-nav.log"
  grep -E 'OK [(]1 tests?[)]' "$phase-nav.log"
  for name in "${scenes[@]}"; do
    file="review/$phase/$name.png"
    if [[ "$name" =~ ^(reserva-menu|calendario|simulador|aquisicoes)$ ]]; then
      adb exec-out run-as "$pkg" cat "cache/$name.png" > "$file"
    fi
    if file "$file" | grep -q 'PNG image'; then
      base64 -w 2300 "$file" | sed "s|^|PILOT $phase/$name |"
    else
      echo "::error::Missing $file"
      exit 1
    fi
  done
  echo "Compose $phase — 11 cenários passaram." >> "$GITHUB_STEP_SUMMARY"
done
adb shell pm clear "$pkg"
adb shell am instrument -w -r -e class "$feature.PurchaseSimulatorScreenTest,$feature.InvoiceActionsTest" "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee functional.log | grep -v ARC_ROUTE
grep -E 'OK \([1-9][0-9]* tests?\)' functional.log >> "$GITHUB_STEP_SUMMARY"
