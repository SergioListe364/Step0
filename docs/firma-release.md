# Firma de release

Los APK que se publican van firmados con una clave propia, no con la de depuración
(Play Protect desconfía mucho más de las apps firmadas con la clave de depuración).

- La clave (`.jks`) y sus contraseñas **nunca** se suben al repositorio: `*.jks` y
  `keystore.properties` están en `.gitignore`.
- Guarda siempre una copia de seguridad de la clave. Si se pierde, no se puede
  publicar una actualización: Android solo acepta actualizar una app firmada con la
  misma clave.

## Compilar el APK firmado

1. Copia `keystore.properties.example` como `keystore.properties` en la raíz y pon la
   ruta de la clave y sus contraseñas (o usa las variables de entorno que indica).
2. `./gradlew assembleRelease`
3. El APK queda en `app/build/outputs/apk/release/app-release.apk`.

Sin `keystore.properties` ni variables de entorno, `assembleRelease` genera un APK sin
firmar que no se puede instalar.

## Huella de la clave actual

SHA-256 del certificado:
`7A:3F:D0:6C:62:12:C8:E9:39:03:E1:1E:FA:13:55:5B:B3:A7:E8:80:0A:A4:94:91:21:10:74:66:0E:CE:CB:79`

Sirve para comprobar que un APK es oficial:
`apksigner verify --print-certs step0.apk`
