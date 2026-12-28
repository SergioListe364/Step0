#!/usr/bin/env bash
# Comprueba en un emulador el APK de publicación (reducido con R8), firmado con la clave de depuración.
# Desinstala Step0 antes de empezar. No sirve para publicar: para eso está docs/firma-release.md.
set -uo pipefail
cd "$(dirname "$0")/.."
source scripts/adb-comun.sh
FAIL=0
ok() { echo "OK   - $1"; }
bad() { echo "FAIL - $1"; FAIL=1; }

./gradlew -q :app:assembleRelease :instagram-de-pega:assembleDebug || exit 1
OUT=app/build/outputs/apk/release
SRC=$(ls -t $OUT/app-release*.apk | head -1)
APK=app/build/prueba-release.apk
BT=$(ls -d "$SDK"/build-tools/* | sort -V | tail -1); BT=${BT%/}
"$BT/zipalign" -f 4 "$SRC" "$APK" || exit 1
# Con java directamente: apksigner.bat se queda colgado desde Git Bash.
"$JAVA_HOME/bin/java" -jar "$BT/lib/apksigner.jar" sign --ks "$(cygpath -m ~ 2>/dev/null || echo ~)/.android/debug.keystore" --ks-pass pass:android "$APK" </dev/null || exit 1

adb uninstall "$PKG" >/dev/null 2>&1
adb install "$APK" || exit 1
adb install -r pruebas/instagram-de-pega/build/outputs/apk/debug/instagram-de-pega-debug.apk || exit 1
adb shell cmd locale set-app-locales "$PKG" --locales es
adb logcat -c
accessibility_on

open_step0; tap "Empezar" || FAIL=1
# Sin el permiso de batería, el asistente vuelve a salir en cada apertura.
for t in "Concentrarme" "Uso por app" "Gestionar apps"; do
  open_step0; tap "Más tarde" || FAIL=1
  if tap "$t"; then ok "abre «$t»"; else FAIL=1; fi
done
adb shell input keyevent KEYCODE_HOME; sleep 2
adb shell am start -n com.instagram.android/.MainActivity --es pantalla visor >/dev/null; sleep 5
if overlay_shown; then ok "corta Reels"; else bad "no corta Reels"; fi
if adb logcat -d -b crash | grep -A8 "$PKG"; then bad "la app se ha cerrado sola"; else ok "sin cierres"; fi
exit $FAIL
