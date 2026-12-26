# Test Layouts en Mycelial Mind

## Mapa Real de Suites y Source Sets

```text
src/
  main/
    java/com/alex/mycelialmind/
      test/                         # @GameTest NeoForge (7 clases modulares + MycelialGameTestRegistry + Support)
    resources/
      data/mycelialmind/structure/  # Plantilla empty.nbt y 30 estructuras .nbt
  test/
    java/com/alex/mycelialmind/     # 32 suites JUnit 5/6 headless (incl. MycelialArchitectureTest, DataGenIntegrityTest)
    resources/
      junit-platform.properties     # Paralelismo controlado en 1 JVM + MinecraftClinitWarmupListener
  jmh/
    java/com/alex/mycelialmind/     # 3 clases con 20 @Benchmark (HomeostasisMap, VoxelVisited, OptimizationPrimitives)
scripts/
  model_studio/tests/               # 58 unittest
  texture_studio/tests/             # 42 unittest
  particle_studio/tests/            # 6 unittest
  sound_studio/tests/               # 25 unittest
  codex_studio/tests/               # 5 unittest
  mcp/test_*.py                     # Tests del bridge FastMCP CodeMode
```

## Checklist Rápido Antes de Cerrar Cambios de Tests

1. **Sin scripts `.sh` en Windows:** usa `run_preflight_audit` en `mycelial-mind-dev` en lugar de scripts shell POSIX.
2. **Separación de capas:**
   - Lógica pura / matemáticas / arquitectura / integridad JSON -> `src/test/java/` (`test`, `archTest`).
   - Interacción con `ServerLevel`, bloques, entidades, mixins o IA -> `src/main/java/com/alex/mycelialmind/test/` (`runGameTestServer` con `isolated_gametests=True`).
3. **Aserciones y calidad:** `pmdTest` en verde (`UnitTestShouldIncludeAssert`), sin archivos temporales fuera de `.agent-tmp/` y sin tests huérfanos tras renombrar clases de producción.
4. **Reporte unificado:** verifica el resultado exacto con `get_latest_junit_report()` (JUnit) y conserva evidencia de `runGameTestServer` si tocaste `@GameTest`.
