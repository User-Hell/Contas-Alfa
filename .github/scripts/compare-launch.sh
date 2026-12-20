#!/usr/bin/env bash
# Only run on the disposable, offline emulator created by visual-port-review.
set -euo pipefail
mkdir -p visual-review
apk="$RUNNER_TEMP/Arcanum-0.20.8.apk"
curl --fail --location --retry 3 https://github.com/User-Hell/Contas-Alfa/releases/download/v0.20.8/Arcanum.apk -o "$apk"
echo "90ecde080a4467ec0f28ace200bc25e38d425b96a6edb70575d34d8cf4fa8a8b  $apk" | sha256sum -c -
adb install "$apk"
adb shell cmd uimode night no
for pkg in br.com.contasalfa br.com.contasalfa.cadastros.test; do
  adb shell pm path "$pkg"
  adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER "$pkg"
  sleep 2
  adb shell am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n "$pkg/br.com.contasalfa.MainActivity"
  sleep 5
  for screen in home extrato listas planejar visao; do
    file="visual-review/$pkg-$screen"
    adb shell uiautomator dump /sdcard/view.xml
    adb exec-out cat /sdcard/view.xml > "$file.xml"
    grep -Fq "package=\"$pkg\"" "$file.xml"
    adb exec-out screencap -p > "$file.png"
    base64 -w 2600 "$file.png" | sed "s/^/CAPTURE_${pkg//./-}-$screen /"
    case "$screen" in
      home) label=Extrato ;;
      extrato) label=Compras ;;
      listas) label=Planejar ;;
      planejar) label=Análises ;;
      visao) break ;;
    esac
    read -r x y < <(python3 - "$file.xml" "$label" <<'PYTHON'
import re, sys, xml.etree.ElementTree as ET
nodes = ET.parse(sys.argv[1]).iter('node')
matches = [node for node in nodes if node.get('content-desc') == sys.argv[2]]
if not matches:
    sys.exit(1)
bounds = [list(map(int, re.findall(r'\d+', node.get('bounds')))) for node in matches]
left, top, right, bottom = max(bounds, key=lambda rect: rect[1])
print((left+right)//2, (top+bottom)//2)
PYTHON
    )
    adb shell input tap "$x" "$y"
    sleep 2
  done
  adb shell am force-stop "$pkg"
done
