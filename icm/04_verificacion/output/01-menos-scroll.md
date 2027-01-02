pass

# Menos scroll: verificación

Hecha el 2027-01-02 sobre los criterios del [análisis](../../01_analisis/output/01-menos-scroll.md). Emulador con Android 17; Android 14 lo prueba el check de GitHub.

| Parte | Resultado | Cómo se ha probado |
|---|---|---|
| 1. Fin de semana | funciona | en sábado, con 2 min gastados: 1 entre semana y 60 el finde deja seguir; 60 y 1 corta. Modo estricto y copia de seguridad: pruebas unitarias |
| 2. Aviso de rato largo | funciona | sale al minuto configurado; «Seguir», aun tocado 34 s después, vuelve a la app y no gasta una apertura. Salir un momento no lo reinicia: prueba unitaria |
| 3. Contador | funciona | sale debajo de la barra de estado; un toque en su centro abre el buscador de la app que hay debajo; desaparece con la pantalla de bloqueo |
| 4. Total en el widget | funciona | 24 min, lo mismo que la pantalla de uso; sin permiso, solo las paradas, como antes |
| 5. Reels de quien sigues | funciona en la app de pega | el de una cuenta seguida se ve, el de una ajena se cierra (`scripts/e2e.sh`, sección 6). En el Instagram real se ha visto el botón «Seguir» en un reel ajeno |
| 6. Limpia tu Instagram | funciona | sale una vez en instalación nueva con Instagram instalado, se puede saltar y se repite desde los ajustes |
| 7. Explorar | funciona en la app de pega | la lupa lleva al buscador y «atrás» al inicio (`scripts/e2e.sh`, sección 6) |
| 8 y 9. Fin del feed, comentarios, directos y tiendas | fuera | no se distinguen con fiabilidad; motivo en el [diseño](../../02_diseno/output/01-menos-scroll.md#decisiones) |

## Revisión

- `code-review`: 9 hallazgos, 8 corregidos y 1 a medias (ver abajo).
- `impeccable audit`: hoja de Instagram en claro y oscuro, español e inglés; hoja y ajustes nuevos con letra al 200 %: nada se corta ni se solapa. Encontró el contador encima de la barra de estado, ya corregido.

## Pruebas automáticas

- `scripts/e2e.sh` con la versión final: código 0, 44 OK. `scripts/prueba-release.sh`: código 0. Checks de GitHub en verde (8014a1f).
- En una pasada anterior, con una compilación a la vez, «atrás» no cerró la pantalla de bloqueo tras `kill -9`. No se repitió en 4 intentos a mano ni en la pasada final; causa sin confirmar.

## Sin comprobar

- Un reel de una cuenta seguida en el Instagram real: que no lleve el botón «Seguir» se deduce de las publicaciones del inicio.
- Step0 nuevo instalado en un móvil real (Xiaomi, Samsung) y TalkBack.

## Límite conocido

- Con «Ocultar Explorar», tocar la lupa desde un perfil abierto en el buscador puede llevar al inicio la primera vez. Se dejó así para no encerrar al usuario en un bucle.
