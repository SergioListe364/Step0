# 01_analisis: entender qué se pide y qué hay

Un trabajo: dejar por escrito el alcance, antes de pensar la solución.

## Inputs
- Working: el encargo del usuario
- Reference: `../../docs/plan-mejora.md`: fases del producto y lo que queda fuera
- Reference: `../../docs/checklist-legal-app.md`: si toca permisos, datos o la publicación

Do NOT load: archivos de código que el encargo no toque.

## Skills
- `grilling`: si el encargo admite varias interpretaciones que cambian el resultado
- `diagnosing-bugs`: si parte de un fallo o de algo lento
- `find-docs`: si depende de cómo se comporta una API de Android

## Process
1. Busca en el código qué existe ya de lo que se pide y qué piezas toca.
2. Escribe alcance, lo que queda fuera, riesgos y criterios de aceptación.
3. Pregunta las dudas que cambien el resultado, las menos posibles.

## Outputs
- `NN-nombre.md` -> `output/`; la primera línea es el estado: `en curso` o `pass`

## Check
Cada criterio de aceptación se puede probar con una acción concreta, y no queda ninguna duda abierta que cambie el resultado.
