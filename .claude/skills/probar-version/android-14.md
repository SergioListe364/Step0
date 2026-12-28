# Emulador de Android 14 en local

El SDK de este PC no tiene `sdkmanager`, así que la imagen se instala a mano (más de 1 GB de descarga). Es la misma que usa GitHub: API 34, `google_apis`, x86_64.

1. Busca el nombre del zip `x86_64-34_r*.zip` en `https://dl.google.com/android/repository/sys-img/google_apis/sys-img2-3.xml` y descárgalo de esa misma carpeta. Comprueba el tamaño y la suma que da el XML.
2. Extráelo en `$ANDROID_HOME/system-images/android-34/google_apis/` con `/c/Windows/System32/tar.exe -xf`. Queda la carpeta `x86_64`.
3. Crea el AVD copiando la configuración del que ya existe:

```bash
A=~/.android/avd; mkdir -p $A/step0_api34.avd
printf 'avd.ini.encoding=UTF-8\npath=%s\npath.rel=avd\\step0_api34.avd\ntarget=android-34\n' "$(cygpath -w $A/step0_api34.avd)" > $A/step0_api34.ini
sed -e 's/^PlayStore.enabled=.*/PlayStore.enabled=no/;s/Medium_Phone_API_37.0/step0_api34/;s/Medium Phone API 37.0/step0_api34/;s#^image.sysdir.1=.*#image.sysdir.1=system-images\\android-34\\google_apis\\x86_64\\#;s/google_apis_playstore/google_apis/;s/Google Play/Google APIs/;s/android-37.0/android-34/;s/^hw.cpu.ncore=.*/hw.cpu.ncore=2/' $A/Medium_Phone.avd/config.ini > $A/step0_api34.avd/config.ini
```

4. Arráncalo con `-avd step0_api34 -port 5556 -no-snapshot` y usa `ANDROID_SERIAL=emulator-5556`.
5. Al acabar, borra solo lo creado aquí: el zip, `system-images/android-34` (si no estaba antes), `step0_api34.avd` y `step0_api34.ini`.
