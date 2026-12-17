#!/usr/bin/env bash
# Prueba de punta a punta en un emulador: el bloqueo tiene que seguir funcionando
# aunque el usuario cierre Step0 desde recientes o Android mate su proceso.
set -uo pipefail

PKG=io.github.sergioliste364.step0
SVC=$PKG/$PKG.vertical.VerticalContentBlockerService
APK=app/build/outputs/apk/debug/app-debug.apk
FAIL=0

log() { echo "== $*"; }

adb install -r "$APK"
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0

# App objetivo: la primera con icono que exista en esta imagen.
TARGET=""
for p in com.google.android.deskclock com.android.deskclock com.google.android.contacts com.android.contacts com.android.calculator2 com.google.android.calculator com.android.chrome; do
  if adb shell cmd package resolve-activity --brief -c android.intent.category.LAUNCHER -a android.intent.action.MAIN "$p" | grep -q /; then
    TARGET=$p; break
  fi
done
log "App objetivo: $TARGET"
[ -n "$TARGET" ] || { echo "No hay app objetivo"; exit 1; }

# Activar la accesibilidad (lo que hace el usuario a mano).
adb shell settings put secure enabled_accessibility_services "$SVC"
adb shell settings put secure accessibility_enabled 1
sleep 3

open_step0() { adb shell am start -W -n "$PKG/.MainActivity" >/dev/null; sleep 2; }

# Bloquear la app objetivo.
open_step0
adb shell am broadcast -n "$PKG/.DebugRuleReceiver" --es pkg "$TARGET" --ei rule 0
sleep 2
adb shell input keyevent KEYCODE_HOME
sleep 1

focus() { adb shell dumpsys window | grep -E "mCurrentFocus" | head -1; }

# Abre la app objetivo y mira si sale la pantalla de bloqueo.
check_block() {
  local name="$1"
  adb shell input keyevent KEYCODE_HOME; sleep 1
  adb shell monkey -p "$TARGET" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1
  local ok=0
  for _ in $(seq 1 10); do
    sleep 1
    if focus | grep -q BlockActivity; then ok=1; break; fi
  done
  log "Proceso de Step0: $(adb shell pidof $PKG || echo 'ninguno')"
  if [ $ok = 1 ]; then
    log "OK   - $name: bloqueado"
  else
    log "FAIL - $name: NO bloqueado ($(focus))"
    FAIL=1
  fi
  adb shell input keyevent KEYCODE_HOME; sleep 1
}

check_block "con Step0 recién abierto"

# 1) Cerrar Step0 deslizándolo en recientes, como haría el usuario.
open_step0
adb shell input keyevent KEYCODE_APP_SWITCH; sleep 2
read -r W H < <(adb shell wm size | tail -1 | sed 's/.*: //; s/x/ /')
adb shell input swipe $((W/2)) $((H/2)) $((W/2)) $((H/10)) 200; sleep 2
adb shell input keyevent KEYCODE_HOME; sleep 2
log "Recientes tras deslizar:"; adb shell dumpsys activity recents | grep -E "Recent #|baseIntent" | head -6
check_block "tras cerrar Step0 desde recientes"

# 2) Android mata el proceso en segundo plano.
open_step0
adb shell input keyevent KEYCODE_HOME; sleep 1
adb shell am kill "$PKG"; sleep 2
check_block "tras matar el proceso (am kill)"

# 3) Proceso muerto de golpe (como hacen algunas marcas al ahorrar batería).
adb shell "kill -9 \$(pidof $PKG)" 2>/dev/null || adb shell "run-as $PKG kill -9 \$(pidof $PKG)" 2>/dev/null || true
sleep 6
check_block "tras matar el proceso de golpe (kill -9)"

# 4) Pasado un rato sin abrir Step0.
sleep 60
check_block "un minuto después, sin abrir Step0"

# 5) Cierre forzado: lo que hacen muchas marcas (Xiaomi, Samsung, Huawei...) al deslizar en recientes.
log "Recientes ahora:"; adb shell dumpsys activity recents | grep -E "Recent #" | head -6
adb shell am force-stop "$PKG"; sleep 3
log "Servicios activados tras force-stop: $(adb shell settings get secure enabled_accessibility_services)"
adb shell dumpsys accessibility | grep -iE "Bound services|Enabled services|Crashed" | head -5
check_block "tras cierre forzado (force-stop), sin abrir Step0"
open_step0; adb shell input keyevent KEYCODE_HOME; sleep 2
check_block "tras cierre forzado y volver a abrir Step0"

log "Estado del servicio:"
adb shell dumpsys accessibility | grep -iE "step0|Bound services|Enabled services" | head -10
log "Errores de Step0 en logcat:"
adb logcat -d -b crash | tail -40
adb logcat -d | grep -iE "step0|AccessibilityManager" | tail -40

exit $FAIL
