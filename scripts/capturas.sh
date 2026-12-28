#!/usr/bin/env bash
# Recorre la app en un emulador y guarda capturas de cada pantalla en $1 (por defecto capturas/).
# Usa el APK de depuración (necesita DebugRuleReceiver para preparar los datos de ejemplo).
set -uo pipefail

PKG=io.github.sergioliste364.step0
SVC=$PKG/$PKG.vertical.VerticalContentBlockerService
APK=${APK:-app/build/outputs/apk/debug/app-debug.apk}
OUT=${1:-capturas}
mkdir -p "$OUT"

log() { echo "== $*"; }
debug() { adb shell am broadcast -n "$PKG/.DebugRuleReceiver" "$@" >/dev/null; sleep 1; }
shot() { sleep 2; adb exec-out screencap -p > "$OUT/$1.png"; log "captura $1"; }
# Sin force-stop: Android apaga la accesibilidad de una app cerrada a la fuerza.
open_step0() { adb shell input keyevent KEYCODE_HOME; sleep 1; adb shell am start -W -n "$PKG/.MainActivity" >/dev/null; sleep 3; }
launch() { adb shell monkey -p "$1" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; }

# Toca el primer elemento cuyo texto (o descripción) contenga $1.
tap_text() {
  for _ in 1 2 3; do
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    xy=$(python3 - "$1" <<'EOF'
import re, sys, xml.etree.ElementTree as ET
want = sys.argv[1]
for n in ET.parse('/tmp/ui.xml').iter('node'):
    if want in (n.get('text') or '') or want in (n.get('content-desc') or ''):
        x1, y1, x2, y2 = map(int, re.findall(r'\d+', n.get('bounds')))
        print((x1 + x2) // 2, (y1 + y2) // 2)
        break
EOF
)
    if [ -n "$xy" ]; then adb shell input tap $xy; sleep 1.5; return 0; fi
    sleep 1
  done
  log "no encuentro \"$1\""; return 1
}

adb install -r "$APK"
# Los toques buscan textos en español (elegir idioma por app existe desde Android 13).
adb shell cmd locale set-app-locales "$PKG" --locales es >/dev/null 2>&1 || true
for k in window_animation_scale transition_animation_scale animator_duration_scale; do adb shell settings put global $k 0; done
adb shell cmd uimode night no

# Tres apps de ejemplo que existan en esta imagen.
APPS=()
for p in com.google.android.youtube com.google.android.apps.maps com.google.android.deskclock com.android.deskclock \
  com.google.android.contacts com.android.contacts com.google.android.calculator com.android.calculator2 com.android.chrome; do
  if adb shell cmd package resolve-activity --brief -c android.intent.category.LAUNCHER -a android.intent.action.MAIN "$p" | grep -q /; then
    APPS+=("$p")
  fi
done
log "Apps: ${APPS[*]}"
BLOCK=${APPS[0]}; TIMER=${APPS[1]}; DONE=${APPS[2]}

# --- Asistente ---
open_step0
shot 01-bienvenida
tap_text "Cuántas horas pierdo" && shot 02-horas-al-ano
adb shell input keyevent KEYCODE_BACK; sleep 1

debug --es flag welcome_seen
open_step0
shot 03-ajustes-restringidos

debug --es flag restricted_confirmed
open_step0
shot 04-accesibilidad

# Datos de ejemplo antes de que arranque el servicio (lee el uso al conectarse).
debug --ez demo true
debug --es pkg "$BLOCK" --ei rule 0
debug --es pkg "$TIMER" --ei rule 45 --es used_pkg "$TIMER" --ei used_min 27
debug --es pkg "$DONE" --ei rule 1 --es used_pkg "$DONE" --ei used_min 1
adb shell settings put secure enabled_accessibility_services "$SVC"
adb shell settings put secure accessibility_enabled 1
sleep 3
open_step0
shot 05-bateria

adb shell dumpsys deviceidle whitelist +"$PKG" >/dev/null
open_step0
shot 06-informe-semanal
tap_text "Ahora no" && shot 07-listo

# --- Panel ---
tap_text "Ir a mi panel" && shot 08-panel
adb shell input swipe 540 1700 540 700 400; shot 09-panel-abajo
tap_text "Gestionar apps" && shot 10-apps
tap_text "min al día" && shot 11-regla-de-una-app
adb shell input keyevent KEYCODE_BACK; sleep 1
adb shell input keyevent KEYCODE_BACK; sleep 1
adb shell input keyevent KEYCODE_HOME; sleep 2

# --- Pantallas de bloqueo ---
launch "$BLOCK"; sleep 4; shot 12-app-bloqueada
adb shell input keyevent KEYCODE_BACK; sleep 2
launch "$DONE"; sleep 4; shot 13-se-acabo-el-tiempo
adb shell input keyevent KEYCODE_BACK; sleep 2

# --- Concentración ---
open_step0
tap_text "Concentrarme" && shot 16-concentracion
adb shell input swipe 540 1700 540 500 400; shot 17-concentracion-abajo
tap_text "Apps permitidas" && shot 18-elegir-apps
tap_text "Listo"
tap_text "horario" && shot 19-horario
adb shell input keyevent KEYCODE_BACK; sleep 1
adb shell input swipe 540 700 540 1900 400
tap_text "Pomodoro" && shot 20-pomodoro
debug --ei work 25 --ei rest 5 --ei rounds 4 --es allowed "$TIMER"
shot 21-sesion-en-marcha
adb shell input keyevent KEYCODE_BACK; shot 22-panel-con-sesion
adb shell input keyevent KEYCODE_HOME; sleep 1
OTHER=com.google.android.contacts
launch "$OTHER"; sleep 4; shot 23-bloqueada-por-concentracion
adb shell input keyevent KEYCODE_BACK; sleep 2
debug --ez focus_stop true
open_step0
adb shell input swipe 540 1700 540 700 400; sleep 1
tap_text "Bloquear todos" && shot 24-reels-de-instagram
adb shell input keyevent KEYCODE_BACK; sleep 1

# --- Modo oscuro ---
adb shell cmd uimode night yes; sleep 2
open_step0
shot 14-panel-oscuro
tap_text "Concentrarme" && shot 25-concentracion-oscuro
adb shell input keyevent KEYCODE_HOME; sleep 2
launch "$BLOCK"; sleep 4; shot 15-app-bloqueada-oscuro
adb shell input keyevent KEYCODE_BACK; sleep 1
adb shell cmd uimode night no

ls -la "$OUT"
