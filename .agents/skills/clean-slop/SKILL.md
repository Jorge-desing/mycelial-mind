---
name: clean-slop
description: >-
  ACTIVA cuando ejecutes /clean-slop, recetas OpenRewrite o barridos globales de
  Spotless, PMD 7, CPD y Gradle DataGen en Mycelial Mind. NO usar para revisión
  rápida pre-commit del diff contra main (usa deslop).
---

# Flujo `/clean-slop` — Limpieza Secuencial Anti-Slop

Ejecuta los cinco pasos en orden estricto sobre un entorno con **JDK 21** (`$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21'`) y respetando siempre [neoforge-anti-slop.md](../../rules/neoforge-anti-slop.md) y [mixins-and-datagen.md](../../rules/mixins-and-datagen.md). En Windows sustituye `./gradlew` por `.\gradlew.bat` (con `--console=plain --max-workers=1`).

> **Revisión rápida pre-commit:** Para limpiar el `git diff` contra `main` antes de cada `git commit` (abstracciones innecesarias, envoltorios vacíos, comentarios redundantes y atajos de tipado en Java, Python y PowerShell), usa la skill complementaria [deslop](../deslop/SKILL.md) (`run_deslop_check` / `task deslop:check`).

## Paso 1 — Refactorización AST segura (`OpenRewrite`)

1. Si deseas auditar el diff antes de aplicar cambios, ejecuta `./gradlew rewriteDryRun --no-configuration-cache` (`task rewrite:dry-run`) y revisa `build/reports/rewrite/rewrite.patch`.
2. Ejecuta `./gradlew rewriteRun --no-configuration-cache` (`task rewrite:run`), que aplica la receta compuesta `com.mod.CleanupAISlop` definida en `rewrite.yml` manteniendo excluidos los paquetes `*.mixin.*`, `*.gametest.*` y `*.test.*` para `RemoveUnusedPrivateMethods`, además de `src/generated/**`, `FastNoiseLite.java` y `*Model.java`.

## Paso 2 — Formateo determinista (`Spotless`)

Ejecuta `./gradlew spotlessApply` (`task format`) para eliminar imports sin usar, normalizar formato con Palantir Java Format `2.50.0`, limpiar espacios finales y asegurar fin de línea en `src/main/java` y `src/test/java`.

## Paso 3 — Análisis estático y duplicación (`PMD` + `CPD`)

Ejecuta `./gradlew pmdMain pmdTest cpdCheck` (y las tareas PMD específicas de `datagen`/`gametest` si existieran en el proyecto; en Mycelial Mind `datagen/` y `test/` GameTests ya forman parte de `pmdMain`, `cpdCheck` encadena `cpdTestCheck`, y `cpdProductionCheck` / `task lint:cpd:prod` audita exclusivamente código de producción).

## Paso 4 — Revisión manual guiada por reportes (`CPD` y `PMD`)

Inspecciona los reportes generados en `build/reports/cpd/` (`cpdCheck.xml`, `cpdTestCheck.xml`, `cpdProductionCheck.xml`) y `build/reports/pmd/` (`main.xml`, `test.xml`) para:

- Refactorizar lógica repetitiva en proveedores de DataGen extrayendo *helpers* parametrizados cuando haya más de 3 variantes similares.
- Simplificar métodos con alta `CognitiveComplexity` dividiéndolos en *helpers* cohesivos sin alterar IDs de registro, formatos `StreamCodec`/`NBT`, firmas de Mixins ni fronteras ArchUnit.
- Eliminar o consolidar tests redundantes y corregir cualquier incidencia nueva en `pmdTest` / `pmdMain`.

## Paso 5 — Verificación final de compilación, DataGen y pruebas

1. Ejecuta `./gradlew test build` (y valida `./gradlew runData` sin errores si se modificó cualquier clase de DataGen) para confirmar que todo compila y pasa las suites unitarias y de arquitectura (`archTest` / `check`).
2. Vía FastMCP `CodeMode` (`mycelial-mind-dev`), también puedes encadenar `run_clean_slop_check()`, inspeccionar XML/parches con `get_latest_quality_report()` (o diagnosticar con `diagnose_symptom("code_quality")`), ejecutar `run_gradle_task(["rewriteDryRun" | "rewriteRun"])` (añade `--no-configuration-cache` automáticamente) y confirmar con `validate_skills` y `audit_codemode_sync`.

## CodeMode (Ejecución Rápida)

- **Recurso MCP:** `mycelial://skills/clean-slop`
- **DoD unificado:** `await call_tool("run_skill_dod", {"skill_name": "clean-slop", "include_gradle": True})` (o `run_clean_slop_check`, `get_latest_quality_report`).
