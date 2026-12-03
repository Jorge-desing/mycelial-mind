# Colonia Soberana, Memoria Territorial, Dialectos, Expediciones y Ciclos

Subsistemas endgame Post-Matriarca (`colony/`, `entity/ai/colony/`, `PostMatriarchExpedition*`, `HiveCycle*`, `FieldEngramId`).

---

## 1. Colonia Soberana (`colony/`, `entity/ai/colony/`, `SovereignNexus*`)

Desbloqueada tras derrotar a `ApexMatriarchEntity` (o vía `/mycelial colony ...`), anclada en `SovereignNexusBlock` / `SovereignNexusBlockEntity` y persistida en `SovereignColonySavedData` (`19` clases en `colony/`):
- **Tiers y Alcance:** Tiers **1–3** con tope **4/8/12** trabajadores y radio base **24/36/48m** + **+8m** por hasta **4** puestos `symbiotic_node` cercanos (`PurificationZoneTracker.getNearbySymbioticOutposts`).
- **Economía, Cola de Órdenes y Automatización:**
  - Acepta `mycelial_biomass` manual o por tolvas (`Capabilities.ItemHandler.BLOCK`).
  - `ColonyOrderBoard` (`ColonyOrder`) mantiene cola priorizada con deduplicación espacial y reservas exclusivas TTL (`DEFAULT_LEASE_TICKS = 200L`).
  - `SovereignCommandStaffItem` (`ModDataComponents.STAFF_MODE`) marca `INPUT`, `OUTPUT` y zonas tácticas.
- **Entidades `ColonySymbiontEntity`:**
  - **5 castas (`SymbiontCaste`):** `HARVESTER`, `EXCAVATOR`, `COURIER`, `ARCHITECT`, `SENTINEL` (goals dedicados en `entity/ai/colony/`).
  - **5 temperamentos (`SymbiontTemperament`)** y **3 rangos (`SymbiontRank`: `NOVICE`, `ADEPT`, `SOVEREIGN`)**.
  - Necesidades internas (`nutrition`, `fatigue`, `morale`) atendidas por `SymbiontRestAndFeedGoal` en Nexo/puestos y mitigadas por aura de `ReclaimedBloomBlock`.
- **Dominio, Auras e Integración Vanilla+:**
  - XP de Dominio desbloquea **5 rasgos globales (`SovereignTrait`)**; `SovereignColonyDirector` otorga aura cooperativa con `MycelialChimeraEntity` y `PurifierDroneEntity` y dispara `triggerRivalRaid` con amenaza `>= 50%` o Ciclos activos.
  - **Inmunidad y curación:** `DamageTelemetryTracker` cancela fuego amigo sobre `ColonySymbiontEntity` y bloquea infección/conversión; `ColonySymbiontEntity.canBeAffected` bloquea `SPORE_ROT`; `NeutralizingSporeProjectile` (`+4 HP`) y `PurifierGrenadeProjectile` (`+6 HP`) curan y limpian infecciones; `BurrowerEntity` y worldgen protegen `sovereign_nexus` y `reclaimed_bloom`.
  - **Resonancia Simbiótica de Colonia (`ColonySymbioticResonance`, `v2.2.0`), Circuito Neuro-Epigenético (`v2.3.0`) y Guerra de Señales Hifales (`v2.4.0`):** combatir dentro del radio de una Colonia Soberana activa reduce a la mitad el exceso sobre `1.0x` del multiplicador de amenaza simbiótica (`0.50x`, piso `>= 1.0x`, sin amenaza negativa) emitiendo `BIO_LUME`; romper nodos hostiles o ejecutar rupturas de contra-adaptación dentro del radio activa **Cautela Acústica** (`240t`, visible en `MycelialJadePlugin`) suspendiendo el amortiguamiento y la asimilación epigenética. En `v2.3.0`, sin Cautela Acústica, `SovereignColonyDirector.stepEpigeneticAssimilation` metaboliza saturación de esporas (`>= 15%`, `ChunkEpigeneticsData.assimilateSporeSaturation`) en biomasa y moral y calma la Homeostasis (`-1.2`); detonar un Eco de Cauterización dentro de la colonia imprime **Eco Táctico** (`400t`, `1.25x` para aliados sobre objetivos Expuestos) y alivia `-6.0` estrés en `deep_mycelium`. En `v2.4.0`, emitir una llamada de dialecto aceptada (`ColonyDialectCallDirector`) llama `HyphalSiegeDirector.disruptHyphalSignalsByDialect` para desfasar ondas/nutrientes (`HyphalVeinEntity.dampenWaveAndNutrient`, cooldown `300t`/colonia, inmunidad `200t`/hebra, piso `2` nutrientes, suspendido bajo Cautela Acústica) en `16m`; cortar hebras enraizadas y vivas (`hasRoot`, nutrientes `>= 3`) en colonia como jugador real (sin `FakePlayer`) con herramienta de corte sobre suelo con esporas (`>= 1%`) bajo Resonancia cosecha `+2` biomasa y `-4.0F` esporas (`200t` cooldown anti-cheese), o alerta `HiveBlackboard` y refresca Cautela Acústica bajo Cautela si la hebra estaba `CHARGED`; y el **Engaño Pavloviano** secuestra hasta `2` emboscadas espaciadas (`160t` cooldown) antes de saturarse y exponer el engaño (`revealDeception`) en `spawnRouteTacticalAmbush` (telemetría en `MycelialJadePlugin` y `BioScannerItem`).
  - **Redstone, Escáner, Jade y JEI/EMI:** `MycelialRedstoneTelemetry.sovereignNexusSignal` (`0..15`); `ClientSetup` resalta simbiontes y `CACHED_THERMAL_NEXUSES` bajo `SYNAPTIC_VISION`; `MycelialJadePlugin` (`NexusServerDataProvider` con estado de Resonancia/Cautela, Eco Táctico y estado epigenético del suelo); `BioScannerItem` (`scanner_neuro_epigenetic_circuit`); `/mycelial status` (`state=<id>`); y `ModDataGenerators` registra las `6` variantes `reclaimed_bloom*` como compostables (`0.65F`).

---

## 2. Memoria Territorial y Reconstrucción (`ColonySiteMemory`, `ColonySiteHabit`, `ColonyReconstruction*`)

- Cada Nexo y puesto `SYMBIOTIC` vinculado conserva observaciones, testigos (`ColonyWitnessMemory`), ensayos (`ColonyReconstruction`, `ColonyReconstructionRules`, `ColonyReconstructionStatus`, `ColonyReconstructionDirector`) y una conducta aprendida propios por sitio (nunca convertidos en regla global ciega del enjambre).
- **Ciclo de aprendizaje por sitio:**
  - `2` incidentes locales abren un ensayo: los simbiontes prueban escolta de mensajeros, descanso preventivo o recolección por turnos (`SymbiontMemoryWitnessGoal`).
  - `2` resultados favorables consolidan el primer hábito (`ColonySiteHabit`); un segundo requiere adopción explícita en la pestaña `Memory` de `SovereignNexusScreen`.
  - Los mensajeros (`COURIER`) pueden portar un hábito aprendido entre sitios (`SovereignColonySavedData` persiste recuerdos y trayectos), donde vuelve a validarse con trabajo local.
- Inspección completa en `SovereignNexusScreen`, `SovereignColonySyncPayload` y `BioScannerItem`.

---

## 3. Dialectos de Colonia (`ColonyDialect`, `ColonyDialectLesson`, `ColonyDialectCallDirector`, `SymbiontDialectLessonGoal`)

- Puestos `SYMBIOTIC` vinculados registran episodios por `ColonySiteHabit` y aprenden llamadas de **2 pulsos tonales (`0..8`)** con **3 eventos `.ogg` propios** (`colony_dialect_tone_{1,2,3}` en `ModSounds`) y barra de acción en emisión, demostración presenciada, consolidación y cancelación.
- `SovereignColonyData.startDialectLesson` acepta cualquier maestro del roster distinto al aprendiz incluso al acuñar (la UI toma por defecto al protagonista del episodio).
- `ColonyDialect.clearCall` / `SovereignColonyData.clearDialectCall` / acción `ACTION_CLEAR_DIALECT_CALL (16)` resuelven colisiones de pulsos desde el botón de conflictos de `SovereignNexusScreen`.
- Telemetría integrada en `BioScannerItem` (`scanner_outpost_dialect`, `scanner_symbiont_dialect_role`), `MycelialJadePlugin` (`symbiont_dialect_observing`, `node_dialect_calls`), `codex_studio` (`sovereign_colony_guide`) y `@GameTest` (`colony_dialect_integration`, `colony_dialect_journey`, `dialect_live_navigation`).

---

## 4. Expediciones de Recuperación Post-Matriarca (`PostMatriarchExpedition*`)

En las 4 dimensiones elegibles (`deep_mycelium`, `overworld`, `the_nether`, `the_end`), `isExpeditionUnlocked()` desbloquea también mundos existentes (`PostMatriarchExpeditionData` por `ServerLevel`, sincronizado en `ModNetworking v"31"` con `dimensionHazardId` y `anchoredDimensionMask`):
- **Tres rutas de enclave (`ROUTE -> GARDEN -> SYNAPSE -> ROUTE`):**
  1. **Ruta defensiva (`ROUTE`):** `3` pulsos de defensa iniciados con `bio_scanner` sobre el nodo o Pilón elegido (`HiveSquadComposer` + `prepareWaveMob`), con UUID de atacantes persistidos hasta eliminación definitiva (descargar chunks no resuelve el pulso; un atacante promovido a escolta aliada deja de contar sin ser eliminado).
  2. **Jardín simbiótico (`GARDEN`):** nodo aliado por `SynapticGraftItem` + `3` focos de `ReclaimedBloomBlock` (indestructibles, rebrote `1200t`, emisión de aura en `6m` cada `80t`, visibles bajo `SYNAPTIC_VISION` en `24m`).
  3. **Biopsia Sináptica (`SYNAPSE`):** vivisección en `3` etapas reales sin destruir el nodo (`!PEACEFUL` y sin `FakePlayer`, `canRecordSynapseSample`): *(0)* pulso de estrés inicial (`beginSynapseGuardians`), *(1)* biopsia de combate vía `BioExtractorItem.interactLivingEntity` -> `onSynapseBiopsySample` o derrota de guardianes frente a testigo real, *(2)* sintonía final tras despejar hostiles, convirtiendo el nodo en `SYMBIOTIC_NODE` (`+10.0F` trauma, `-8.0` amenaza, `+35` XP / `+15` biomasa de Colonia) y otorgando `+25%` (`SYNAPSE_STIMULUS_DECAY_BONUS`) al decaimiento dimensional de estímulos mientras haya enclaves `SYNAPSE` estables (`>= 50` estabilidad).
- **Contramedidas Dinámicas Adaptativas (`ExpeditionCounterMeasure`):** hasta `3` activaciones por expedición (`COUNTER_MEASURE_COOLDOWN_TICKS = 160L`, escalada a `112L`/`120L` según Directiva) elegidas según memoria real de la Colmena (`selectAdaptiveCounterMeasure`): `PYLON_SIPHON` (drena `6` cargas al Pilón si domina Bastión), `SYNAPTIC_INTERFERENCE` (invoca `SynapticMimicEntity` + arco direccional `JuiceCuePayload`) y `OVERPRESSURE_VEIN` (inyecta `+12.0F` saturación de esporas en el chunk); cada contramedida resuelta suma progreso hacia la Síntesis Endgame (`+15` pts, máx. `3`).
- **Corredores Micorrízicos, Asedios Vivos y Directivas Tácticas (`Ola 2`):**
  - **Corredores Micorrízicos (`CorridorLink`):** pares de enclaves recuperados separados `32..256` bloques con `stability >= 40` forman corredores vivos (`computeActiveCorridors`); emiten partículas bio-sensoriales en mundo (`emitCorridorBioParticles`), transfieren `+2` estabilidad desde vecinos fuertes (`>= 70`, `computeEnclaveStabilityDelta`) y aportan `+15` pts c/u (máx. `3`) a la Síntesis Endgame.
  - **Asedios Vivos (`triggerEnclaveSiege` / `canStartEnclaveSiege`):** enclaves debilitados (`stability <= 45`) o con Tríada bajo Marea Fúngica en `!PEACEFUL` disparan asedios acotados (`2..3` atacantes, orden automática `DEFEND_THREAT` prio `95`, máximo `2400t` antes de drenar `-18`); repelerlos otorga `+20` estabilidad al sitio, `+6` a enclaves conectados, inmunidad temporal (`3600t`), recompensas a la Colonia Soberana y `+20` pts c/u (máx. `2`) a la Síntesis.
  - **Directivas Tácticas (`ExpeditionDirective`):** seleccionables antes del primer hito (`canSelectDirective` anti-cheese vía `BioScannerCodexScreen` -> `EnclaveActionPayload.SET_DIRECTIVE (4)` o `/mycelial expedition directive`): `THERMAL_SILENCE` (prohíbe >1 pilón en `ROUTE` o pilones en `GARDEN`/`SYNAPSE`, cooldown `0.70x`, duplica crédito de contramedidas y `+15` estabilidad vecina), `TIDAL_EXTRACTION` (`!PEACEFUL`, límite `6000t`, `+12` estabilidad vecina + bono Colonia) y `EPIGENETIC_OVERDRIVE` (`+10.0F` esporas iniciales, `+1` atacante acotado, cooldown `0.75x`, recompensa `+10.0F` trauma y `-6.0` amenaza); cada directiva cumplida aporta `+25` pts (máx. `2`) a la Síntesis.
  - **Expediciones Interdimensionales y Anclas Resonantes (`Ola 3`):** peligros propios por dimensión (`ExpeditionDimensionHazard`): `CORE_HOMEOSTASIS` (`deep_mycelium`), `BREACH_CONTAGION` (`overworld`: calma estrés/amenaza `-5.0` al completar y presiona esporas si un enclave cae desprotegido `<60`), `THERMAL_CORROSION` (`the_nether`: `-2` estabilidad sin defensa, cooldown `0.80x` piso `80t`, prioridad `OVERPRESSURE_VEIN`, recompensas Colonia `1.20x`) y `VOID_DESYNC` (`the_end`: prioridad `SYNAPTIC_INTERFERENCE` y `+0.15` élite en asedios); mantener `>=1` enclave con `stability >= 50` en `2..4` dimensiones (`hasStableAnchorEnclave`) activa **Anclas Resonantes** (`+30/+60/+90` pts en `computeEndgameSynthesisBonus`, `+10%/+20%/+30%` decaimiento global de estímulos en `DamageTelemetryTracker`, amortiguación cruzada `+15%` de `FIRE`/`EXPLOSION` si Nether está anclado o `MAGIC`/`PROJECTILE` si End está anclado, consulta vía `/mycelial expedition anchors`).
- **Tríada Resonante, Estabilidad, Logros y Colonia Soberana:** reunir al menos `1 ROUTE + 1 GARDEN + 1 SYNAPSE` con `stability >= 50` y separación `>= 32` bloques por par (`MIN_TRIAD_ENCLAVE_SEPARATION_SQ = 1024`) activa la **Tríada Resonante** (`+60` pts en `HiveCycleEngine.computeEndgameSynthesisBonus`); cada `600t`, los enclaves mantienen su estabilidad compartida, publican órdenes `DEFEND_THREAT`, aceptan despacho manual vía `EnclaveActionPayload.DISPATCH_COLONY (3)` (`dispatchColonyToEnclave`), otorgan los logros de `ModAdvancements` (`MYCORRHIZAL_CORRIDOR`, `TACTICAL_DIRECTIVE`, `SIEGE_BREAKER`, `INTERDIMENSIONAL_ANCHORS`) y se integran en `BioScannerCodexScreen` (atajos `1-5`/flechas/rueda), `MycelialJadePlugin`, `MycelialJourneyMapPlugin` y `/mycelial expedition status|directive|siege|anchors`.
- **Invariantes críticas de pulso e interrupción:**
  - El avance se pausa fuera del área y se conserva al guardar; retirar o ahogar el Pilón vinculado llama `onDefensePylonDisabled`, interrumpe solo el pulso en curso (atacantes descargados quedan marcados para retirarse al cargar) y permite re-vincular otro Pilón conservando pulsos defendidos.
  - El vínculo del Pilón no puede cambiar durante un pulso activo; un pulso vacío distingue terreno sin espacio, ausencia de atacables y fallo de creación sin avanzar en ninguno.
  - Al formar escuadrón, cada atacante elige al jugador válido más cercano dentro de `32m` y evalúa diplomacia `canAttack` **después** de aplicar promociones.
  - Si el nodo activo ya no existe, la pestaña `Territory` permite abandonar con confirmación y validación de chunk en servidor.
  - `ClientExpeditionCache` se limpia íntegramente al cerrar sesión cliente (incluyendo directorio, marcadores y destino personal).
  - Mesa sináptica duplica `2` flores del mismo `PALETTE` con `1` flor + `1` biomasa (sin catalizador, compatible con tolvas y JEI/EMI).

---

## 5. Ciclos de la Colmena y Engramas de Campo (`HiveCycle*`, `FieldEngramId`)

- **Engramas de Campo (`FieldEngramId` — `10` IDs + `ModItems.FIELD_ENGRAM`):**
  - Se absorben con clic derecho directo a `PlayerDiscoveryData` (`discoveredEngramsMask`), desbloqueando capítulos `engram:<id>` en el Códice (`12` capítulos / `62` entradas / `271` páginas), o archivan excedentes destilando XP, `SYNAPTIC_INSIGHT` y `-2%` amenaza.
- **Ciclos Post-Matriarca (`HiveCycleMutator`, `HiveCycleEngine`, `HiveCycleSavedData`, `HiveCycleDirector`, `CycleProtocolScreen`):**
  - Tras derrotar a `ApexMatriarchEntity`, interactuar con `MatriarchAltarBlock` sin ofrenda válida (devuelve `FAIL` antes de derrotarla) abre `CycleProtocolScreen` (`CycleProtocolSyncPayload` / `CycleProtocolActionPayload`).
  - Activa **1–3** de los **6 mutadores (`HiveCycleMutator`):** `HYPER_ADAPTATION`, `PERPETUAL_TIDE`, `ACUTE_HOMEOSTASIS`, `SYNAPTIC_SWARM`, `PRIMORDIAL_APEX`, `HYPHAL_OVERLOAD`.
  - Escala jefes (`computeScaledCarapaceIntegrity`), oleadas, expediciones, aprendizaje, homeostasis y presión hifal hasta derrotar de nuevo a la Matriarca, evaluando puntuación, rango `S+..C`, récord histórico y engrama `OVERMIND_CYCLE` (`+50 * ciclo XP`, `+16` biomasa para el Nexo).
- **Endgame Integrado (`v2.5.0` — Ciclos + Expediciones ↔ Epigenética de Chunks y Señales Hifales):**
  - En `deep_mycelium`, pulsar una Ruta sobre `cauterized_scar` reduce promoción de élite (`-12%`, acotado `[0.0, 0.95]`) y descarga un **Contra-Pulso Epigenético** exponiendo `<=2` atacantes no-jefe (`applyCauterizationEchoExposure`) mientras consume `6.0F` de trauma (`ChunkEpigeneticsData.consumePurificationTrauma`); sobre `hyper_saturated` con `HYPHAL_OVERLOAD` suma `+1` atacante extra (máx. `3`) y `+10%` promoción; los focos de Jardín (`linkGardenFocus` -> `applyGardenFocusEpigenetics`) metabolizan hasta `8.0F` esporas y calman `-4.0` estrés de Homeostasis solo si drenaron `>=1.0F` espora real (anti-cheese); y completar un Ciclo tras `>=200t` (`MIN_SYNTHESIS_ELAPSED_TICKS`) añade hasta `+200` pts de **Síntesis Endgame** (`computeEndgameSynthesisBonus`, combinando enclaves, cicatriz cauterizada e impronta de Eco Táctico). Telemetría en `BioScannerItem`, `MycelialJadePlugin` y `PostMatriarchExpeditionGameTests` (`batch = "expedition_epigenetic_endgame"`).
