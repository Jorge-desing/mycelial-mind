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
