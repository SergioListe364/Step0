#!/usr/bin/env bash
# Rehace las 4 capturas por idioma de la ficha (fastlane/) en un emulador con YouTube, Maps y Reloj.
# Desinstala Step0 antes de empezar. Necesita ffmpeg. Para revisar todas las pantallas: capturas.sh.
set -uo pipefail
cd "$(dirname "$0")/.."
source scripts/adb-comun.sh
debug() { adb shell am broadcast -n "$PKG/.DebugRuleReceiver" "$@" >/dev/null; sleep 2; }
demo() { adb shell am broadcast -a com.android.systemui.demo -e command "$@" >/dev/null; }
# Play rechaza las capturas con transparencia: rgb24.
shot() { adb exec-out screencap -p | ffmpeg -v error -y -f image2pipe -i - -pix_fmt rgb24 "$DIR/$1.png" || exit 1; }

YT=com.google.android.youtube; MAPS=com.google.android.apps.maps; CLOCK=com.google.android.deskclock
for p in $YT $MAPS $CLOCK; do adb shell pm path $p >/dev/null || { echo "Falta $p en el emulador"; exit 1; }; done

./gradlew -q :app:assembleDebug || exit 1
adb uninstall "$PKG" >/dev/null 2>&1
adb install app/build/outputs/apk/debug/app-debug.apk || exit 1
trap 'demo exit; adb shell wm size reset' EXIT
adb shell wm size 1080x2160
adb shell cmd uimode night no >/dev/null
adb shell settings put global sysui_demo_allowed 1
demo enter; demo clock -e hhmm 1000; demo notifications -e visible false

for f in welcome_seen restricted_confirmed; do debug --es flag $f; done
debug --ez demo true
debug --es pkg $YT --ei rule 0
debug --es pkg $MAPS --ei rule 45 --es used_pkg $MAPS --ei used_min 27
debug --es pkg $CLOCK --ei rule 30 --es used_pkg $CLOCK --ei used_min 12
accessibility_on
adb shell dumpsys deviceidle whitelist +"$PKG" >/dev/null
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS

captures() { # carpeta, idioma, texto de Gestionar apps, texto de Concentrarme
  DIR=fastlane/metadata/android/$1/images/phoneScreenshots; mkdir -p "$DIR"
  adb shell cmd locale set-app-locales "$PKG" --locales "$2"; sleep 2
  open_step0; shot 1
  tap "$3" || exit 1; shot 3
  open_step0; adb shell input keyevent KEYCODE_BACK; sleep 1; open_step0
  tap "$4" || exit 1; shot 4
  adb shell input keyevent KEYCODE_BACK; sleep 1; adb shell input keyevent KEYCODE_HOME; sleep 2
  adb shell monkey -p $YT -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; sleep 5
  overlay_shown || { echo "FAIL - no sale la pantalla de bloqueo"; exit 1; }
  shot 2; adb shell input keyevent KEYCODE_BACK; sleep 3
}
captures en-US en "Manage apps" "Start focusing"
captures es-ES es "Gestionar apps" "Concentrarme"
echo "OK   - 8 capturas"
