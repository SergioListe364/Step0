Step0 1.0.1 viene firmado con la clave de release propia del proyecto en lugar de la de depuración. Es el primer paso para que Google Play Protect deje de marcarlo.

**Importante si ya tienes Step0 instalado**: desinstala la versión 1.0 antes de instalar esta. Al cambiar de firma, Android no deja actualizar encima. Tendrás que volver a pasar el asistente y dar los permisos.

**Qué cambia**
- APK firmado con clave de release (no depurable) y más ligero.
- Las funciones son las mismas que en la 1.0.

**Instalar**: descarga `step0-1.0.1.apk`, ábrelo en el móvil, permite instalar desde esta fuente y sigue el asistente. Android 8.0 o superior.

**Comprobar que el APK es oficial**: la huella SHA-256 del certificado es
`7A:3F:D0:6C:62:12:C8:E9:39:03:E1:1E:FA:13:55:5B:B3:A7:E8:80:0A:A4:94:91:21:10:74:66:0E:CE:CB:79`
(`apksigner verify --print-certs step0-1.0.1.apk`).
