# Publicar Step0 2.0

Consultado el 2026-12-28. "[sin verificar]" = no comprobado en una fuente oficial.

## 0. Antes de publicar (bloqueos)

- [ ] La 2.0 en `main`: inglés, uso real, widget, ajustes rápidos y copia local. `versionCode = 18`, `versionName = "2.0"`. Revisar que descripciones y privacidad coincidan con el código final.
- [x] **Aviso destacado y consentimiento** en la app antes de abrir los ajustes de accesibilidad: qué lee (incluida la dirección del navegador), para qué, que no se guarda ni se envía, con botones "Aceptar y abrir ajustes" y "Ahora no" (`AccessibilityConsentActivity`; comprobar en dispositivo).
- [x] Enlace a la política de privacidad dentro de la app (Play lo pide [sin verificar en esta consulta]). Solo está en la pantalla del aviso, que deja de salir tras aceptar.
- [ ] Revisar `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`: Play solo lo admite si el ahorro de batería rompe la función principal. Alternativa más segura: abrir la lista con `ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS` y quitar el permiso.
- [ ] Incluir en la app el texto de la licencia OFL de Manrope (en el repo ya está: `licencias/Manrope-OFL.txt`).
- [ ] Revisar el contacto (ahora, los issues de GitHub) y la fecha en `privacidad.md` y `privacy.md`.
- [ ] Capturas en inglés y capturas nuevas de la 2.0.

## 1. Firma y etiqueta

1. Sigue `docs/firma-release.md`. Guarda dos copias de la clave.
2. Commit final en `main`, árbol limpio.
3. `./gradlew testDebugUnitTest assembleRelease bundleRelease`
4. `apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk`
5. Etiqueta `v2.0`, súbela y crea la release de GitHub con el APK llamado `step0-2.0.apk`.

## 2. F-Droid

Se publica con una solicitud (merge request) en [fdroiddata](https://gitlab.com/fdroid/fdroiddata). Pasos: fork, rama `io.github.sergioliste364.step0`, archivo `metadata/io.github.sergioliste364.step0.yml`, `fdroid lint`, `fdroid rewritemeta`, `fdroid build`, y merge request.

Borrador [sin probar con `fdroid build`]:

```yaml
Categories:
  - Time   # [sin verificar] elegir una de la lista de fdroiddata
License: GPL-3.0-only   # decidir: -only u -or-later
SourceCode: https://github.com/SergioListe364/Step0
IssueTracker: https://github.com/SergioListe364/Step0/issues
Changelog: https://github.com/SergioListe364/Step0/releases

AutoName: Step0

RepoType: git
Repo: https://github.com/SergioListe364/Step0.git

Binaries: https://github.com/SergioListe364/Step0/releases/download/v%v/step0-%v.apk

Builds:
  - versionName: '2.0'
    versionCode: 18
    commit: PENDIENTE_hash_completo_de_v2.0
    subdir: app
    gradle:
      - yes

AllowedAPKSigningKeys: 7a3fd06c6212c8e93903e11efa13555bb3a7e8800aa49491211074660ececb79

AutoUpdateMode: Version
UpdateCheckMode: Tags
CurrentVersion: '2.0'
CurrentVersionCode: 18
```

Las descripciones, capturas y novedades salen de `fastlane/` del repo, que debe estar en la etiqueta.

**Build reproducible** (opcional, recomendado): con `Binaries` y `AllowedAPKSigningKeys`, F-Droid publica tu APK, con tu firma, solo si su compilación coincide. Así se puede actualizar entre GitHub y F-Droid. Si no lo consigues, quita esas dos líneas (F-Droid firmará con su clave). Causas habituales de diferencias: compilar con el árbol sucio, `baseline.prof` y R8.

Riesgos [sin verificar]: que el servidor de F-Droid admita Gradle 9.9, AGP 9.5, JDK 25 y compileSdk 37; y que rechace `gradle/gradle-daemon-jvm.properties` (descarga un JDK de foojay; si falla, borrarlo en `prebuild`).

Fuentes: [inclusión](https://f-droid.org/docs/Inclusion_How-To/), [formato de receta](https://f-droid.org/docs/Build_Metadata_Reference/), [builds reproducibles](https://f-droid.org/docs/Reproducible_Builds/), [descripciones y capturas](https://f-droid.org/docs/All_About_Descriptions_Graphics_and_Screenshots/).

## 3. Google Play

### Cuenta y subida

- Cuenta de desarrollador (pago único [sin verificar: 25 USD]) y verificación de identidad.
- Se sube el AAB. En la firma de apps de Play, elige **usar tu propia clave** para que la firma coincida con GitHub y F-Droid [sin verificar; no se puede cambiar después].
- Nivel de API: se exige 36 o más; Step0 usa 37.
- Ficha: textos de `fastlane/`, icono 512x512 y gráfico 1024x500 (**faltan**), de 2 a 8 capturas (las actuales, 540x1200, **no cumplen**: el lado largo no puede pasar del doble del corto).
- Política de privacidad: URL pública de `docs/privacy.md` en `main`, o GitHub Pages.

### Declaración de accesibilidad

Contenido de la app > API de accesibilidad. **No** marcar como herramienta de accesibilidad.

Texto (inglés):

> Step0 is a digital wellbeing app. Its core feature is stopping vertical short videos and enforcing app limits chosen by the user. It uses the AccessibilityService API to detect the foreground app and recognise Reels, Shorts, TikTok, Facebook Reels and Snapchat Spotlight screens, to read the address bar of Chrome, Brave, Edge, Firefox and Samsung Internet in order to detect short video pages, and to press Back or go Home and show a block screen, following rules set by the user. All processing happens on the device. Screen content and URLs are not stored, logged or transmitted. The app has no internet permission. It is not an accessibility tool.

Texto (español):

> Step0 es una app de bienestar digital. Su función principal es cortar los vídeos cortos verticales y aplicar los límites de apps que elige la persona. Usa la API AccessibilityService para detectar la app abierta y reconocer las pantallas de Reels, Shorts, TikTok, Reels de Facebook y Spotlight de Snapchat, leer la barra de dirección de Chrome, Brave, Edge, Firefox y Samsung Internet para detectar páginas de vídeos cortos, y pulsar Atrás o ir al inicio y mostrar una pantalla de bloqueo, según reglas fijadas por la persona. Todo se procesa en el dispositivo. El contenido de la pantalla y las direcciones no se guardan, registran ni envían. La app no tiene permiso de Internet. No es una herramienta de accesibilidad.

Si preguntan por datos personales: se accede a ellos en el dispositivo, no se recogen ni se comparten.

### Vídeo de prueba

Móvil real, sin cortes en el consentimiento, subtítulos en inglés, enlace de YouTube oculto:

1. Abrir Step0 y llegar al aviso destacado; mostrarlo entero, despacio.
2. Pulsar "Ahora no": no se abre la accesibilidad.
3. Volver a abrir el aviso, "Aceptar y abrir ajustes" y activar el servicio.
4. Abrir Shorts en YouTube: Step0 saca al usuario.
5. Abrir una web de Shorts en Chrome: igual.
6. Abrir una app bloqueada: pantalla de bloqueo.

### Seguridad de los datos

- ¿Recoge o comparte datos de usuario?: **No** (Play cuenta como "recoger" solo lo que sale del dispositivo).
- Con "No" no se piden cifrado en tránsito ni solicitud de borrado.
- URL de privacidad: obligatoria igualmente.

### Otras declaraciones

- Anuncios: no. Acceso a la app: sin inicio de sesión.
- Clasificación de contenido: cuestionario como app de utilidad, sin violencia, sexo, apuestas, compras, contenido de usuarios ni ubicación. Resultado esperado: para todos [sin verificar].
- Público objetivo: 13 años o más; no dirigida a niños.
- Declaración de apps de salud y funciones financieras: responder lo que pida la consola [sin verificar si el bienestar digital cuenta como salud].
- Acceso al uso: comprobar si la consola pide declaración [sin verificar].

### Prueba cerrada

Cuentas personales creadas después del 13-11-2023: al menos **12 probadores** apuntados **14 días seguidos**; luego "Solicitar producción" (revisión de una semana aprox.). Las cuentas de organización no lo necesitan [sin verificar].

Fuentes: [accesibilidad](https://support.google.com/googleplay/android-developer/answer/10964491), [prueba cerrada](https://support.google.com/googleplay/android-developer/answer/14151465), [seguridad de los datos](https://support.google.com/googleplay/android-developer/answer/10787469), [nivel de API](https://support.google.com/googleplay/android-developer/answer/11926878), [gráficos](https://support.google.com/googleplay/android-developer/answer/9866151), [clasificación](https://support.google.com/googleplay/android-developer/answer/9859455), [batería](https://developer.android.com/training/monitoring-device-state/doze-standby).

## 4. Verificación de desarrollador

Desde el 30-09-2026 se aplica en Brasil, Indonesia, Singapur y Tailandia; en 2027, en todo el mundo. Hazlo aunque solo publiques fuera de Play:

1. Verifica tu identidad en Play Console (o Android Developer Console si no usas Play).
2. Registra el paquete `io.github.sergioliste364.step0` con la huella SHA-256 de tu clave.
3. Si F-Droid o Play firman con otra clave, añade también esa huella.

Fuentes: [programa](https://developer.android.com/developer-verification), [apps de código abierto](https://developer.android.com/developer-verification/guides/open-source-app-registration.md.txt).
