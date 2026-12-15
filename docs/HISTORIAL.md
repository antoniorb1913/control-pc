# Historial de tareas confirmadas

> Una entrada por tarea confirmada. Los cinco campos obligatorios están definidos en `AGENTS.md`, apartado 6.5.

## T01 — Fundaciones y documentación base · PR pendiente

1. **Nombre:** Fundaciones y documentación base
2. **¿Qué hace y por qué?:** Crea la documentación base del proyecto (README, listado de tareas T01–T19, historial, requisitos del entorno y ADR de arquitectura y seguridad), la estructura inicial de carpetas y la configuración base de calidad. Deja el proyecto preparado para empezar T02 con el alcance, las decisiones y el flujo de trabajo acordados.
3. **Dónde verlo (archivo y líneas):** `AGENTS.md` (líneas 1–385), `README.md` (líneas 1–59), `docs/tareas.md` (líneas 1–39), `docs/entorno.md` (líneas 1–37), `docs/adr/0000-plantilla.md` (líneas 1–21), `docs/adr/0001-arquitectura-y-stack.md` (líneas 1–35), `docs/adr/0002-seguridad-y-red-local.md` (líneas 1–34), `.gitignore` (líneas 1–70), `.editorconfig` (líneas 1–22), `.gitattributes` (líneas 1–16) y la estructura de carpetas con `.gitkeep` (`protocol/`, `src/pc/`, `src/android/`, `tests/pc/`, `scripts/`, `.github/workflows/`).
4. **Cómo comprobar que funciona:**
   1. Abre la carpeta del proyecto y mira que en la raíz están `README.md`, `AGENTS.md`, `.gitignore`, `.editorconfig`, `.gitattributes` y la carpeta `docs`.
   2. Abre `README.md` y pulsa los enlaces de la sección "Documentación". Deben abrir todos.
   3. Abre `docs/tareas.md`, mira la tabla y comprueba que aparecen T01 a T19. La fila de T01 debe decir `esperando validación` y su rama debe ser `chore/T01-fundaciones`.
   4. Abre `docs/HISTORIAL.md` y comprueba que solo está el aviso de que todavía no hay tareas confirmadas.
   5. Abre `docs/entorno.md` y mira la tabla del estado del PC.
   6. Revisa que existen las carpetas `protocol/`, `src/pc/`, `src/android/`, `tests/pc/`, `scripts/` y `.github/workflows/`, y los tres ADR en `docs/adr/`.

   Deberías ver: 19 tareas ordenadas, T01 esperando validación, el historial sin entradas, los 3 ADR y las carpetas preparadas.
   Si no aparece: si algún enlace falla, falta una carpeta, no ves las 19 tareas o T01 no está en `esperando validación`, dímelo y lo corrijo en la misma rama.

   Nota: T01 se confirmó el 2026-12-15; por eso ahora `docs/tareas.md` la muestra como `✅ confirmada` y esta entrada existe en el historial.
5. **Fecha de creación:** 2026-12-15
