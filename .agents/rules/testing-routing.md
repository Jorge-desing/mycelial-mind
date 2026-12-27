---
trigger: glob
globs: "{src/test/java/**,src/jmh/java/**}"
---

# Enrutamiento Automático: `minecraft-testing`

Antes de crear o modificar pruebas JUnit headless, reglas `ArchUnit`, `DataGenIntegrityTest` o benchmarks JMH, **lee obligatoriamente** `.agents/skills/minecraft-testing/SKILL.md` y `.agents/skills/minecraft-testing/references/test-recipes.md` para ampliar la suite existente sin disparar `BuiltInRegistries.<clinit>`.
