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

# Dejar Step0 configurado como lo deja el asistente: bienvenida vista, batería e informe.
adb shell dumpsys deviceidle whitelist +"$PKG"
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS || true
adb shell am broadcast -n "$PKG/.DebugRuleReceiver" --es flag welcome_seen
sleep 1

# Bloquear la app objetivo.
open_step0
adb shell am broadcast -n "$PKG/.DebugRuleReceiver" --es pkg "$TARGET" --ei rule 0
sleep 2
adb shell input keyevent KEYCODE_HOME
sleep 1

visible_step0_tasks() {
  adb shell dumpsys activity recents | grep "baseIntent=.*cmp=$PKG/" | while read -r line; do
    flg=$(echo "$line" | sed -n 's/.*flg=\(0x[0-9a-f]*\).*/\1/p')
    [ -z "$flg" ] && flg=0x0
    if [ $(( flg & 0x00800000 )) -eq 0 ]; then echo "$line"; fi
  done
}

focus() { adb shell dumpsys window | grep -E "mCurrentFocus" | head -1; }
# La pantalla de bloqueo es una ventana del servicio llamada Step0Block (no una actividad).
overlay_shown() { adb shell dumpsys window windows | grep -q "Step0Block"; }

# Abre la app objetivo y mira si sale la pantalla de bloqueo.
check_block() {
  local name="$1"
  adb shell input keyevent KEYCODE_HOME; sleep 1
  adb shell monkey -p "$TARGET" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1
  local ok=0
  for _ in $(seq 1 10); do
    sleep 1
    if overlay_shown; then ok=1; break; fi
  done
  log "Proceso de Step0: $(adb shell pidof $PKG || echo 'ninguno')"
  if [ $ok = 1 ]; then
    log "OK   - $name: bloqueado"
  else
    log "FAIL - $name: NO bloqueado ($(focus))"
    FAIL=1
  fi
  # "Atrás" cierra la pantalla de bloqueo.
  sleep 1
  log "Foco con la pantalla de bloqueo: $(focus) · debajo: $(adb shell dumpsys activity activities | grep -m1 topResumedActivity)"
  adb shell input keyevent KEYCODE_BACK; sleep 2
  if overlay_shown; then
    log "FAIL - $name: la pantalla de bloqueo no se cierra con atrás (foco: $(focus))"; FAIL=1
    adb shell dumpsys window windows | grep -E "Window\{.*(Step0Block|deskclock)" | head -5
    adb shell input keyevent KEYCODE_BACK; sleep 2
  fi
  adb shell input keyevent KEYCODE_HOME; sleep 2
  if [ -n "$(visible_step0_tasks)" ]; then
    log "FAIL - $name: queda una tarjeta de Step0 en recientes"; FAIL=1
  fi
}

check_block "con Step0 recién abierto"

# 1) Step0 no tiene que quedar en recientes al salir: así no se puede deslizar ni cerrar a la fuerza.
#    Una tarea sale en recientes si existe y no tiene el flag FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS (0x00800000).
open_step0
adb shell input keyevent KEYCODE_HOME; sleep 2
log "Tareas de Step0 en recientes:"; adb shell dumpsys activity recents | grep "cmp=$PKG/" || echo "(ninguna)"
if [ -n "$(visible_step0_tasks)" ]; then
  log "FAIL - Step0 sigue en recientes al salir: se puede deslizar y cerrar a la fuerza"; FAIL=1
else
  log "OK   - Step0 no queda en recientes al salir"
fi
check_block "tras pasar por recientes"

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

# 5) Diagnóstico (no cuenta como fallo): un cierre forzado hace que Android apague la accesibilidad
#    de Step0. Por eso Step0 no sale en recientes. Si pasa, el panel pide reactivarla.
SAVED_FAIL=$FAIL
adb shell am force-stop "$PKG"; sleep 3
log "Servicios activados tras force-stop: $(adb shell settings get secure enabled_accessibility_services)"
check_block "diagnóstico: tras cierre forzado"
FAIL=$SAVED_FAIL

log "Estado del servicio:"
adb shell dumpsys accessibility | grep -iE "step0|Bound services|Enabled services" | head -10
log "Errores de Step0 en logcat:"
adb logcat -d -b crash | tail -40
adb logcat -d | grep -iE "step0|AccessibilityManager" | tail -40

exit $FAIL
