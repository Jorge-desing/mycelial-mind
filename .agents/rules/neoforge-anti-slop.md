---
trigger: always_on
description: Gobernanza anti-slop para Mycelial Mind (NeoForge 1.21.1, Java 21, MixinExtras, DataGen, GameTest y JUnit 5)
---

# Gobernanza NeoForge Anti-Slop

- **Stack oficial:** Minecraft `1.21.1`, NeoForge `21.1.267`, Java `21`, ParchmentMC `2024.11.17`, Mixin `0.8.7`, MixinExtras `0.5.5`, GameTest, JUnit 5 y DataGen.
- **Mixins (MixinExtras primero):** Queda prohibido usar `@Overwrite` o `@Redirect` siempre que exista alternativa en MixinExtras (`@ModifyExpressionValue`, `@WrapOperation`, `@WrapWithCondition`). Conserva intactas las firmas de métodos `@Inject` y aísla cualquier helper interno con `@Unique`.
- **DataGen parametrizado:** Prohibido copiar y pegar bloques repetitivos en los `DataProvider`. Cuando se registren más de 3 variantes similares de recetas, modelos o *loot tables*, extrae obligatoriamente un método *helper* parametrizado y valida siempre con `runData`.
- **GameTest y JUnit con aserciones reales:** Prohibido crear pruebas vacías, de relleno o que solo ejerciten *getters* triviales. Todo `@GameTest` debe verificar al menos una condición real del mundo o de la entidad antes de llamar a `helper.succeed()`, y todo `@Test` de JUnit 5 debe incluir aserciones significativas (`pmdTest` aplica `UnitTestShouldIncludeAssert`).
- **Revisión `deslop` pre-commit (complementaria a `clean-slop`):** Antes de cada `git commit`, ejecuta `.agents/skills/deslop/SKILL.md` (`run_deslop_check` / `task deslop:check`) sobre el diff propio contra `main` para limpiar abstracciones innecesarias, envoltorios vacíos y comentarios redundantes en Java, Python y PowerShell; reserva `/clean-slop` para barridos profundos de OpenRewrite/Spotless/PMD/CPD.
- **Verificación obligatoria antes de cerrar:** Tras cualquier cambio en código Java o pruebas, ejecuta con JDK 21 `task verify:quick` (`spotlessApply` más el test JUnit/`@GameTest` puntual afectado mediante `TEST=...`/`FILTER=...`) y, cuando modifiques suites o lógica compleja, `pmdTest` (`.\gradlew.bat pmdTest --console=plain --max-workers=1`); deja la batería completa (`build`, `archTest`, `237` `@GameTest` y `spotlessCheck`) a GitHub Actions (`verify.yml`), ejecutando `pmdMain` o `cpdCheck` bajo demanda.
