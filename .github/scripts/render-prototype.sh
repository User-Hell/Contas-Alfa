#!/usr/bin/env bash
set -euo pipefail
source .github/scripts/start-offline-emulator.sh
adb shell wm size 390x844
adb shell wm density 160
mapfile -t apks < <(find ui-prototype/build/outputs/apk/debug -maxdepth 1 -name '*.apk' -type f)
test "${#apks[@]}" -eq 1
adb install "${apks[0]}"
adb shell am start -W -n br.com.contasalfa.uiprototype/br.com.contasalfa.ui.rebuild.PrototypeActivity

dump_ui() {
  adb shell rm -f /sdcard/rebuild.xml
  for attempt in 1 2 3 4 5; do
    sleep 1
    adb shell uiautomator dump /sdcard/rebuild.xml || true
    if adb shell test -s /sdcard/rebuild.xml; then
      adb pull /sdcard/rebuild.xml "$RUNNER_TEMP/rebuild.xml" >/dev/null
      return
    fi
  done
  adb logcat -b crash -d
  return 1
}

tap_label() {
  local coordinates
  for attempt in 1 2 3 4; do
    dump_ui
    if coordinates=$(python3 - "$RUNNER_TEMP/rebuild.xml" "$1" <<'PY'
import re
import sys
import xml.etree.ElementTree as ET

tree = ET.parse(sys.argv[1])
label = sys.argv[2]
matches = [node for node in tree.iter("node") if label in (node.get("text"), node.get("content-desc"))]
for node in matches:
    left, top, right, bottom = map(int, re.findall(r"\d+", node.get("bounds")))
    if right > left and bottom > top:
        print((left + right) // 2, (top + bottom) // 2)
        break
else:
    sys.exit(1)
PY
    ); then
      read -r x y <<< "$coordinates"
      adb shell input tap "$x" "$y"
      sleep 1
      return
    fi
    adb shell input swipe 220 690 220 320 225
  done
  printf 'Destino ausente: %s\n' "$1"
  return 1
}

capture() {
  for attempt in 1 2 3; do
    dump_ui
    if grep -Fq "$2" "$RUNNER_TEMP/rebuild.xml"; then break; fi
    adb shell input swipe 210 675 210 385 220
  done
  grep -Fq "$2" "$RUNNER_TEMP/rebuild.xml"
  adb exec-out screencap -p > "$RUNNER_TEMP/$1.png"
  base64 -w 160 "$RUNNER_TEMP/$1.png" | sed "s/^/PROTOTYPE_$1 /"
}
drawer() {
  tap_label "Home"
  for attempt in 1 2 3; do
    dump_ui
    if grep -Fq 'text="☰"' "$RUNNER_TEMP/rebuild.xml"; then break; fi
    adb shell input swipe 210 260 210 730 220
  done
  tap_label "☰"
  tap_label "$1"
}

capture HOME "Saldo real"
tap_label Extrato
capture EXTRATO "Resultado das movimentações"
tap_label Planejar
capture PLANEJAR "Planejamento mensal"
tap_label "Limites por categoria"
capture LIMITES "Orçamento de gastos"
drawer "Metas"
capture METAS "Total reservado para metas"
drawer "Reserva"
capture RESERVA "Sua segurança financeira"
drawer "Cartões"
capture CARTOES "Fatura"
tap_label Compras
capture COMPRAS "Seu carrinho"
drawer "Análises"
capture ANALISES "Resultado realizado"
drawer "Calendário"
capture CALENDARIO "Panorama do mês"
drawer "Projeções"
capture PROJECOES "Resultado livre projetado"
drawer "Simulador"
capture SIMULADOR "Impacto"
drawer "Fixos e recorrências"
capture FIXOS "Total comprometido"
tap_label "Assinaturas"
capture ASSINATURAS "Custo equivalente"
drawer "Ajustes"
capture AJUSTES "Personalização"
tap_label "Navegação"
capture NAVEGACAO "Ativos"
adb shell input keyevent 4
tap_label "Kyu"
capture KYU "Comportamento e falas"
adb shell input keyevent 4
tap_label "Backup"
capture BACKUP "Último backup"

for preset in Bento Agenda Analítico; do
  drawer "Ajustes"
  tap_label "Tela inicial"
  tap_label "$preset"
  tap_label "Ver preset"
  case "$preset" in
    Bento) adb shell input swipe 220 690 220 220 280; capture HOME_BENTO "Próximos vencimentos" ;;
    Agenda) adb shell input swipe 220 690 220 220 280; capture HOME_AGENDA "Agenda do mês" ;;
    Analítico) adb shell input swipe 220 690 220 200 260; capture HOME_ANALITICO "Agenda compacta" ;;
  esac
done

drawer "Ajustes"
tap_label "Tela inicial"
tap_label "Organizar Home"
capture ORGANIZAR_HOME "Componentes ativos"
