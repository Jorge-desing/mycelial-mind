---
name: deslop
description: >-
  ACTIVA antes de cada git commit para revisión semántica del diff contra main
  (run_deslop_check / deslop:check): elimina abstracciones innecesarias,
  envoltorios vacíos, comentarios redundantes y atajos de tipado. NO usar para
  barridos globales OpenRewrite/PMD/CPD (usa clean-slop).
---

# `deslop` — Limpieza Semántica Pre-Commit del Diff

Adaptación para **Mycelial Mind** de la skill `deslop` (`brianlovin/agent-config`). Se ejecuta **antes de cada `git commit`** sobre el diff propio contra `main` (según [git-auto-commit.md](../../rules/git-auto-commit.md)), complementando al pipeline Gradle de [clean-slop](../clean-slop/SKILL.md).

## 1. Alcance y Frontera del Diff

- **Qué revisar:**
  - En rama de feature/PR: `git diff origin/main...HEAD` más tus cambios locales en stage/working tree.
  - Si trabajas en `main` con cambios ajenos sin commitear: limita la inspección exclusivamente a los archivos y hunks propios (`git diff -- <tus-archivos>` o `git diff --cached`). **Nunca modifiques trabajo ajeno.**
- **Lenguajes cubiertos:** Java (`src/main/java/`, `src/test/java/`, `src/jmh/java/`), Python (`scripts/**/*.py`) y PowerShell (`scripts/**/*.ps1`).
- **Exclusiones permanentes:** `src/generated/**`, `FastNoiseLite.java` y modelos generados `*Model.java`.

## 2. Flujo de Ejecución (4 Pasos)

### Paso 1 — Barrido heurístico rápido y receta unificada en `CodeMode` (`<1 s`)

Ejecuta el detector determinista sobre las líneas añadidas (`+`) del diff (opcionalmente con `include_diff=True` para inspeccionar los hunks sin salir al shell y `worktree_path="..."` para worktrees registrados):
- **Receta unificada en un solo `execute()` (`mycelial-mind-dev`):**
  ```python
  import asyncio
  deslop_res, preflight_res = await asyncio.gather(
      call_tool("run_deslop_check", {"base_ref": "origin/main", "include_diff": True, "max_diff_lines": 200}),
      call_tool("run_preflight_audit", {"mode": "changed"}),
  )
  return {"deslop": deslop_res, "preflight_ok": preflight_res.get("ok")}
  ```
- Vía CLI / Taskfile: `task deslop:check` (o `task deslop:check:staged`).

### Paso 2 — Revisión semántica línea por línea del diff

Inspecciona el `git diff` completo buscando patrones que las heurísticas no ven por sí solas:

1. **Abstracciones innecesarias de un solo uso:** clases auxiliares, interfaces, *builders* o *helpers* privados que envuelven 1–3 líneas usadas en un único sitio y oscurecen el flujo.
2. **Métodos envoltorio vacíos (`pass-through`):** métodos o funciones que solo reenvían sus parámetros idénticos a otra función sin adaptar tipos, validar invariantes ni aportar nombre de dominio real.
3. **Comentarios redundantes:** narración paso a paso (`// Step 1: ...`), etiquetas vacías (`// Main logic`, `// Helper function`), separadores decorativos (`// ========`), emojis en código, TODOs vagos o comentarios que repiten literalmente la firma/línea siguiente.
4. **Programación defensiva excesiva:** bloques `try/catch (Exception)` que tragan fallos o comprobaciones `null`/rango redundantes sobre rutas internas ya validadas, cuando el resto del archivo asume contrato limpio.
5. **Atajos de tipado:** `@SuppressWarnings("unchecked")` / `@SuppressWarnings("rawtypes")` sin justificación, `# type: ignore` genéricos sin código de error específico o casts innecesarios.
6. **Inconsistencia de estilo local:** convenciones ajenas al archivo circundante (por ejemplo, estilo imperativo verboso dentro de un módulo conciso o viceversa).

### Paso 3 — Limpieza quirúrgica con guardrails de NeoForge

Aplica las simplificaciones **únicamente** en tu diff y respetando las fronteras intocables descritas en [references/mycelial-guardrails.md](references/mycelial-guardrails.md), [mixins-and-datagen.md](../../rules/mixins-and-datagen.md) y [neoforge-anti-slop.md](../../rules/neoforge-anti-slop.md). En caso de duda sobre un contrato NeoForge, Mixin, `StreamCodec`, `Dist` o fachada pública, **conserva el código**.

### Paso 4 — Re-verificación mínima y cierre compacto

1. Re-ejecuta las comprobaciones ligeras correspondientes a lo tocado:
   - Java: `spotlessApply` / `spotlessCheck` y los tests JUnit/GameTest afectados.
   - Python/MCP: `py_compile` y `unittest` correspondientes (`scripts/test_deslop_check.py`, `scripts/mcp/test_bridge_unit.py`).
2. Vuelve a correr `run_deslop_check` / `task deslop:check` para confirmar `0` hallazgos evitables.
3. **Cierre obligatorio estilo `brianlovin/deslop`:** reporta al final únicamente un **resumen compacto de 1 a 3 frases** con lo eliminado o simplificado (o `"Sin slop detectado en el diff."`).

## 3. Puerta Automática en Antigravity (`.agents/hooks.json`)

El workspace refuerza el **Antislop Delivery Gate** y `deslop` automáticamente para el agente principal y subagentes mediante [hooks.json](../../hooks.json), [antigravity_deslop_hook.py](../../../scripts/antigravity_deslop_hook.py) y [antislop_delivery_gate.py](../../../scripts/antislop_delivery_gate.py):
- **`SessionStart`:** inyecta un recordatorio obligatorio de ejecutar `python scripts/antislop_delivery_gate.py --base origin/main` (o `task antislop:gate`) antes de cada `git commit`, incluso en sesiones de backend, datos o tests.
- **`PostToolUse`:** al ejecutarse `antislop_delivery_gate.py` / `task antislop:gate` sin `FAIL`, sella el hash SHA-256 de todos los archivos del diff en `<artifactDirectoryPath>/scratch/.antislop_gate.json` (y también el de `deslop` para código inspeccionable). Al ejecutarse `run_deslop_check`, `run_preflight_audit(changed)` o `deslop_check.py`, sella `<artifactDirectoryPath>/scratch/.deslop_reviewed.json`.
- **`PreToolUse` (`run_command`):** antes de cualquier `git commit` con cambios (acotando el diff a los archivos explícitos en `git add <paths>; git commit`), bloquea (`deny`) si el Antislop Delivery Gate falla (`R-02` rayas, `R-16` buzzwords, emojis decorativos en headings/bullets MD, hallazgos de `deslop_check`), si falta el sello `PASS` o ante errores internos (`fail-closed`). Solo omite el bloqueo cuando `--no-verify` se pasa como flag real de `git commit` (no dentro de `-m`).

## 4. Relación con Otras Skills

| Skill | Cuándo usarla | Alcance |
| --- | --- | --- |
| **`deslop`** (esta skill) | **Antes de cada `git commit`** | Revisión semántica rápida del `git diff` contra `main` (Java, Python, PowerShell) |
| **[clean-slop](../clean-slop/SKILL.md)** | Limpieza estructural o auditoría Java profunda | Pipeline Gradle completo (`OpenRewrite` + `Spotless` + `PMD` + `CPD`) |
| `antislop-code` (global) | Edición focalizada solo en comentarios | Higiene estricta de comentarios sin tocar código ejecutable |

## CodeMode (Ejecución Rápida)

- **Recurso MCP:** `mycelial://skills/deslop`
- **DoD unificado:** `await call_tool("run_skill_dod", {"skill_name": "deslop"})` (o `run_deslop_check(base_ref="origin/main")`).
