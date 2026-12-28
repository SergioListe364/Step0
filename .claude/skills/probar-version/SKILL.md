---
name: probar-version
description: Prueba una versión de Step0 en emulador antes de publicarla. Usar al terminar una versión o cambiar el servicio de accesibilidad, para revisar el APK de publicación (R8), o para rehacer las capturas de la ficha de la tienda.
---

# Probar una versión de Step0

Comandos en Git Bash desde la raíz. Los scripts de Step0 desinstalan la app: solo en emulador, nunca en el móvil del usuario.

## 1. Compilar y arrancar

```bash
export MSYS_NO_PATHCONV=1 ANDROID_SERIAL=emulator-5554 ANDROID_HOME="$(cygpath -m "$LOCALAPPDATA/Android/Sdk")"
export JAVA_HOME="C:/Program Files/Android/Android Studio/jbr" PATH="$PATH:$(cygpath -u "$ANDROID_HOME")/platform-tools"
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :instagram-de-pega:assembleDebug
```

Emulador, en segundo plano (`-list-avds` da el nombre; `-read-only` deja intacto el AVD del usuario):

```bash
"$ANDROID_HOME/emulator/emulator.exe" -avd Medium_Phone_API_37.0 -port 5554 -read-only -no-window -no-audio -no-boot-anim -no-snapshot-save -gpu swiftshader_indirect -memory 3072
```

Listo cuando `adb shell getprop sys.boot_completed` da 1, y 20 segundos más.

## 2. Prueba de punta a punta

```bash
adb uninstall io.github.sergioliste364.step0; bash scripts/e2e.sh
```

- Sin desinstalar antes, los minutos y aperturas ya gastados dan fallos falsos.
- Tarda varios minutos: en segundo plano y con la salida en un archivo.
- Correcto: termina con código 0. El `FAIL` de «diagnóstico: tras cierre forzado» es esperado y no cuenta.
- Android 14 lo prueba el check `emulator` de GitHub en cada push, y ahí han salido errores que en Android 17 no se ven. Hay que tener los dos en verde. Para reproducir un fallo de Android 14 en local: [android-14.md](android-14.md).

## 3. APK de publicación

`bash scripts/prueba-release.sh` lo compila con R8 y comprueba que abre, recorre pantallas y corta Reels. Correcto: código 0. Con `keystore.properties` prueba el APK oficial (`app/build/outputs/apk/release/app-release.apk`); sin él, uno firmado con la clave de depuración que no se publica (`docs/firma-release.md`).

## 4. Capturas de la ficha (si ha cambiado la interfaz)

`bash scripts/capturas-tienda.sh` rehace las 8 de `fastlane/`. Júntalas en una sola imagen pequeña y mírala antes del commit: idioma correcto, sin diálogos encima.

## 5. Cerrar

`adb emu kill`. Commit, push y checks en verde. Di al usuario qué no cubre esto: móvil real (Xiaomi, Samsung), Instagram, YouTube y TikTok auténticos y TalkBack. Para publicar: `docs/publicar.md`.

## Si algo falla

- **El bloqueo no sale mientras miras la pantalla:** `uiautomator` suspende los servicios de accesibilidad mientras corre. Si quedó uno abierto: `adb shell pkill -f uiautomator`.
- **Tras `am force-stop` no bloquea nada:** Android apaga la accesibilidad de la app; hay que volver a activarla.
- **Falla casi todo en GitHub y en local no:** foco atascado en su emulador. Relanza el check una vez; si se repite, es un error real.
