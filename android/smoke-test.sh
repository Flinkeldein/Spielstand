#!/usr/bin/env bash
# Startet den Release-Build auf dem angeschlossenen Emulator. R8 entfernt Code still,
# deshalb zeigt nur ein echter Start, ob die App läuft. Screenshots landen in android/smoke/.
set -euo pipefail
cd "$(dirname "$0")"
APP=de.flinkeldein.spielzettel
mkdir -p smoke

shot() { adb exec-out screencap -p > "smoke/$1.png"; }
# Koordinaten der Mitte des ersten Elements, dessen Text auf $1 passt
find_text() {
  adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1 || true
  adb exec-out cat /sdcard/ui.xml > smoke/ui.xml 2> /dev/null || true
  python3 - "$1" <<'PY'
import re, sys
xml = open("smoke/ui.xml", encoding="utf-8", errors="ignore").read()
for node in re.findall(r"<node [^>]*>", xml):
    text = " ".join(re.findall(r'(?:text|content-desc)="([^"]*)"', node))
    if re.search(sys.argv[1], text):
        x1, y1, x2, y2 = map(int, re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node).groups())
        print((x1 + x2) // 2, (y1 + y2) // 2)
        break
PY
}
wait_for() {
  for _ in $(seq 1 15); do
    pos=$(find_text "$1")
    if [ -n "$pos" ]; then echo "$pos"; return 0; fi
    sleep 2
  done
  return 1
}
fail() { shot fehler; adb logcat -d > smoke/logcat.txt; echo "FEHLER: $1"; exit 1; }

adb install -r app/build/outputs/apk/release/app-release.apk
adb logcat -c
adb shell am start -W -n "$APP/.MainActivity"

# Einwilligungsdialog erscheint nur, wenn Google den Standort der EU zuordnet.
if pos=$(wait_for '^\s*(Consent|Einwilligen)\s*$'); then
  shot 1-einwilligung
  adb shell input tap $pos
fi

pos=$(wait_for 'Rommé') || fail "Spielauswahl nicht gefunden"
sleep 8
shot 2-start
adb shell input tap $pos
wait_for 'Spiel starten' > /dev/null || fail "Zettel öffnet nicht"
shot 3-romme
adb shell input keyevent BACK
wait_for 'Spiel auswählen' > /dev/null || fail "Zurück-Taste geht nicht"
adb shell pidof "$APP" > /dev/null || fail "App ist abgestürzt"
adb logcat -d > smoke/logcat.txt
if grep -A2 'FATAL EXCEPTION' smoke/logcat.txt | grep -q "$APP"; then fail "Absturz im Log"; fi
echo "OK"
