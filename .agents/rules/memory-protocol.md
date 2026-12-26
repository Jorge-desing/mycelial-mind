---
trigger: always_on
description: Protocolo obligatorio de consulta al inicio de cada chat/sesión y anexión al final en MEMORY.md
---

# Protocolo Obligatorio de Memoria Local (`MEMORY.md`)

1. **PRIMER PASO OBLIGATORIO EN CADA CHAT O SESIÓN:**
   - En tu **primer turno**, antes de planificar, responder sobre el estado del proyecto o editar cualquier archivo, consulta **`mycelial://memory/summary` + `mycelial://memory/tail`** (o vía CodeMode `get_memory_tail(include_summary=True)` / `search_memory(query)`), o lee de forma acotada la cabecera (`## 1`–`## 2`) y el final de `c:\Users\Alex\Documents\Mod Minecraft\MEMORY.md`.

2. **ÚLTIMO PASO OBLIGATORIO ANTES DE CERRAR:**
   - Antes de emitir tu respuesta final en cualquier sesión o pasada donde hayas realizado cambios, tomado decisiones, ejecutado pruebas o encontrado hallazgos relevantes, ejecuta **`write_file` con `Append: true` sobre `c:\Users\Alex\Documents\Mod Minecraft\MEMORY.md`** para agregar una entrada compacta al final de `## 4. Bitácora Reciente`:
     ```markdown
     ## [YYYY-MM-DD HH:MM] — Título corto del hito o contexto
     - **Tipo:** `DECISIÓN` | `IMPLEMENTACIÓN` | `CORRECCIÓN` | `VERIFICACIÓN` | `NOTA`
     - **Resumen:** Qué se hizo o decidió (2–4 viñetas concisas con datos verificados).
     - **Archivos / Símbolos:** Rutas o clases relevantes.
     - **Verificación / Skills / Estado:** Suites ejecutadas, skills revisadas/actualizadas y pendiente.
     ```

3. **Append-only diario + compactación controlada:**
   - En sesiones ordinarias, `MEMORY.md` es exclusivamente para **leer, consultar y agregar al final** (`prohibido` usar `edit_file` o `Overwrite=true` sobre entradas recientes).
   - Solo se permite compactar historial antiguo hacia `## 3. Historial Compactado` cuando `MEMORY.md` supere `800` líneas o `150 KB` (`get_memory_tail()["needs_compaction"] == True`) o por petición explícita del usuario, conservando siempre intacto el historial literal previo en Git.
