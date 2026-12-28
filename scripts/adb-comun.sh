# Funciones comunes de prueba-release.sh y capturas-tienda.sh (se carga con "source").
export MSYS_NO_PATHCONV=1
SDK=${ANDROID_HOME:-$(cygpath -m "$LOCALAPPDATA/Android/Sdk")}
export ANDROID_HOME="$SDK"
export PATH="$PATH:$(cygpath -u "$SDK/platform-tools" 2>/dev/null || echo "$SDK/platform-tools")"
export JAVA_HOME="${JAVA_HOME:-C:/Program Files/Android/Android Studio/jbr}"
PKG=io.github.sergioliste364.step0
SVC=$PKG/$PKG.vertical.VerticalContentBlockerService

# Estos scripts desinstalan Step0: en un móvil real se perderían sus datos.
[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" = 1 ] || { echo "Solo en un emulador (elige uno con ANDROID_SERIAL)"; exit 1; }

# Con animaciones, uiautomator no encuentra ningún texto ("could not get idle state").
for k in window_animation_scale transition_animation_scale animator_duration_scale; do adb shell settings put global $k 0; done

open_step0() { adb shell input keyevent KEYCODE_HOME; sleep 1; adb shell am start -W -n "$PKG/.MainActivity" >/dev/null; sleep 4; }
overlay_shown() { adb shell dumpsys window windows | grep -q Step0Block; }
accessibility_on() {
  adb shell settings put secure enabled_accessibility_services "$SVC"
  adb shell settings put secure accessibility_enabled 1
  sleep 3
}
# Un elemento por línea: texto o descripción, y su posición.
ui() {
  adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1
  adb exec-out cat /sdcard/u.xml | tr '>' '\n' | grep -oE '(text|content-desc|bounds)="[^"]+"' | paste -sd' ' | sed 's/ bounds=\("[^"]*"\)/ \1\n/g'
}
# Toca el primer elemento que contenga $1.
tap() {
  local line
  for _ in 1 2 3; do
    line=$(ui | grep -F -- "$1" | head -1)
    if [ -n "$line" ]; then
      adb shell input tap $(echo "$line" | grep -oE '\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"$' | tr -c '0-9\n' ' ' | awk '{print int(($1+$3)/2), int(($2+$4)/2)}')
      sleep 2; return 0
    fi
    sleep 1
  done
  echo "FAIL - no encuentro \"$1\""; return 1
}
