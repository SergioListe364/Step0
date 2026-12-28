# Step0

App Android que bloquea contenido vertical (Reels, Shorts, TikTok, Facebook Reels) con un AccessibilityService, bloquea apps al 100% y pone un temporizador diario por app.

- Stack: Kotlin + Jetpack Compose. minSdk 26.
- Sin red: no pedir `INTERNET`, sin analítica, sin anuncios, sin librerías que llamen a casa.
- Privacidad primero: lo que lee el servicio de accesibilidad no se guarda ni se registra. Configuración solo en local (DataStore).
- Código mínimo: pocas dependencias, nada de arquitectura que no haga falta.
- Docs: `docs/checklist-legal-app.md` (requisitos de Play/legales) y `docs/reglas-diseno.md` (UI).
- Implementación mediana o grande: sigue las fases de `icm/CONTEXT.md`; cada una dice qué skills usar.
- Skills del proyecto en `.claude/skills/`.
