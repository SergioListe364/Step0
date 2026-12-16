# Step0

App Android de código abierto para bajar el tiempo de pantalla: bloquea el contenido vertical (Reels, Shorts, TikTok) sin bloquear las apps enteras, y te deja bloquear o limitar las apps que tú elijas.

> Estado: en desarrollo. Todavía no hay versión publicada.

## Qué hace

- **Bloqueo de contenido vertical**: Reels de Instagram, Shorts de YouTube, TikTok y Reels de Facebook. Instagram, YouTube y Facebook siguen funcionando (mensajes, perfiles, vídeos normales); solo se cierra la sección de vídeos verticales.
- **Bloqueo total de apps**: eliges las apps que no quieres abrir y Step0 las cierra al instante.
- **Temporizador diario**: das a una app un tiempo de uso al día (por ejemplo, 30 minutos). Al agotarlo, se bloquea hasta el día siguiente.

## Instalar

1. Descarga el último `.apk` desde [Releases](../../releases).
2. Ábrelo en el móvil y permite instalar desde esta fuente.
3. Abre Step0 y activa su servicio de accesibilidad cuando te lo pida.

Requiere Android 8.0 (API 26) o superior.

## Por qué usa accesibilidad

Android no deja a otras apps saber qué pantalla estás viendo dentro de Instagram o YouTube. El servicio de accesibilidad es la única forma de detectar que has entrado en Reels o Shorts y sacarte de ahí, sin root.

## Privacidad

- Step0 **no recoge, guarda ni envía ningún dato**. No tiene permiso de Internet, ni analítica, ni anuncios.
- Lo que ve el servicio de accesibilidad se procesa en el momento en tu móvil y se descarta.
- Tu configuración (apps bloqueadas y límites) solo se guarda en tu dispositivo.
- El código es abierto: puedes comprobarlo tú mismo.

## Licencia

[GPL-3.0](LICENSE).

La tipografía [Manrope](https://github.com/sharanda/manrope) va incluida en la app bajo la licencia SIL Open Font License 1.1.
