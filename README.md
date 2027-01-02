# Step0

Español · [English](README.en.md)

**Recupera las horas que se te van deslizando vídeos.** Step0 es una app Android gratuita y de código abierto que corta Reels, Shorts y TikTok sin bloquearte el resto del móvil. Sin cuentas, sin Internet, sin anuncios.

<p align="center">
  <img src="docs/capturas/01-bienvenida.png" width="22%" alt="Bienvenida">
  <img src="docs/capturas/08-panel.png" width="22%" alt="Panel principal">
  <img src="docs/capturas/12-app-bloqueada.png" width="22%" alt="App bloqueada">
  <img src="docs/capturas/14-panel-oscuro.png" width="22%" alt="Panel en modo oscuro">
</p>

**[Descargar el APK de la última versión](../../releases/latest)** · Android 8.0 o superior · en español e inglés

## Qué hace

- **Vídeos verticales:** te saca de Reels de Instagram, Shorts, TikTok, Reels de Facebook y Spotlight de Snapchat; mensajes, perfiles y vídeos normales siguen funcionando. En Instagram eliges cuánto filtrar: por ejemplo, ver de uno en uno los reels de quien sigues, u ocultar Explorar.
- **Navegadores:** también en Chrome, Brave, Edge, Firefox y Samsung Internet (con la barra de dirección escondida, solo Shorts de YouTube).
- **Límites:** bloquear apps, tiempo o veces al día, grupos con tiempo común, otro límite el fin de semana, pausa antes de abrir y modo estricto.
- **Mientras usas una app:** aviso cuando llevas un rato largo seguido y contador en pantalla (los dos opcionales).
- **Concentración:** sesiones, Pomodoro y horarios.
- **Uso real por app:** lo que has usado cada día (opcional, con el permiso de acceso al uso).
- **Widget y botón de ajustes rápidos.**
- **Copia de seguridad** de tus límites y ajustes en un archivo; no incluye el uso ni el historial.

No es un control parental: siempre se puede apagar desde Android. Los filtros pueden fallar cuando las otras apps cambian. Con la **Protección Avanzada**, Android 17 no deja usar la accesibilidad a apps como Step0: la app te avisa, y tú decides si la mantienes.

## Instalar

1. Descarga el `.apk`, ábrelo y permite instalar desde esa fuente.
2. Abre Step0 y sigue el asistente: antes de abrir la accesibilidad te muestra qué lee y pide tu consentimiento, y explica cada permiso (accesibilidad, batería y, según el móvil, ajustes restringidos o de la marca).

## Privacidad

No tiene permiso de Internet. Lo que lee el servicio de accesibilidad se procesa al momento y no se guarda ni se registra; la configuración se queda en el móvil. Detalle en la [política de privacidad](docs/privacidad.md).

## Para desarrolladores

Kotlin y Jetpack Compose, minSdk 26.

- `./gradlew testDebugUnitTest`: pruebas unitarias.
- `scripts/e2e.sh`: prueba de bloqueo en un emulador (también en GitHub Actions).
- `scripts/capturas.sh`: saca las capturas.

## Licencia

[GPL-3.0](LICENSE). La tipografía [Manrope](https://github.com/sharanda/manrope) va incluida bajo la [SIL Open Font License 1.1](app/src/main/res/raw/manrope_ofl.txt).
