en curso

# Menos scroll: lo que tiene Tweak y cabe sin Internet

Encargo (2027-01-02): añadir a Step0 lo que ofrece [Tweak](https://play.google.com/store/apps/details?id=app.gettweak.android) sin pedir Internet. Los reels de cuentas que sigues pueden verse. En la bienvenida, ayudar a dejar de seguir cuentas de reels.

## Alcance y criterios de aceptación

| Parte | Qué | Se acepta si |
|---|---|---|
| 1 | Límite de fin de semana, por app y por grupo | con 30 min entre semana y 60 el sábado, el sábado corta a los 60; con modo estricto, subirlo exige esperar; la copia de seguridad lo conserva |
| 2 | Aviso de rato largo deslizando | tras el tiempo elegido sin salir de la app sale el aviso, y salir un momento no lo reinicia |
| 3 | Contador sobre la app | se ve el tiempo de hoy, no tapa botones ni recibe toques, y desaparece al salir |
| 4 | Tiempo total de hoy en el widget | coincide con la pantalla de uso; sin el permiso, el widget queda como ahora |
| 5 | Reels solo de cuentas que sigues | uno de una cuenta seguida se ve; uno de una cuenta no seguida se cierra |
| 6 | Paso «Limpia tu Instagram» en la bienvenida, opcional y repetible desde los ajustes | sale solo con Instagram instalado, se puede saltar y no se repite |
| 7 | Explorar de Instagram | la cuadrícula se cierra y buscar una cuenta sigue funcionando |
| 8 | Fin del feed | al llegar a los sugeridos sale la pantalla de parada; antes, nada |
| 9 | Comentarios, directos y tiendas | cada uno con su interruptor; el resto de la app no cambia |

Las partes 1 a 4 no dependen de otras apps. Las partes 5, 7, 8 y 9 necesitan una captura de la estructura real de las apps (`Diagnosis.kt`); la que no se distinga con fiabilidad no se hace.

## Lo que ya hay

- `InstagramReels.kt`: el modo `SECTION` deja abrir un reel desde el feed o un perfil y cierra al deslizar, pero no distingue si sigues la cuenta. Explorar ya se reconoce (`search_tab`).
- `VerticalContentBlockerService.kt`: cuenta cada segundo el uso de las apps con límite y avisa a falta de un minuto.
- `onboarding/Steps.kt`: pasos opcionales que se preguntan una vez (`NOTIFICATIONS`).

## Fuera

- Internet, navegador interno, ocultar anuncios o publicaciones de IA, cuentas, plan familiar y suscripción.
- Dejar de seguir automáticamente: lo hace siempre el usuario en Instagram.

## Riesgos

- Step0 no puede saber qué cuentas sigues sin leer esa lista en pantalla. Leerla y enseñarla cambia lo que promete `docs/privacidad.md`, y la lista no dice quién publica sobre todo reels.
- Las listas «Más vistas en el feed» y «Con las que menos interactúas» de Instagram están documentadas en 2020: hay que comprobar que siguen.
- Los detectores dependen de nombres internos y pueden romperse con cada actualización.
- Si cambia lo que se lee, hay que revisar el consentimiento, la política de privacidad y la declaración de Google Play.

## Dudas abiertas

1. Cómo se eligen las cuentas que se proponen dejar de seguir.
2. Si se puede deslizar de un reel de una cuenta seguida a otro.
3. Si ese modo es el de serie.
4. Qué hace el aviso de rato largo y cada cuánto.
5. En qué apps sale el contador.
6. En qué apps se cierran comentarios, directos y tiendas.
7. Con qué móvil se capturan las pantallas reales.
