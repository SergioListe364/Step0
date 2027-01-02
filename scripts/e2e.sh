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
# El emulador está en inglés y las búsquedas de texto son en español (solo Android 13+).
adb shell cmd locale set-app-locales "$PKG" --locales es >/dev/null 2>&1 || true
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

# Alguna vez el emulador arranca con el foco atascado en la pantalla de inicio y falla todo lo demás.
for i in 1 2 3; do
  adb shell am start -W -a android.settings.SETTINGS >/dev/null; sleep 4
  if adb shell dumpsys window | grep mCurrentFocus | grep -q com.android.settings; then break; fi
  [ $i = 3 ] && { echo "El emulador no cambia el foco de ventana"; exit 1; }
  log "Foco atascado: se reinicia el emulador"
  adb reboot; adb wait-for-device
  until [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ]; do sleep 2; done
  sleep 15
done
adb shell input keyevent KEYCODE_HOME; sleep 1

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
  local name="$1" target="${2:-$TARGET}"
  adb shell input keyevent KEYCODE_HOME; sleep 1
  adb shell monkey -p "$target" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1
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

# 5) Concentración: se bloquea todo menos lo permitido, sin reglas por app.
debug() { adb shell am broadcast -n "$PKG/.DebugRuleReceiver" "$@" >/dev/null; sleep 2; }
# Abre una app y comprueba que NO sale la pantalla de bloqueo.
check_open() {
  local name="$1" target="$2" shown=0
  adb shell input keyevent KEYCODE_HOME; sleep 1
  adb shell monkey -p "$target" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1
  for _ in $(seq 1 5); do sleep 1; if overlay_shown; then shown=1; fi; done
  if [ $shown = 0 ] && focus | grep -q "$target"; then log "OK   - $name: se puede usar"
  else log "FAIL - $name: bloqueado o sin abrir ($(focus))"; FAIL=1; fi
}
debug --es pkg "$TARGET"
CLOCK=""; OTHER=""
# Contactos pide permisos al abrirse y taparía la prueba.
for p in READ_CONTACTS WRITE_CONTACTS GET_ACCOUNTS POST_NOTIFICATIONS READ_PHONE_STATE CALL_PHONE; do
  adb shell pm grant com.google.android.contacts android.permission.$p >/dev/null 2>&1
done
for p in com.google.android.deskclock com.android.deskclock com.google.android.contacts com.android.contacts com.android.camera2 com.android.chrome; do
  adb shell cmd package resolve-activity --brief -c android.intent.category.LAUNCHER -a android.intent.action.MAIN "$p" | grep -q / || continue
  case $p in *deskclock) CLOCK=${CLOCK:-$p};; *) OTHER=${OTHER:-$p};; esac
done
log "Concentración con $OTHER (reloj: $CLOCK)"
[ -n "$OTHER" ] && [ -n "$CLOCK" ] || { log "FAIL - faltan apps para probar la concentración"; FAIL=1; }

check_open "sin sesión" "$OTHER"
debug --ei focus_min 30
check_block "sesión de concentración" "$OTHER"
check_open "Ajustes durante la sesión" com.android.settings
check_open "Reloj durante la sesión" "$CLOCK"
adb shell "run-as $PKG kill -9 \$(pidof $PKG)" 2>/dev/null || adb shell am kill "$PKG"; sleep 6
check_block "sesión tras matar el proceso" "$OTHER"
debug --ei focus_min 30 --es allowed "$OTHER"
check_open "app permitida durante la sesión" "$OTHER"
debug --ez focus_stop true
check_open "sesión terminada antes de tiempo" "$OTHER"

# Pomodoro de 1 min + 1 min de descanso: la app de descanso solo se abre en la pausa y se cierra sola al acabar.
adb shell input keyevent KEYCODE_HOME; sleep 1
debug --ei work 1 --ei rest 1 --ei rounds 2 --es rest_app "$OTHER"
T0=$(date +%s)
check_block "app de descanso mientras trabajas" "$OTHER"
sleep $(( 63 - ($(date +%s) - T0) ))
check_open "app de descanso en la pausa" "$OTHER"
sleep $(( 124 - ($(date +%s) - T0) ))
if overlay_shown; then log "OK   - al acabar la pausa se cierra sola"
else log "FAIL - la pausa ha acabado y $OTHER sigue abierta ($(focus))"; FAIL=1; fi
adb shell input keyevent KEYCODE_BACK; sleep 2
sleep $(( 184 - ($(date +%s) - T0) ))
check_open "Pomodoro terminado" "$OTHER"
log "Avisos: $(adb shell dumpsys notification --noredact | grep -E 'android.title=.*(Sesi|Descanso|Concentra)' | sort -u | tr -s ' ' | head -5)"
adb shell input keyevent KEYCODE_HOME; sleep 1
debug --es pkg "$TARGET" --ei rule 0

# 5b) Pausa: hay que esperar para poder abrir la app, y descartarla lleva al inicio.
debug --es pkg "$CLOCK"
debug --es pause "$CLOCK" --ez on true
check_block "pausa antes de abrir (descartada con atrás)" "$CLOCK"
# El botón de abrir es el último de la pantalla (vale con barra de gestos y con tres botones).
read -r W H < <(adb shell wm size | tail -1 | tr -d '\r' | sed 's/.*: //; s/x/ /')
DPI=$(adb shell wm density | tail -1 | tr -d '\r' | sed 's/.*: //')
tap_open() { adb shell input tap $((W / 2)) $((H - 50 * DPI / 160)); }
adb shell monkey -p "$CLOCK" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; sleep 4
tap_open; sleep 1
if overlay_shown; then log "OK   - la pausa no se puede saltar antes de tiempo"
else log "FAIL - la pausa se salta sin esperar ($(focus))"; FAIL=1; fi
sleep 9; tap_open; sleep 2
if ! overlay_shown && focus | grep -q "$CLOCK"; then log "OK   - tras la espera se abre la app"
else log "FAIL - tras la espera no se abre ($(focus))"; FAIL=1; fi
check_open "app abierta tras la pausa: no vuelve a preguntar enseguida" "$CLOCK"
debug --es pause "$CLOCK" --ez on false
adb shell input keyevent KEYCODE_HOME; sleep 1

# 6) Reels, con una app de pega que usa los mismos nombres internos que Instagram.
IG=com.instagram.android
adb install -r pruebas/instagram-de-pega/build/outputs/apk/debug/instagram-de-pega-debug.apk
ig() { adb shell am start -W -n "$IG/.MainActivity" --es pantalla "$1" >/dev/null; }
ig_top() { focus | grep -q "$IG"; }
# Pasa por las pantallas $3... y comprueba si el visor se queda abierto (si) o se cierra (no).
check_reel() {
  local name="$1" want="$2" got=si; shift 2
  adb shell input keyevent KEYCODE_HOME; sleep 4
  for p in "$@"; do ig "$p"; sleep 1.5; done
  sleep 1; if overlay_shown; then got=no; fi
  if [ $got = "$want" ]; then log "OK   - $name"; else log "FAIL - $name ($(focus))"; FAIL=1; fi
}
debug --es reels ALL
check_reel "bloquear todos: se cierra el de un chat" no inicio chat visor
adb shell input keyevent KEYCODE_BACK; sleep 1
debug --es reels FRIENDS
check_reel "permitir los que te mandan: se cierra el del inicio" no inicio visor
adb shell input keyevent KEYCODE_BACK; sleep 1
check_reel "permitir los que te mandan: se abre el de un chat" si inicio chat visor
adb shell input swipe 540 1700 540 300 200
for _ in 1 2 3 4 5; do sleep 1; if overlay_shown; then break; fi; done
if overlay_shown; then log "OK   - al deslizar al siguiente reel se cierra"; else log "FAIL - se puede seguir deslizando reels ($(focus))"; FAIL=1; fi
adb shell input keyevent KEYCODE_BACK; sleep 1
debug --es reels FOLLOWED
check_reel "gente que sigues: se abre el de una cuenta seguida" si inicio visor
adb shell input keyevent KEYCODE_BACK; sleep 1
check_reel "gente que sigues: se cierra el de una cuenta ajena" no inicio ajeno
adb shell input keyevent KEYCODE_BACK; sleep 1
check_reel "gente que sigues: se abre el ajeno que te mandan" si inicio chat ajeno
adb shell input keyevent KEYCODE_BACK; sleep 1
debug --es reels SECTION
check_reel "solo la sección: se abre el del inicio" si inicio visor
check_reel "solo la sección: se cierra la pestaña Reels" no inicio pestana
adb shell input keyevent KEYCODE_BACK; sleep 1
# Explorar: con el ajuste puesto se ve el buscador, y "atrás" desde él lleva al inicio de Instagram.
check_ig() {
  if adb shell dumpsys activity "$IG" | grep -q "$2"; then log "OK   - $1"; else log "FAIL - $1 ($(focus))"; FAIL=1; fi
}
debug --ez explore false; adb shell input keyevent KEYCODE_HOME; sleep 4
ig inicio; sleep 1; ig explorar; sleep 2
check_ig "Explorar sin el ajuste: se ve la cuadrícula" grid_card_layout_container
debug --ez explore true
ig inicio; sleep 1; ig explorar; sleep 2
check_ig "ocultar Explorar: se abre el buscador" 'EditText{.*action_bar_search_edit_text'
adb shell input keyevent KEYCODE_BACK; sleep 1; adb shell input keyevent KEYCODE_BACK; sleep 2
check_ig "ocultar Explorar: al volver del buscador, al inicio" row_feed_photo_imageview
debug --ez explore false

# 6b) Aperturas y grupos.
debug --es pkg "$CLOCK"
debug --es opens "$CLOCK" --ei max 1
check_open "aperturas: la primera se abre" "$CLOCK"
check_open "aperturas: volver enseguida no cuenta" "$CLOCK"
adb shell input keyevent KEYCODE_HOME; sleep 35
check_block "aperturas: la segunda no se abre" "$CLOCK"
debug --es opens "$CLOCK" --ei max 0
check_open "aperturas: sin máximo vuelve a abrirse" "$CLOCK"
adb shell input keyevent KEYCODE_HOME; sleep 1
debug --es group "$CLOCK,$OTHER" --ei min 1
check_open "grupo: con tiempo se abre" "$OTHER"
for _ in $(seq 1 14); do sleep 5; if overlay_shown; then break; fi; done
if overlay_shown; then log "OK   - grupo: al agotar el tiempo se cierra"
else log "FAIL - grupo: sigue abierta tras 1 minuto ($(focus))"; FAIL=1; fi
adb shell input keyevent KEYCODE_BACK; sleep 2
check_block "grupo: la otra app también" "$CLOCK"
debug --es group -
check_open "grupo: borrado, vuelve a abrirse" "$CLOCK"
adb shell input keyevent KEYCODE_HOME; sleep 1

# 6c) Vídeos verticales en el navegador.
BROWSER=com.android.chrome
if adb shell pm path "$BROWSER" >/dev/null 2>&1; then
  adb shell am set-debug-app --persistent "$BROWSER"
  adb shell "echo 'chrome --disable-fre --no-default-browser-check --no-first-run' > /data/local/tmp/chrome-command-line"
  adb shell pm grant "$BROWSER" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1
  adb shell am force-stop "$BROWSER"
  web() { adb shell am start -a android.intent.action.VIEW -d "$1" -p "$BROWSER" >/dev/null; for _ in $(seq 1 10); do sleep 1; if overlay_shown; then return 0; fi; done; return 1; }
  if web "https://example.com/"; then log "FAIL - navegador: una página normal no se puede cerrar"; FAIL=1; else log "OK   - navegador: página normal abierta ($(focus))"; fi
  for u in "https://www.youtube.com/shorts/aqz-KE-bpKQ" "https://www.tiktok.com/"; do
    if web "$u"; then log "OK   - navegador: se cierra $u"; else log "FAIL - navegador: sigue abierto $u ($(focus))"; FAIL=1; fi
    adb shell input keyevent KEYCODE_BACK; sleep 2
  done
  adb shell am clear-debug-app
  adb shell input keyevent KEYCODE_HOME; sleep 1
fi

# 7) Diagnóstico (no cuenta como fallo): un cierre forzado hace que Android apague la accesibilidad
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
