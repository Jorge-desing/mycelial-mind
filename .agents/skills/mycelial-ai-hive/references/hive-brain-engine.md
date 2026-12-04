# Motor Nativo `HiveBrain 4.5`, Utility AI, HTN Recursivo, Escuadrones y Gobernador

Arquitectura clean-room (`entity/ai/brain/{core,sensor,behaviour,btree,steering,hive}`, `74` clases Java en `brain/`), **cero dependencias externas de librerías cerebrales, cero Access Transformers y cero Mixins**. Documentación complementaria de clases e invariantes en [HIVE_BRAIN_ARCHITECTURE.md](../../../../docs/HIVE_BRAIN_ARCHITECTURE.md).

---

## 1. Cobertura Actual y Contrato `HiveBrainOwner<T>` (`20/20` entidades)

Las **20/20** entidades con IA del mod implementan `HiveBrainOwner<T extends LivingEntity & HiveBrainOwner<T>>`:
- **Hostiles (`MycelialMob`):** `Sporeling`, `ChitinBrute`, `MycelialStalker`, `AcidSpitter`, `Burrower`, `PyroShroom`, `SynapseWeaver`, `GoliathCarrier`, `LeechParasite`, `ColonyWarden`, `SporeArchitect`, `SynapticMimic`, `RootKeeperEntity`.
- **Jefes (`MycelialBossMob`):** `SporeBehemothEntity`, `HiveCoreBossEntity`, `ApexMatriarchEntity`.
- **Aliados y Fauna:** `MycelialChimeraEntity`, `ColonySymbiontEntity`, `PurifierDroneEntity`, `SporeGliderEntity`.

Contrato primario en las clases raíz:
- `getSensors()`, `getCoreTasks()`, `getIdleTasks()`, `getFightTasks()`, `getAdditionalTasks()`, `getAlwaysRunningActivities()`, `getDefaultActivity()`, `getActivityPriorities()`, `getBrainSchedule()`.
- `getHiveBrain()` / `setHiveBrain(@Nullable HiveBrain<T>)` (con puente `default` `getHiveBrainRuntime()` / `setHiveBrainRuntime(...)`).
- `replaceVanillaBrain(Brain<T>)` (reasigna `LivingEntity.brain` `protected`, cero ATs/Mixins).
- `shouldTickBrain(ServerLevel, T)` delegando en `HiveBrainOwner.evaluateStandardLod(level, entity, highPriority)`.
- `customServerAiStep()` invocando `tickBrain(this)` cuando `shouldTickBrain` es verdadero.
- `addAdditionalSaveData` / `readAdditionalSaveData` llamando a `saveBrainState(tag)` / `loadBrainState(tag)`.

---

## 2. Subsistema `HiveBrain 4.0 / 4.5` (`entity/ai/brain/core/` & `steering/`)

1. **Perfiles Comportamentales Ejecutables (`HiveBrainProfile<T>`):**
   - Registrados por `getBrainProfiles()` (`applyProfile` / `applyBrainProfile(level, entity, name)`).
   - Incluyen prioridades, `HiveBrainSchedule`, sensores, `lodIntervalMultiplier` y reconstrucción completa de `BrainActivityGroup` preservando memorias en `HiveBrainFactory.rebuildBrainForProfile`:
     - `MycelialMob`: `"frenzy"`, `"desync"`
     - `MycelialBossMob`: `"phase_2"`, `"phase_3"`, `"staggered"`
     - `MycelialChimeraEntity`: `"follow"`, `"patrol"`, `"wait"`
2. **Módulos y Arbitraje de Recursos (`HiveBrainModule<T>`, `HiveResourceChannel`, `HiveResourceArbiter`):**
   - `HiveBrainModule` se ejecuta dentro de `HiveBrain.tick()` respetando pausa/LOD (`"tactical_btree"` y `"cortex_htn_planner"` en `MycelialMob`).
   - **5 canales exclusivos (`HiveResourceChannel`):** `MOVE`, `LOOK`, `COMBAT`, `ABILITY`, `TERRAFORM`.
   - `HiveResourceArbiter` arbitra con preempción por prioridad declarada en `HiveBehaviour` (opt-in con `.requireChannels(...)` para coexistir sin bloquear tareas legacy o `GoalSelector`).
3. **Señales Reactivas e Interrupciones (`HiveBrainSignal`, `SignalType`):**
   - **10 tipos:** `DAMAGE_TAKEN`, `ALLY_ALERT`, `ACOUSTIC_PULSE`, `DESYNC_TRIGGERED`, `LEADER_ORDER`, `PROJECTILE_INCOMING`, `PHASE_SHIFT`, `SYNAPTIC_INHERITANCE`, `SENSORY_CONTACT`, `CUSTOM`.
   - `IncomingProjectilesSensor` emite `PROJECTILE_INCOMING`; jefes emiten `PHASE_SHIFT`; líderes de escuadrón emiten `LEADER_ORDER`; muertes no-jefe emiten `SYNAPTIC_INHERITANCE`.
   - Soporta `.interruptOnSignal(...)` en `HiveBehaviour`, listeners `brain.onSignal(...)`, `dispatchBrainSignal(...)` inmediato y `enqueueBrainSignal(...)` en cola (despertando entidades throttled por LOD).
4. **Pizarrón Local Tipado (`HiveBrainKey<V>` + `HiveBrainBlackboard`):**
   - Cero `BuiltInRegistries` (100% testeable en JUnit 5/6 puro).
   - Soporta TTL, cooldowns y persistencia NBT bajo `"HiveBrainState"`.
5. **Corteza Sensorial Multimodal (`HiveSensoryCortex`):**
   - Buffer acotado (`MAX_CONTACTS = 8`) con modalidades `VISUAL`, `ACOUSTIC`, `TELEPATHIC`, `OLFACTORY`, decaimiento por tick y predicción de velocidad (`predictPosition`, máx. `12t` / `4.0m`) + detección de señuelos (`markDecoyAt`). Los mobs investigan la última posición predicha en lugar de tener wallhack omnisciente.
6. **Neuroplasticidad Sináptica Interceptable (`HiveSynapticWeights`):**
   - Vector Hebbiano persistido en NBT (`"SynapticWeights"`) sobre `5` ejes (`FLANK`, `PRESSURE`, `KITING`, `SHELTER`, `SIEGE`, `[0.25..2.50]`, linaje `0..12`), reforzado/penalizado por el resultado de planes y heredado al morir (`DamageTelemetryTracker.dispatchSynapticInheritanceOnDeath`, máx. `4` aliados en `14m` con partículas `SYNAPSE_SPARK`).
   - **Contrajuego diegético:** `DESYNC` o `PurificationPylon` bloquean la herencia (`inheritance_blocked`, partículas `PURIFIER_CROSS` + `DESYNC_FRAGMENT`), y `FalseEngram` activo (`hive.isDeceptionActive`) corrompe los pesos heredados invirtiéndolos bajo neutral.
7. **Planificador Táctico HTN-lite (`HiveTacticalPlanner`):**
   - Selector zero-alloc con histéresis (`SENSORY_SEARCH`, `PINCER_CONVERGENCE`, `BASTION_BREACH`, `TACTICAL_REGROUP`, `PRESSURE_ASSAULT`, `NONE`), secuencia de `2–3` pasos, interrupción por señales (`DESYNC_TRIGGERED`) y refuerzo Hebbiano automático. Jefes mantienen solo conciencia `VISUAL` aditiva sin alterar `BossStateGatedMeleeGoal`.
8. **Gobernador Adaptativo de CPU (`HiveBrainGovernor`):**
   - Presupuesto por `ServerLevel` (`soft=48`, `hard=96`, limpiado en `HiveBlackboard.onLevelUnload`), integrado en `HiveBrainOwner.evaluateStandardLod` y cronometrado por tick en `HiveBrain.tick()` sin privar nunca a jefes ni combate cercano al jugador.
9. **Observabilidad (`HiveBrainTrace`, `HiveBrainSnapshot`):**
   - `HiveBrainTrace`: ring-buffer de `16` entradas con **9 `EventKind`:** `ACTIVITY`, `PROFILE`, `SIGNAL`, `INTERRUPT`, `CHANNEL_PREEMPT`, `MODULE`, `PLAN`, `SYNAPSE`, `PAUSE`.
   - `HiveBrainSnapshot` (`plan`, `sens`, `syn`, `lastTickMicros`), `/mycelial ai [radio|trace|profile|pause|signal|cortex|plan|htn [radio]|perf|squad]` (incluyendo `HiveHtnBudget` + hit rate de caché en `perf` y estado/barreras/pesos en `htn`) y sección `[HiveBrain]` + telemetría `squad`/`htn`+barrera en `BioScannerItem`.
10. **Motor Tres Capas `HiveBrain 4.5` (`Utility` + `HTN 2.0` + `HiveSquadBlackboard` + `HiveDeferredPathfinder`):**
   - **Capa 1 (Utilidad):** `HiveBehaviour.getUtility(ServerLevel, E)` + `UtilitySelectorBehaviour` (`LevelUtilityScorer`, inercia default `RECOMMENDED_INERTIA_BONUS = 0.15F`, cadencia amortizada `% 10` opt-in con `.amortized()` / `.evalIntervalTicks(10)`).
   - **Capa 2 (HTN 2.0 Que Actúa, Aprende y se Rompe):** `HiveHtnDomains` (`BASE_HOSTILE`, `9` overlays por arquetipo no-jefe, `COLONY_SYMBIONT` con fallback legado `HiveHtnGate > 100t`, y `CHIMERA` subordinado a `CommandMode` donde `WAIT` desactiva e invalida al instante), `HiveHtnScorer` + `HiveHtnMethodWeights` (persistidos en `"HtnMethodWeights"` y heredados en muerte), `HiveHtnPlanState` (`"HtnPlanState"`), `HiveHtnPlanCache` (`256` entradas LRU), `HiveHtnBudget` (`MAX_PLANS_PER_TICK = 6` por `ServerLevel`), `HiveHtnPlanModule` (compartido `% 10` y degradación por `HiveCognitiveBandwidth`), `HiveHtnExecutorBehaviour` (`stillValid` cada `5t`, `SyncKind.BARRIER`, y `repair()` de sufijo), ejecutando handlers reales `WALK_TARGET`/`ATTACK_TARGET` vía `HiveHtnBehaviours` (anexados a `FIGHT` sin tocar jefes mediante `HiveBrainOwner.getBonusFightBehaviours()`).
   - **Capa 3 (Blackboard de Escuadrón & Quórum Interrumpible):** `HiveSquadBlackboard` + `HiveSquadBarrier` agrupa escuadrones dinámicos por `ServerLevel` (`VANGUARD`, `FLANKER`, `RANGED_SUPPORT`, `BREACHER`), sincroniza barreras de escuadrón y expone **Quórum Micelial Interrumpible** (`DESYNC`/muerte de ancla fractura barreras con `DESYNC_FRAGMENT` y dispara fallback `solo_*`; `NeuralEchoDecoy` / `FalseEngram` envenenan el objetivo compartido).
   - **TPS (`HiveDeferredPathfinder`):** prefiltrado geométrico baratos (`generateFlankCandidates`/`generateCoverCandidates` + `selectBestGeometricCandidate` + `isWalkableColumn`) antes de `tryNavigateDeferred` (`cooldown = 10` ticks), integrado en `SwarmFlankGoal` y `TacticalShelterGoal`.

---

## 3. Sensores, Memorias y Comportamientos (`ModMemoryTypes`, `sensor/`, `behaviour/`)

- **12 registros en `ModMemoryTypes`:**
  - **11 `MemoryModuleType`:** `SHARED_TARGET_POS`, `HIVE_ALERT_LEVEL`, `NEAREST_NODE_POS`, `STALKER_FLANK_POS`, `WEAVER_SUPPORT_POS`, `NEAREST_PYLON_POS`, `HIVE_ORDER`, `MOB_COMBAT_XP`, `LAST_ATTACK_STIMULUS`, `NEARBY_ALLY_COUNT`, `INCOMING_PROJECTILE_POS`.
  - **1 `SensorType`:** `hive_mind_sensor`.
- **Sensores y fábricas de grupos en `HiveBrainBridge`:**
  - `createDefaultHiveSensors()`: `NearbyLivingEntitySensor`, `NearbyPlayersSensor`, `HurtBySensor`, `UnreachableTargetSensor`, `HiveMindSensor`.
  - `createDefaultHiveSensorsWithProjectiles()`: añade `IncomingProjectilesSensor`.
  - `createFightTasks(...)` incorpora `ReactToUnreachableTarget`.
  - `createInvestigateTasks(...)` / `createNodeInvestigateTasks()`: bloque reutilizable de investigación hacia nodos/rastros miceliales.
- **Sincronización en `HiveMindSensor`:**
  - Nunca fija `NEAREST_NODE_POS` sobre nodos aliados `SYMBIOTIC` ni nodos protegidos por Pilón (`PurificationZoneTracker.findNearestEnemyNode`).
  - Detecta `PurifierDroneEntity`, `ColonySymbiontEntity`, nodos `SYMBIOTIC` y `SovereignColonySavedData.findContainingColony` para erosionar `control` (`[0, 1]`) y registrar amenaza en `HiveInfluenceMap`.
  - Consulta `MycorrhizalAcousticTracker.getNearestActiveDecoy(...)` para propagar señuelos a `SHARED_TARGET_POS`.
- **XP de Combate (`addCombatXp`):** autopromueve a `100` (`MUTATED`) / `250` (`ELITE`), excluyendo `HiveCoreBossEntity` y `ApexMatriarchEntity`, con retroalimentación `+2.0` a `HiveMindSavedData`.
- **Behaviours incluidos:** `HiveNodeRegenBehaviour`, `HiveHotspotPatrolBehaviour` (`idleTasks` + `Activity.INVESTIGATE`), `WeaverSupportBehaviour`, `StalkerFlankBehaviour`, `AcidSpitterCombatBehaviour`, `UtilitySelectorBehaviour`, `AllApplicableBehaviours`, `FirstApplicableBehaviour`, `SequentialBehaviour`, `DelayedBehaviour`, `CustomBehaviour`, `AnimatableMeleeAttack`, `StrafeTarget`, `AvoidEntity`, `FleeTarget`, `ReactToUnreachableTarget`, `HiveBrainSchedule` y actividades `INVESTIGATE`, `REST`, `PANIC`.

---

## 4. Steering, BehaviorTree, Utilidad y Mapa de Influencia

- **`HiveBehaviorTree` (`entity/ai/brain/btree/`) + `HiveTacticalTree` + `HiveAiBlackboard`:**
  - Arquitectura *"BT outside, utility inside"* con `HiveBtComposite` (base compartida para `HiveBtDynamicGuardSelector`, `HiveBtSelector`, `HiveBtSequence`) y `HiveBtLeafTask`.
  - Utilidades transversales de soporte: `EnumBitmask` (`util/EnumBitmask.java`, codificación/decodificación pura de máscaras enum), `ModNetworking.sendToPlayerIfReady` (envío seguro de payloads), `MycelialMob.{registerStandardAmbientGoals,registerStandardPlayerTargets}` (metas base de ambulación/objetivos), `MycelialBossMob.{getIdleTasks,assignBossPartIds}`, `AbstractSymbiontCasteGoal` y `ColonyGoalSupport` (`entity/ai/colony/`) y `HiveBrainFactory.createDefaultFlyingNavigation`.
  - `HiveAiBlackboard` es zero-allocation y expone `HiveDoctrine`, `influenceTrauma01`, `MobEpisodicMemory` y cooldowns persistentes en cadencia adaptativa (`4`/`10`/`20` ticks con despertar al adquirir objetivo o señal).
  - En `MycelialMob`, `HiveTacticalTree` ordena `DesyncLeaf` > `FRENZY_CHARGE` > `PHALANX_GUARD`.
- **`HiveSteeringEngine` & `HiveContextSteering` (`entity/ai/brain/steering/`) + `HiveSwarmCoordinator`:**
  - Steering nativo zero-alloc (cero `gdxAI`): `Separation`, `Cohesion`, `Alignment`, `Arrive`, `Pursuit`, `Evade`, repulsión de Pilón y `computeAttackSlotPosition` en anillo angular (`computeTacticalArriveSteering`), más **`HiveContextSteering`** (mapa de interés/peligro 2D en `8` direcciones `computeContextDirection2D` usado en `HiveSwarmCoordinator.computeContextApproachVector`, y `computeContextDirection3D` con evitación de altitud en `PurifierDroneEntity` y `SporeGliderEntity`).
  - Usa `MycelialFastNoise.organicFlow2D` / `foragingAffinity` (`ThreadLocal<FastNoiseLite>`, `OpenSimplex2` + `FBm`, MIT) para aproximación orgánica y dispersión de patrulla.
- **`HiveUtilityEvaluator` (`entity/ai/HiveUtilityEvaluator.java`):**
  - Puntuaciones `[0.0, 1.0]` con curvas `responseSigmoid`, `responseExponential`, `compensate(rawProduct, factorCount)` (preserva `0.0F` como veto duro), `applyHysteresis(rawScore, isCurrent, bonus)` (inercia solo si `rawScore > 0`) e `inverseLerp01`.
  - `evaluateChargeUtility`, `evaluateKiteUtility` y `evaluateRegroupUtility` leen `HiveInfluenceMap` en $O(1)$ (`threat`, `pheromone`, `1 - control`), más `combatXpChargeBonus`, `stimulusKiteOffset` y `stimulusRegroupBonus`.
- **`HiveInfluenceMap`:** rejilla gruesa ($16 \times 16$) por instancia de `ServerLevel` con canales `control`, `threat`, `trauma` y `pheromone` en `[0.0, 1.0]`, difusión cardinal `0.35F` y poda automática (`stepDecay`).

---

## 5. Arbitraje GoalSelector / HiveBrain en Unidades Clave

- **`SynapseWeaverEntity` (`WeaverSupportBehaviour` / `WeaverSupportGoal`):**
  - Registra posición de aliado cercano; el goal inicia a `> 8m` y continúa hasta `6m`, verificando un aliado vivo y no rival cerca de la posición memorizada.
  - Cede navegación a `EvasiveStrafeGoal` cuando `PROJECTILE_DEFLECT` está activo y un objetivo apunta con arco/ballesta a `<= 20m`, y se detiene ante amenaza a `<= 4m`.
- **`AcidSpitterEntity` (`AcidSpitterCombatBehaviour`):**
  - Sin objetivo, usa `evaluateRegroupUtility` hacia un nodo válido cuando supera `0.65`, tras atender orden vigente y señuelos activos (`getNearestActiveDecoy`).
  - Retirada táctica con navegación directa (`findRetreatDestination`) y respaldo `LandRandomPos`.
  - `AcidSpitProjectile`: daño mágico, Debilidad y Veneno contra cepas rivales sin infectar otros `MycelialMob`; atasca torretas y drones (`TURRET_CORROSIVE_JAM_TICKS` / `DRONE_PARASITIC_JAM_TICKS`).
- **`MycelialStalkerEntity` (`StalkerFlankBehaviour` / `SwarmFlankGoal`):**
  - Calcula `STALKER_FLANK_POS` solo con `FLANK_PERIMETER` vigente y lo borra en `tick()`/`stop()` al perder objetivo, cambiar orden o sufrir `DESYNC`. `SwarmFlankGoal` exige objetivo atacable para iniciar/continuar y conserva salto y ataque.
- **`HiveRegroupGoal`:** acepta `RALLY_NODE` con nodo enemigo cargado y válido; detiene ruta si la orden o el nodo dejan de ser válidos.
