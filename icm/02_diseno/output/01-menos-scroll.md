aprobado: 2027-01-02

# Menos scroll: diseño

Alcance y criterios: [análisis](../../01_analisis/output/01-menos-scroll.md).

## Decisiones

- **Dejar de seguir:** Step0 abre Instagram y explica cómo llegar a la lista de seguidos. No lee la lista: cambiaría la promesa de privacidad y no diría quién publica sobre todo reels. Una lista fija de cuentas se descarta: se queda vieja y señala a creadores.
- **Reels de quien sigues:** se ve el que se abre; al deslizar se cierra. De serie solo en instalaciones nuevas; quien ya usa la app conserva su modo.
- **Aviso de rato largo:** pantalla con «Salir» y «Seguir» a los 15 minutos, repetida cada 15. Ajustable, apagado de serie.
- **Contador:** solo en apps con límite, pequeño y arriba, apagado de serie.
- **Cómo se sabe si se sigue a la cuenta:** en el visor, solo las que no se siguen llevan el botón «Seguir» (`inline_follow_button`, visto en Instagram 460). Los reels abiertos desde Explorar se cierran siempre.
- **Explorar:** un interruptor, apagado de serie. Cambia la cuadrícula por el buscador; al volver atrás desde él, al inicio.
- **Fuera, porque no se han podido distinguir con una captura real:** comentarios, directos y tiendas. El fin del feed tampoco: los sugeridos salen mezclados con lo de quien sigues.
- **Fin de semana:** sábado y domingo. Clave aparte por app (`weekend_<paquete>`) y `minutos/finde` en el grupo, para que las copias anteriores sigan valiendo. Solo existe con límite diario; una app bloqueada lo está siempre.

## Plan

| Parte | Archivos | Comprobación |
|---|---|---|
| 1. Límite de fin de semana [hecha] | `limits/Limits.kt`, `Settings.kt`, `Backup.kt`, `AppsScreen.kt`, `Groups.kt`, `Widget.kt`, servicio | pruebas unitarias y emulador en sábado |
| 2. Aviso de rato largo [hecha] | servicio, `BlockOverlay.kt`, `BlockScreen.kt`, ajustes | prueba unitaria del contador y emulador |
| 3. Contador en pantalla [hecha] | servicio, ajustes | emulador: los toques pasan a la app |
| 4. Tiempo total en el widget [hecha] | `Widget.kt`, `usage/Usage.kt` | emulador con y sin permiso |
| 5. Reels de quien sigues [hecha] | `InstagramReels.kt` | capturas reales y prueba unitaria |
| 6. Limpia tu Instagram [hecha] | `onboarding/` | emulador y móvil |
| 7. Explorar [hecha]; fin del feed, comentarios, directos y tiendas, fuera | `InstagramReels.kt`, servicio | capturas reales; lo que no se distinga, fuera |
