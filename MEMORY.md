# Memoria y Contexto Permanente Local (`Mycelial Mind`)

> [!IMPORTANT]
> **POLÍTICA DE MEMORIA — APPEND-ONLY DIARIO + COMPACTACIÓN CONTROLADA:**
> - **Sesiones ordinarias:** **Solo anexión (`append-only`)** al final de `## 4. Bitácora Reciente` usando `write_file(..., Append=true)`. **Prohibido** editar, reordenar o borrar entradas recientes en sesiones normales.
> - **Consulta rápida:** Lee primero `mycelial://memory/summary` + `mycelial://memory/tail` (o `get_memory_tail(include_summary=True)` / `search_memory(query)` vía CodeMode) en lugar de cargar el archivo completo.
> - **Compactación controlada:** Permitida únicamente cuando `MEMORY.md` supere `800` líneas o `150 KB` (`needs_compaction=True`) o por petición explícita del usuario. El historial literal pre-compactación (`955` entradas, `2026-11-15 → 2026-12-26`) se conserva íntegro en Git (`801344cc` y anteriores vía `git log -p -- MEMORY.md`).

---

## Formato Compacto para Nuevas Entradas

```markdown
## [YYYY-MM-DD HH:MM] — Título corto del hito o contexto
- **Tipo:** `DECISIÓN` | `IMPLEMENTACIÓN` | `CORRECCIÓN` | `VERIFICACIÓN` | `NOTA`
- **Resumen:** Qué se hizo o decidió (2–4 viñetas concisas con datos verificados).
- **Archivos / Símbolos:** Rutas o clases relevantes.
- **Verificación / Skills / Estado:** Suites ejecutadas, skills revisadas/actualizadas y pendiente.
```

---

## 1. Estado Vigente del Proyecto (Snapshot 2026-12-26)

- **Identidad y Toolchain:** `Mycelial Mind` (`mod_id = mycelialmind`, `mod_version = 2.5.0`, paquete `com.alex.mycelialmind`, licencia `MIT`), Minecraft `1.21.1`, NeoForge `21.1.267`, Java `21`, ParchmentMC `2024.11.17`, Mixin `0.8.7` / MixinExtras `0.5.5`, red `ModNetworking v"32"`.
- **Inventario y Métricas Verificadas:**

| Área | Estado actual | Referencia / Comando |
| --- | --- | --- |
| Pruebas Unitarias (JUnit 6) | `305` tests en `32` suites XML (incl. `MycelialArchitectureTest` ArchUnit) | `run_gradle_task(["test"])` / `["archTest"]` |
| `@GameTest` NeoForge | `232` tests en `67` batches (`-PisolatedGameTests=true`) | `run_gradle_task(["runGameTestServer"], isolated_gametests=True)` |
| Microbenchmarks JMH | `20` `@Benchmark` en `3` clases (`HomeostasisMap`, `VoxelVisited`, `OptimizationPrimitives`) | `runPerfJmh` / `runJmh` / `runVoxelJmh` (`-PjmhInclude`) |
| Registros Java | `24` archivos `registry/Mod*.java` (`28` bloques, `24` entidades, `34` partículas, `226` sonidos) | `get_registered_content()` |
| Studios Python | Model (`58`), Texture (`42`), Particle (`6`), Sound v9 (`25`, `95` stems RTX), Codex (`5`), Structure (`30` `.nbt`) | `run_*_studio(check_only=True)` |
| Calidad y UI | Spotless + PMD `7.7.0` (`pmdTest=0`) + CPD `3.0.19` + OpenRewrite + `DESIGN.md` WCAG AA (`MycelialUiPalette`) | `run_clean_slop_check()` / `get_latest_quality_report()` |
| Puente MCP `mycelial-mind-dev` | `80` herramientas / `17` etiquetas / `10` recursos / `9` Open Agent Skills | `codemode_sync.py --check --strict` / `validate_skills()` |

- **Referencias detalladas:** [docs/project-context.md](docs/project-context.md), [DESIGN.md](DESIGN.md), [docs/HIVE_BRAIN_ARCHITECTURE.md](docs/HIVE_BRAIN_ARCHITECTURE.md), [docs/PERFORMANCE_OPTIMIZATION_SPEC.md](docs/PERFORMANCE_OPTIMIZATION_SPEC.md), [docs/development-automation.md](docs/development-automation.md).

---

## 2. Decisiones Permanentes e Invariantes

1. **Mixins y Separación Cliente/Servidor:** MixinExtras primero (`@ModifyExpressionValue`, `@WrapOperation`, `@WrapWithCondition`; prohibido `@Overwrite`/`@Redirect` salvo imposibilidad); firmas `@Inject` inmutables; helpers internos con `@Unique`; cero referencias `net.minecraft.client.*` en clases comunes (`ArchUnit` lo valida).
2. **DataGen Dual-Root y Registry IDs:** Nunca editar manualmente `src/generated/resources/` ni cambiar `ResourceLocation` existentes; usar `DataProvider` parametrizados + `runData` y verificar con `DataGenIntegrityTest`.
3. **IA y Rendimiento Clean-Room:** `HiveBrain` 2.0–4.5, `HiveMind 5.0`, `HTN 2.0` y primitivas `util/perf/` (`BitMaskedList`, `HashedReferenceList`, `SyncPayloadDeduplicator`, `SpatialCoalescer`, `CompactVoxelVisibilityCache`, `DirectMappedPredicateCache`, etc.) sin Mixins sobre clases vanilla.
4. **Aislamiento de Pruebas y Clientes:** Todo `@GameTest` corre en `artifacts/diagnostics/isolated-gametest-server` (`-PisolatedGameTests=true`) y sesiones live/MC Pilot en directorios aislados, nunca sobre mundos del usuario; OpenAL EFX loopback requiere `java.io.tmpdir` accesible para `lwjgl.dll`.
5. **UI Bio-Sináptica Accesible (`DESIGN.md`):** Usar `MycelialUiPalette` (WCAG AA >= 4.5:1 / `ACCENT_CORAL`), respetar `MycelialClientConfig.isReducedUiMotion()`, cero rayas (`—`) en copy visible o docs de usuario y cero banners/comentarios obvios en código.
6. **CodeMode-First y Flujo Git:** Toda auditoría de suites/activos/RCON/JFR pasa por `mycelial-mind-dev` (`execute()`); todo cambio propio se revisa, commitea, pasa CI en PR, se integra vía merge en `main` y se sincroniza localmente preservando trabajo ajeno.

---

## 3. Historial Compactado por Fase y Subsistema (2026-11-15 → 2026-12-08)

| Fase / Eje | Fechas clave | Hitos y Símbolos Consolidados |
| --- | --- | --- |
| **Núcleo, Combate y Progresión (`v0.1.0 → v2.0.0`)** | 2026-11-15 → 2026-11-19 | `HiveMindSavedData` (`Threat`, `StimulusType`, `AdaptationTrait` N1/N2, sinergias), `PurificationPylonBlock`, Marea Fúngica, Red Micorrízica (`MycelialNode`), Guerra Civil Sináptica (cepas y diplomacia), Bio-Forja de Quimeras, Memoria Sináptica y Engaño Pavloviano, IA Táctica / "Campo Vivo" y Homeostasis Dimensional v2.0 (`deep_mycelium`, trauma tisular, corrosión tech). |
| **HiveBrain 2.0–4.5, HiveMind 5.0 y HTN 2.0** | 2026-11-26 → 2026-12-06 | Motor nativo `HiveBrainOwner` en 20/20 entidades, `HiveHtnPlanner`/`HiveHtnPlanCache`/`HiveHtnBudget`, `HiveSquadBlackboard`/`HiveSquadBarrier`, `HiveDeferredPathfinder`, `HivePredictiveCortex` (Markov + Choque Cognitivo), `HiveCognitiveBandwidth`, `HiveCampaignDirector` y comandos `/mycelial mind` y `/mycelial ai htn\|perf`. |
| **Colonia Soberana, Dialectos, Ciclos y Códice** | 2026-11-23 → 2026-12-04 | `SovereignNexusBlockEntity` (T1–T3, órdenes/arrendamientos, asedios rivales), aprendizaje de dialectos químicos, reconstrucción de recuerdos por testigo, Expediciones Post-Matriarca / Tríada Resonante, Ciclos Post-Matriarca con mutadores y puntuación `S`, Códice reestructurado (`MycelialCodexBookScreen` + `CodexSynapticGraphView`). |
| **Física Hifal Verlet 3D, Worldgen y Estructuras** | 2026-11-17 → 2026-12-08 | `HyphalVerletRope` + `HyphalVeinEntity` (ondas sísmicas, corte con división y emboscadas), Sima Micelial de 3 estratos, `WorldgenAuditEngine` (prefetch paralelo), `30` estructuras `.nbt` (`StructureVisualSmoke` determinista con SSIM/pHash/LPIPS). |
| **Estudios Python y Audio OpenAL EFX** | 2026-11-15 → 2026-12-03 | `ModelStudio` (18 EntityModels, UV manifests, poses/springs), `TextureStudio` (Oklab/SDF/LabPBR 1.3 `_n`/`_s`), `ParticleStudio` (`34` partículas procedurales + galería), `SoundStudio` v9 (`226` eventos / `596` `.ogg`, `95` stems RTX, OpenAL `ALC_SOFT_loopback` + `ALC_EXT_EFX`, enmascaramiento Bark 24-bandas), `CodexStudio`. |
| **Infraestructura, Calidad Anti-Slop y `util/perf/`** | 2026-11-25 → 2026-12-07 | `ModDataGenerators` + `DataGenIntegrityTest`, `MycelialArchitectureTest` (ArchUnit), Ola 4 NeoForge (`ChunkEpigeneticsData`, FE, `DataMapType`), PMD `7.7.0` + CPD `3.0.19` + Spotless + OpenRewrite, y primitivas clean-room `util/perf/` (Ola 1+2) + `OptimizationPrimitivesBenchmark` JMH `-prof gc`. |
| **Automatización FastMCP `mycelial-mind-dev`** | 2026-11-17 → 2026-12-07 | Evolución de `CodeMode` (`MontySandboxProvider`, `tools/*.py`, `parsers.py`, `gradle_support.py`, `codemode_sync.py`): lock multi-cliente, fallbacks `.gradle-user-home`/TLS JKS/caché global, `run_preflight_audit`, `run_clean_slop_check`, `start_live_session`/MC Pilot/JFR, `runPerfJmh`, `get_live_mind_status` y `79` herramientas / `9` recursos. |

> *Historial literal pre-compactación (`955` entradas, `1.63 MB`) archivado en Git hasta el commit `801344cc`.*

---

## 4. Bitácora Reciente (Append-Only)

## [2026-12-08] — Emboscada de ruta en cliente real
- **Tipo:** `VERIFICACIÓN` | `DIAGNÓSTICO`
- **Resumen:** En servidor aislado live-007e1929, veinte desplazamientos controlados de CampaignA en supervivencia provocaron hifas de ruta y un mímico `neoforge:spawn_type=EVENT`; una hebra tenía 13 nodos, longitud de reposo 12,203 y raíz/punta fijas. Se grabó hypha-route-real.mp4 (356 fotogramas, 30 fps, sin descartes) y se capturó artifacts/diagnostics/hypha-route-real-20261208.png. Para encuadrar se cambió a creativo y se teletransportó el mímico existente cerca de la ruta; el encuentro y las hifas se generaron previamente por el juego. Los fotogramas examinados muestran hebras y criatura, pero la distancia y oclusiones impiden evaluar saltos finos o paridad de grosor/color; falta toma próxima y comparación. Servidor y cliente detenidos limpiamente.
- **Skills:** revisadas mycelial-diagnostics y mycelial-codemode sin cambios; validate_skills 9/9. El cambio de interpolación y el objetivo integral siguen pendientes de validación, controles CI y publicación.

## [2026-12-08] — Medición cercana de la rigidez hifal
- **Tipo:** `DIAGNÓSTICO` | `VERIFICACIÓN`
- **Resumen:** En live-6ad6141f se reprodujo otra emboscada mediante veinte desplazamientos; se observaron hifas generadas y mímico EVENT, recolocado para encuadre. Captura cercana artifacts/diagnostics/hypha-route-detail-20261208.png muestra tramos casi rectos; la hebra consultada tenía 7,2300 de longitud de reposo y anclajes separados siete bloques. Se cambió solo en el mundo aislado su RestLength a 8,05 mediante RCON: artifacts/diagnostics/hypha-route-slack-experiment-20261208.png y posiciones posteriores muestran mayor desviación lateral. Experimento no demuestra estabilidad ni resuelve migración de hifas guardadas. Vídeo hypha-route-close.mp4, 900 fotogramas sin descartes, guardado en campaign-mct/clients/campaign-a/minecraft/recordings. Servidor y cliente detenidos.
- **Skills:** revisadas mycelial-diagnostics y mycelial-codemode sin cambios; validate_skills 9/9. Próximo paso: definir holgura limitada para rutas nuevas y existentes, cubrir solver y persistencia, y comparar movimiento antes/después.

## [2026-12-08] — Holgura limitada para rutas
- **Tipo:** `CAMBIO` | `VERIFICACIÓN`
- **Resumen:** HyphalVerletRope calcula longitud efectiva 1,15/1,03 de la guardada para hebras de ruta con ambos anclajes, sin alterar ni acumular el valor persistido; HyphalVeinEntity sincroniza la condición de ruta y la restablece desde TrailIndex. Para extremos libres y hebras ajenas a rutas mantiene la longitud original. JUnit cubre cálculo y excepciones. compileJava, test HyphalPhysicsTest y jar pasaron; la escena preparada con datos de ruta antiguos mantuvo RestLength=7,23 y mostró mayor curvatura (hypha-route-slack-implemented-20261208.png). La imagen también muestra esquinas en las uniones: el render traza segmentos lineales, por lo que falta suavizar el trazado y verificar movimiento, colisiones y persistencia/reinicio en una emboscada real. Servidor y cliente aislados detenidos.
- **Skills:** revisadas mycelial-diagnostics y mycelial-codemode sin cambios; validate_skills 9/9, git diff --check sin errores. Pendientes CI y publicación.

## [2026-12-08] — Suavizado visual de las hifas
- **Tipo:** `CAMBIO` | `VERIFICACIÓN`
- **Resumen:** El render subdivide la línea de nodos físicos dos veces mediante interpolaciones convexas, conservando extremos; color y longitud usan nodos físicos, y la posición del pulso se adapta a la subdivisión. La física y el guardado no se modifican por el suavizado. JUnit verifica extremos, envolvente y redondeo. compileJava, jar y HyphalPhysicsTest 13/13 pasaron; escena preparada de ruta antigua en cliente muestra curva sin las esquinas anteriores en artifacts/diagnostics/hypha-route-smooth-20261208.png; vídeo hypha-smooth.mp4 capturó 345 fotogramas. No se ha comprobado todavía que el trazado suavizado respete obstáculos y la tolerancia de corte, ni se ha evaluado el movimiento en emboscada real. Servidor y cliente detenidos.
- **Skills:** revisadas mycelial-diagnostics y mycelial-codemode sin cambios; validate_skills 9/9 y git diff --check sin errores. Pendientes pruebas de geometría e interacción, regresión visual de encuentro, CI y publicación.

## [2026-12-08] — Guarda de geometría visual hifal
- **Tipo:** `CAMBIO` | `VERIFICACIÓN`
- **Resumen:** El render usa el trazado suavizado solo si sus muestras no superan la mitad de PICK_TOLERANCE respecto a segmentos físicos y los tramos pasan el clip de colisión del mundo; si no, conserva el trazado físico. JUnit cubre el rechazo por distancia y obstáculo simulado y la aceptación libre; compileJava, jar y 14/14 HyphalPhysicsTest pasaron. El cliente en escena preparada despejada mostró curva en artifacts/diagnostics/hypha-guarded-smooth-20261208.png. Aún faltan interacción real de corte, paredes, rendimiento y emboscada en movimiento; servidor y cliente de prueba detenidos.
- **Skills:** revisadas mycelial-diagnostics y mycelial-codemode sin cambios; validate_skills 9/9; git diff --check sin errores. Pendientes CI y publicación.

## [2026-12-08] — Suite integral y aislamiento del entorno
- **Tipo:** `VERIFICACIÓN` | `DIAGNÓSTICO`
- **Resumen:** Se corrigió el formato con Spotless. La primera ejecución build + GameTests falló en dos pruebas de expedición sobre el mundo persistente y en OpenAlEfxLoopbackTest al no poder cargar lwjgl.dll. La repetición de todos los GameTests con isolatedGameTests=true pasó 232/232. Repetir JUnit usando java.io.tmpdir en artifacts/diagnostics/jvm-temp-hypha permitió cargar las bibliotecas nativas: 305/305 pasaron. Las verificaciones fueron ejecuciones separadas; no equivalen todavía a un build completo y publicación simulada aprobados conjuntamente. El servidor GameTest emitió error TLS de comprobación de versiones sin impedir su aprobación.
- **Skills:** revisadas mycelial-codemode y mycelial-diagnostics, sin cambios; validate_skills 9/9 y git diff --check sin errores. Faltan prueba visual de encuentro/corte y coste, CI aplicable completo, revisión y push.

## [2026-12-08] — Verificación conjunta y sincronización de pruebas
- **Tipo:** `VERIFICACIÓN` | `MANTENIMIENTO`
- **Resumen:** CodeMode ejecutó build + runGameTestServer con mundo aislado y java.io.tmpdir accesible: BUILD SUCCESSFUL y 232/232 GameTests. publishMods se ejecutó aparte en dry-run forzado y confirmó Dry run publishGithub. En origin/main 4787b256832f04227d8520a72b167dab5079f208, Verify Mycelial Mind 47785795229 y Cleanup Actions Caches 47911771415 están completados en verde. Model, Texture y Particle Studio check_only pasaron. El conteo real de JUnit subió de 302 a 305; actualizados los cuatro documentos de CodeMode afectados. run_bridge_self_tests pasó 66/66, audit_codemode_sync estricto y validate_skills pasaron.
- **Skills:** actualizada mycelial-codemode y referencias por conteo; revisada mycelial-diagnostics sin cambios. Siguen pendientes pruebas visuales de corte, obstáculos y rendimiento, revisión final, controles de assets restantes y publicación del trabajo propio.

## [2026-12-08] — Corte y observación con obstáculo
- **Tipo:** `VERIFICACIÓN`
- **Resumen:** En servidor aislado live-43c1a9f6, cliente real con espada simbiótica atacó una hebra de nueve nodos; el servidor confirmó la mitad con raíz y PinEnd=0 tras el corte. Se añadieron doce hebras preparadas y una columna; captura artifacts/diagnostics/hypha-cut-wall-20261208.png muestra la escena, pero su perspectiva y solapamiento no prueban ausencia de penetración desde todos los ángulos. MC Pilot indicó rendererFps 119 antes y 118 después de añadir hebras: son lecturas puntuales, no benchmark ni prueba de coste bajo carga. Servidor y cliente detenidos.
- **Skills:** revisadas mycelial-diagnostics y mycelial-codemode sin cambios; validate_skills 9/9. Pendientes comparación en emboscada, pruebas geométricas/coste sostenido y publicación.

## [2026-12-08] — Reconciliación de nodos solo en tick
- **Tipo:** `CAMBIO` | `VERIFICACIÓN`
- **Resumen:** Las consultas cliente de culling/render ya no aplican datos nuevos a una hebra inicializada entre ticks; la reconciliación ocurre en tick después de guardar la pose anterior, mientras la inicialización sigue disponible. Esto evita una vía de salto detectada por inspección, pero todavía requiere prueba dinámica de crecimiento y corte con el cliente actualizado. CodeMode build + GameTests aislados pasó, con 305/305 JUnit y 232/232 GameTests; hubo error TLS en comprobación de versiones NeoForge sin fallo de la suite. git diff --check sin errores.
- **Skills:** revisadas mycelial-codemode y mycelial-diagnostics sin cambios; validate_skills 9/9. Pendientes prueba visual dinámica, publicación simulada actual, revisión final y push.

## [2026-12-08] — Emboscada y corte con reconciliación actualizada
- **Tipo:** `VERIFICACIÓN`
- **Resumen:** En live-167755eb, veinte desplazamientos de supervivencia generaron hebras y mímico; se pasó a creativo y se recolocó el mímico para encuadrar. El cliente actualizado grabó hypha-final-growth-cut.mp4: 650 capturas a 30 fps, 1 duplicado y 0 descartes; la captura artifacts/diagnostics/hypha-final-ambush-20261208.png muestra hebras curvas y mímico parcialmente en escena. Ataque dirigido con espada simbiótica devolvió éxito y el servidor observó PinEnd=0 en la hebra más cercana. La grabación comienza después del crecimiento; las muestras visuales no prueban continuidad de ese proceso ni ausencia de todos los saltos. Servidor y cliente detenidos.
- **Skills:** revisadas mycelial-diagnostics y mycelial-codemode sin cambios; validate_skills 9/9. Pendientes crecimiento grabado, comprobación CI restante, revisión y publicación.

## [2026-12-08] — Crecimiento grabado desde cliente espectador
- **Tipo:** `VERIFICACIÓN`
- **Resumen:** Dos clientes conectaron al servidor aislado live-a6e33978. CampaignB grabó desde espectador fijo antes de que CampaignA recorriera la ruta en supervivencia mediante veinte teletransportes controlados. La grabación hypha-growth-fixed-camera.mp4 contiene 1736 capturas, dos duplicados y un descarte; las muestras cada cuatro segundos muestran aparición y crecimiento de hebras y llegada de atacantes. La captura artifacts/diagnostics/hypha-growth-fixed-camera-20261208.png muestra el estado final. El muestreo espaciado no descarta saltos breves y el recorrido automatizado no equivale a una partida cooperativa. Los dos clientes y el servidor fueron detenidos.
- **Skills:** revisadas mycelial-diagnostics y mycelial-codemode sin cambios; validate_skills 9/9. Pendientes revisión dinámica más fina, revisión final y publicación.

## [2026-12-08] — Continuidad al añadir nodos
- **Tipo:** `CAMBIO` | `VERIFICACIÓN`
- **Resumen:** Cuando el cliente recibe una hebra con un solo nodo adicional y los nodos existentes permanecen próximos, conserva la pose previa y sitúa la historia de la punta nueva en la punta anterior; los cambios incompatibles conservan el reinicio anterior. La prueba existente cubre crecimiento válido, tamaño inesperado y desplazamiento grande. Spotless, build y GameTests aislados pasaron: 305/305 JUnit y 232/232 GameTests. NeoForge informó error TLS en su comprobación de versiones sin impedir la suite. El vídeo anterior precede este ajuste; falta capturar y evaluar crecimiento con el JAR nuevo y completar revisión y publicación.
- **Skills:** revisadas mycelial-codemode y mycelial-diagnostics sin cambios; validate_skills 9/9 y git diff --check sin errores.

## [2026-12-08] — Grabación de crecimiento con sincronización actualizada
- **Tipo:** `VERIFICACIÓN`
- **Resumen:** live-32385def conectó dos clientes con el JAR actualizado; CampaignB grabó desde espectador fijo antes de veinte desplazamientos controlados de CampaignA. hypha-growth-current.mp4 contiene 1727 capturas, un duplicado y cero descartes; servidor confirmó mímico y artifacts/diagnostics/hypha-growth-current-20261208.png muestra hebras curvadas y criaturas, con oclusiones. Se confirmó captura del encuentro, pero queda examinar los fotogramas de transición para evaluar saltos finos. Clientes y servidor detenidos.
- **Skills:** revisadas mycelial-diagnostics y mycelial-codemode sin cambios; validate_skills 9/9. Pendientes examen de transición, revisión final y publicación.

## [2026-12-08] — Revisión de fotogramas y diff
- **Tipo:** `VERIFICACIÓN` | `REVISIÓN`
- **Resumen:** Del vídeo hypha-growth-current.mp4 se inspeccionó una secuencia de 30 fotogramas consecutivos a partir del segundo 18: la hebra visible no muestra salto grande en esa ventana, pero es solo un segundo y las criaturas ocultan parte de la escena, por lo que no acredita todas las transiciones. Revisados los diffs de entidad y puente; audit_codemode_sync estricto, validate_skills y git diff --check pasaron. Falta completar revisión de geometría, controles de CI aplicables y commit/push; no se declara terminada la integración general.
- **Skills:** revisadas mycelial-codemode y mycelial-diagnostics sin cambios.

## [2026-12-16 14:50] — Limpieza integral Antislop (`antislop` + `antislop-code` + `antislop-copywriting`)
- **Tipo:** `CORRECCIÓN` | `VERIFICACIÓN`
- **Resumen:** Aplicado `/antislop` (`during`, `global preference`), `/antislop-code` (incluyendo limpieza agresiva en `@GameTest`s) y `/antislop-copywriting` (quirúrgico conservando voz bio-horror/científica y paridad 1:1) en todo el repositorio (`48` archivos propios modificados, conservando intactos los `10` archivos previos sin commitear, `.agent-tmp/` y `.codex/`):
  - **Copywriting (`en_us.json`, `es_es.json`, `scripts/codex_studio/`, `README.md`, `docs/`):** Eliminados `100%` de guiones largos (`—`): `43` claves en `en_us.json` (+ `Elevate` -> `Upgrade` en `sovereign_colony_tier3.description`), `43` en `es_es.json`, `6` líneas en `scripts/codex_studio/{__init__,content_part2,exporters}.py`, `9` en `README.md`, `15` en `docs/project-context.md`, `3` en `docs/HIVE_BRAIN_ARCHITECTURE.md`, `3` en `docs/codex/INTEGRACION_LIBRO_JUEGO.md`, más `75` regenerados limpiamente en `docs/codex/CODICE_MICELIAL.md` y exports de Códice vía `run_codex_studio`.
  - **Comentarios Java y Python (`0` cambios en código ejecutable):** Eliminados `26` banners decorativos `====`/`----` en `ModSounds.java` (`12`) y `MycelialParticles.java` (`14`); limpiados comentarios numerados en `10` clases productivas (`46` líneas) y removidas `179` líneas de narración numerada en `6` clases `@GameTest` (`MycelialGameTests`, `WorldgenAndOutbreakGameTests`, `EntityAiAndCombatGameTests`, `HomeostasisAndHyphalGameTests`, `ColonyAndDialectsGameTests`, `NeoForgeWave4GameTests`); comprimidos bloques de 3 líneas en `MycelialCommands.java` y `EntityAiAndCombatGameTests.java` (conservando `FastNoiseLite.java` intacto); y removidos `128` banners `# ====`/`# ----` en `15` scripts Python de `scripts/{codex,model,particle,sound,texture}_studio/`.
- **Archivos / Símbolos:** `README.md`, `docs/{project-context,HIVE_BRAIN_ARCHITECTURE,codex/*}.md`, `src/main/resources/assets/mycelialmind/lang/{en_us,es_es}.json`, `scripts/{codex,model,particle,sound,texture}_studio/**/*.py`, `ModSounds`, `MycelialParticles`, `MycelialCommands`, `SovereignNexusBlockEntity`, `ClientAcousticController`, `OpenAlEfxBridge`, `CodexSynapticGraphView`, `HiveHtnExecutorBehaviour`, `TacticalTerraformingGoal`, `MycelialBossMob`, `HabitTelemetryTracker`, `TwistedCitadelPiece` y `6` suites `@GameTest`.
- **Skills revisadas:** Revisadas las `9` skills del proyecto; ninguna requirió modificación (`validate_skills` `9/9` OK, `audit_codemode_sync(strict_tests=True)` OK).
- **Verificación:** Auditoría estática (`0` em dashes en `lang`/docs/`codex_studio`, `0` banners/narración numerada/bloques `>=3` líneas en `598` `.java` y `94` `.py`, `NON_COMMENT_CHANGES_IN_CODE_FILES=0`); `spotlessApply pmdTest test build` PASS (`305/305` JUnit); `runGameTestServer -PisolatedGameTests=true` PASS (`232/232` en `11.38s`); CodeMode `run_codex_studio`, `run_model_studio`, `run_texture_studio`, `run_particle_studio`, `run_sound_studio`, `audit_mod_assets` (`2549/2549` EN/ES), `validate_skills`, `audit_codemode_sync` y `run_bridge_self_tests` (`66/66`) todos en verde.
- **Estado / Siguiente paso:** Commit selectivo de los `48` archivos propios, push a `origin/main` y vigilancia de GitHub Actions CI.

## [2026-12-25 16:54] — Auditoría y rediseño completo Antislop (UI, Human/WCAG, Copywriting, Code)
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - Creado `DESIGN.md` con identidad **Laboratorio Bio-Sináptico Abisal** (`Dial: ENERGY 2 / RHYTHM 2 / MOTION 1`), tokens CSS `:root` y tabla WCAG 2.x (`>= 4.5:1` texto/acentos, `>= 3.0:1` bordes/ranuras).
  - Creada paleta centralizada `MycelialUiPalette` (`relativeLuminance`/`contrastRatio`) sin imports `net.minecraft.client.*` para verificación JUnit headless; añadido `REDUCED_UI_MOTION` / `isReducedUiMotion()` en `MycelialClientConfig` y documentado en `scripts/codex_studio/content_part3.py`.
  - Rediseñadas pantallas y HUDs del mod (`CycleProtocolScreen`, `SynapticBenchScreen`, `SovereignNexusScreen`, `BioScannerCodexScreen`, `MycelialCodexBookScreen`, `CodexPageWidgetRenderer`, `CodexSynapticGraphView`, `DiegeticToastManager`, `BioScannerHudOverlay`) con jerarquía plana, orden lógico de pestañas en Nexo (`[1] Resumen`, `[2] Memoria`, `[3] Dialecto`), navegación/foco por teclado (`BORDER_FOCUS`), estados vacíos explícitos (`R-27`), `reducedUiMotion` y sincronización de clic en `VisualSmokeClient`.
  - Actualizados generadores HTML de `scripts/particle_studio/build_particles.py` y `scripts/sound_studio/metrics.py` (regenerados `particle_gallery.html` y `sound_audition.html`) con tokens de `DESIGN.md`, `:focus-visible`, `@media (prefers-reduced-motion: reduce)`, `<main>`, `aria-label`/`aria-pressed`, estados vacíos y `0` rayas (`—`).
  - Limpieza `antislop-code` en comentarios obvios (`SynapticBenchMenu`, `CodexSynapticGraphView`, pantallas) y `antislop-copywriting` (`en_us.json`, `es_es.json`, `content_part2.py`).
- **Verificaciones:**
  - `spotlessApply pmdTest test build` (JDK 21): **PASS** (`305/305` JUnit en `32` suites, incluyendo aserciones WCAG 2.x en `CodexBookScreenLogicTest`; `0` violaciones nuevas en archivos propios).
  - `runGameTestServer -PisolatedGameTests=true`: **PASS** (`232/232`).
  - `runVisualSmoke` (`dialect` y `expedition`): **PASS**.
  - CodeMode: `run_particle_studio` (`6/6`), `run_sound_studio` (`check_only=True`, `25/25`), `run_codex_studio` (`5/5`, cobertura 100%), `audit_mod_assets` (`ok=True`, `2555` claves `en_us`/`es_es`), `validate_skills` (`9/9`), `audit_codemode_sync` (`ok=True`), `run_bridge_self_tests` (`66/66`).
- **Skills revisadas:** Revisadas `.agents/skills/` aplicables al cierre (`clean-slop`, `mycelial-particle-studio`, `mycelial-sound-studio`, `mycelial-diagnostics`, `neoforge-gametest`); ninguna skill propia requirió edición (se preservan sin tocar los archivos preexistentes de `mycelial-codemode`).

## [2026-12-25 17:40] — Segunda pasada Antislop (`after + during` residual)
- **Tipo:** `CORRECCIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - Generado reporte local `anti-slop/audit-001-2026-12-25.md` (no versionado por petición del usuario) con 10 hallazgos antes/después.
  - Migrados colores residuales purpúreos/bajo contraste a `MycelialUiPalette` en `BioScannerHudOverlay` (67→62 hexes + `isReducedUiMotion()` en pulso), `DiegeticToastManager` (4→0 hexes), `BioScannerCodexScreen` (barras/umbrales/telemetría), `MycelialCodexBookScreen` (40→25 hexes) y `SovereignNexusScreen` (15→2 hexes).
  - Eliminados hexes inline heredados (`#f3e8ff`, `#a855f7`, `#090a0f`, `#07080c`, `#22d3ee`, `#34d399`, etc.) en `scripts/sound_studio/metrics.py` y añadido `prefersReducedMotion` en `drawVisualizers()` regenerando `sound_audition.html` sin reconstruir `.ogg`.
  - Limpiado título de `SECURITY.md` (`—` → `:`) y removidos comentarios obvios de etiqueta en `SovereignColonyDirector.java:73` y `CodexSynapticGraphView.java:135`.
- **Verificaciones:**
  - `spotlessApply pmdTest test build` (JDK 21): **PASS** (`305/305` JUnit en `32` suites).
  - `runGameTestServer -PisolatedGameTests=true`: **PASS** (`232/232`).
  - `runVisualSmoke` (`dialect` y `expedition`): **PASS**.
  - CodeMode: `run_particle_studio`, `run_sound_studio`, `run_codex_studio`, `audit_mod_assets`, `validate_skills`, `audit_codemode_sync`, `run_bridge_self_tests` todos en verde.
- **Skills revisadas:** Revisadas `.agents/skills/` aplicables (`clean-slop`, `mycelial-sound-studio`, `mycelial-diagnostics`, `neoforge-gametest`); sin cambios necesarios.

## [2026-12-25 18:15] — Pasada #002 Antislop (`audit-002` tras `/plan` + `/grill-me`)
- **Tipo:** `CORRECCIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - Generado reporte local `anti-slop/audit-002-2026-12-25.md` (sin commitear) con `12` hallazgos Before/After.
  - Añadido token WCAG AA `ACCENT_CORAL` (`#FF9B71` / `0xFFFF9B71`, `9.20:1` sobre `#0B1117`) en `DESIGN.md`, `MycelialUiPalette.java` y `CodexBookScreenLogicTest.java`.
  - Erradicados los `60` hexes púrpura/magenta residuales (`60 -> 0`) en `MycelialCodexBookScreen` (incluyendo placeholder WCAG fail `0xFF7B6796` `3.79:1 -> TEXT_MUTED`), `CodexPageWidgetRenderer`, `BioScannerCodexScreen` (diferenciación geométrica en radar) y `BioScannerHudOverlay` (`flashToggle` protegido con `!MycelialClientConfig.isReducedUiMotion()`).
  - Cumplidos Hard Gates web en `build_particles.py` (`width/height="112"` en `116` `<img>`, `#toggle-anim` Pausa/Reanudar, `44px`, `<footer>`) y `metrics.py` (`<label for>` en `5` filtros + `#efxEnvSelect`, densidad híbrida `44px`/`32px`, `.table-wrap`, `<footer>`, `Loop Seam`/`Ref A`/`Ref B`).
  - Pulidos `tooltip.mycelialmind.mycelial_biomass` (`en_us.json`), `tooltip.mycelialmind.root_heart_resin.hint` (`es_es.json`) y comentario en `EntityAiAndCombatGameTests.java:3582`.
- **Verificaciones:** `spotlessApply pmdTest test build` (`305/305` JUnit), `runGameTestServer -PisolatedGameTests=true` (`232/232`), `runVisualSmoke` (`dialect` y `expedition`), CodeMode (`particle`, `sound`, `codex`, `audit_mod_assets`, `validate_skills`, `audit_codemode_sync`, `run_bridge_self_tests`) todos **PASS**.
- **Skills revisadas:** Revisadas `.agents/skills/` aplicables sin cambios necesarios.

## [2026-12-26 10:12] — Optimización de suite JUnit (`MycelialArchitectureTest`)
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - Optimizado `MycelialArchitectureTest`: `importModClasses()` (`@BeforeAll`) importa directamente `build/classes/java/main` cuando existe en disco (con fallback a `importPackages("com.alex.mycelialmind")`) y prefiltra `compatClasses` una sola vez.
  - Reescrito `eachOptionalModApiMustStayInsideItsOwnCompatSubpackage()` con un `ArchCondition<JavaClass>` de pasada única sobre `compatClasses` en lugar de iterar 10 reglas sobre todas las clases del mod.
  - Métricas medidas (`gradlew test --rerun-tasks --no-daemon --max-workers=1`, JDK 21): tiempo de muro **`65.62s → 36.95s` (-43.7%)**; suma de tiempos JUnit XML **`20.60s → 9.49s` (-53.9%)**; `OptionalCompatIsolation` **`1.425s → 0.589s`**.
- **Verificaciones:** `spotlessApply pmdTest archTest build` **PASS**, `305/305` JUnit en `32` suites, `audit_codemode_sync` **PASS**, `validate_skills` **9/9**, `run_bridge_self_tests` **66/66**.
- **Skills revisadas:** Revisadas `.agents/skills/` aplicables sin cambios necesarios.

## [2026-12-26 10:28] — Optimización de Studios Python y prefiltrado en `MycelialArchitectureTest`
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - `scripts/model_studio/tests/test_visual_regression.py`: ajustado `_make_scene` al mínimo validado por `structure_visual_check` (`360x240 → 320x200`), reduciendo `model_studio` de `4.90s → 4.28s` (`test_validate_structure_shots_lifecycle_and_regression`: `3.795s → 3.259s`).
  - `scripts/sound_studio/tests/test_sound_studio.py`: precalentamiento paralelo de variaciones en `test_variation_determinism_and_pairwise_distinctiveness` (`1.692s → 1.298s`). Descartados hilos adicionales bajo GIL en `test_entity_evolution.py` y `min(12)` tras medición comparativa.
  - `src/test/java/com/alex/mycelialmind/MycelialArchitectureTest.java`: prefiltrados `nonCompatClasses`, `nonMixinClasses`, `nonDatagenClasses` y `nonGameTestClasses` una sola vez en `@BeforeAll`.
- **Verificaciones:** `spotlessApply pmdTest archTest test build` **PASS** (`305/305` JUnit); CodeMode `run_model_studio` (`58/58`), `run_texture_studio` (`42/42`), `run_sound_studio` (`25/25`), `audit_codemode_sync` **PASS**, `validate_skills` (`9/9`), `run_bridge_self_tests` (`66/66`).
- **Skills revisadas:** Revisadas `.agents/skills/` aplicables sin cambios necesarios.

## [2026-12-26 10:49] — Reestructuración y compactación de `MEMORY.md` + `search_memory` y `mycelial://memory/summary`
- **Tipo:** `IMPLEMENTACIÓN` | `DECISIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - Compactado `MEMORY.md` de `7,915` líneas / `1,629,413` bytes (`955` entradas, `2026-11-15 → 2026-12-26`) a una estructura de 4 secciones (`207` líneas base / `~33.5 KB`, `-97.9%` en tamaño): `§1 Estado Vigente`, `§2 Decisiones Permanentes`, `§3 Historial Compactado por Fase y Subsistema` (preservando historial literal previo en Git hasta `801344cc`) y `§4 Bitácora Reciente` (con las `20` entradas más recientes íntegras).
  - Actualizado el protocolo en `AGENTS.md`, `GEMINI.md` y `.agents/rules/memory-protocol.md` a **append-only diario + compactación controlada** (`> 800` líneas o `> 150 KB` o petición explícita) con plantilla compacta.
  - Ampliado `mycelial-mind-dev` a `80` herramientas y `10` recursos: `search_memory(query, section, entry_type, limit)`, metadatos/resumen en `get_memory_tail(include_summary=True)` (`needs_compaction`, `size_bytes`, `entry_count`, `sections`) y nuevo recurso `mycelial://memory/summary`.
- **Archivos / Símbolos:** `MEMORY.md`, `AGENTS.md`, `GEMINI.md`, `.agents/rules/{memory-protocol,codemode-first}.md`, `scripts/mcp/{server.py,README.md,test_bridge_unit.py,test_server.py}`, `scripts/mcp/tools/meta.py` (`search_memory`, `get_memory_tail`, `_extract_memory_summary`, `_parse_memory_blocks`).
- **Verificación / Skills / Estado:** Local en verde (`66/66` unit tests MCP, `codemode_sync --check --strict` `80/17/10`, `validate_skills` `9/9`, `py_compile` `0`, `git diff --check` `0`). Skills revisadas (`9/9`): actualizadas `mycelial-codemode` y `mycelial-diagnostics` (`SKILL.md`); las `7` restantes no requirieron cambios. Abriendo PR hacia `main` y vigilando CI.

## [2026-12-26 10:57] — Refuerzo de puerta de cierre obligatoria (commit y push al terminar)
- **Tipo:** `DECISIÓN` | `IMPLEMENTACIÓN`
- **Resumen:** Reforzada explícitamente la regla de cierre en `.agents/rules/git-auto-commit.md`, `AGENTS.md` (§9) y `GEMINI.md`: prohibido finalizar una tarea o pasada con cambios propios sin commitear o sin pushear a `origin`, o cerrar indicando «pendiente commit y push» salvo instrucción explícita del usuario o bloqueo real verificable.
- **Archivos / Símbolos:** `.agents/rules/git-auto-commit.md`, `AGENTS.md`, `GEMINI.md`.
- **Verificación / Skills / Estado:** `validate_agent_skills.py` (`9/9`), `codemode_sync.py --check --strict` (`80/17/10`) y `git diff --check` en verde. Skills revisadas (`9/9`): sin cambios necesarios. Publicado vía PR a `main`.

## [2026-12-26 14:27] — Instalación, adaptación y configuración de `deslop` (`brianlovin/agent-config`)
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - Creada la skill `.agents/skills/deslop/` (`SKILL.md` + `references/mycelial-guardrails.md`) adaptada a Mycelial Mind (Java `src/main`, `src/test`, `src/jmh`; Python `scripts/**/*.py`; PowerShell `scripts/**/*.ps1`, excluyendo `src/generated/**`, `FastNoiseLite.java`, `*Model.java` y protegiendo fronteras Mixin/`compat.*`/`StreamCodec`/`Dist`) con cierre compacto de 1–3 frases y enrutamiento cruzado con `clean-slop`.
  - Implementado el escáner heurístico `scripts/deslop_check.py` (stdlib, `<1 s`, 5 reglas sobre líneas `+` del diff) + `scripts/test_deslop_check.py`, tareas `deslop:check` / `deslop:check:staged` en `Taskfile.yml`, aviso no bloqueante en `.githooks/pre-commit` (`scripts/git_hook_runner.py`), integración en `.github/workflows/verify.yml` y reglas obligatorias pre-commit en `.agents/rules/{git-auto-commit,neoforge-anti-slop,codemode-first}.md`, `AGENTS.md`, `GEMINI.md` y `docs/development-automation.md`.
  - Registrada la herramienta MCP `run_deslop_check` en `scripts/mcp/tools/meta.py` (`80 → 81` tools) integrada como aviso en `run_preflight_audit(mode="changed")` y en `diagnose_symptom("code_quality")`, sincronizando `mycelial-codemode` (`codemode_sync.py --sync`).
- **Archivos / Símbolos:** `.agents/skills/deslop/{SKILL.md,references/mycelial-guardrails.md}`, `.agents/skills/clean-slop/SKILL.md`, `scripts/{deslop_check.py,test_deslop_check.py,git_hook_runner.py}`, `scripts/mcp/tools/{meta.py,diagnostics.py}`, `scripts/mcp/{test_server.py,test_bridge_unit.py,README.md}`, `.agents/skills/mycelial-codemode/**`, `Taskfile.yml`, `.github/workflows/verify.yml`, `.agents/rules/{git-auto-commit,neoforge-anti-slop,codemode-first}.md`, `AGENTS.md`, `GEMINI.md`, `docs/development-automation.md`.
- **Verificación / Skills / Estado:** `validate_agent_skills.py` (`13/13` skills, `49` enlaces, `81` tools / `17` tags / `10` recursos), `codemode_sync.py --check --strict` **PASS**, `py_compile` **PASS**, `unittest` (`70/70` tests en `test_deslop_check`, `test_live_lifecycle`, `test_bridge_unit`), `test_server.py --ci` **PASS**, `deslop_check.py --base origin/main --strict` (`0` hallazgos). Skills revisadas: creada `deslop`, actualizadas `clean-slop` y `mycelial-codemode`; las `10` restantes sin cambios requeridos.

## [2026-12-26 17:36] — Refuerzo automático de `deslop` en Antigravity (`.agents/hooks.json`)
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - Configurado `.agents/hooks.json` (`deslop-precommit-gate`) respaldado por `scripts/antigravity_deslop_hook.py` (stdlib, `<1 s`, JSON camelCase estricto): `SessionStart` inyecta recordatorio, `PostToolUse` (`run_command|call_mcp_tool`) sella el hash SHA-256 del diff inspeccionable al ejecutarse `run_deslop_check`/`deslop_check.py`/`deslop:check`, y `PreToolUse` (`run_command` con `git commit`) bloquea (`deny`) si hay hallazgos de slop o si falta el sello para el diff actual (bypass explícito solo con `--no-verify`).
  - Añadidas pruebas unitarias en `scripts/test_antigravity_deslop_hook.py` e integradas en `scripts/git_hook_runner.py`, `Taskfile.yml` (`mcp:test`), `.github/workflows/verify.yml`, `.agents/skills/deslop/SKILL.md`, `.agents/rules/git-auto-commit.md` y `docs/development-automation.md`.
- **Archivos / Símbolos:** `.agents/hooks.json`, `scripts/{antigravity_deslop_hook.py,test_antigravity_deslop_hook.py,git_hook_runner.py}`, `Taskfile.yml`, `.github/workflows/verify.yml`, `.agents/skills/deslop/SKILL.md`, `.agents/rules/git-auto-commit.md`, `docs/development-automation.md`.
- **Verificación / Skills / Estado:** `validate_agent_skills.py` (`15/15` skills, `54` enlaces, `81/17/10`), `codemode_sync.py --check --strict` **PASS**, `py_compile` **PASS**, `unittest` (`73/73` tests), `test_server.py --ci` **PASS**, `deslop_check.py --base origin/main --strict` (`0` hallazgos). Skills revisadas: actualizada `deslop`; las `14` restantes sin cambios requeridos.

## [2026-12-26 17:54] — Integración bidireccional `deslop` ↔ `CodeMode` ↔ Antigravity
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - Unificado `compute_diff_fingerprint` en `scripts/deslop_check.py` (eliminando duplicación con `antigravity_deslop_hook.py`) y añadidos `diff_hash`, `inspectable_files`, `include_diff` (`max_diff_lines` acotado `1..500` con `diff_excerpt` / `diff_truncated`) y `resolve_allowed_worktree` (validado contra `git worktree list`) en `run_deslop_check` (`scripts/mcp/tools/meta.py`), manteniendo `81` tools y `10` recursos.
  - Ampliado `scripts/antigravity_deslop_hook.py` para sellar el hash también con `run_preflight_audit` (en modo `changed`/predeterminado, excluyendo `fast`/`full`) e incluir el snippet exacto de `CodeMode` en `PreToolUse`, y añadida validación de `.agents/hooks.json` en `scripts/validate_agent_skills.py`.
  - Documentada la receta unificada de pre-commit en un solo `execute()` en `.agents/skills/deslop/SKILL.md` y ampliadas las pruebas en `test_deslop_check.py`, `test_antigravity_deslop_hook.py` y `test_bridge_unit.py`.
- **Archivos / Símbolos:** `scripts/{deslop_check.py,antigravity_deslop_hook.py,validate_agent_skills.py,test_deslop_check.py,test_antigravity_deslop_hook.py}`, `scripts/mcp/tools/meta.py`, `scripts/mcp/test_bridge_unit.py`, `.agents/skills/deslop/SKILL.md`.
- **Verificación / Skills / Estado:** `validate_agent_skills.py` (`15/15` skills, `.agents/hooks.json` `2/4`, `81/17/10`), `codemode_sync.py --check --strict` **PASS**, `py_compile` **PASS**, `unittest` (`73/73` tests), `test_server.py --ci` **PASS**, `deslop_check.py --base origin/main --strict` (`0` hallazgos). Skills revisadas: actualizada `deslop`; las `14` restantes sin cambios requeridos.

## [2026-12-26 11:04] — Auditoría y limpieza quirúrgica de código y recursos huérfanos
- **Tipo:** `VERIFICACIÓN` / `CORRECCIÓN`
- **Resumen:**
  - Auditoría completa en `src/main/java` (572 archivos) y `src/main/resources`: 0 huérfanos en `DeferredRegister`, `blockstates/`, `models/`, `particles/`, `sounds/`, `.mcmeta`, `data/mycelialmind/`, `lang/` y `src/generated/resources`.
  - Eliminadas 3 texturas huérfanas (`atlas_items_weapons{,_n,_s}.png`) y movido `_WEAPON_ATLAS_BASE` fuera de `ATLAS_SPECS` en `atlas_3d.py`.
  - Eliminados 16 métodos `static` muertos en 13 clases Java; preservadas fachadas API (`MycelialParticles`, `HiveBrainKey`, `Client*Cache`, `HyphalPhysics`) y clases latentes/solo-test (`PackedSectionIndex`, `WfcCavernLayout`).
- **Archivos / Símbolos:** `scripts/texture_studio/generators/atlas_3d.py`, `textures/model_atlas/atlas_items_weapons*.png`, `ReclaimedBloomBlock`, `MonumentRenderParts`, `ModelAnimationMath`, `OpenAlEfxBridge`, `SovereignColonyData`, `DamageTelemetryTracker`, `HiveBlackboard`, `HiveSwarmCoordinator`, `HiveWaveDirector`, `PostMatriarchExpeditionRules`, `HiveHtnBudget`, `HiveBrainFactory`, `HiveBrainUtils`.
- **Verificación / Skills / Estado:** Gradle `spotlessApply pmdTest test build runGameTestServer -PisolatedGameTests=true` verde (`232/232` GameTests); CodeMode `run_texture_studio`, `run_model_studio`, `junit` (`305/305`), `audit_mod_assets`, `validate_skills`, `audit_codemode_sync` y `run_bridge_self_tests` en `ok: true`. Skills revisadas: ninguna requirió cambios.

## [2026-12-26 13:45] — Instalación y adaptación de skills `neoforge-modding`, `minecraft-testing` y `minecraft-imagegen`
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - Verificados requisitos de `siredvin/minecraft-modding-skills` (`neoforge-modding`) y `jahrome907/minecraft-agent-skills` (`minecraft-testing`, `minecraft-imagegen`) frente a Mycelial Mind (`1.21.1` / NeoForge `21.1.267` / JDK `21` / Windows sin `bash` en PATH).
  - Instaladas las `3` skills en `.agents/skills/` adaptadas al proyecto: podados MockBukkit/Fabric/NeoForge `26.x`/scripts `.sh`, enlazado `CodeMode` (`mycelial-mind-dev`), delegados `@GameTest`/RCON/MC Pilot a `neoforge-gametest` y restringida `minecraft-imagegen` a arte externo/promo/logo/look-dev fuera de `mycelial-texture-studio` y `mycelial-particle-studio`.
  - Añadidas notas mínimas de enrutamiento en `.agents/skills/neoforge-gametest/SKILL.md` y `.agents/skills/mycelial-texture-studio/SKILL.md`.
- **Archivos / Símbolos:** `.agents/skills/neoforge-modding/{SKILL.md,references/version-contracts.md}`, `.agents/skills/minecraft-testing/{SKILL.md,references/test-layouts.md}`, `.agents/skills/minecraft-imagegen/{SKILL.md,references/{asset-recipes,prompt-patterns,asset-brief-template}.md}`, `.agents/skills/{neoforge-gametest,mycelial-texture-studio}/SKILL.md`.
- **Verificación / Skills / Estado:** CodeMode `validate_skills` (`12/12` Open Agent Skills, `36` enlaces), `audit_codemode_sync` (`80` tools / `17` tags / `10` resources, `0` errores), `run_bridge_self_tests` (`67/67`) y `git diff --check` todos en verde.

## [2026-12-26 14:05] — Especialización profunda de `neoforge-modding`, `minecraft-testing` y `minecraft-imagegen` para futuras funciones
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - `neoforge-modding`: añadido `references/feature-blueprints.md` con playbooks *end-to-end* para bloques/red sináptica, ítems/DataComponents, criaturas/jefes multiparte (`MycelialBossPart`)/`HiveBrain`, payloads `ModNetworking v"32"` (`sendToPlayerIfReady`), worldgen/Colonia/expediciones, `DataMaps`/`GlobalLootModifiers`/compat aislada (`compat.<modid>`) y Mixins, integrando la puerta de iniciativa inédita (`.agents/rules/mod-vision-and-originality.md`) y DoD vía `CodeMode`.
  - `minecraft-testing`: añadido `references/test-recipes.md` con el mapa exacto de las suites en `src/test/java/` (ampliar antes de duplicar), recetas sin bootstrap (`MycelialConfig.read*Safe`, `RandomSource` único), escalado a las `7` clases `@GameTest`, JMH y `pitest`.
  - `minecraft-imagegen`: añadido `references/brand-and-releases.md` con narrativa visual por Acto (`I–III` + Post-Matriarca), entregables para GitHub Releases (`Jorge-desing/mycelial-mind`)/Modrinth/CurseForge y frontera estricta frente a `texture_studio`/`particle_studio`.
- **Archivos / Símbolos:** `.agents/skills/neoforge-modding/{SKILL.md,references/feature-blueprints.md}`, `.agents/skills/minecraft-testing/{SKILL.md,references/test-recipes.md}`, `.agents/skills/minecraft-imagegen/{SKILL.md,references/brand-and-releases.md}`.
- **Verificación / Skills / Estado:** CodeMode `validate_skills` (`12/12`, `42` enlaces), `audit_codemode_sync` (`80/17/10`, `0` errores), `run_bridge_self_tests` (`67/67`) y `git diff --check` en verde. Skills hermanas revisadas: sin cambios adicionales requeridos.

## [2026-12-26 14:45] — Instalación y adaptación de `minecraft-world-generation` y `minecraft-commands-scripting`
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - Instalada `minecraft-world-generation` en `.agents/skills/minecraft-world-generation/` (`SKILL.md` + `references/worldgen-blueprints.md`) adaptada a `1.21.1` / `NeoForge 21.1.267` (`MycelialDatapackProvider` `13` registros, `ModWorldgenKeys`, `4` procesadores, `31` `.nbt` en `build_structures.py`, `WorldgenAuditEngine`, `DimensionalHomeostasisEngine`, `!level.isOutsideBuildHeight(pos)` y DoD vía `CodeMode`), podando `26.x`/Fabric/`.sh`.
  - Instalada `minecraft-commands-scripting` en `.agents/skills/minecraft-commands-scripting/` (`SKILL.md` + `references/{command-blueprints,vanilla-1211-cheatsheet}.md`) adaptada a `MycelialCommands.java`, `MycelialPermissions.java` (`PermissionAPI`), `27` suites `verify`, sintaxis `1.21.1` (`/execute`, selectores, `DataComponents [...]`) y automatización RCON/Live aislada vía `mycelial-mind-dev`.
  - Añadidas notas de enrutamiento en `.agents/skills/neoforge-modding/SKILL.md`.
- **Archivos / Símbolos:** `.agents/skills/minecraft-world-generation/{SKILL.md,references/worldgen-blueprints.md}`, `.agents/skills/minecraft-commands-scripting/{SKILL.md,references/{command-blueprints,vanilla-1211-cheatsheet}.md}`, `.agents/skills/neoforge-modding/SKILL.md`.
- **Verificación / Skills / Estado:** CodeMode `validate_skills` (`15/15` Open Agent Skills, `52` enlaces), `audit_codemode_sync` (`81/17/10`, `0` errores), `run_bridge_self_tests` (`68/68`) y `git diff --check` en verde.

## [2026-12-26 17:42] — Refuerzo automático de skills en Antigravity (3 capas)
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - **Capa 1 (`description` frontmatter):** optimizadas las `description` de `neoforge-modding`, `minecraft-testing`, `minecraft-imagegen`, `minecraft-world-generation` y `minecraft-commands-scripting` con disparadores ES/EN, símbolos exactos y fronteras anti-solapamiento.
  - **Capa 2 (`trigger: glob`):** creadas `5` reglas contextuales en `.agents/rules/` (`{neoforge-modding,worldgen,commands,testing,imagegen}-routing.md`) sin consumir presupuesto `always_on`.
  - **Capa 3 (`PreInvocation` hook):** añadido `.agents/hooks.json` + `scripts/agy_skill_router.py` (cubre las `15` skills, `invocationNum == 0`, top-3 por puntaje, deduplicación por `conversationId` en `scratch/.skill_router_state.json`, contrato estricto camelCase y *fail-open*) + `scripts/tests/test_agy_skill_router.py` (`6/6` unittest).
- **Archivos / Símbolos:** `.agents/hooks.json`, `.agents/rules/{neoforge-modding,worldgen,commands,testing,imagegen}-routing.md`, `.agents/skills/{neoforge-modding,minecraft-testing,minecraft-imagegen,minecraft-world-generation,minecraft-commands-scripting}/SKILL.md`, `scripts/agy_skill_router.py`, `scripts/tests/test_agy_skill_router.py`.
- **Verificación / Skills / Estado:** `test_agy_skill_router.py` (`6/6`), CodeMode `validate_skills` (`15/15`, `54` enlaces), `audit_codemode_sync` (`81/17/10`, `0` errores), `run_bridge_self_tests` (`68/68`), `run_deslop_check` (`0` hallazgos) y `git diff --check` todos en verde.

## [2026-12-26 18:15] — Integración bidireccional avanzada `Skills ↔ CodeMode` (`87` tools)
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - **Fuente única de verdad (`scripts/agy_skill_router.py`):** ampliadas las `15` `SkillRule` con `codemode_tools` y `path_prefixes`; añadidos `route_skills_for_context(prompt, paths)` y mención de herramientas `CodeMode` en el `systemMessage` del hook `PreInvocation`.
  - **Skills -> CodeMode (`scripts/mcp/tools/meta.py`, `81 -> 87` tools):** añadidos `route_skills(prompt, paths)` y `5` ejecutores dedicados rápidos por defecto con escalado opcional (`run_modding_dod`, `run_worldgen_dod`, `run_testing_dod`, `run_commands_dod`, `run_imagegen_dod`) sobre un motor común `_execute_skill_dod`; enriquecido `list_skills()` con `description` y `codemode_tools`; añadido `recommended_skills` a `run_preflight_audit(mode="changed")`.
  - **Anti-drift (`scripts/validate_agent_skills.py`):** valida `.agents/hooks.json`, `agy_skill_router.py` (skills y `codemode_tools` contra `collect_codemode_facts`) y `.agents/rules/*-routing.md`.
  - **Sincronización y pruebas:** ejecutado `codemode_sync.py --sync` (`mycelial-codemode/*` + `scripts/mcp/README.md`), enlazados los `run_*_dod` en las `5` skills nuevas y añadida suite `scripts/mcp/test_skills_integration.py`.
- **Archivos / Símbolos:** `scripts/agy_skill_router.py`, `scripts/mcp/tools/meta.py`, `scripts/validate_agent_skills.py`, `scripts/tests/test_agy_skill_router.py`, `scripts/mcp/test_skills_integration.py`, `scripts/mcp/test_bridge_unit.py`, `scripts/mcp/README.md`, `.agents/skills/{mycelial-codemode,neoforge-modding,minecraft-world-generation,minecraft-testing,minecraft-commands-scripting,minecraft-imagegen}/*`.
- **Verificación / Skills / Estado:** `84/84` unit tests Python (`test_agy_skill_router`, `test_antigravity_deslop_hook`, `test_skills_integration`, `test_bridge_unit`, `test_live_lifecycle`), `validate_agent_skills.py` (`15/15`, `54` enlaces, `.agents/hooks.json`, `87/17/10`), `codemode_sync.py --check` en verde.

## [2026-12-26 18:22] — Optimización de `.github/workflows/verify.yml` (`Verify Mycelial Mind`)
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - Añadido job ligero `changes` (`Detect changed paths`, `ubuntu-latest`) que clasifica `renovate`, `automation`, `assets` y `gradle` en una sola pasada de `git diff --name-only` (con fallback a todo `true` en `workflow_dispatch`, cambios en `verify.yml` o ausencia de base SHA), conservando los `3` nombres requeridos (`Validate automation config`, `Asset checks`, `Build and GameTests`).
  - Migrado `Asset checks` de `windows-latest` (`2x` coste) a `ubuntu-latest` (`1x` coste) ejecutando `uv sync --locked` y los studios `model`/`texture --pbr`/`particle` en paralelo vía bash.
  - Configurado `upload-artifact` solo en fallo o `workflow_dispatch` (`if: failure() || github.event_name == 'workflow_dispatch'`) y añadidos `scripts/agy_skill_router.py`, `scripts/tests/test_agy_skill_router.py` y `scripts/mcp/test_skills_integration.py` a `Validate automation config`.
- **Archivos / Símbolos:** `.github/workflows/verify.yml`.
- **Verificación / Skills / Estado:** YAML válido (`['changes', 'automation-config', 'assets', 'gradle']`), `validate_agent_skills.py` (`15/15`, `87/17/10`) y `git diff --check` en verde. Skills revisadas: sin cambios necesarios.

## [2026-12-26 18:45] — Estabilización de `@GameTest` en CI, `/mycelial epigenetics` y kit visual `v2.5.0`
- **Tipo:** `CORRECCIÓN` | `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - **`minecraft-testing` / `neoforge-gametest`:** reforzado `MycelialGameTestSupport.forceArenaChunks`/`releaseArenaChunks` (`setChunkForced` + `getChunkSource().tick(() -> true, false)`), ajustados `hyphalFilamentEntitySimulatesVerletAndSnapsWhenAnchorBreaks` y `chimeraGeneRerollRankEvolutionAndAutonomousMutation` (de fallar en CI a **2/2 PASS en 598.5 ms**), y añadido `@Test` `chunkEpigeneticsSpreadTurretCadenceAndResetBoundariesWork` en `NeoForgeNativeIntegrationTest`.
  - **`minecraft-commands-scripting`:** añadidos `/mycelial epigenetics <status|set|reset> [pos]` (`COMMAND_STATUS`/`COMMAND_ADMIN`) y `/mycelial verify epigenetics` (reversible con snapshot NBT) en `MycelialCommands.java`.
  - **`minecraft-imagegen`:** generado y verificado el kit visual voxel Minecraft `1.21.1` `16:9` (`1344x756`) en `docs/media/v2.5.0/` (`release-banner-v2-5-0.png`, `spotlight-hive-mind.png`, `spotlight-homeostasis.png`, `spotlight-sovereign-colony.png`) usando exclusivamente bloques, ítems y mobs reales de `texture_studio/exports/`.
- **Archivos / Símbolos:** `MycelialGameTestSupport.java`, `HomeostasisAndHyphalGameTests.java`, `EntityAiAndCombatGameTests.java`, `NeoForgeNativeIntegrationTest.java`, `MycelialCommands.java`, `docs/media/v2.5.0/*.png`, `.agents/skills/mycelial-codemode/*`, `scripts/mcp/README.md`.
- **Verificación / Skills / Estado:** `spotlessApply pmdTest compileJava archTest test --tests *NeoForgeNativeIntegrationTest*` (**PASS**), `runGameTestServer` (`2/2` **PASS**), CodeMode `run_imagegen_dod`/`run_testing_dod`/`run_commands_dod` (`0` hallazgos `deslop`), `validate_skills` (`15/15`, `54` enlaces) y `codemode_sync` (`303` JUnit) en verde. Skills revisadas: sin cambios adicionales requeridos.

## [2026-12-26 18:52] — Banco oficial de referencia visual (`docs/media/v2.5.0/`) enlazado a Studio y Modding skills
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - Creado `docs/media/v2.5.0/README.md` catalogando los `4` PNGs voxel (`release-banner-v2-5-0.png`, `spotlight-hive-mind.png`, `spotlight-homeostasis.png`, `spotlight-sovereign-colony.png`) como referencia visual oficial (*look-dev*) para crear o recrear bloques, armaduras, ítems y mobs.
  - Enlazado este banco visual en `.agents/skills/mycelial-texture-studio/SKILL.md`, `.agents/skills/mycelial-model-studio/SKILL.md`, `.agents/skills/neoforge-modding/references/feature-blueprints.md`, `.agents/skills/minecraft-imagegen/SKILL.md` y `.agents/skills/minecraft-imagegen/references/brand-and-releases.md`.
- **Archivos / Símbolos:** `docs/media/v2.5.0/README.md`, `.agents/skills/{mycelial-texture-studio,mycelial-model-studio,minecraft-imagegen}/SKILL.md`, `.agents/skills/neoforge-modding/references/feature-blueprints.md`, `.agents/skills/minecraft-imagegen/references/brand-and-releases.md`.
- **Verificación / Skills / Estado:** Validado con `validate_skills` y `run_deslop_check`; publicado en `main` junto con la vigilancia de `Verify Mycelial Mind` sobre `3b70664c`.

## [2026-12-26 19:05] — Optimización de Build and GameTests en GitHub Actions (`verify.yml`)
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Aplicado paquete equilibrado en `.github/workflows/verify.yml`: nuevos filtros `gametests` y `publish_dry_run` en el job `changes` para omitir `runGameTestServer` en commits puros de `src/test/**`/`config/**`/`rewrite.yml` y `publishMods -PpublishDryRun=true` en commits ordinarios de `src/**`.
  - Añadido caché de `build/moddev/artifacts` y `.gradle/*/executionHistory` en el job `gradle` (`actions/cache@55cc8345863c7cc4c66a329aec7e433d2d1c52a9 # v6.1.0`), `-x downloadAssets` para `gameTestServer` headless y `-XX:TieredStopAtLevel=1 -XX:+UseParallelGC` en `org.gradle.jvmargs`.
- **Archivos / Símbolos:** `.github/workflows/verify.yml` (`changes`, `gradle`).
- **Verificación / Skills / Estado:** YAML validado con PyYAML, `run_deslop_check` limpio (`0` hallazgos). Skills revisadas (`mycelial-codemode`, `neoforge-gametest`): sin cambios requeridos. Pendiente push y medición de runs cold/warm en GitHub Actions.

## [2026-12-26 19:13] — Verificación CI cold/warm de `Build and GameTests` (`verify.yml`)
- **Tipo:** `VERIFICACIÓN`
- **Resumen:**
  - Corregido en `b66b1044` el fallo de `5e1496e0` (`52042041244`): eliminado `-x downloadAssets` (requerido por `:prepareGameTestServerRun` vía `build/moddev/minecraft_assets.properties`) y añadido `build/moddev/minecraft_assets.properties` al caché `moddev-artifacts-v2`.
  - Medición en `Verify Mycelial Mind`:
    - Baseline previo (`52041137031`): `Build and GameTests` **1m 31s** (Gradle `1m 01s`).
    - Caché fría (`52042272487`, commit `b66b1044`): **1m 15s** en verde.
    - Caché caliente (`52042643746`, `workflow_dispatch` completo): **1m 07s** en verde (Gradle **45s**, `:downloadAssets` ~0.3s, `232/232` `@GameTest` + `303` JUnit + dry-run publish).
- **Archivos / Símbolos:** `.github/workflows/verify.yml`.
- **Verificación / Skills / Estado:** `Verify Mycelial Mind` verde en `origin/main` (`52042272487`, `52042643746`). Skills revisadas sin cambios adicionales.

## [2026-12-26 22:55] — Asimilación Funcional de Estructuras (`VILLAGE`, `MINESHAFT`, `ANCIENT_SANCTUM`)
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - Implementado motor puro `StructureAssimilationEngine` (`DORMANT` -> `PARASITIZED` -> `HIJACKED`) y coordinador runtime `StructureAssimilationDirector` acoplados a `ChunkEpigeneticsData` (campos NBT retrocompatibles + inmunidad por cauterización).
  - Conectado al tick de `SynapticNodeBlockEntity` (carga de biomasa en minas, pulsos `MAGIC` en santuarios, saturación en aldeas) y al contrajuego de Purificación/Cauterización en `PurificationPylonBlock`, destrucción de nodos (`DamageTelemetryTracker`) y `/mycelial assimilation` + `/mycelial verify assimilation`.
  - Añadida telemetría en `BioScannerItem` y `MycelialJadePlugin`, claves bilingües `en_us`/`es_es`, JUnit `structureAssimilationEngineAndChunkPersistenceWork` y `@GameTest` `functionalStructureAssimilationAndPurificationCauterizationWork`.
- **Archivos / Símbolos:** `StructureAssimilationEngine.java`, `StructureAssimilationDirector.java`, `ChunkEpigeneticsData.java`, `SynapticNodeBlockEntity.java`, `PurificationPylonBlock.java`, `DamageTelemetryTracker.java`, `BioScannerItem.java`, `MycelialJadePlugin.java`, `MycelialCommands.java`, `NeoForgeWave4GameTests.java`, `NeoForgeNativeIntegrationTest.java`, `en_us.json`, `es_es.json`, `docs/project-context.md`.
- **Verificación / Skills / Estado:** `spotlessApply`, `compileJava`, `pmdTest`, `archTest`, `NeoForgeNativeIntegrationTest`, `LocalizationTest` y `runGameTestServer` (`neoforge_wave4_structure_assimilation`: 1/1 PASS en 334.3 ms) en verde; `run_deslop_check` (`0` hallazgos). Skills revisadas: `mycelial-codemode` sincronizada (`304` JUnit / `233` `@GameTest`, batch `neoforge_wave4_structure_assimilation` documentado en `test-matrix.md`); resto sin cambios.

## [2026-12-26 23:03] — Mejora del motor puro `StructureAssimilationEngine`, Pitest y tests de bordes
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - Ampliado `StructureAssimilationEngine`: sanitización `clampProgress` (`NaN`/`Infinity`/negativos), clasificación extendida (`pillager_outpost`, `igloo`, `trail_ruins`, `swamp_hut`, `ruined_portal`, `fortress`, `bastion`, `end_city`), sobrecarga 8-arg `computeAdvanceDelta` (resistencia por `purificationTrauma`, `HiveProgressionTier`, pausa en Remisión y nodos enlazados), `computePassiveDecay`, `computeComparatorSignal` (`0..15`) y recompensas escalonadas `PARASITIZED` vs `HIJACKED` en `evaluatePurification`.
  - Registrado `com.alex.mycelialmind.hive.StructureAssimilationEngine*` en `pitest.targetClasses` (`build.gradle`) y añadidos 2 `@Test` de bordes/mutación en `NeoForgeNativeIntegrationTest` (`306` JUnit total).
- **Archivos / Símbolos:** `StructureAssimilationEngine.java`, `build.gradle`, `NeoForgeNativeIntegrationTest.java`, `.agents/skills/mycelial-codemode/*`, `scripts/mcp/README.md`.
- **Verificación / Skills / Estado:** `spotlessApply`, `compileJava`, `pmdTest`, `archTest`, `NeoForgeNativeIntegrationTest` en verde; `run_deslop_check` limpio (`0` hallazgos). Skills revisadas: `mycelial-codemode` sincronizada (`306` JUnit / `233` `@GameTest`).

## [2026-12-27 00:00] — Evolución de HiveMind 5.0: Markov de orden variable, 3 nuevos hábitos, bucle bidireccional HTN-Campaña y sync v33
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - **Corteza Predictiva de Orden Variable (`HivePredictiveCortex`):** añadida matriz de 2do orden `25x5` (`prev2->prev1->next`, ventana `200t`, `MIN_ORDER2_SAMPLES = 2.0F`, filtro anti-oscilación de 2 ciclos y backoff automático a orden 1), habilitada solo con `HiveCognitiveBandwidth >= 0.85F`; multiplicadores de orden 2 (`0.80F`/`1.28F`) y **Choque Cognitivo en Cascada** (`DamageTelemetryTracker.broadcastCognitiveShockCascade`, radio `16m`, invalida planes HTN 2.0 cercanos y despacha `HiveBrainSignal.desyncTriggered(40, now)`).
  - **3 nuevos `PlayerHabit` (`7` totales):** `SHIELD_TURTLE` (`LivingShieldBlockEvent` + desarme Brute/Warden `120t`), `AERIAL_KITER` (elytra o `>= 3.5m` sobre mobs hostiles) y `TRAP_ENGINEER` (`TNT`/`FIRE`/`MAGMA_BLOCK`/`CAMPFIRE` + contramedida `FIRE_RESISTANCE`), enrutados por `HabitTelemetryTracker`, `SynapticMimicArchitectureEngine`, `HiveSquadComposer` y `HiveCampaignDirector`.
  - **Bucle Bidireccional Macro <-> Micro:** `HiveBlackboard.PredictiveSnapshot` inyecta predicción, choque y hábito dominante en `HiveHtnWorldState`/`HiveHtnPlanCache`/`HiveHtnScorer`; `HiveHtnExecutorBehaviour.OutcomeFeedback` reenvía resultados coincidentes a `HiveCampaignDirector.recordHtnFieldFeedback` (`40t` cooldown).
  - **Red `v"33"`, UI, Códice y aislamiento de tests:** `ModNetworking` a `"33"`, `HiveSyncPayload`/`ClientHiveCache`/`BioScannerCodexScreen`/EN+ES/`/mycelial habits`, cobertura en `scripts/codex_studio/content_part1.py` + JSONs regenerados, y limpieza de `PurificationZoneTracker` en `injuredSpitterRegroupsAndReevaluatesDestroyedNode` y `outbreakFissureRespectsSlopesAndProtectedBlocks`.
- **Archivos / Símbolos:** `HivePredictiveCortex.java`, `DamageTelemetryTracker.java`, `PlayerHabit.java`, `HabitTelemetryTracker.java`, `SynapticMimicArchitectureEngine.java`, `HiveBlackboard.java`, `HiveCampaignDirector.java`, `HiveSquadComposer.java`, `HiveHtn{WorldState,PlanCache,Scorer,ExecutorBehaviour,Behaviours}.java`, `ModNetworking.java`, `HiveSyncPayload.java`, `ClientHiveCache.java`, `BioScannerCodexScreen.java`, `MycelialCommands.java`, `en_us.json`, `es_es.json`, `scripts/codex_studio/content_part1.py`, `codex_book.json`, `habitos_telemetria.json`, `HiveAlgorithmsUnitTest.java`, `HiveBrainEngineUnitTest.java`, `MigratedGameTestLogicTest.java`, `EntityAiAndCombatGameTests.java`, `WorldgenAndOutbreakGameTests.java`, `scripts/mcp/test_server.py`.
- **Verificación / Skills / Estado:** `spotlessApply pmdTest archTest test build runGameTestServer -PisolatedGameTests=true` en verde (`312/312` JUnit en `26` suites, `234/234` `@GameTest` en `69` batches); `run_codex_studio`, `audit_mod_assets` (`2574/2574` EN/ES), `validate_skills`, `audit_codemode_sync(strict_tests=True)`, `run_deslop_check` (`0` hallazgos) y `scripts/mcp/test_server.py --ci` todos en verde. Skills actualizadas: `mycelial-ai-hive`, `mycelial-codemode`, `neoforge-modding`; resto revisadas sin cambios necesarios.

## [2026-12-27 12:00] — Activación automática 15/15 de skills (`rules`, `SKILL.md`, `hooks`, `AGENTS.md`)
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - Creadas las `10` reglas `trigger: glob` faltantes en `.agents/rules/*-routing.md` y reforzadas las descripciones (`ACTIVA cuando...` / `NO usar para...`) de las `10` skills originales para lograr cobertura `15/15`.
  - Ampliado `mycelial-skill-router` (`.agents/hooks.json` + `scripts/agy_skill_router.py`) con `PreToolUse` (`read_file|edit_file|write_file`, no bloqueante `{"decision": "allow"}`) que encola rutas no vistas en `pending_paths` para inyección en el siguiente `PreInvocation` aun cuando `invocationNum > 0`.
  - Añadida tabla compacta de enrutamiento `15/15` en `AGENTS.md` (§12) y validación anti-drift `15/15` (`SKILL_RULES` + `*-routing.md`) en `scripts/validate_agent_skills.py` y `scripts/tests/test_agy_skill_router.py`.
- **Archivos / Símbolos:** `.agents/rules/*-routing.md`, `.agents/skills/*/SKILL.md`, `.agents/hooks.json`, `AGENTS.md`, `scripts/agy_skill_router.py`, `scripts/validate_agent_skills.py`, `scripts/tests/test_agy_skill_router.py`.
- **Verificación / Skills / Estado:** `validate_agent_skills.py` (`15/15`, `5` handlers en `hooks.json`), `codemode_sync.py --check` (`87` tools, `309` JUnit, `234` `@GameTest`), `15/15` tests Python (`test_agy_skill_router` + `test_skills_integration`) y `run_deslop_check` (`0` hallazgos) en verde. Skills revisadas y actualizadas: las `10` skills originales (`clean-slop`, `deslop`, `mycelial-ai-hive`, `mycelial-codemode`, `mycelial-diagnostics`, `mycelial-model-studio`, `mycelial-particle-studio`, `mycelial-sound-studio`, `mycelial-texture-studio`, `neoforge-gametest`).

## [2026-12-27 12:03] — Integración total `CodeMode ↔ Skills` (`15/15`, `88` tools)
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - Añadido despachador universal `run_skill_dod(skill_name, ...)` en `scripts/mcp/tools/meta.py` cubriendo las `15/15` skills del workspace (`87 -> 88` herramientas) y enriquecido `get_skill_guide` con `resource_uri` (`mycelial://skills/<name>`), `codemode_tools` y `dod_example`.
  - Añadido bloque `## CodeMode (Ejecución Rápida)` en las `10` `SKILL.md` originales y actualizadas las aserciones/pruebas en `test_server.py`, `test_skills_integration.py` y `test_bridge_unit.py` (`88` tools).
- **Archivos / Símbolos:** `scripts/mcp/tools/meta.py` (`run_skill_dod`, `get_skill_guide`), `scripts/mcp/test_server.py`, `scripts/mcp/test_skills_integration.py`, `scripts/mcp/test_bridge_unit.py`, `scripts/mcp/README.md`, `.agents/skills/*/SKILL.md`, `.agents/skills/mycelial-codemode/references/{catalog-and-sandbox,test-matrix}.md`.
- **Verificación / Skills / Estado:** `codemode_sync.py --sync` (`88` tools, `17` tags, `10` recursos), `validate_agent_skills.py` (`15/15`), `test_bridge_unit.py` + `test_skills_integration.py` + `test_agy_skill_router.py`, `test_server.py --ci` y `run_deslop_check` (`0` hallazgos) en verde. Skills revisadas y actualizadas: las `10` skills originales.

## [2026-12-27 12:23] — Perfeccionamiento de la inteligencia de la Mente Colmena (`HiveMind 5.0` <-> `HiveBrain 4.5`)
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - **Higiene causal, DoT debounce y saliencia (`HivePredictiveCortex`):** `observeCombatStimulus` pondera refuerzo por saliencia (`computeSalienceWeight`, `[0.35F..1.85F]`) y filtra ticks repetidos de DoT pasivo (`DOT_DEBOUNCE_TICKS = 8L`); `recordConsolidatedStimulus` aísla consolidaciones `30s` (`SynapticNodeBlockEntity`) y fuentes no combativas (`SporeBulbBlock`, `SporelingEntity`, `ChimeraOvumItem`, `tryConvertInfectedMob`, bloqueos de micelio/esporas).
  - **Topología `JGraphT` y Lobotomía Sináptica:** `HiveCognitiveBandwidth` penaliza islas (`clusters > 1`) y degrada redes fragmentadas a `REACTIVE`; romper o injertar un punto de articulación crítico (`PurificationZoneTracker.isCriticalArticulationNode`) dispara `DamageTelemetryTracker.applySynapticLobotomyCounterplay` (`applySynapticLobotomy` purga `75%` de orden 2 + `140t` shock + `LobotomyCount` NBT, fractura quórum y desincroniza mobs en `24m`).
  - **Jefes cognitivos e Impronta Sináptica Inicial:** `BossCombatArchitectureEngine` + `MycelialBossMob` mapean los `7` hábitos, priorizan la predicción en vivo (`+4.5D`/`+6.5D`), cancelan `resolveComboFollowUp` y amplían `recoveryTicks` (`+35%`) bajo shock; `HiveSquadComposer` alinea `composeIncubatorPair` y aplica `applyDeploymentSynapticPriming` (invertido bajo `FalseEngram`) en incubadoras y oleadas; `HiveCampaignDirector` persiste `HtnFeedbackAccepted` en NBT.
- **Archivos / Símbolos:** `HivePredictiveCortex.java`, `HiveMindSavedData.java`, `SynapticMemoryRouter.java`, `HiveCognitiveBandwidth.java`, `PurificationZoneTracker.java`, `DamageTelemetryTracker.java`, `SynapticGraftItem.java`, `BossCombatArchitectureEngine.java`, `MycelialBossMob.java`, `HiveSquadComposer.java`, `SynapticNodeBlockEntity.java`, `HiveWaveDirector.java`, `HiveCampaignDirector.java`, `SporeBulbBlock.java`, `SporelingEntity.java`, `ChimeraOvumItem.java`, `en_us.json`, `es_es.json`, `HiveAlgorithmsUnitTest.java`, `HiveBrainEngineUnitTest.java`, `EntityAiAndCombatGameTests.java`.
- **Verificación / Skills / Estado:** `spotlessApply pmdTest archTest test build` (`317/317` local, `314/314` commiteado) y `runGameTestServer -PisolatedGameTests=true` (**`235/235`** `@GameTest` en `69` batches) en verde; CodeMode (`audit_mod_assets`, `validate_skills`, `run_deslop_check`, `test_server.py --ci`) en verde. Skills actualizadas: `mycelial-ai-hive`, `mycelial-codemode`; resto revisadas sin cambios.

## [2026-12-27 15:05] — Optimización de tokens de contexto (reglas y project-context)
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Deduplicados `AGENTS.md` (`14.9 KB` → `4.48 KB`), `GEMINI.md` (`8.7 KB` → `1.19 KB`) y `.agents/rules/codemode-first.md` (`7.2 KB` → `2.29 KB`), reduciendo el peso combinado en `-74.2%` sin borrar reglas.
  - Extraído detalle operativo a `docs/agent-handbook.md` y tabla de equivalencias a `.agents/skills/mycelial-codemode/references/equivalences.md`.
  - Dividido `docs/project-context.md` (`51.4 KB`) en índice (`0.7 KB`) + `docs/project-context/{01-identidad,02-arquitectura,03-inventario,04-estado}.md` (`170` líneas preservadas).
- **Archivos / Símbolos:** `AGENTS.md`, `GEMINI.md`, `docs/agent-handbook.md`, `.agents/rules/codemode-first.md`, `.agents/skills/mycelial-codemode/{SKILL.md,references/equivalences.md}`, `docs/project-context.md`, `docs/project-context/*.md`.
- **Verificación / Skills / Estado:** `validate_skills` (`ok=True`), `audit_codemode_sync` (`contract_ok=True`), `run_deslop_check` (`ok=True`). Skill `mycelial-codemode` actualizada con enlace a `references/equivalences.md`; resto sin cambios requeridos.

## [2026-12-28 00:12] — Contramedida aérea `SporeRaptorEntity` y ponderación multi-hábito continua (`HiveHabitProfile`)
- **Tipo:** `IMPLEMENTACIÓN` / `VERIFICACIÓN`
- **Resumen:**
  - Implementado `SporeRaptorEntity` (`spore_raptor`) como contramedida aérea hostil para `AERIAL_KITER`: órbita 3D (`HiveContextSteering`), telegrafía `10t`, picado con **Hifa Lastre** (`stopFallFlying`, limpia `SLOW_FALLING`, `50t` `MOVEMENT_SLOWDOWN`), contrajuego por bloqueo de escudo (`GROUNDED_STUN` `40t` vía `LivingShieldBlockEvent`), repulsión por Pilones e interrupción por `Desync`; reutiliza `SporeGliderModel` mediante `UV_SHARED_MODEL_ALIASES` con skin propio en `entity_skins.py` y entrada en Codex.
  - Añadido `HiveHabitProfile` (`0.0F..1.0F` desde `30.0..200.0`, `quantizeMask()`, `dominantActiveHabit()`, `secondaryActiveHabit(...)`) integrado en `HiveBlackboard.PredictiveSnapshot`, HTN 2.0 (`ID_RAPTOR`, `KEY_HABIT_*`, `HiveHtnTask`, `HiveHtnPlanCache`, `HiveHtnScorer`, `HiveHtnBehaviours`), `HiveSquadBlackboard.SquadHabitDirective`, `HiveCampaignDirector` y `HiveSquadComposer` (inyección condicionada de `SPORE_RAPTOR`, 2º contrahábito en oleadas `>= 4` y priming continuo).
- **Archivos / Símbolos:** `SporeRaptorEntity.java`, `HiveHabitProfile.java`, `HabitTelemetryTracker.java`, `ModEntities.java`, `ModItems.java`, `ClientSetup.java`, `HiveHtnDomains.java`, `HiveHtnTask.java`, `HiveHtnWorldState.java`, `HiveHtnPlanCache.java`, `HiveHtnScorer.java`, `HiveHtnBehaviours.java`, `HiveSquadBlackboard.java`, `HiveMindSensor.java`, `HiveCampaignDirector.java`, `HiveSquadComposer.java`, `HiveAlgorithmsUnitTest.java`, `HiveBrainEngineUnitTest.java`, `EntityAiAndCombatGameTests.java`, `DataGenIntegrityTest.java`, `scripts/{model_studio,texture_studio,codex_studio}/...`.
- **Verificación / Skills / Estado:** `runData` OK (`447` cacheados); `spotlessApply pmdTest archTest test build runGameTestServer -PisolatedGameTests=true` OK (`321` JUnit locales / `318` propios, `236/236` `@GameTest`s); `model_studio` (`58/58`), `texture_studio`, `codex_studio` (`5/5`), `audit_mod_assets`, `run_deslop_check` (`0` hallazgos) y `test_server.py --ci` OK. Skills revisadas y sincronizadas: `mycelial-ai-hive/SKILL.md`, `mycelial-codemode/{SKILL.md,references/test-matrix.md,references/audit-playbooks.md}`, `scripts/mcp/README.md`, `docs/HIVE_BRAIN_ARCHITECTURE.md`.

## [2026-12-27 17:33] — Cableado runtime v2 de Asimilación Estructural, Redstone y `/mycelial assimilation`
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - Conectado `StructureAssimilationEngine` v2 en runtime: `StructureAssimilationDirector` (5-arg con `linked.size()`, `purificationTrauma`, `HiveProgressionTier` y pausa por Remisión desde `SynapticNodeBlockEntity`), decaimiento pasivo en `ChunkEpigeneticsData.applyAssimilationPassiveDecay`/`applyPassiveDecay`, y multiplicador de estímulo en combate (`DamageTelemetryTracker.resolveStructureAssimilationMultiplier`).
  - Añadida telemetría Redstone analógica `0..15` en `MycelialRedstoneTelemetry.hostileNodeSignal(..., assimilationSignal)` y `MycelialNodeBlock.getAnalogOutputSignal`.
  - Ampliados `/mycelial assimilation status` (`comparator`, `threatMult`), `/mycelial assimilation decay [ticks] [pos]`, `/mycelial assimilation scan [radiusChunks]` y `/mycelial verify assimilation`.
- **Archivos / Símbolos:** `ChunkEpigeneticsData.java`, `StructureAssimilationDirector.java`, `SynapticNodeBlockEntity.java`, `DamageTelemetryTracker.java`, `MycelialRedstoneTelemetry.java`, `MycelialNodeBlock.java`, `MycelialCommands.java`, `NeoForgeNativeIntegrationTest.java`, `NeoForgeWave4GameTests.java`.
- **Verificación / Skills / Estado:** `spotlessApply`, `pmdTest`, `compileJava`, `archTest`, `NeoForgeNativeIntegrationTest`, `runGameTestServer` (`neoforge_wave4_structure_assimilation` `1/1` PASS en `269.9 ms`) y `run_deslop_check` (`0` hallazgos) en verde. Skills revisadas (`neoforge-modding`, `minecraft-commands-scripting`): sin cambios necesarios.

## [2026-12-27 17:44] — Mejoras Brigadier `/mycelial` (`SuggestionProvider`, `query`, `verify all` + `rcon_verify.py`)
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - Añadidos helpers puros de autocompletado en `MycelialCommandSupport` (`stimulusIds`, `archetypeIds`, `mutagenIds`, `strainIds`, `casteIds`, `cycleMutatorIds`, `queryMetricIds`, `suggestFrom`) conectados a `MycelialCommands.java`.
  - Implementado `/mycelial query <threat|spore|trauma|assimilation|comparator> [pos]` (`COMMAND_STATUS`) con retorno entero exacto para `/execute store result score`.
  - Integrados `epigenetics` y `assimilation` en `/mycelial verify all` (`24 -> 26` escenarios) y generalizada la aserción regex en `scripts/rcon_verify.py`.
- **Archivos / Símbolos:** `MycelialCommandSupport.java`, `MycelialCommands.java`, `scripts/rcon_verify.py`, `.agents/skills/minecraft-commands-scripting/SKILL.md`, `NeoForgeNativeIntegrationTest.java`, `NeoForgeWave4GameTests.java`.
- **Verificación / Skills / Estado:** `spotlessApply`, `compileJava`, `pmdTest`, `archTest`, `NeoForgeNativeIntegrationTest`, `runGameTestServer` (`neoforge_wave4_structure_assimilation` `1/1` PASS en `289.7 ms`), `codemode_sync.py --sync` (`310` JUnit / `234` `@GameTest`), `validate_agent_skills.py` (`15/15`) y `run_deslop_check` (`0` hallazgos) en verde. Skills revisadas y actualizadas: `minecraft-commands-scripting`, `mycelial-codemode`.

## [2026-12-27 17:56] — 5.º `StructureProcessor` vivo (`EpigeneticStratumProcessor`, DataGen 1.21.1)
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - Implementado `EpigeneticStratumProcessor` (`mycelialmind:epigenetic_stratum` en `ModStructures`) que lee el historial epigenético/asimilación del chunk (`ChunkEpigeneticsData`): vitrifica tejido orgánico en `CAUTERIZED_SCAR` (`creeping_mycelium -> mycelial_stone`, `spore_vent -> chitin_pillar`, `spore_bulb -> mycelial_arch_brick`) y sobre-expresa `luminescent_amber_vein` / `spore_bulb` en `HYPER_SATURATED` / `HIJACKED`.
  - Conectado en `MycelialStructureBootstrap.bootstrapProcessorLists` (`ModWorldgenKeys.ARCHITECTURAL_REFLECTION`) y regenerado `architectural_reflection.json` vía `runData`.
  - Añadidos `@Test epigeneticStratumProcessorModeResolutionAndDeterminismWork` y `@GameTest epigeneticStratumProcessorTransformsBlocksByChunkHistory` (`worldgen_epigenetic_stratum`).
- **Archivos / Símbolos:** `EpigeneticStratumProcessor.java`, `ModStructures.java`, `MycelialStructureBootstrap.java`, `architectural_reflection.json`, `NeoForgeNativeIntegrationTest.java`, `WorldgenAndOutbreakGameTests.java`, `.agents/skills/minecraft-world-generation/SKILL.md`, `.agents/skills/mycelial-codemode/*`, `scripts/mcp/README.md`.
- **Verificación / Skills / Estado:** `spotlessApply`, `compileJava`, `runData`, `pmdTest`, `archTest`, `NeoForgeNativeIntegrationTest`, `DataGenIntegrityTest`, `runGameTestServer` (`worldgen_epigenetic_stratum` `1/1` PASS en `320.7 ms`), `codemode_sync.py --sync` (`311` JUnit / `235` `@GameTest`), `validate_agent_skills.py` (`15/15`) y `run_deslop_check` (`0` hallazgos) en verde. Skills revisadas y actualizadas: `minecraft-world-generation`, `mycelial-codemode`.

## [2026-12-28 01:03] — Paridad Codex Studio es_es/en_us para epigenetic_stratum y CI en verde
- **Tipo:** `VERIFICACIÓN`
- **Resumen:**
  - Añadido `epigenetic_stratum` y su descripción al texto `es_es` de `megastructures` en `scripts/codex_studio/content_part3.py`, regenerados los exports de Codex Studio y publicado el commit `9e4559a2` en `origin/main` preservando intactos los archivos ajenos del working tree.
  - Verificado `Verify Mycelial Mind` run `52199097727` en verde en todos sus jobs (`Detect changed paths`, `Asset checks`, `Validate automation config`, `Build and GameTests`).
- **Archivos / Símbolos:** `scripts/codex_studio/content_part3.py`, `docs/codex/**`, `src/main/resources/assets/mycelialmind/lang/{en_us,es_es}.json`, `src/main/resources/data/mycelialmind/codex/codex_book.json`.
- **Verificación / Skills / Estado:** `run_codex_studio(check_only=False)` (`ok=True`, 5/5 `CodexStudioTests`), `run_deslop_check` (`0` hallazgos), `test_server.py --ci` (`0`), CI `52199097727` (`success`). Skills ya sincronizadas en `b2bd54e1`; sin cambios adicionales requeridos.

## [2026-12-27 19:02] — Códice como guía progresiva del jugador con niebla de progreso y apéndice técnico oculto
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:** Convertido el Códice Micelial en una guía progresiva viva para el jugador que desvela entradas y capítulos conforme avanza en la partida, moviendo las entradas técnicas internas a un apéndice oculto (`apendice_tecnico`, `unlock_gate="admin"`, visible solo en Creativo u OP):
  - **Motor granular y niebla de progreso (`ProgressionGoalEngine`, `CodexProgressionGuide`):** añadidos `CodexProgressState` e `isCodexGateUnlocked(gate, state)` con soporte para `milestone:*`, `research:*`, `species_count:*`, `trait_count:*`, `strain_count:*`, `secret_hint`, `secret_spoiler`, `act_2..4`, `deep_mycelium`, `post_matriarch`, `engram:*`, `admin` y cierre por defecto (`false` ante puertas desconocidas). `CodexProgressionGuide` resuelve visibilidad `UNLOCKED` / `FRONTIER_LOCKED` / `HIDDEN`, visibilidad progresiva de capítulos (`isChapterVisible`) y siguiente objetivo (`findNextFrontier`).
  - **10 capítulos y puertas granulares (`scripts/codex_studio/content.py`):** 9 capítulos de guía para el jugador + Cap. 10 `apendice_tecnico` (`admin`); sincronizados `codex_book.json`, Modonomicon (`10` categorías / `64` entradas) y claves bilingües EN/ES (`2610/2610`).
  - **Notificación automática y GUI (`DiegeticToastManager`, `ClientUnreadCodexTracker`, `ClientDiscoveryCache`, `ClientHiveCache`, `CodexSynapticGraphView`, `MycelialCodexBookScreen`):** aviso diegético (`ToastCategory.CODEX_ENTRY`) e insignia `NUEVO` al desbloquear nuevas entradas, nodos `HIDDEN` ocultos y `FRONTIER_LOCKED` velados (`[???]` + pista diegética concreta), botón `Spoilers` restringido a Creativo/OP, búsqueda restringida a entradas desbloqueadas en Supervivencia y barra clicable de **Siguiente Paso**.
  - **Skills y docs:** actualizados conteos JUnit (`320` → `325` en `26` suites) en `.agents/skills/mycelial-codemode/{SKILL.md,references/test-matrix.md,references/audit-playbooks.md}` y `scripts/mcp/README.md`, más docstring de `run_codex_studio` en `scripts/mcp/tools/studios.py` y `docs/codex/INTEGRACION_LIBRO_JUEGO.md`.
- **Verificación:** `spotlessCheck`, `pmdTest`, `archTest`, `test` (`325/325` JUnit en `32` suites XML), `build`, `runGameTestServer -PisolatedGameTests=true` (`237/237` `@GameTest` en `10.72s`), `run_codex_studio` (`5/5` Python OK), `audit_mod_assets` (`2610/2610` EN/ES, `0` faltantes), `validate_skills`, `audit_codemode_sync(strict_tests=True)` (`0` advertencias) y `deslop_check.py` (`0` hallazgos). Pendiente push final y confirmación en verde del CI de GitHub Actions.

## [2026-12-27 22:04] — Aligeramiento de verificación local y hooks para delegar baterías completas a GitHub Actions
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:** Eliminada la duplicación local frente a lo que ya valida `.github/workflows/verify.yml`:
  - **Hooks más ligeros (`scripts/git_hook_runner.py`, `scripts/mcp/test_bridge_unit.py`):** `pre-commit` mantiene bloqueo `.agent-tmp/`, `py_compile`, `spotlessCheck` (solo si hay `.java` staged) y aviso `deslop`, omitiendo `validate_agent_skills` y `mcp_unit_tests`; `pre-push` ejecuta únicamente `codemode_sync.py --check` (`<0.5s`, sin `--strict` ni `mcp_unit_tests`).
  - **Iteración rápida (`Taskfile.yml`):** añadida tarea `verify:quick` (`spotlessApply` + `compileJava` o `TEST=...` / `FILTER=...` puntuales en offline).
  - **Reglas, skills y guía (`git-auto-commit.md`, `neoforge-anti-slop.md`, `neoforge-modding/SKILL.md`, `mycelial-codemode/SKILL.md`, `docs/development-automation.md`):** formalizada la política **Local rápido + CI completo** (delegando `build`, `237` `@GameTest`, `Verify-Assets.ps1`, `validate_agent_skills` y suites completas MCP a CI, manteniendo en local tests filtrados y checks que no corren en CI como `codex_studio`, `sound_studio`, `structure_studio`, `runData`, `runVisualSmoke`, RCON, PMD/CPD, Pitest y JMH).
- **Verificación:** `validate_skills` OK, `audit_codemode_sync` (`contract_ok=true`, `0` errores de contrato), `deslop_check` (`0` hallazgos) y `run_bridge_self_tests` (`66/67`, único fallo esperado en `test_audit_codemode_sync_and_dry_run_sync` por `HyphalPhysicsTest.java` dirty ajeno `325` vs `322`). Pendiente push y confirmación en verde de GitHub Actions CI.

## [2026-12-27 22:21] — Auditoría de regresiones del Códice progresivo, Taskfile y CI
- **Tipo:** `CORRECCIÓN`
- **Resumen:**
  - Corregidas 6 regresiones del Códice/Atlas progresivo: capítulos bloqueados con entradas ya desbloqueadas ahora son visibles (`CodexProgressionGuide.isChapterVisible`), flechas arriba/abajo saltan entradas `HIDDEN` (`stepVisibleEntryIndex`), páginas `secret_spoiler` desbloqueadas en Supervivencia ya no quedan enmascaradas (`shouldMaskSpoilerPage`), botones `<`/`>` se deshabilitan en entradas bloqueadas, `buildLockedEntryMessage` soporta `secret_count:` con claves bilingües y el banner de `archivo_engramas` muestra el total real de `10` entradas.
  - Corregido `Taskfile.yml` cambiando `-Command "..."` por `-Command '...'` para evitar expansión de `$env:*`/`$tasks` en `sh`, colocado `--tests` tras `test` en `verify:quick`, añadido `PYTHONPATH` en `mcp:test` y retirado `.agents/**` de `on.push.paths-ignore` en `.github/workflows/verify.yml`.
  - Actualizado el conteo de JUnit commiteados a `324` en `mycelial-codemode` y `scripts/mcp/README.md` tras añadir 2 pruebas en `CodexBookScreenLogicTest`.
- **Archivos / Símbolos:** `CodexProgressionGuide`, `CodexSynapticGraphView`, `MycelialCodexBookScreen`, `CodexBookScreenLogicTest`, `es_es.json`, `en_us.json`, `Taskfile.yml`, `.github/workflows/verify.yml`, `.agents/skills/mycelial-codemode/*`, `scripts/mcp/README.md`.
- **Verificación / Skills / Estado:** `task hooks:status`, `task verify:quick` (`CodexBookScreenLogicTest`), `HiveProgressionAndTelemetryUnitTest`, `DataGenIntegrityTest`, `@GameTest` aislados (`hyphalEcosystemPurificationAcousticsRemissionAndCodexWork`, `fieldEngramAbsorptionPersistsAndSyncs`), `run_codex_studio`, `audit_mod_assets` (`2611` claves `es_es`/`en_us`), `validate_skills`, `audit_codemode_sync` y `run_deslop_check` en verde; `task mcp:test` `89/90` (único fallo esperado por `HyphalPhysicsTest.java` sucio ajeno `+3`). Skills revisadas y sincronizadas (`mycelial-codemode`).

## [2026-12-27 23:06] — Optimización sin pérdida de cobertura en Build and GameTests (CI)
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Optimizado el job `Build and GameTests` en `.github/workflows/verify.yml` manteniendo los `237` `@GameTest` en cualquier cambio de `src/main/`:
    - Activado `cache-read-only` en `gradle/actions/setup-gradle` para pushes ordinarios en `main` salvo cambios de build/workflow (`publish_dry_run == 'true'` o `workflow_dispatch`), evitando re-subidas redundantes de caché.
    - Añadido `.gradle/configuration-cache` al caché `moddev-artifacts-v3` (con hash de `settings.gradle` y `gradle-wrapper.properties`).
    - Añadido `-Dorg.gradle.vfs.watch=false` a `./gradlew` en CI efímero.
- **Archivos / Símbolos:** `.github/workflows/verify.yml`.
- **Verificación / Skills / Estado:** `yaml.safe_load` (`YAML_OK`), `validate_skills`, `audit_codemode_sync` y `run_deslop_check` (`0` hallazgos) en verde; pendiente de verificar el run en GitHub Actions tras el push. Skills revisadas sin cambios necesarios.

## [2026-12-27 23:13] — Paralelización de @GameTest en 2 shards deterministas en CI
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Añadido sharding determinista (`-PgameTestShard=<i>/<n>` y `-PgameTestDir=<ruta>`) en `MycelialGameTestRegistry` y `build.gradle` (particionando `defaultBatch` por método y manteniendo intactos los batches dedicados).
  - Paralelizado `runGameTestServer` en `.github/workflows/verify.yml` en 2 shards (`0/2` y `1/2`) sobre directorios aislados, validando que la suma de `@GameTest` aprobados sea `>= 237`.
  - Añadida prueba unitaria `gameTestShardSpecPartitionsBatchesAndDefaultBatchDeterministically` en `CodexBookScreenLogicTest` y actualizado el conteo commiteado de JUnit a `325`.
- **Archivos / Símbolos:** `MycelialGameTestRegistry`, `build.gradle`, `CodexBookScreenLogicTest`, `.github/workflows/verify.yml`, `.agents/skills/neoforge-gametest/SKILL.md`, `.agents/skills/mycelial-codemode/*`, `scripts/mcp/README.md`.
- **Verificación / Skills / Estado:** `task verify:quick` (`CodexBookScreenLogicTest`), `yaml.safe_load`, `validate_skills`, `audit_codemode_sync` y `run_deslop_check` (`0` hallazgos) en verde; pendiente de verificar el run en GitHub Actions tras el push. Skills revisadas y sincronizadas (`neoforge-gametest`, `mycelial-codemode`).

## [2026-12-27 23:22] — Benchmark empírico en CI: invocación única vs 2 shards en runner de 4 vCPUs
- **Tipo:** `VERIFICACIÓN`
- **Resumen:**
  - Los runs `52237673495` (`1m30s`) y `52238274465` (`1m50s`) demostraron que lanzar 2 procesos Gradle+GameTestServer simultáneos en el runner de 4 vCPUs añade contención de CPU/arranque y resulta más lento que la invocación única `./gradlew build runGameTestServer` (`1m25s` en `52236663864`), además de aislar peor `hive_htn_v2`.
  - Se conserva el soporte `-PgameTestShard` / `-PgameTestDir` en `MycelialGameTestRegistry` y `build.gradle`, y se restaura la invocación única en `.github/workflows/verify.yml` manteniendo `cache-read-only`, `.gradle/configuration-cache` (`v3`) y `-Dorg.gradle.vfs.watch=false`.
- **Archivos / Símbolos:** `.github/workflows/verify.yml`, `MycelialGameTestRegistry`, `build.gradle`, `EntityAiAndCombatGameTests`.
- **Verificación / Skills / Estado:** `yaml.safe_load` y `run_deslop_check` en verde; pendiente de confirmar el run en GitHub Actions tras el push. Skills revisadas sin cambios adicionales.

## [2026-12-28 06:45] — Endurecimiento de WfcCavernLayout y telemetría epigenética/sumideros en WorldgenAuditEngine
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Ampliado `WfcCavernLayout` de 4 a 11 `Tile` direccionales (esquinas y bordes N/E/S/W), añadidos `north()`/`east()`/`south()`/`west()`/`isMycelial()`, guarda para dimensiones `<= 0` y validador `verifyAdjacency` (con helper `verifyCellAdjacency`).
  - Añadida telemetría aditiva `EpigeneticAuditStats` (`epigenetics`) y `SinkholeAuditStats` (`sinkhole_ecosystem`) a `WorldgenAuditEngine` y `WorldgenAuditReport` (sin alocar `CHUNK_EPIGENETICS` en chunks sin datos mediante `chunk.hasData(...)`).
  - Añadidas 3 pruebas JUnit en `HiveWorldgenAndTerrainUnitTest` (`WfcCavernLayout`, `SinkholeEcosystemEngine` bordes/NaN/null, serialización de auditoría) y 1 `@GameTest` en `WorldgenAndOutbreakGameTests` (`worldgen_audit_epigenetics_sinkhole`).
- **Archivos / Símbolos:** `WfcCavernLayout.java`, `WorldgenAuditEngine.java`, `HiveWorldgenAndTerrainUnitTest.java`, `WorldgenAndOutbreakGameTests.java`, `.agents/skills/minecraft-world-generation/SKILL.md`, `.agents/skills/mycelial-codemode/{SKILL.md,references/audit-playbooks.md,references/test-matrix.md}`, `scripts/mcp/README.md`.
- **Verificación / Skills / Estado:** `spotlessApply`, `compileJava`, `pmdTest`, `archTest`, `HiveWorldgenAndTerrainUnitTest`, `DataGenIntegrityTest`, `@GameTest` `worldgen_audit_epigenetics_sinkhole` (`362.0 ms`), `run_deslop_check` (`0` hallazgos), `test_server.py --ci` (`0`), `codemode_sync.py --check --strict` (`328` JUnit / `238` GameTests / `71` batches), commit `35881e3e` en `origin/main` y CI `52241321766` en verde (`Build and GameTests`, `Validate automation config`). Skills actualizadas y sincronizadas.

## [2026-12-28 07:00] — DoctrineFortificationProcessor y nuevas piezas Jigsaw en Nether Breach y End Spire
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Creado y registrado `DoctrineFortificationProcessor` (`mycelialmind:doctrine_fortification` en `ModStructures`) conectado a `ARCHITECTURAL_REFLECTION`, `NETHER_BREACH_DEGRADE` y `END_SPIRE_DEGRADE` en `MycelialStructureBootstrap`: muta mampostería según `HiveDoctrine` (`SIEGE_ASSAULT` -> `chitin_pillar`/`mycelial_arch_brick`/`spore_vent`, `ADAPTIVE_HUNT` -> `creeping_mycelium`/`spore_bulb`, `RECOVERY` -> `luminescent_amber_vein`/`root_sap_moss`).
  - Añadidas 2 nuevas piezas `.nbt` 6-conectadas en `scripts/build_structures.py` (`nether_breach/cauterized_crucible.nbt` en `NETHER_BREACH_WINGS` y `end_spore_spire/resonance_bridge.nbt` en `END_SPIRE_BRIDGES`) y regenerado DataGen (`runData`) y Codex Studio (`es_es`/`en_us`).
  - Añadidas pruebas JUnit (`HiveWorldgenAndTerrainUnitTest`) y `@GameTest` (`worldgen_doctrine_fortification` en `WorldgenAndOutbreakGameTests`).
- **Archivos / Símbolos:** `DoctrineFortificationProcessor.java`, `ModStructures.java`, `MycelialStructureBootstrap.java`, `scripts/build_structures.py`, `scripts/codex_studio/content_part3.py`, `src/generated/resources/**`, `HiveWorldgenAndTerrainUnitTest.java`, `WorldgenAndOutbreakGameTests.java`, `.agents/skills/minecraft-world-generation/SKILL.md`, `.agents/skills/mycelial-codemode/{SKILL.md,references/audit-playbooks.md,references/test-matrix.md}`, `scripts/mcp/README.md`.
- **Verificación / Skills / Estado:** `run_structure_studio` (`32` `.nbt`), `run_codex_studio` (`5/5`), `spotlessApply`, `runData`, `compileJava`, `pmdTest`, `archTest`, `HiveWorldgenAndTerrainUnitTest`, `DataGenIntegrityTest`, `@GameTest` `worldgen_doctrine_fortification` (`321.4 ms`), `run_deslop_check` (`0` hallazgos), `codemode_sync.py --check --strict` (`329` JUnit / `239` GameTests / `72` batches), commit `1cd03252` en `origin/main` y CI `52243810524` en verde en sus 4 jobs (`Detect changed paths`, `Validate automation config`, `Asset checks`, `Build and GameTests`). Skills actualizadas y sincronizadas.

## [2026-12-28 07:12] — Evolución viva en TwistedCitadelPiece y MatriarchCitadelPiece (WFC + Epigenética + Doctrina)
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Conectados `ArchitecturalAccentProcessor`, `EpigeneticStratumProcessor` y `DoctrineFortificationProcessor` en `TwistedCitadelPiece.createPlacementSettings`.
  - Adaptadas `CitadelPalette.resolve` y el anillo medio (`8 < r < 20.5`) de la arena de `MatriarchCitadelPiece` mediante `WfcCavernLayout.generate(41, 41, center.asLong())` y `selectWfcFloorState` según epigenética (`CAUTERIZED_SCAR`/`HYPER_SATURATED`) y `HiveDoctrine` (`SIEGE_ASSAULT`/`RECOVERY`), manteniendo intactos el estrado del trono (`r <= 8`) y el collar exterior (`r >= 20.5`).
  - Añadida prueba JUnit `wfcArena41x41GridSatisfiesStrictAdjacency` en `HiveWorldgenAndTerrainUnitTest` y `@GameTest` `worldgen_citadel_adaptation` en `WorldgenAndOutbreakGameTests`.
- **Archivos / Símbolos:** `TwistedCitadelPiece.java`, `MatriarchCitadelPiece.java`, `HiveWorldgenAndTerrainUnitTest.java`, `WorldgenAndOutbreakGameTests.java`, `.agents/skills/minecraft-world-generation/SKILL.md`, `.agents/skills/mycelial-codemode/{SKILL.md,references/audit-playbooks.md,references/test-matrix.md}`, `scripts/mcp/README.md`.
- **Verificación / Skills / Estado:** `spotlessApply`, `compileJava`, `pmdTest`, `archTest`, `HiveWorldgenAndTerrainUnitTest`, `DataGenIntegrityTest`, `@GameTest` `worldgen_citadel_adaptation` (`304.9 ms`), `run_deslop_check` (`0` hallazgos), `codemode_sync.py --check --strict` (`330` JUnit / `240` GameTests / `73` batches), commit `74026674` en `origin/main` y CI `52245407274` en verde (`Detect changed paths`, `Validate automation config`, `Build and GameTests`). Skills actualizadas y sincronizadas.

## [2026-12-28 07:21] — Paridad epigenética en Nether/End y 2 nuevas piezas `.nbt` (`engram_sanctuary`, `engram_vault`)
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Conectado `EpigeneticStratumProcessor` en `NETHER_BREACH_DEGRADE` y `END_SPIRE_DEGRADE` en `MycelialStructureBootstrap`, logrando paridad epigenética en las 5 estructuras.
  - Añadidas 2 nuevas piezas `.nbt` 6-conectadas en `scripts/build_structures.py` (`34` totales): `hive_sanctum/engram_sanctuary.nbt` (en `HIVE_SANCTUM_ROOMS`) y `twisted_reflection/engram_vault.nbt` (seleccionada dinámicamente para el ala oeste en `TwistedCitadelPiece.selectWestWingTemplate` cuando la proporción es `BUNKER_VAULT`/`HALL_GALLERY` o la doctrina es `SIEGE_ASSAULT`/`RECOVERY`).
  - Regenerados DataGen (`runData`), Codex Studio (`es_es`/`en_us`) y añadido `@GameTest` `worldgen_engram_templates` en `WorldgenAndOutbreakGameTests`.
- **Archivos / Símbolos:** `MycelialStructureBootstrap.java`, `TwistedCitadelPiece.java`, `scripts/build_structures.py`, `scripts/codex_studio/content_part3.py`, `src/generated/resources/**`, `WorldgenAndOutbreakGameTests.java`, `.agents/skills/minecraft-world-generation/SKILL.md`, `.agents/skills/mycelial-codemode/{SKILL.md,references/audit-playbooks.md,references/test-matrix.md}`, `scripts/mcp/README.md`.
- **Verificación / Skills / Estado:** `run_structure_studio` (`34` `.nbt`), `run_codex_studio` (`5/5`), `spotlessApply`, `runData`, `pmdTest`, `archTest`, `HiveWorldgenAndTerrainUnitTest`, `DataGenIntegrityTest`, `@GameTest` `worldgen_engram_templates` (`316.4 ms`), `run_deslop_check` (`0` hallazgos), `codemode_sync.py --check --strict` (`330` JUnit / `241` GameTests / `74` batches), commit `1c1fc45a` en `origin/main` y CI `52246804787` en verde en sus 4 jobs (`Detect changed paths`, `Validate automation config`, `Asset checks`, `Build and GameTests`). Skills actualizadas y sincronizadas.

## [2026-12-28 17:04] — Meteorización por bioma del Nether y piezas `obsidian_bridge` / `chorus_incubator`
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Ampliado `CaveBiomeDegradeStyle` en `TerrainPlacementPolicy` y `MycelialBiomeDegradeProcessor` con los 4 biomas del Nether (`SOUL_SAND_VALLEY`, `CRIMSON_FOREST`, `WARPED_FOREST`, `BASALT_DELTAS`) y conectado en `NETHER_BREACH_DEGRADE`.
  - Añadidas 2 nuevas piezas `.nbt` 6-conectadas en `scripts/build_structures.py` (`36` totales): `nether_breach/obsidian_bridge.nbt` (en `NETHER_BREACH_BRIDGES`) y `end_spore_spire/chorus_incubator.nbt` (en `END_SPIRE_WINGS`).
  - Regenerados DataGen (`runData`), Codex Studio (`es_es`/`en_us`), añadida prueba JUnit en `HiveWorldgenAndTerrainUnitTest` y `@GameTest` `worldgen_nether_biome_and_pieces` en `WorldgenAndOutbreakGameTests`.
- **Archivos / Símbolos:** `TerrainPlacementPolicy.java`, `MycelialBiomeDegradeProcessor.java`, `MycelialStructureBootstrap.java`, `scripts/build_structures.py`, `scripts/codex_studio/content_part3.py`, `src/generated/resources/**`, `HiveWorldgenAndTerrainUnitTest.java`, `WorldgenAndOutbreakGameTests.java`, `.agents/skills/minecraft-world-generation/SKILL.md`, `.agents/skills/mycelial-codemode/{SKILL.md,references/audit-playbooks.md,references/test-matrix.md}`, `scripts/mcp/README.md`.
- **Verificación / Skills / Estado:** `run_structure_studio` (`36` `.nbt`), `run_codex_studio` (`5/5`), `spotlessApply`, `runData`, `pmdTest`, `archTest`, `HiveWorldgenAndTerrainUnitTest`, `DataGenIntegrityTest`, `@GameTest` `worldgen_nether_biome_and_pieces` (`343.0 ms`), `run_deslop_check` (`0` hallazgos), `codemode_sync.py --check --strict` (`331` JUnit / `242` GameTests / `75` batches), commit `9198a3ca` en `origin/main` y CI `52342925094` en verde en sus 4 jobs (`Detect changed paths`, `Validate automation config`, `Asset checks`, `Build and GameTests`). Skills actualizadas y sincronizadas.

## [2026-12-28 17:13] — Adaptación viva por bioma y `HiveDoctrine` en `MycelialSinkholeFeature`
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Añadidos selectores puros `selectThroatAccentBlockId` y `selectCavernFloraBlockId` en `SinkholeEcosystemEngine`, y su resolución `BlockState` (`selectThroatAccentState`, `selectCavernFloraState`) en `MycelialSinkholeFeature`.
  - Adaptada la garganta del sumidero al bioma subterráneo (`LUSH`, `DRIPSTONE`, `DEEP_DARK`, `DEEP_MYCELIUM`) y a la `HiveDoctrine` activa (`SIEGE_ASSAULT` -> `chitin_pillar`/`spore_vent`, `RECOVERY` -> `root_sap_moss`, `ADAPTIVE_HUNT` -> `creeping_mycelium`/`spore_bulb`) preservando intactos los bloques funcionales del sumidero.
  - Añadida prueba JUnit en `HiveWorldgenAndTerrainUnitTest` y `@GameTest` `worldgen_sinkhole_adaptation` en `WorldgenAndOutbreakGameTests`.
- **Archivos / Símbolos:** `SinkholeEcosystemEngine.java`, `MycelialSinkholeFeature.java`, `HiveWorldgenAndTerrainUnitTest.java`, `WorldgenAndOutbreakGameTests.java`, `.agents/skills/minecraft-world-generation/SKILL.md`, `.agents/skills/mycelial-codemode/{SKILL.md,references/audit-playbooks.md,references/test-matrix.md}`, `scripts/mcp/README.md`.
- **Verificación / Skills / Estado:** `spotlessApply`, `compileJava`, `pmdTest`, `archTest`, `HiveWorldgenAndTerrainUnitTest`, `DataGenIntegrityTest`, `@GameTest` `worldgen_sinkhole_adaptation` (`336.9 ms`), `run_deslop_check` (`0` hallazgos), `codemode_sync.py --check --strict` (`332` JUnit / `243` GameTests / `76` batches), commit `d954567a` en `origin/main` y CI `52344718788` en verde (`Detect changed paths`, `Validate automation config`, `Build and GameTests`). Skills actualizadas y sincronizadas.


## [2026-12-28 17:40] — Renovación integral de la física Verlet 3D de las hifas (`HyphalVerletRope`, `HyphalVeinEntity`, `HyphalVeinRenderer`)
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Renovado `HyphalVerletRope` con `stepVerletAdvanced` sobre arreglos primitivos `double[]`, masa decreciente raíz→punta (`1.35..0.65`), rigidez a flexión 2-hop modulada por turgencia (`bendingStiffnessForTurgor`), colisión contra techos, fricción tangencial superficial y muestreo de fluidos (`SurfaceCollider`, `FluidSampler`, `StepOutcome`), además de látigo físico transversal (`applyTransverseWaveImpulse`), impulso por AABB (`applyEntityBoxImpulse`) y adelgazamiento por tensión (efecto Poisson en `visualHalfWidth(..., tensionRatio)`).
  - Integrado en `HyphalVeinEntity`: colisión exacta por `VoxelShape` (`resolveVoxelCollision` + `resolveVoxelBoxAt` con chequeo `bp.below()`), flotabilidad/corriente/deshidratación térmica en lava (`sampleFluidAt`), reposo/despertar automático (`physicsSleeping`/`wakePhysics`), ruptura localizada en el segmento de mayor tensión, y tigmotropismo vivo (`tickThigmotropicReanchor`: puntas sueltas con raíz se reanclan fuera de `PurificationZoneTracker`).
  - Actualizado `HyphalVeinRenderer` con marcos sin torsión por transporte paralelo (Bishop frame) y adelgazamiento por tensión; ampliadas las pruebas en `HyphalPhysicsTest` (`19/19`) y `HomeostasisAndHyphalGameTests` (`2` nuevos `@GameTest` en `hyphal_verlet_filament`).
- **Archivos / Símbolos:** `HyphalVerletRope.java`, `HyphalVeinEntity.java`, `HyphalVeinRenderer.java`, `HyphalPhysicsTest.java`, `HomeostasisAndHyphalGameTests.java`, `.agents/skills/mycelial-ai-hive/references/world-ecosystems-and-integration.md`, `.agents/skills/mycelial-codemode/{SKILL.md,references/test-matrix.md,references/audit-playbooks.md}`, `scripts/mcp/README.md`.
- **Verificación / Skills / Estado:** `spotlessApply`, `pmdTest`, `archTest`, `HyphalPhysicsTest` (`19/19`), `@GameTest` `hyphal_verlet_filament,hyphal_route_veins` (`10/10` en `853.2 ms`), `run_deslop_check` (`0` hallazgos), `audit_codemode_sync(strict_tests=True)` y `validate_skills()` en verde (`340` JUnit / `245` GameTests / `76` batches). Skills actualizadas y sincronizadas.


## [2026-12-28 18:08] — Rediseño integral de las hifas: red vascular causal, 3 morfologías, peristalsis, cauterización e injerto simbiótico
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Creado `HyphalMorphology` (`EXPLORATORY`, `ARTERIAL`, `TENDON`) y `HyphalVascularNetwork` (verificación de fuente primaria, anastomosis por contacto, reconciliación BFS causal que marchita ramas huérfanas y preserva anillos anastomosados, y ramificación lateral trópica).
  - Ampliado `HyphalPhysics` (`scoreTropicCandidate`, `resolveMorphology`, `computeVascularNutrients`, `computeEntityDragFactor` por morfología/injerto) y `HyphalVerletRope` (anclaje estricto en extremos + colisión de puntos medios de segmento contra aristas `VoxelShape` y ondas peristálticas de masa `bolusPhase`/`bolusStrength`).
  - Integrado en `HyphalVeinEntity`, `HyphalSiegeDirector` y `HyphalVeinRenderer`: cauterización térmica/lumínica (`>= 13`, partículas `ModParticles.HIVE_EMBER`), resistencia de `TENDON` a golpes sin herramienta cortante, injerto simbiótico (`ROOT_SAP_VIAL`/`TRUCE_PHEROMONE`), y renderizado con bolos luminosos y nudo de anastomosis.
- **Archivos / Símbolos:** `HyphalMorphology.java`, `HyphalVascularNetwork.java`, `HyphalPhysics.java`, `HyphalVerletRope.java`, `HyphalVeinEntity.java`, `HyphalSiegeDirector.java`, `HyphalVeinRenderer.java`, `HyphalPhysicsTest.java`, `HomeostasisAndHyphalGameTests.java`, `.agents/skills/mycelial-ai-hive/references/world-ecosystems-and-integration.md`, `.agents/skills/mycelial-codemode/{SKILL.md,references/test-matrix.md,references/audit-playbooks.md}`, `scripts/mcp/README.md`.
- **Verificación / Skills / Estado:** `spotlessApply`, `pmdTest`, `archTest`, `HyphalPhysicsTest` (`24/24`), `@GameTest` (`hyphal_verlet_filament,hyphal_route_veins,hyphal_route_ambush,neoforge_wave4_signal_warfare`, `14/14` en `1.471 s`). Skills actualizadas y sincronizadas.


## [2026-12-28 18:27] — Perfeccionamiento Verlet 3D v4 y renderizado volumétrico 3D (`HyphalVerletRope`, `HyphalVeinEntity`, `HyphalVeinRenderer`)
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Añadido `SolverWorkspace` reutilizable sin alocaciones GC, sub-stepping adaptativo (`1..2` subpasos con límite de velocidad), amortiguación longitudinal Rayleigh (`DEFAULT_STRETCH_DAMPING = 0.12D`), spawn parabólico `initCatenary` en vanos suspendidos, ráfagas espaciales 3D según clima/cielo (`computeSpatialWind`), spline exacto `catmullRomVisualNodes` / `safeCatmullRomVisualNodes` y selector LOD `selectTubeSidesForDistanceSq` en `HyphalVerletRope`.
  - Integrado en `HyphalVeinEntity` (`solverWorkspace`, `resolveVisualSplineNodes` con caché por tick ignorando bloques de anclaje fijados, `cachedWindAmplitude` por cielo/lluvia/tormenta).
  - Renovado `HyphalVeinRenderer` a tubos 3D volumétricos por distancia (hexagonal `<= 20m`, cuadrado `<= 48m`, cintas cruzadas `> 48m`), normales radiales suaves, degradado de color/luz por vértice, scroll UV de savia (respetando `isReducedUiMotion()`), capa emisiva `entityTranslucentEmissive` y bulbos octaédricos 3D en raíz/anastomosis.
- **Archivos / Símbolos:** `HyphalVerletRope.java`, `HyphalVeinEntity.java`, `HyphalVeinRenderer.java`, `HyphalPhysicsTest.java`, `HomeostasisAndHyphalGameTests.java`, `.agents/skills/mycelial-ai-hive/references/world-ecosystems-and-integration.md`, `.agents/skills/mycelial-codemode/{SKILL.md,references/test-matrix.md,references/audit-playbooks.md}`, `scripts/mcp/README.md`.
- **Verificación / Skills / Estado:** `spotlessApply`, `pmdTest`, `archTest`, `HyphalPhysicsTest` (`28/28`), `@GameTest` `hyphal_verlet_filament,hyphal_route_veins` (`13/13` en `989.4 ms`). Skills actualizadas y sincronizadas.

## [2026-12-28 16:35] — Perfeccionamiento de Morfologías Dinámicas de Hifas
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - **Histéresis y morfogénesis (`HyphalPhysics.stepMorphologyHysteresis`):** 2 evaluaciones consecutivas (`40` ticks) en tick periódico para evitar parpadeos 1-tick entre morfologías (con cambio inmediato para anastomosis/injerto simbiótico), emitiendo partículas (`CHITIN_SHARD`, `SYNAPSE_SPARK`, `SPORE_MOTE`) y audio diegético al transicionar.
  - **Roles tácticos y contrajuego:** `EXPLORATORY` como antena quimiosensorial (`sensoryRadius = 2.2m`, cada `10t`, ignora agachados y `CHITIN_BOOTS`, alimenta `HiveBlackboard`, mayor fragilidad a ondas `0.45F`); `ARTERIAL` entrega `+1.0 HP` por ciclo de bolo (`40t`) a `MycelialMob` o `ColonySymbiontEntity` (injerto) y suelta `+1 MYCELIAL_BIOMASS` garantizado al cortarla viva y presurizada con herramienta cortante (`computeSeverBiomassBonus`), mientras cauterizar sella el flujo y suprime el spray; `TENDON` traba intrusos que esprintan (`Slowness II` `35t`, frenado `0.35x`, twang + onda `0.85F`) y la cauterización ablanda su quitina (`canTendonResistHit`) para cortarla con cualquier golpe.
  - **Siluetas 3D y telemetría diegética (`HyphalVerletRope`, `HyphalVeinRenderer`, `BioScanner`, Jade/TOP):** punta afilada emisiva en `EXPLORATORY`, pulso peristáltico profundo en `ARTERIAL`, nervaduras quitinosas + brillo ámbar de estrés (`tensionRatio > 1.25F`) en `TENDON`, y telemetría bilingüe EN/ES en `BioScanner`, Jade (`MycelialJadePlugin`) y The One Probe (`MycelialTopCompat` vía `MycelialCompatTooltipSupport`).
  - También se estabilizó el canal de agua fluyendo en `hyphalVoxelShapeSlabWaterCurrentAndLocalizedTensionSnapWork` para flujo `+X` determinista.
- **Archivos / Símbolos:** `HyphalMorphology.java`, `HyphalPhysics.java`, `HyphalVerletRope.java`, `HyphalVeinEntity.java`, `HyphalVeinRenderer.java`, `MycelialCompatTooltipSupport.java`, `MycelialJadePlugin.java`, `MycelialTopCompat.java`, `en_us.json`, `es_es.json`, `HyphalPhysicsTest.java`, `HomeostasisAndHyphalGameTests.java`.
- **Verificación / Skills / Estado:** `spotlessApply`, `pmdTest`, `archTest`, `HyphalPhysicsTest` (`32` tests en suite, `+4`), `DataGenIntegrityTest`, `15/15` `@GameTest` (`hyphal_verlet_filament` ahora `7`, `hyphal_route_veins`, `hyphal_route_ambush`), `audit_mod_assets` (`2623/2623` EN/ES, `vanilla_particle_hits=0`), `run_deslop_check` (`0` hallazgos), `run_bridge_self_tests`, `audit_codemode_sync(strict_tests=True)` y `validate_skills` verificados. Skills sincronizadas: `mycelial-ai-hive/references/world-ecosystems-and-integration.md`, `mycelial-codemode/{SKILL.md,references/test-matrix.md,references/audit-playbooks.md}`, `scripts/mcp/README.md`.

## [2026-12-28 19:42] — Morfologías Dinámicas v2: Órgano Compuesto en Red, Sesgo Doctrinal y Morph-Lerp 3D
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - **Sinergias en red (`HyphalVeinEntity`, `HyphalVascularNetwork`):** al detectar un intruso, `EXPLORATORY` arma los `TENDON`es vecinos por `80t` (`DATA_PRIMED_TICKS`, pulso ámbar + `Slowness III` `45t` + tirón horizontal + onda `0.95F`); al completar un ciclo de bolo, `ARTERIAL` ejecuta `relayArterialBolus` (`+0.12` turgor, `+2` nutrientes, boost de crecimiento `1.35x` en `EXPLORATORY` conectadas) y, si **2+ `ARTERIAL` sanas convergen** en una hebra cauterizada fuera de cicatriz epigenética, **purgan su cauterización tras 3 ciclos (`canPurgeCauterization`)**.
  - **Sesgo doctrinal y epigenético (`HyphalPhysics.resolveMorphology`):** `RECOVERY` favorece `ARTERIAL`; `SIEGE_ASSAULT`, `ADAPTIVE_HUNT` y chunks con alto trauma epigenético (`>= 25..40`) promueven `TENDON`; `FORAGING`/`DORMANT` mantienen `EXPLORATORY`.
  - **Morph-lerp 3D y telemetría (`HyphalVerletRope`, `HyphalVeinRenderer`, `MycelialCompatTooltipSupport`, `en_us.json`, `es_es.json`):** transición visual de `20t` raíz→punta (`localMorphBlendFactor`, `visualHalfWidthBlended`, `lerpStrandRgba`) con onda luminosa `morphWaveFrontGlow` y estado `Primed Snare / Lazo Armado` en `BioScanner`, Jade y TOP.
- **Archivos / Símbolos:** `HyphalPhysics.java`, `HyphalVerletRope.java`, `HyphalVascularNetwork.java`, `HyphalVeinEntity.java`, `HyphalVeinRenderer.java`, `MycelialCompatTooltipSupport.java`, `en_us.json`, `es_es.json`, `HyphalPhysicsTest.java`, `HomeostasisAndHyphalGameTests.java`.
- **Verificación / Skills / Estado:** `spotlessApply`, `pmdTest`, `archTest`, `HyphalPhysicsTest` (`36` tests en suite, `+4`), `DataGenIntegrityTest`, `132/132` `@GameTest` (`hyphal_verlet_filament` ahora `8`, `hyphal_route_veins`, `hyphal_route_ambush`, `defaultBatch`), `audit_mod_assets` (`2625/2625` EN/ES, `vanilla_particle_hits=0`), `run_deslop_check` (`0`), `run_bridge_self_tests` (`67/67`), `audit_codemode_sync(strict_tests=True)` y `validate_skills` en verde. Skills sincronizadas: `mycelial-ai-hive/references/world-ecosystems-and-integration.md`, `mycelial-codemode/{SKILL.md,references/test-matrix.md,references/audit-playbooks.md}`, `scripts/mcp/README.md`.

## [2026-12-28 21:47] — Morfologías Dinámicas v3: 4ª Morfología SPORANGIAL, Latigazo Físico y Persistencia NBT
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - **4ª Morfología `SPORANGIAL` (`HyphalMorphology`, `HyphalPhysics`, `HyphalVeinEntity`, `HyphalVeinRenderer`):** emerge en hebras nutridas (`>= 12`) y húmedas (`turgor >= 0.75`) junto a `SPORE_VENT`/`SPORE_BULB`/`RECLAIMED_BLOOM` o saturación epigenética `>= 50` (fuera de `SIEGE_ASSAULT`). Madura en `100t` (`0..100%`) mostrando 3 sacos octaédricos 3D (`sporangialSacRadius`); al `>= 70%` se cosecha con `SHEARS` (`LATENT_SPORE` sin cortar la hebra); al `100%` con objetivo en `4m` estalla en nube química (`Glowing` `80t` + `Blindness` `40t` en hostil; `+2 HP` y limpia `Poison`/`Weakness` en injerto simbiótico). Cauterizarla la esteriliza.
  - **Biomecánica de latigazo en `TENDON`:** deforma el nodo más cercano al enganchar (`deformClosestNodeToward`) y, al romperse por sobre-tensión en estado hostil no cauterizado, inflige `2.0 HP` + empuje radial `0.35D` en `1.8m` (`computeTendonWhiplashDamage`).
  - **Persistencia NBT y telemetría:** guarda y restaura `PrimedTicks`, `ArterialBoostUntil`, `CauterizePurgeInfusions` y `SporangialCharge`, y expone `Órgano Esporangial / Sacos de Esporas: %d%%` en `BioScanner`, Jade y TOP.
- **Archivos / Símbolos:** `HyphalMorphology.java`, `HyphalPhysics.java`, `HyphalVerletRope.java`, `HyphalVeinEntity.java`, `HyphalVeinRenderer.java`, `MycelialCompatTooltipSupport.java`, `en_us.json`, `es_es.json`, `HyphalPhysicsTest.java`, `HomeostasisAndHyphalGameTests.java`.
- **Verificación / Skills / Estado:** `spotlessApply`, `pmdTest`, `archTest`, `HyphalPhysicsTest` (`40` tests en suite, `+4`), `DataGenIntegrityTest`, `9/9` `@GameTest` en `hyphal_verlet_filament`, `audit_mod_assets` (`2628/2628` EN/ES, `vanilla_particle_hits=0`), `run_deslop_check` (`0`), `run_bridge_self_tests` (`67/67`), `audit_codemode_sync(strict_tests=True)` y `validate_skills` en verde. Skills sincronizadas: `mycelial-ai-hive/references/world-ecosystems-and-integration.md`, `mycelial-codemode/{SKILL.md,references/test-matrix.md,references/audit-playbooks.md}`, `scripts/mcp/README.md`.

## [2026-12-28 22:05] — Física Verlet 3D v5 + Render Volumétrico v5 en hifas
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Verlet 3D v5 en `HyphalVerletRope` y `HyphalVeinEntity`: parámetros diferenciados por `HyphalMorphology` (`effectiveGravityForMorphology`, `bendingStiffnessForMorphology`, `windScaleForMorphology`, `stretchDampingForMorphology`), masa/gravedad localizada en sacos `SPORANGIAL` (`sporangialSacNodeLoad`), solver Gauss-Seidel alternante (forward/backward) y strain-limiting anti-chicle (`DEFAULT_MAX_SEGMENT_STRETCH = 1.45D`).
  - Render Volumétrico v5 en `HyphalVeinRenderer`: `ThreadLocal<RenderScratch>` zero-GC, torsión helicoidal 3D (`helicalTwistAngle`) + sección elíptica (`crossSectionAxisScaleA/B`) + micro-vibración en `TENDON` cebado/tenso (`tendonVibrationOffset`), tapas cónicas cerradas (`emitEndCap`) en extremos abiertos sin bulbo, respiración + halo bioluminiscente diferenciado en sacos `SPORANGIAL` (con respeto a `isReducedUiMotion()` y culling `>48m` en `sides < 4`).
- **Archivos / Símbolos:** `HyphalVerletRope.java`, `HyphalVeinEntity.java`, `HyphalVeinRenderer.java`, `HyphalPhysicsTest.java` (44/44), `HomeostasisAndHyphalGameTests.java` (`hyphal_verlet_filament` 10/10).
- **Verificación / Skills / Estado:** `pmdTest`, `archTest`, `HyphalPhysicsTest` (44/44), `DataGenIntegrityTest`, `hyphal_verlet_filament` (10/10), `hyphal_route_veins` (7/7), `hyphal_route_ambush` (1/1), `defaultBatch` (116/116), `audit_mod_assets` (`vanilla_particle_hits=0`), `run_deslop_check` (`0` hallazgos). Skills sincronizadas (`mycelial-ai-hive`, `mycelial-codemode`, `scripts/mcp/README.md`) a `365` JUnit / `252` `@GameTest`. Listo para commit, push y CI.

## [2026-12-29 05:58] — Adaptación de brotes (`MycelialOutbreakFeature`) por bioma, epigenética y `HiveDoctrine`
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Añadidos selectores puros `selectOutbreakRimBlockId` y `selectOutbreakFloraBlockId` en `TerrainPlacementPolicy` y sus resolvers `BlockState` (`selectOutbreakRimState`, `selectOutbreakFloraState`) en `MycelialOutbreakFeature`.
  - Cableada la fisura de `MycelialOutbreakFeature.buildFissure` para adaptar el borde exterior y la flora al bioma subterráneo (`LUSH`, `DRIPSTONE`, `DEEP_DARK`, `DEEP_MYCELIUM`), la epigenética del chunk (`CAUTERIZED_SCAR` vitrificado, `HYPER_SATURATED` con ámbar/bulbos) y la `HiveDoctrine` activa (`SIEGE_ASSAULT`, `RECOVERY`, `ADAPTIVE_HUNT`).
  - Añadida prueba JUnit en `HiveWorldgenAndTerrainUnitTest` y `@GameTest` `worldgen_outbreak_adaptation` en `WorldgenAndOutbreakGameTests`.
- **Archivos / Símbolos:** `TerrainPlacementPolicy.java`, `MycelialOutbreakFeature.java`, `HiveWorldgenAndTerrainUnitTest.java`, `WorldgenAndOutbreakGameTests.java`, `.agents/skills/minecraft-world-generation/SKILL.md`, `.agents/skills/mycelial-codemode/{SKILL.md,references/audit-playbooks.md,references/test-matrix.md}`, `scripts/mcp/README.md`.
- **Verificación / Skills / Estado:** `spotlessApply`, `compileJava`, `pmdTest`, `archTest`, `HiveWorldgenAndTerrainUnitTest`, `DataGenIntegrityTest`, `@GameTest` `worldgen_outbreak_adaptation` (`230.5 ms`), `run_deslop_check` (`0` hallazgos), `codemode_sync.py --check --strict` (`366` JUnit / `253` GameTests / `77` batches), commit `45860c56` en `origin/main` y CI `52460230657` en verde (`Detect changed paths`, `Validate automation config`, `Build and GameTests`). Skills actualizadas y sincronizadas.

## [2026-12-29 06:24] — Acoplamiento epigenético y por `HiveDoctrine` en `OutbreakNaturalGrowth`
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Añadidos selectores puros `computeGrowthAdvanceChance` (`0.25F` en `CAUTERIZED_SCAR`) y `computeMaxGrowthSteps` (`2` en `HYPER_SATURATED` o `SIEGE_ASSAULT`) en `OutbreakNaturalGrowth`.
  - Actualizado `OutbreakNaturalGrowth.pulse` para modular avance y pasos según epigenética y `HiveDoctrine`, y `OutbreakNaturalGrowth.grow` para registrar `ChunkEpigeneticsData.recordSporeActivity(..., 1.5F)` al expandir un brote.
  - Añadida prueba JUnit en `HiveWorldgenAndTerrainUnitTest` y `@GameTest` `worldgen_outbreak_growth_epigenetics` en `WorldgenAndOutbreakGameTests`.
- **Archivos / Símbolos:** `OutbreakNaturalGrowth.java`, `HiveWorldgenAndTerrainUnitTest.java`, `WorldgenAndOutbreakGameTests.java`, `.agents/skills/minecraft-world-generation/SKILL.md`, `.agents/skills/mycelial-codemode/{SKILL.md,references/audit-playbooks.md,references/test-matrix.md}`, `scripts/mcp/README.md`.
- **Verificación / Skills / Estado:** `spotlessApply`, `compileJava`, `pmdTest`, `archTest`, `HiveWorldgenAndTerrainUnitTest`, `DataGenIntegrityTest`, `@GameTest` `worldgen_outbreak_growth_epigenetics` (`309.6 ms`), `run_deslop_check` (`0` hallazgos), `codemode_sync.py --check --strict` (`367` JUnit / `254` GameTests / `78` batches), commit `db85d9db` en `origin/main` y CI `52463826226` en verde (`Detect changed paths`, `Validate automation config`, `Build and GameTests`). Skills actualizadas y sincronizadas.

## [2026-12-29 06:35] — Acoplamiento epigenético y por `HiveDoctrine` en `OutbreakSurfaceEmergence` y `SurfaceOutbreakFissure`
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Añadidos selectores puros `computeEmergenceRollBound` (`250` en `CAUTERIZED_SCAR`, `50` en `HYPER_SATURATED`, `60` en `SIEGE_ASSAULT`, `80` en `ADAPTIVE_HUNT`, `100` base) y `computeSinkholeRollBound` (`0` en `CAUTERIZED_SCAR`, `2` en `HYPER_SATURATED`/`SIEGE_ASSAULT`, `3` base) en `OutbreakSurfaceEmergence`, además de registrar `ChunkEpigeneticsData.recordSporeActivity` (`16.0F`/`10.0F`) al emerger.
  - Añadidos `isBlockedByEpigenetics` (bloqueo de fisuras superficiales en `CAUTERIZED_SCAR`) y `selectSurfaceMarkerBlockId` / `selectSurfaceMarkerState` (`spore_vent`, `root_sap_moss`, `spore_bulb`, `luminescent_amber_vein`) en `SurfaceOutbreakFissure`.
  - Añadida prueba JUnit en `HiveWorldgenAndTerrainUnitTest` y `@GameTest` `worldgen_surface_emergence_epigenetics` en `WorldgenAndOutbreakGameTests`.
- **Archivos / Símbolos:** `OutbreakSurfaceEmergence.java`, `SurfaceOutbreakFissure.java`, `HiveWorldgenAndTerrainUnitTest.java`, `WorldgenAndOutbreakGameTests.java`, `.agents/skills/minecraft-world-generation/SKILL.md`, `.agents/skills/mycelial-codemode/{SKILL.md,references/audit-playbooks.md,references/test-matrix.md}`, `scripts/mcp/README.md`.
- **Verificación / Skills / Estado:** `spotlessApply`, `compileJava`, `pmdTest`, `archTest`, `HiveWorldgenAndTerrainUnitTest`, `DataGenIntegrityTest`, `@GameTest` `worldgen_surface_emergence_epigenetics` (`297.2 ms`), `run_deslop_check` (`0` hallazgos), `codemode_sync.py --check --strict` (`368` JUnit / `255` GameTests / `79` batches), commit `06abac68` en `origin/main` y CI `52465201432` en verde (`Detect changed paths`, `Validate automation config`, `Build and GameTests`). Skills actualizadas y sincronizadas.

## [2026-12-28 23:59] — DataMap `outbreak_substrate` y eventos `MycelialOutbreakEvent` para generación de brotes
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Añadido `ModDataMaps.OUTBREAK_SUBSTRATE` (`DataMapType<Block, OutbreakSubstrateData>`, `replaceable` y `growth_multiplier` en `[0.0, 4.0]`) con DataGen en `MycelialDataMapProvider` (`obsidian`/`crying_obsidian`/`reinforced_deepslate` inmunes `0.0F`; `moss_block`/`mud`/`mycelial_stone` fértiles `1.5F`; `deepslate`/`tuff` densos `0.75F`).
  - Creado `MycelialOutbreakEvent` (`PreSpawn` y `Growth` concretos e `ICancellableEvent`) en `NeoForge.EVENT_BUS`, cableado junto con `OUTBREAK_SUBSTRATE` en `MycelialOutbreakFeature` y `OutbreakNaturalGrowth`.
  - Corregida la condición de cielo asíncrona en `MycelialGameTests.daytimeSurfaceSpawnAndIncubatorRespectThreatThresholds` despejando la columna completa y difiriendo 2 ticks con `helper.runAfterDelay(2, ...)` para permitir la propagación de `ThreadedLevelLightEngine`.
- **Archivos / Símbolos:** [ModDataMaps.java](src/main/java/com/alex/mycelialmind/registry/ModDataMaps.java), [ModDataGenerators.java](src/main/java/com/alex/mycelialmind/datagen/ModDataGenerators.java), [MycelialOutbreakEvent.java](src/main/java/com/alex/mycelialmind/event/MycelialOutbreakEvent.java), [MycelialOutbreakFeature.java](src/main/java/com/alex/mycelialmind/world/MycelialOutbreakFeature.java), [OutbreakNaturalGrowth.java](src/main/java/com/alex/mycelialmind/world/OutbreakNaturalGrowth.java), [OutbreakNeoForgeApiTest.java](src/test/java/com/alex/mycelialmind/world/OutbreakNeoForgeApiTest.java), [WorldgenAndOutbreakGameTests.java](src/main/java/com/alex/mycelialmind/test/WorldgenAndOutbreakGameTests.java), [MycelialGameTests.java](src/main/java/com/alex/mycelialmind/test/MycelialGameTests.java).
- **Verificación / Skills / Estado:** `runData`, `spotlessApply`, `compileJava`, `pmdTest`, `OutbreakNeoForgeApiTest` (`3/3`), `DataGenIntegrityTest`, `MycelialArchitectureTest`, `@GameTest` `worldgen_outbreak_neoforge_api` (`2/2`), `daytimesurfacespawnandincubatorrespectthreatthresholds` (`1/1`), `run_deslop_check` (`0` hallazgos), `codemode_sync.py --check --strict` (`371` JUnit / `257` `@GameTest` / `80` batches), `test_server.py --ci` en verde; commits `76fe31e5` y `c4485d01` en `origin/main` con CI `Verify Mycelial Mind` run `52468734946` en verde. Revisadas `neoforge-modding` y `mycelial-codemode` (`test-matrix.md` actualizado).

## [2026-12-29 00:55] — Eventos `PostSpawn`/`SurfaceEmergence` y tag DataGen `outbreak_replaceable_substrates`
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Añadido `ModBlocks.OUTBREAK_REPLACEABLE_SUBSTRATES` (`mycelialmind:outbreak_replaceable_substrates`) con DataGen en `MycelialBlockTagsProvider`, reemplazando listas hardcodeadas de bloques en `MycelialOutbreakFeature` y `OutbreakNaturalGrowth` manteniendo compatibilidad con `ModDataMaps.OUTBREAK_SUBSTRATE`.
  - Completado `MycelialOutbreakEvent` con `PostSpawn` (`nodeType`, `subterranean`, `bioVaultPlaced`) y `SurfaceEmergence` cancelable (`source`, `sinkhole`), cableados en `MycelialOutbreakFeature`, `OutbreakSurfaceEmergence` y `SurfaceOutbreakFissure`.
- **Archivos / Símbolos:** [ModBlocks.java](src/main/java/com/alex/mycelialmind/registry/ModBlocks.java), [MycelialBlockTagsProvider.java](src/main/java/com/alex/mycelialmind/datagen/MycelialBlockTagsProvider.java), [MycelialOutbreakEvent.java](src/main/java/com/alex/mycelialmind/event/MycelialOutbreakEvent.java), [MycelialOutbreakFeature.java](src/main/java/com/alex/mycelialmind/world/MycelialOutbreakFeature.java), [OutbreakNaturalGrowth.java](src/main/java/com/alex/mycelialmind/world/OutbreakNaturalGrowth.java), [OutbreakSurfaceEmergence.java](src/main/java/com/alex/mycelialmind/world/OutbreakSurfaceEmergence.java), [SurfaceOutbreakFissure.java](src/main/java/com/alex/mycelialmind/world/SurfaceOutbreakFissure.java), [OutbreakNeoForgeApiTest.java](src/test/java/com/alex/mycelialmind/world/OutbreakNeoForgeApiTest.java), [WorldgenAndOutbreakGameTests.java](src/main/java/com/alex/mycelialmind/test/WorldgenAndOutbreakGameTests.java).
- **Verificación / Skills / Estado:** `runData`, `spotlessApply`, `compileJava`, `pmdTest`, `OutbreakNeoForgeApiTest`, `DataGenIntegrityTest`, `MycelialArchitectureTest`, `@GameTest` `worldgen_outbreak_neoforge_api` (`3/3`), `run_deslop_check` (`0` hallazgos), `codemode_sync.py --check --strict` (`371` JUnit / `258` `@GameTest` / `80` batches), `test_server.py --ci` en verde; commit `0c405e62` en `origin/main` con CI `Verify Mycelial Mind` run `52476650256` en verde. Revisadas `neoforge-modding` y `mycelial-codemode` (`test-matrix.md` actualizado).

## [2026-12-29 01:09] — Endurecimiento de hooks de Antigravity y Git hooks
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - `scripts/antigravity_deslop_hook.py`: parser real de `--no-verify` solo como flag de `git commit` (ignora texto en `-m` y otros comandos), validación AST en `PostToolUse` sobre `execute` + rechazo de salidas con `ok=False`/`findings`, alcance acotado para `git add <paths>; git commit`, limpieza de regex no usadas y modo `fail-closed` en `PreToolUse` para `git commit`.
  - `scripts/git_hook_runner.py`: ampliado `py_compile` a cualquier `scripts/**/*.py` en stage, añadido bloqueo de `src/generated/resources/` (exige `--no-verify` tras `runData` intencional) y escaneo ligero de secretos/tokens en líneas añadidas (`+`) con valores redactados.
  - Ampliadas las pruebas unitarias en `scripts/test_antigravity_deslop_hook.py` y `scripts/mcp/test_bridge_unit.py`.
- **Archivos / Símbolos:** `scripts/antigravity_deslop_hook.py`, `scripts/git_hook_runner.py`, `scripts/test_antigravity_deslop_hook.py`, `scripts/mcp/test_bridge_unit.py`, `.agents/skills/deslop/SKILL.md`.
- **Verificación / Skills / Estado:** `19/19` tests de hooks/deslop/router en verde, `validate_skills`, `audit_codemode_sync` y `run_deslop_check` (`0` hallazgos) en verde. Skill `deslop` sincronizada.

## [2026-12-29 01:10] — Extracción de `MycelialDataMapProvider` / `MycelialGlobalLootModifierProvider` y refuerzo de `DataGenIntegrityTest`
- **Tipo:** `REFACTOR` / `VERIFICACIÓN`
- **Resumen:**
  - Extraídos `MycelialDataMapProvider` y `MycelialGlobalLootModifierProvider` desde clases internas de `ModDataGenerators` a archivos independientes en `datagen/` con helpers parametrizados anti-slop (`addCompostableBatch`, `addSubstrateBatch`, `addTraceModifier`).
  - Reforzado `DataGenIntegrityTest` (`8` tests): añadido `outbreak_substrate.json` a la lista verificada y nuevo test `generatedDataMapsAndBlockTagsMatchRegistry()` que comprueba paridad 1:1 de los `5` DataMaps en `ModDataMaps.java`, tags generados (`outbreak_replaceable_substrates.json`, `hive_protected_blocks.json`) y `.cache`.
- **Archivos / Símbolos:** [MycelialDataMapProvider.java](src/main/java/com/alex/mycelialmind/datagen/MycelialDataMapProvider.java), [MycelialGlobalLootModifierProvider.java](src/main/java/com/alex/mycelialmind/datagen/MycelialGlobalLootModifierProvider.java), [ModDataGenerators.java](src/main/java/com/alex/mycelialmind/datagen/ModDataGenerators.java), [DataGenIntegrityTest.java](src/test/java/com/alex/mycelialmind/DataGenIntegrityTest.java).
- **Verificación / Skills / Estado:** `runData` (`written: 0`, cero drift), `spotlessApply`, `compileJava`, `pmdTest`, `DataGenIntegrityTest` (`8/8`), `MycelialArchitectureTest`, `run_deslop_check` (`0` hallazgos), `codemode_sync.py --check --strict` (`372` JUnit / `258` `@GameTest` / `80` batches), `test_server.py --ci` en verde; commit `2928668a` en `origin/main` con CI `Verify Mycelial Mind` run `52478538777` en verde. Revisadas `neoforge-modding` y `mycelial-codemode`.

## [2026-12-29 01:25] — Refuerzo de /clean-slop, /antislop, /antislop-code y /antislop-copywriting en hooks
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - `scripts/deslop_check.py`: añadidos `is_copywriting_path`, `scan_copywriting_diff` (error bloqueante `em_dash_copywriting` R-02 en `lang/*.json`, `docs/**/*.md` y docs raíz; avisos `copywriting_buzzword` R-16 y `copywriting_emoji` R-36) y `_check_overexplained_comment_blocks` (aviso `overexplained_comment_block` de `antislop-code` para bloques `>= 4` líneas de comentarios).
  - Auditoría de `es_es.json`, `en_us.json` y `docs/**/*.md`: `0` rayas `—` y `0` buzzwords existentes.
  - `scripts/antigravity_deslop_hook.py`: recordatorio `SessionStart` ampliado con `/clean-slop`, `antislop`, `antislop-code` y `antislop-copywriting`, y bloqueo `PreToolUse` sobre `em_dash_copywriting` incluso en commits sin código.
  - `scripts/git_hook_runner.py`: bloqueo `pre-commit` sobre `em_dash_copywriting` y avisos no bloqueantes para `copywriting_buzzword` / `copywriting_emoji`.
- **Archivos / Símbolos:** `scripts/deslop_check.py`, `scripts/antigravity_deslop_hook.py`, `scripts/git_hook_runner.py`, `scripts/test_deslop_check.py`, `scripts/test_antigravity_deslop_hook.py`, `scripts/mcp/test_bridge_unit.py`.
- **Verificación / Skills / Estado:** `21/21` tests unitarios de hooks/deslop/router en verde, `validate_skills`, `audit_codemode_sync` y `run_deslop_check` (`0` hallazgos) en verde. Skills revisadas sin cambios adicionales.

## [2026-12-29 12:15] — Integración de blockbench-mcp y adaptación de chouzz/minecraft-mod-dev
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Creada la skill consolidada `.agents/skills/blockbench-mcp/SKILL.md` (con `references/modeling-and-animation.md` y `references/textures-pbr-and-particles.md`) adaptada desde `jasonjgardner/blockbench-mcp-project` a NeoForge `1.21.1` y a las fronteras de `model_studio`, `texture_studio` (LabPBR) y `particle_studio`.
  - Enriquecida `.agents/skills/neoforge-modding/` con `references/mod-links.md` y `references/migration-guide.md` adaptados desde `chouzz/minecraft-mod-dev` (sin Fabric ni `@OnlyIn`).
  - Configurados `blockbench` (HTTP `http://localhost:3000/bb-mcp`) y `blockbench-headless` (`stdio` vía tarball HTTPS `v1.11.0`) en `.mcp.json` y en `C:\Users\Alex\.gemini\config\mcp_config.json`, pre-instalando y verificando el arranque de `blockbench-mcp-headless 1.11.0`.
  - Integrado el enrutamiento `16/16` en `.agents/rules/blockbench-mcp-routing.md`, `scripts/agy_skill_router.py`, `scripts/mcp/tools/meta.py` (`run_skill_dod`), `AGENTS.md` y `scripts/tests/test_agy_skill_router.py`.
- **Archivos / Símbolos:** `.mcp.json`, `AGENTS.md`, `.agents/skills/blockbench-mcp/*`, `.agents/skills/neoforge-modding/*`, `.agents/rules/blockbench-mcp-routing.md`, `scripts/agy_skill_router.py`, `scripts/mcp/tools/meta.py`, `scripts/tests/test_agy_skill_router.py`.
- **Verificación / Skills / Estado:** `blockbench-mcp-headless 1.11.0 ready`, `validate_agent_skills.py` (`16` skills / `61` links), `17/17` tests de router e integración, `validate_skills`, `audit_codemode_sync` y `run_deslop_check` (`0` hallazgos) en verde.

## [2026-12-29 12:31] — Upgrade 3D Blockbench (5 bloques / 8 modelos) + SovereignNexusRenderer
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Esculpidos, validados (`0` errores/advertencias) y renderizados con `blockbench-headless` MCP (`bbmodel_create`/`add_texture`/`edit`/`validate`/`contact_sheet`/`export_java_block` v`1.9.0`) 8 modelos 3D (`sovereign_nexus`, `spore_updraft_vent/_inactive`, `antibody_cyst/_withered`, `root_sap_moss/_depleted`, `luminescent_amber_vein`) preservando texturas y LabPBR (`_n`/`_s`).
  - Añadido `.noOcclusion()` en `ModBlocks`, `VoxelShape` esculpidos en 4 bloques (conservando colisión `16x16x16` en `RootSapMossBlock`) y `SovereignNexusRenderer` con `SyncingBlockEntity` (`SyncedTier`/`SyncedActive`) registrado en `ClientSetup`.
- **Archivos / Símbolos:** `scripts/model_studio/exports/blockbench/blocks/*.bbmodel`, `src/main/resources/assets/mycelialmind/models/block/*.json`, `ModBlocks.java`, `SovereignNexusBlock.java`, `SporeUpdraftVentBlock.java`, `AntibodyCystBlock.java`, `LuminescentAmberVeinBlock.java`, `SovereignNexusBlockEntity.java`, `SovereignNexusRenderer.java`, `ClientSetup.java`, `Blockbench3dBlockModelsTest.java`, `ColonyAndDialectsGameTests.java`.
- **Verificación / Skills / Estado:** `audit_mod_assets` OK, `run_model_studio` 58/58 OK, `run_texture_studio` 42/42 OK, `run_deslop_check` 0 hallazgos, `spotlessApply` + JUnit (`Blockbench3dBlockModelsTest`, `DataGenIntegrityTest`, `MycelialArchitectureTest`) + `pmdTest` + `@GameTest` `blockbench_3d_shapes` 1/1 OK. Skills actualizadas: `blockbench-mcp`, `mycelial-model-studio`.

## [2026-12-29 13:34] — Modelos 3D de ítems con Blockbench MCP, telemetría Jade/TOP y fix de flake CI
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Promovidos los 7 ítems planos restantes (`sovereign_command_staff`, `mycelial_codex`, `resonant_sap_elixir`, `root_sap_vial`, `field_engram`, `root_heart_resin`, `canopy_membrane`) a modelos 3D Java esculpidos vía `blockbench-headless` (`bbmodel_export_java_block` v`1.9.0`), normalizados para MC 1.21.1 con bloques `display` 3D y retirados de `MycelialItemModelProvider` + `runData` para eliminar duplicados en `src/generated/resources/`.
  - Añadida telemetría en vivo de `LuminescentAmberVeinBlock.hasAdjacentSymbioticAnchor(level, pos)` en Jade (`MycelialJadePlugin`) y The One Probe (`MycelialTopCompat`) con claves `jade.mycelialmind.amber_vein_linked` y `jade.mycelialmind.amber_vein_idle` en `en_us.json` y `es_es.json`.
  - Corregido el flake de chunks en `EntityAiAndCombatGameTests.weaverSupportWindowTracksCoverage` ampliando `forceArenaChunks(helper, -4, 22, -5, 16)`.
  - Actualizado `check_item_icon_language` en `scripts/texture_studio/build_textures.py` para aceptar `mycelialmind:item/mycelial_codex` en modelos 3D sin `layer0`.
- **Archivos / Símbolos:** `scripts/model_studio/exports/blockbench/items/*.bbmodel`, `src/main/resources/assets/mycelialmind/models/item/*.json`, `MycelialItemModelProvider.java`, `MycelialJadePlugin.java`, `MycelialTopCompat.java`, `en_us.json`, `es_es.json`, `EntityAiAndCombatGameTests.java`, `Blockbench3dBlockModelsTest.java`, `scripts/texture_studio/build_textures.py`.
- **Verificación / Skills / Estado:** `runData`, `spotlessApply test` (`Blockbench3dBlockModelsTest`, `DataGenIntegrityTest`, `MycelialArchitectureTest`), `pmdTest`, `runGameTestServer` (5/5 `entity_ai_weaver,blockbench_3d_shapes`), `audit_mod_assets`, `run_model_studio(check_only=True)`, `run_texture_studio(check_only=True)`, `unittest` de `texture_studio` (42/42), `run_deslop_check` (0 issues), `codemode_sync.py --sync/--check` y `validate_agent_skills.py` en verde. Skills actualizadas: `.agents/skills/blockbench-mcp/SKILL.md` y `.agents/skills/mycelial-codemode/*` (vía `codemode_sync.py`).

## [2026-12-29 13:52] — Integración integral de `/mycelial-codemode` (`gradle_user_home`, DoD `16/16` y guardas anti-drift)
- **Tipo:** `IMPLEMENTACIÓN` | `CORRECCIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - Integrado el cambio local pendiente de `scripts/mcp/tools/gradle_tools.py` (`gradle_user_home` / `custom_gradle_home` confinado bajo `artifacts/diagnostics/`, requiere `gradle_home="local"`, preservado en reintento TLS) con cobertura unitaria nueva.
  - Corregido bug real en `run_skill_dod("neoforge-gametest")` (`meta.py`): ahora pasa `gametest_filter=test_filter` en vez de `test_filter` a `run_gradle_task(["runGameTestServer"])`; corregido docstring `15/15 → 16/16` y añadidas rutas de preflight para Blockbench 3D (`Blockbench3dBlockModelsTest` / `blockbench_3d_shapes`), Outbreak (`OutbreakNeoForgeApiTest` / `worldgen`) y Jade/TOP (`ModCompatTest`).
  - Endurecido `scripts/mcp/codemode_sync.py` con `skill_count` y comprobación/sincronización automática de `tool_count=<N>` y `<N>/<N>` skills en `.agents/skills/mycelial-codemode/SKILL.md` (eliminando drift `tool_count=78 → 88` y `15/15 → 16/16`).
- **Archivos / Símbolos:** `scripts/mcp/tools/gradle_tools.py`, `scripts/mcp/tools/meta.py`, `scripts/mcp/codemode_sync.py`, `scripts/mcp/test_bridge_unit.py`, `scripts/mcp/test_skills_integration.py`, `.agents/skills/mycelial-codemode/SKILL.md`.
- **Verificación / Skills / Estado:** Local en verde (`77/77` unit tests `test_bridge_unit` + `test_live_lifecycle` + `test_skills_integration`, `codemode_sync --check --strict` `88/17/10`, `validate_agent_skills` `16/16` / `61` links, `py_compile` `0`, `deslop_check` `0` hallazgos, `git diff --check` `0`). Skills revisadas (`16/16`): actualizada `mycelial-codemode/SKILL.md`; las `15` restantes no requirieron cambios. Config de Codex (`C:\Users\Alex\.codex\config.toml`) dejada intacta (ya tiene `mycelial-mind-dev`; `blockbench`/`blockbench-headless` no están allí).

## [2026-12-29 14:21] — Integración profunda de `/mycelial-codemode` (epigenética, asimilación, Blockbench y prueba live)
- **Tipo:** `IMPLEMENTACIÓN` | `CORRECCIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - Ampliado `mycelial-mind-dev` a `89` herramientas / `17` etiquetas / `10` recursos / `16` skills: añadidos parsers `_parse_epigenetics_status_output` y `_parse_assimilation_status_output` (`parsers.py`), nueva herramienta `get_live_epigenetics_status` (`rcon.py`), presets `epigenetics_and_assimilation` y `expedition_and_anchors` (`live_sessions.py`), chequeo de paridad `.bbmodel` en `audit_mod_assets()` (`blockbench_bbmodel_counts`, `missing_blockbench_exports`) y síntomas `epigenetics_assimilation` / `blockbench_outbreak` en `diagnose_symptom`.
  - Validación real en servidor smoke aislado `live-f8686770` (`polish-gradle-home`, `45s`): `get_live_hive_status` OK, `get_live_mind_status` OK (`FRAGMENTED`), `mycelial verify epigenetics` `PASSED`, `mycelial verify assimilation` `PASSED`, `mycelial epigenetics status`, `mycelial assimilation status`, `mycelial expedition status` y `mycelial query threat` OK. Detectado y corregido bug real en el preset `expedition_and_anchors` y en `minecraft-commands-scripting/SKILL.md`: el comando real es `mycelial expedition anchors` (no `mycelial anchors`).
  - Sincronizados `mycelial-codemode` (`SKILL.md`, `catalog-and-sandbox.md`, `live-game-lifecycle.md`, `test-matrix.md` actualizado a `26` suites `/mycelial verify`), `minecraft-commands-scripting/SKILL.md` y `scripts/mcp/README.md`.
- **Archivos / Símbolos:** `scripts/mcp/{parsers.py,server.py,README.md,test_bridge_unit.py,test_server.py}`, `scripts/mcp/tools/{rcon.py,live_sessions.py,studios.py,diagnostics.py}`, `.agents/skills/mycelial-codemode/**`, `.agents/skills/minecraft-commands-scripting/SKILL.md`.
- **Verificación / Skills / Estado:** `78/78` unit tests MCP (`test_bridge_unit`, `test_live_lifecycle`, `test_skills_integration`), `LIVE_PARSERS_OK` sobre salidas reales de `live-f8686770`, `codemode_sync --check --strict` (`89/17/10`), `validate_agent_skills` (`16/16` / `61` links), `deslop_check` (`0` hallazgos) y `git diff --check` en verde. Skills revisadas (`16/16`): actualizadas `mycelial-codemode` y `minecraft-commands-scripting`; las `14` restantes sin cambios necesarios. Publicando PR a `main`.

## [2026-12-29 15:14] — Auditoría visual de 15 modelos 3D Blockbench y corrección de `mycelial_codex`
- **Tipo:** `CORRECCIÓN`
- **Resumen:**
  - Inspección visual completa con `blockbench-headless` (`bbmodel_validate` + `bbmodel_contact_sheet`, 6 vistas ortográficas `studio`) sobre los **15 modelos 3D nuevos** (`8` bloques + `7` ítems; los 20 `.bbmodel` de entidades quedaron fuera de alcance).
  - Hallado y corregido defecto real en **`mycelial_codex`**: era el único modelo 3D del mod que mapeaba caras estructurales (`spine`, `front_cover`, `back_cover`, `pages`) a `item/mycelial_codex.png` (`16×64`, `57.4%` transparente), provocando huecos negros y cortes. Reasignado a `block/sovereign_nexus_bottom` (cubiertas/lomo, opaco `16×16`) y `block/sovereign_nexus_side` (páginas, opaco `16×16`), conservando `sovereign_nexus_top` en broche/emblema y `"particle": "mycelialmind:item/mycelial_codex"`.
  - Auditoría global de transparencia sobre todos los modelos JSON 3D (`models/{block,item}/*.json`): `0` referencias transparentes o faltantes. `root_heart_resin` mantiene un único warning suave `mirror` por asimetría orgánica intencional en `lobe_left/right`.
- **Archivos / Símbolos:** `scripts/model_studio/exports/blockbench/items/mycelial_codex.bbmodel`, `src/main/resources/assets/mycelialmind/models/item/mycelial_codex.json`.
- **Verificación / Skills / Estado:** `bbmodel_validate` (`0E/0W` post-fix) y `bbmodel_contact_sheet` verificados en las 6 vistas; `Blockbench3dBlockModelsTest` PASS (`13 s`); `deslop_check.py --base origin/main --strict` (`0 findings`); `validate_agent_skills.py` (`16/16` skills); `codemode_sync.py --check --strict` OK. Revisadas `blockbench-mcp` y `mycelial-model-studio` (la regla ya está documentada; sin cambios necesarios). Listo para PR y merge en `main`.

## [2026-12-29 15:32] — Auditoría visual, corrección de 20 `.bbmodel` de entidades y pulido de siluetas
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Inspección y validación con `blockbench-headless` de los **20 `.bbmodel` de entidades restantes** (35/35 `.bbmodel` del repo cubiertos).
  - Corregido `scripts/model_studio/bbmodel_exporter.py`: añadidos `textures[0].uuid`, `elements[].faces` (`box_uv`) y PNG `source` embebido (manteniendo `format_version: "4.10"` para migración automática limpia en Blockbench 5.0). Antes, **20/20** fallaban `bbmodel_validate` y renderizaban en blanco en `blockbench-headless`.
  - Corregidos **6 defectos reales de geometría/espejo** en `legendary_upgrades.py`: UUID/nombre duplicado `pauldron_horn_r`/`l` → `pauldron_horn_rear_r`/`l` en `spore_behemoth` (`2 ERRORs → 0`); y desfases de 1 px por `x=-1` no invertido en `apex_matriarch` (`royal_cloak_l`, `mantle_membrane_l`), `goliath_carrier` (`howdah_spur_l`, `carrier_banner_l`) y `synaptic_mimic` (`echo_tendril_l`).
  - Mejoras estéticas de silueta en los **5 mobs más sencillos** (`model_defs.py`): `purifier_drone` (`17→24` cubos: visera, mejillas, collar emisor, cresta dorsal `w=2` despejando rotores, alerones), `spore_architect` (`20→28`: hombreras, capucha, cinturón), `spore_glider` (`24→28`: puntas luminosas de ala, envergadura `24→30`), `pyro_shroom` (`21→24`: cresta y ventilaciones laterales), `root_keeper` (`21→22`: visera frontal). Regenerados `build_models.py --all --check`, `build_textures.py --all --export-extras --pbr --check` y refrescado de PNG embebidos.
- **Archivos / Símbolos:** `scripts/model_studio/bbmodel_exporter.py`, `scripts/model_studio/legendary_upgrades.py`, `scripts/model_studio/model_defs.py`, 20 `*Model.java`, 20 `.bbmodel`, texturas/PBR y `.agents/skills/mycelial-model-studio/SKILL.md`.
- **Verificación / Skills / Estado:** `model_studio` **`58/58`** PASS; `texture_studio` **`42/42`** PASS; `compileJava` OK; JUnit **`363/364`** (1 fallo ajeno de entorno: `OpenAlEfxLoopbackTest` `UnsatisfiedLinkError` y `runVisualSmoke` con `LWJGL windows/arm64` en la caché offline `polish-gradle-home`). Re-render `blockbench-headless` verificado en los 5 mobs mejorados (incluyendo `purifier_drone` final con PNG embebido fresco). Actualizada skill `mycelial-model-studio`; revisada `blockbench-mcp` (sin cambios). Listo para PR y merge en `main`.

## [2026-12-29 16:05] - Pipeline completo Blockbench MCP (94 .bbmodel, rigs de jefes y contact sheets)
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Descargado `blockbench-mcp-plugin` `v1.11.0` (`mcp.js`, 1.05 MB) en `%APPDATA%\Blockbench\plugins\mcp.js` para Blockbench Desktop `5.2.4` (pendiente activación manual única en **File -> Plugins -> Load Plugin from File** para abrir `http://localhost:3000/bb-mcp`).
  - Extendidos `bbmodel_exporter.py` y `build_models.py` para exportar los **94 `.bbmodel`** del mod (`20` entidades `modded_entity` + `32` bloques y `42` ítems `java_block`, incluidos manuales como `root_cap_shelf`) con texturas `mycelialmind:` embebidas e índice global `manifest.json`.
  - Añadidos clips procedurales por `anim_role` (`idle`, `walk`, `attack`, `phase_shift`/`rally`) en los 3 jefes y 2 mayores (`spore_behemoth`, `hive_core`, `apex_matriarch`, `goliath_carrier`, `colony_warden`) e `idle` garantizado en los 15 restantes (incluido `burrower`).
  - Añadido `render_bbmodel_sheets.py` y generados los **94/94** contact sheets PNG de 6 vistas (`contact_sheets/{entities,blocks,items}/<id>.png`) con el runtime headless WebGPU (`three-blockbench` + Dawn).
- **Archivos / Símbolos:** `scripts/model_studio/bbmodel_exporter.py`, `scripts/model_studio/build_models.py`, `scripts/model_studio/render_bbmodel_sheets.py`, `scripts/model_studio/tests/test_bbmodel_exports.py`, `scripts/model_studio/exports/blockbench/manifest.json`, `.agents/skills/blockbench-mcp/SKILL.md`, `.agents/skills/mycelial-model-studio/SKILL.md`.
- **Verificación / Skills / Estado:** `python -m unittest discover -s scripts/model_studio/tests -v` (`61/61` OK); `bbmodel_validate` (`0` errores/`0` warnings en `hive_altar`, `symbiotic_blade`, `root_cap_shelf`, `reclaimed_bloom`, `overmind_crown`); `bbmodel_validate_animations` (`0` errores en los 5 jefes/mayores); CodeMode `run_skill_dod("blockbench-mcp")`, `validate_skills` y `run_deslop_check` OK. Skills actualizadas: `blockbench-mcp`, `mycelial-model-studio`. Revisada `minecraft-testing`: sin cambios necesarios. Pendiente: activar `mcp.js` en Blockbench Desktop para verificar `http://localhost:3000/bb-mcp` en vivo.

## [2026-12-29 16:18] - Inspección visual en vivo en Blockbench Desktop y capas limpias por defecto
- **Tipo:** `VERIFICACIÓN` / `IMPLEMENTACIÓN`
- **Resumen:**
  - Confirmado **Blockbench Desktop MCP `v1.11.0`** activo en vivo en `http://127.0.0.1:3000/bb-mcp` y `[::1]:3000` (`HTTP 200`, PID `13680`). Documentado el detalle de transporte HTTP en Python (usar socket TCP crudo si el servidor envía `Transfer-Encoding: chunked` sobre JSON sin prefijos de tamaño).
  - Actualizado `scripts/model_studio/bbmodel_exporter.py` para exportar capas condicionales `rank_min`/`phase_min` (`MUTATED`, `ELITE`, `phase2`, `phase3`) con `visibility: false` e `isOpen: false` por defecto (mostrando limpia la silueta BASE en Blockbench Desktop sin perder `export: true`) y suavizadas las amplitudes de `walk`/`attack`.
  - Inspeccionados visualmente en **Blockbench Desktop** (`Preview.selected.canvas.toDataURL`) los 5 jefes/mayores (`apex_matriarch`, `hive_core`, `spore_behemoth`, `goliath_carrier`, `colony_warden`) y 5 bloques/ítems clave (`matriarch_altar`, `purification_turret`, `root_cap_shelf`, `overmind_crown`, `symbiotic_blade`).
  - Re-actualizado `.agents/skills/blockbench-mcp/SKILL.md` para dejar **`blockbench` (Desktop)** explícitamente como servidor **por defecto** y `blockbench-headless` solo como fallback/batch.
- **Archivos / Símbolos:** `scripts/model_studio/bbmodel_exporter.py`, `scripts/model_studio/exports/blockbench/*.bbmodel`, `scripts/model_studio/exports/blockbench/contact_sheets/entities/*.png`, `.agents/skills/blockbench-mcp/SKILL.md`.
- **Verificación / Skills / Estado:** `model_studio` `61/61` OK; `bbmodel_validate_animations`: **`0` errores / `0` warnings** en `apex_matriarch`, `hive_core` y `goliath_carrier` (`0` errores en `spore_behemoth` y `colony_warden`). Skill actualizada: `blockbench-mcp`.

## [2026-12-29 16:36] — Integración integral CodeMode ↔ Blockbench Desktop (`9` herramientas, `98` tools total)
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Creado `scripts/mcp/tools/blockbench.py` con cliente TCP crudo JSON-RPC para Blockbench Desktop (`127.0.0.1:3000/bb-mcp`), soporte de `Transfer-Encoding: chunked` sin prefijo (quirk Windows `v1.11.0`) y SSE, reconexión automática de `Mcp-Session-Id` y ciclo de vida `auto_launch=True` vía `Start-Process` en Windows con cierre limpio por PID solo de la instancia lanzada por el puente.
  - Expuestas **9 herramientas** bajo la etiqueta `blockbench` (`89 → 98` tools, `17 → 18` tags): `get_blockbench_status`, `list_blockbench_models`, `list_blockbench_tools`, `call_blockbench_tool`, `open_blockbench_model` (carga con `fs.readFileSync` evitando `//` en `risky_eval`, soporta `show_conditional_layers` y `animation`), `capture_blockbench_screenshot` (PNG en `.agent-tmp/blockbench/` sin base64), `validate_blockbench_model`, `export_blockbench_java_block` (normalización MC `1.21.1`) e `inspect_blockbench_contact_sheet`.
  - Integrado en `server.py`, `run_skill_dod("blockbench-mcp")` (`tools/meta.py`), `diagnose_symptom` (`blockbench_outbreak` en `tools/diagnostics.py`), `codemode_sync.py`, `blockbench-mcp/SKILL.md` y `mycelial-codemode` (`SKILL.md`, `catalog-and-sandbox.md`, `test-matrix.md`, `scripts/mcp/README.md`).
- **Archivos / Símbolos:** `scripts/mcp/tools/blockbench.py`, `scripts/mcp/test_blockbench_integration.py`, `scripts/mcp/server.py`, `scripts/mcp/tools/meta.py`, `scripts/mcp/tools/diagnostics.py`, skills y README de `scripts/mcp/`.
- **Verificación / Skills / Estado:** Smoke en vivo real contra Blockbench Desktop `5.2.4` / MCP `1.11.0` (`PORT 3000` en 1 s, `tool_count=17`, apertura real de `spore_behemoth` con `136` elem. / `walk`, captura real `1236×908` `smoke_spore_behemoth.png` inspeccionada y cierre limpio del PID); `test_blockbench_integration.py` **`5/5` PASS**; `codemode_sync.py --check --strict`, `validate_agent_skills.py` y `deslop_check.py`. Actualizadas `blockbench-mcp` y `mycelial-codemode`. Listo para PR y merge en `main`.

## [2026-12-29 17:04] - Auditoría visual completa 94/94 en Blockbench Desktop y 0/0 warnings en jefes
- **Tipo:** `VERIFICACIÓN` / `CORRECCIÓN`
- **Resumen:**
  - Relanzado **Blockbench Desktop** (`PID 15956`, `http://localhost:3000/bb-mcp` operativo en `511 ms`).
  - Barrido visual completo en vivo dentro de **Blockbench Desktop** (`Preview.selected.canvas.toDataURL`) de los **94 modelos** en 6 hojas de revisión: las `15` entidades estándar restantes en silueta BASE, los `5` jefes/mayores con todas las capas `MUTATED`/`ELITE`/`phase2`/`phase3` activadas, los `32` bloques 3D y los `42` ítems 3D. Sin texturas rotas, sin caras flotantes inesperadas y con siluetas limpias y diferenciadas.
  - Eliminados los últimos 2 avisos de `ground_sink` en `scripts/model_studio/bbmodel_exporter.py` (`walk` `biped_leg_r/l` con `amp = 8` y elevación vertical `+1.0` en `0.25s`/`0.75s`).
  - Auditoría estructural de los `74` `.bbmodel` de bloques e ítems: `0` problemas de límites, volumen cero, referencias de textura o PNG embebido.
- **Archivos / Símbolos:** `scripts/model_studio/bbmodel_exporter.py`, `scripts/model_studio/exports/blockbench/spore_behemoth.bbmodel`, `scripts/model_studio/exports/blockbench/colony_warden.bbmodel`.
- **Verificación / Skills / Estado:** `bbmodel_validate_animations` **`0` errores / `0` warnings** en los **5/5** jefes y mayores (`apex_matriarch`, `hive_core`, `spore_behemoth`, `goliath_carrier`, `colony_warden`); `model_studio` `61/61` OK. Skills revisadas (`blockbench-mcp`, `mycelial-model-studio`): sin cambios necesarios.

## [2026-12-29 17:08] - Regla y ciclo de vida de cierre automático de Blockbench Desktop
- **Tipo:** `DECISIÓN`
- **Resumen:**
  - Documentado el ciclo de vida obligatorio de **Blockbench Desktop** (`localhost:3000/bb-mcp`): abrirlo únicamente para inspección visual, capturas o edición en vivo (`auto_launch=True` o `blockbench_launch`) y cerrarlo siempre al finalizar cuando ya no se necesite (`Stop-Process -Name Blockbench`, confirmando `0` procesos y puerto `3000` libre) para liberar RAM/GPU.
- **Archivos / Símbolos:** `.agents/rules/codemode-first.md`, `.agents/skills/blockbench-mcp/SKILL.md`.
- **Verificación / Skills / Estado:** Skill actualizada: `blockbench-mcp`. Verificación con `codemode_sync.py --check --strict` y `run_deslop_check`.

## [2026-12-29 17:56] - Rediseño orgánico monstruoso y bioluminiscente de los 3 jefes
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Rediseñados los **3 jefes principales** en dirección monstruosa/orgánica (sin losas planas ni chimeneas/tubos rectos) manteniendo intactos `renderScale`, `shadow`, `hitbox` y `aoe_inflate`:
    - `spore_behemoth` (`143` cubos / `113` base): cuernos fúngicos gemelos asimétricos, sacos dorsales y repisas fúngicas; paleta `abyssal_obsidian` + `venom_emerald` + `acid_lime` + `ember_orange` (`moss_strength=0.30`).
    - `hive_core` (`135` cubos / `118` base): alas/arbotantes fúngicos escalonados con cápsulas bioluminiscentes (reemplazando `outer_rib_w/e` planos) y corona florecida con astas; paleta `abyssal_indigo` + `mycelial_violet` + `spectral_bone` + `biolum_cyan` + `royal_gold` (`moss_strength=0.18`).
    - `apex_matriarch` (`177` cubos / `146` base): corona imperial en media luna con astas y aletas de cría esculpidas sobre `royal_outrider`; paleta `abyssal_obsidian` + `predator_amethyst` + `warm_ivory` + `histamine_rose` + `mutant_amber` (`moss_strength=0.22`, `lift=0.09`).
  - Regenerados los 3 `*Model.java` (formateados con `spotlessApply`), atlas `512x512` + mapas LabPBR/emisivos, `.bbmodel`/`.geo.json` y contact sheets de entidades.
  - Verificados visualmente en **Blockbench Desktop** (3 vistas por jefe, luego cerrado con `BB_PROCS=0`, `PORT_3000=0` según regla de ciclo de vida) y en **Minecraft NeoForge `1.21.1`** vía `runVisualSmoke` (`visual_smoke_bosses.png`, `visual_smoke_mobs.png`); baselines actualizados.
- **Archivos / Símbolos:** `scripts/model_studio/legendary_upgrades.py`, `scripts/texture_studio/generators/entity_skins.py`, `src/main/java/com/alex/mycelialmind/client/model/{SporeBehemoth,HiveCore,ApexMatriarch}Model.java`, `src/main/resources/assets/mycelialmind/textures/entity/{spore_behemoth,hive_core,apex_matriarch}*`, `scripts/model_studio/exports/baseline_visual_smoke*.png`.
- **Verificación / Skills / Estado:** `model_studio` `61/61` OK; `texture_studio` `42/42` OK; `bbmodel_validate_animations` `0/0` en los 3 jefes; `spotlessApply compileJava` (`16s`) y `runVisualSmoke` (`36s`) OK. Skills actualizadas: `mycelial-model-studio`, `mycelial-texture-studio`. Revisadas `blockbench-mcp`, `neoforge-modding`, `minecraft-commands-scripting`: sin cambios necesarios.

## [2026-12-29 18:22] - Corrección y rediseño anatómico de las 18 patas arácnidas
- **Tipo:** `CORRECCIÓN` / `IMPLEMENTACIÓN`
- **Resumen:**
  - Corregida la paridad de coordenadas en `scripts/model_studio/bbmodel_exporter.py`: `export_bbmodel_dict` ahora invierte **X e Y** y espeja caras en `_box_uv_faces` igual que el códec `modded_entity` de Blockbench (eliminando patas dobladas hacia arriba en `.bbmodel` e inversiones izquierda/derecha), y `export_bedrock_geo_dict` usa signos `[+rx, +ry, -rz]`.
  - Rediseñado `_arachnid_leg` en `scripts/model_studio/model_defs.py` de 3 a **7 cubos conectados** (`trochanter`, `coxa`, `femur_crest`, `patella`, `tibia`, `tibia_spur`, `claw`), sellando la rodilla de 77 grados y corrigiendo los signos de `yaw`, altura de cadera, fémur de Quimera (`coxa_len=5, tibia_len=10`) y el 4.º par trasero de `apex_matriarch` en `legendary_upgrades.py` para abanico radial monótono sin cruces y contacto en suelo (`y ~ 24.0`).
  - Añadidas pruebas anti-regresión en `test_models.py` (`test_arachnid_legs_fan_monotonically_without_crossing_and_touch_ground`) y `test_bbmodel_exports.py` (`test_arachnid_legs_point_downward_in_bbmodel`).
- **Archivos / Símbolos:** `scripts/model_studio/bbmodel_exporter.py`, `scripts/model_studio/model_defs.py`, `scripts/model_studio/legendary_upgrades.py`, `scripts/model_studio/tests/{test_models,test_bbmodel_exports}.py`, `AcidSpitterModel.java`, `MycelialChimeraModel.java`, `ApexMatriarchModel.java`, `.bbmodel`, texturas `entity/`, contact sheets y baselines.
- **Verificación / Skills / Estado:** `model_studio` `63/63` OK; `texture_studio` `42/42` OK; `bbmodel_validate_animations` `0/0` en los 5 jefes/mayores; Blockbench Desktop inspeccionado en vivo y cerrado (`BB_PROCS=0`, `PORT_3000=0`); `spotlessApply compileJava pmdTest test --tests *SpringAnimation* runVisualSmoke` OK (`41s`). Skills actualizadas: `mycelial-model-studio`, `minecraft-testing`, `mycelial-codemode/references/test-matrix.md`.
