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

# 1) Step0 no tiene que aparecer en recientes: así no se puede deslizar ni cerrar a la fuerza desde ahí.
in_overview() {
  adb shell input keyevent KEYCODE_APP_SWITCH; sleep 3
  adb shell uiautomator dump --compressed /sdcard/ui.xml || true
  adb shell cat /sdcard/ui.xml > /tmp/ui.xml || true
  log "Bloques de recientes de Step0:"
  adb shell dumpsys activity recents | grep -A25 "A=.*$PKG\|I=$PKG" | grep -iE "Task\{|exclude|isVisible|inRecents|mUserSetup|effectiveUid" | head -20
  adb shell input keyevent KEYCODE_HOME; sleep 1
  grep -o 'content-desc="[^"]*"' /tmp/ui.xml | sort -u | head -20
}
open_step0
adb shell am start -W -a android.settings.SETTINGS >/dev/null; sleep 2
log "Recientes (con Step0 abierta antes que Ajustes):"
in_overview
if grep -q 'Step0' /tmp/ui.xml; then
  log "FAIL - Step0 aparece en recientes: se puede deslizar y cerrar a la fuerza"; FAIL=1
elif grep -qi 'settings\|ajustes' /tmp/ui.xml; then
  log "OK   - Step0 no aparece en recientes (Ajustes sí)"
else
  log "AVISO - no se pudo leer la vista de recientes"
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
