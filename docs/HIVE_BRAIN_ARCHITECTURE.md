# `HiveBrain` Native AI Architecture (`com.alex.mycelialmind.entity.ai.brain`)

Mycelial Mind runs its creature, boss, and ally AI on a self-contained, clean-room `HiveBrain` engine built purely on public Minecraft/NeoForge 1.21.1 `Brain`, `BehaviorControl`, and `Sensor` APIs, with **zero external AI/brain-library dependencies** (no SmartBrainLib, no gdxAI), **zero Access Transformers**, and **zero Mixins**.

## Package Layout

```text
com.alex.mycelialmind.entity.ai.brain
├── core/
│   ├── HiveBrain.java               # First-class coordinator: cortex, planner, synapses, profiles, modules, arbiter, traces & governor timing
│   ├── HiveBrainOwner.java          # Primary entity contract (getHiveBrain/setHiveBrain, replaceVanillaBrain, profiles, modules, LOD + Governor)
│   ├── HiveBrainGovernor.java         # Per-ServerLevel adaptive CPU tick budget & dynamic LOD pressure scaling (JUnit)
│   ├── HiveBrainProfile.java        # Executable behavioral profiles (priorities, schedule, sensors, LOD multiplier & task-group swap)
│   ├── HiveBrainModule.java         # Pluggable per-tick cognitive modules (tactical_btree, cortex_htn_planner) unified under pause & LOD
│   ├── HiveSensoryCortex.java        # Bounded multimodal belief buffer (VISUAL, ACOUSTIC, TELEPATHIC, OLFACTORY) + velocity prediction (JUnit)
│   ├── HiveSynapticWeights.java      # Hebbian weights (FLANK, PRESSURE, KITING, SHELTER, SIEGE), NBT persistence & interceptable inheritance (JUnit)
│   ├── HiveTacticalPlanner.java      # Zero-alloc HTN-lite multi-step tactical planner & signal-driven replanning (JUnit)
│   ├── HiveResourceChannel.java     # Motor/cognitive resource lock channels (MOVE, LOOK, COMBAT, ABILITY, TERRAFORM)
│   ├── HiveResourceArbiter.java     # Zero-alloc priority preemption arbiter across concurrent HiveBehaviour tasks (JUnit)
│   ├── HiveBrainTrace.java          # 16-entry ring-buffer (ACTIVITY, PROFILE, SIGNAL, INTERRUPT, CHANNEL_PREEMPT, MODULE, PLAN, SYNAPSE, PAUSE)
│   ├── HiveBrainSignal.java         # Immutable reactive interrupt record (10 types incl. SYNAPTIC_INHERITANCE & SENSORY_CONTACT)
│   ├── HiveBrainKey.java            # Type-safe keys with ephemeral and persistent NBT factories (zero registry deps)
│   ├── HiveBrainBlackboard.java     # Per-entity typed storage, TTL expiration, unified named cooldowns & NBT serialization
│   ├── HiveBrainSnapshot.java       # Immutable live telemetry snapshot (activity, profile, signals, modules, channels, plan, sens, syn, CPU, trace)
│   ├── HiveHtnWorldState.java       # Shallow copy world-state map + archetype/bandwidth/fracture/colony/chimera keys (JUnit)
│   ├── HiveHtnTask.java             # Sealed Primitive/Method/Compound/HiveHtnDomain model + SyncKind barriers & overlay()
│   ├── HiveHtnDomains.java          # Domain catalog (BASE_HOSTILE + 9 archetype overlays + COLONY_SYMBIONT + CHIMERA) (JUnit)
│   ├── HiveHtnScorer.java           # Utility/cost + learned method/synaptic weight + campaign/role/trauma scorer (JUnit)
│   ├── HiveHtnMethodWeights.java    # Per-entity bounded [0.35..2.00] method weights persisted & inherited (JUnit)
│   ├── HiveHtnPlanCache.java        # Bounded 256-entry LRU cache on discretized state signatures (JUnit)
│   ├── HiveHtnBudget.java           # Per-ServerLevel TPS replan budget (MAX_PLANS_PER_TICK=6) & telemetry (JUnit)
│   ├── HiveHtnPlanState.java        # Serializable HtnPlanState (root, queue, trace, score, barrier, repair counters) (JUnit)
│   ├── HiveSquadBarrier.java        # Pure squad rendezvous barrier released on quorum/timeout, shattered on fracture (JUnit)
│   ├── HiveHtnContextProvider.java  # Entity-agnostic context bridge for HiveHtnPlanModule
│   ├── HiveHtnPlanModule.java       # Shared % 10 module with cache/budget/NBT restore + invalidation helper
│   ├── HiveHtnGate.java             # Stale-safe (>100t) legacy Goal synchronization gate
│   ├── HiveHtnPlanner.java          # Recursive + scored planScored() (bw-tiered) + suffix repair() + signal gating (JUnit)
│   ├── HiveHtnExecutorBehaviour.java # Real Fight executor with 5t stillValid, SyncKind.BARRIER waits & suffix repair
│   ├── HiveSquadBlackboard.java     # Per-ServerLevel squad clustering (VANGUARD/FLANKER/RANGED_SUPPORT/BREACHER), sensor sharing & Quorum Counterplay (JUnit)
│   ├── HiveDeferredPathfinder.java  # Geometry-first candidate prefilter + 10-tick cooldown navigation throttling for TPS preservation (JUnit)
│   ├── HiveBrainFactory.java        # Class-keyed memory caching + ThreadLocal spec handoff (single compilation)
│   ├── HiveBrainRuntime.java        # Backwards-compatible HiveBrain subclass returned by initializeBrain
│   ├── HiveBrainSchedule.java       # Clean-room day-tick windows, predicate rules & callbacks
│   ├── HiveBrainScheduler.java      # Pure deterministic scheduling, phasing, LOD wake windows, hysteresis utility & weights (JUnit)
│   ├── HiveBrainUtils.java          # Null-safe memory & target helpers over Brain<?>
│   ├── BrainActivityGroup.java      # Activity task group builder (CORE, IDLE, FIGHT, custom)
│   ├── HiveBehaviour.java           # BehaviorControl<E> base with fluent conditions, cooldowns, timeouts
│   ├── GroupBehaviour.java          # Composite base collecting child memories automatically
│   ├── FirstApplicableBehaviour.java
│   ├── OneRandomBehaviour.java
│   ├── AllApplicableBehaviours.java # Optional reEvaluateStoppedChildren(true) reactive mode
│   ├── UtilitySelectorBehaviour.java # Dynamic utility scorer (getUtility / LevelUtilityScorer) with +0.15F inertia & % 10 amortized slicing
│   ├── SequentialBehaviour.java
│   ├── DelayedBehaviour.java
│   └── CustomBehaviour.java
├── btree/
│   ├── HiveBehaviorTree.java        # Clean-room tactical BehaviorTree (zero external AI libs)
│   ├── HiveBtComposite.java
│   ├── HiveBtTask.java              # Base node with guards, start/end, cancel, reset
│   ├── HiveBtLeafTask.java
│   ├── HiveBtDynamicGuardSelector.java
│   ├── HiveBtSelector.java
│   ├── HiveBtSequence.java
│   └── HiveBtStatus.java
├── steering/
│   ├── HiveSteeringEngine.java      # Zero-alloc 2D XZ steering (Separation, Cohesion, Alignment, Arrive, Pursuit, Evade, Pylon repulsion, attack slots)
│   └── HiveContextSteering.java     # 8-direction XZ interest/danger map solver + 3D altitude-aware context steering (JUnit)
├── sensor/
│   ├── HiveSensor.java              # Sensor<E> base with per-instance scan rate & post-scan callback
│   ├── PredicateSensor.java
│   ├── NearbyLivingEntitySensor.java
│   ├── HurtBySensor.java
│   ├── NearbyPlayersSensor.java
│   ├── UnreachableTargetSensor.java
│   └── IncomingProjectilesSensor.java  # Tracks incoming airborne projectiles -> INCOMING_PROJECTILE_POS
├── behaviour/
│   ├── LookAtTarget.java
│   ├── MoveToWalkTarget.java
│   ├── TargetOrRetaliate.java
│   ├── SetPlayerLookTarget.java
│   ├── SetRandomLookTarget.java
│   ├── SetRandomWalkTarget.java
│   ├── Idle.java
│   ├── InvalidateAttackTarget.java
│   ├── SetWalkTargetToAttackTarget.java
│   ├── AnimatableMeleeAttack.java
│   ├── ReactToUnreachableTarget.java   # Clears stalled navigation + runs custom reaction after window
│   ├── StrafeTarget.java               # Orbital MoveControl strafing at target spacing
│   ├── AvoidEntity.java                # Evades close threats via DefaultRandomPos + LOS fallback
│   └── FleeTarget.java                 # Retreats from HURT_BY_ENTITY / ATTACK_TARGET
└── hive/
    ├── HiveBrainBridge.java         # Typed Hive memory accessors, XP promotion, sidestep/sync presets
    ├── HiveMindSensor.java          # Syncs HiveMindSavedData, HiveBlackboard, PurificationZoneTracker
    ├── HiveNodeRegenBehaviour.java
    ├── HiveHotspotPatrolBehaviour.java
    ├── AcidSpitterCombatBehaviour.java
    ├── StalkerFlankBehaviour.java
    └── WeaverSupportBehaviour.java
```

## Registered Brain Memories & Sensors (`ModMemoryTypes`)

- **`11` `MemoryModuleType` entries:** `SHARED_TARGET_POS`, `HIVE_ALERT_LEVEL`, `NEAREST_NODE_POS`, `STALKER_FLANK_POS`, `WEAVER_SUPPORT_POS`, `NEAREST_PYLON_POS`, `HIVE_ORDER`, `MOB_COMBAT_XP`, `LAST_ATTACK_STIMULUS`, `NEARBY_ALLY_COUNT`, and `INCOMING_PROJECTILE_POS` (plus standard vanilla combat/navigation/entity memories pre-registered in `HiveBrainFactory`).
- **`SensorType`:** `HIVE_MIND_SENSOR`.
- **Default Presets (`HiveBrainBridge`):**
  - `createDefaultHiveSensors()`: `NearbyLivingEntitySensor`, `NearbyPlayersSensor`, `HurtBySensor`, `UnreachableTargetSensor`, `HiveMindSensor`.
  - `createDefaultHiveSensorsWithProjectiles()`: adds `IncomingProjectilesSensor`.
  - `createFightTasks(int attackDelayTicks)`: `InvalidateAttackTarget`, `ReactToUnreachableTarget(60L)`, `SetWalkTargetToAttackTarget`, `AnimatableMeleeAttack`.

## Integrated Entities, Bosses & Allies (`HiveBrainOwner`)

| Entity Class | Sensors | Core / Idle / Fight & Additional Activities | Coexistence Model |
|---|---|---|---|
| `MycelialMob` (default) | `createDefaultHiveSensors()` | `LookAtTarget`, `MoveToWalkTarget`, `TargetOrRetaliate`, `OneRandomBehaviour` (`HiveNodeRegen`, `HiveHotspotPatrol`, `SetRandomWalkTarget`, `Idle`), `ReactToUnreachableTarget` | Coexists with subclass `GoalSelector` |
| `AcidSpitterEntity` | + `NearbyPlayersSensor`, `UnreachableTargetSensor`, `IncomingProjectilesSensor` | `AcidSpitterCombatBehaviour` + `AllApplicableBehaviours` (`.reEvaluateStoppedChildren(true)`); `FIGHT`: `ReactToUnreachableTarget` | Brain owns target & combat nav; `FloatGoal`/`TacticalTerraformingGoal` remain in `GoalSelector` |
| `MycelialStalkerEntity` | `createDefaultHiveSensorsWithProjectiles()` | `StalkerFlankBehaviour`, `FirstApplicableBehaviour` (low-HP `FleeTarget` / projectile sidestep), `MoveToWalkTarget`; `FIGHT`: `ReactToUnreachableTarget` | Coexists with leap/ambush/flank Goals |
| `SynapseWeaverEntity` | `createDefaultHiveSensorsWithProjectiles()` | `WeaverSupportBehaviour`, `UtilitySelectorBehaviour` (`projectileSidestep` vs `AvoidEntity` with hysteresis), reactive `AllApplicableBehaviours` idle regen+look; `FIGHT`: `ReactToUnreachableTarget` | Yields gracefully to `WeaverSupportGoal` when safe |
| `ChitinBruteEntity` | Inherits default + unreachable | `FIGHT`: `ReactToUnreachableTarget` (speed surge) + `SequentialBehaviour` (look+press) + melee; `Activity.INVESTIGATE`: `HiveHotspotPatrolBehaviour` when `HIVE_ALERT_LEVEL >= 0.4` | Coexists with `BruteChargeGoal`/`TacticalTerraformingGoal` |
| `BurrowerEntity` | Inherits default + unreachable | `FIGHT`: `ReactToUnreachableTarget` (30t ambush speed burst/particles) + `DelayedBehaviour` tunnel tremor + melee | Coexists with tunneling & flanking Goals |
| `PyroShroomEntity` | `createDefaultHiveSensorsWithProjectiles()` | `FIGHT`: `FirstApplicableBehaviour` (`AvoidEntity` when defused/weakened, `SequentialBehaviour` thermal telegraph `DelayedBehaviour`+advance) | Coexists with fuse detonation logic |
| `ColonyWardenEntity` | Inherits default + unreachable | `FIGHT`: `ReactToUnreachableTarget` (rallying bellow + ally speed pulse); `Activity.INVESTIGATE`: `AllApplicableBehaviours` (`SetPlayerLookTarget` + `HiveNodeRegenBehaviour`) | Coexists with aura & shockwave Goals |
| `SynapticMimicEntity` | `createDefaultHiveSensorsWithProjectiles()` | `UtilitySelectorBehaviour`: shocked unmasked `FleeTarget`, `StrafeTarget` (`SPORE_MARKSMAN`), covert `DelayedBehaviour` observation (disguised) | Coexists with Mimic stance/sabotage AI |
| `SporeBehemothEntity` | `createDefaultHiveSensorsWithProjectiles()` | Additive non-hijacking: boss target sync, `LookAtTarget`, projectile awareness; `FIGHT`: `InvalidateAttackTarget`, `ReactToUnreachableTarget` roar; `Activity.INVESTIGATE` hotspot orientation | Preserves `BossStateGatedMeleeGoal` & carapace phases |
| `HiveCoreBossEntity` | `createDefaultHiveSensorsWithProjectiles()` | Additive non-hijacking: boss target sync, `AllApplicableBehaviours` (`LookAtTarget` + projectile `HiveBlackboard` alert); empty `FIGHT` | Preserves Phase 2 Sentinel anchors & state machine |
| `ApexMatriarchEntity` | `createDefaultHiveSensorsWithProjectiles()` | Additive non-hijacking: boss target sync, multi-player awareness + projectile flare; `FIGHT`: `ReactToUnreachableTarget` + `DelayedBehaviour` psychic pulse | Preserves 3-phase boss state machine |
| `MycelialChimeraEntity` | `NearbyLivingEntitySensor`, `NearbyPlayersSensor`, `HurtBySensor`, `IncomingProjectilesSensor` | Projectile sidestep (when unmounted & not `WAIT`); `Activity.REST` when `CommandMode == WAIT` (`MemoryModuleType.HOME`) | Preserves `CommandMode` (`FOLLOW`/`PATROL`/`WAIT`) & riding; LOD + NBT |
| `ColonySymbiontEntity` | `NearbyLivingEntitySensor`, `NearbyPlayersSensor`, `HurtBySensor`, `UnreachableTargetSensor` | `LookAtTarget` + `ReactToUnreachableTarget` (clears stalled paths); `Activity.PANIC` (`HURT_BY_ENTITY` -> `FleeTarget` for non-`SENTINEL` castes when active) | Preserves all 5 Sovereign Colony caste Goals; LOD + NBT |
| `PurifierDroneEntity` | `NearbyLivingEntitySensor`, `NearbyPlayersSensor`, `HurtBySensor`, `IncomingProjectilesSensor` | `LookAtTarget`, hover evade/sidestep & jam awareness | Preserves drone patrol/purification Goals & NBT |
| `SporeGliderEntity` | `IncomingProjectilesSensor`, `NearbyPlayersSensor`, `HurtBySensor` | `LookAtTarget`, evade & ambient gliding | Preserves `FlyingMoveControl`, home anchor & moss pollination |
| `RootKeeperEntity` | Inherits `MycelialMob` default | Inherits `MycelialMob` reactive signals, LOD & NBT | Dynamic range & pylon weakening via `SinkholeEcosystemEngine` |

## Lifecycle & Zero-AT Design (`HiveBrain 4.0 / 4.5`)

1. **Construction & Primary Contract (`HiveBrainOwner` & `HiveBrainFactory`):**
   - `HiveBrainOwner<T>` defines `getHiveBrain()` / `setHiveBrain(@Nullable HiveBrain<T>)` as the primary abstract contract across all 5 root entity classes (`MycelialMob`, `MycelialChimeraEntity`, `ColonySymbiontEntity`, `PurifierDroneEntity`, `SporeGliderEntity`, covering `20/20` AI entities), while default `getHiveBrainRuntime()` / `setHiveBrainRuntime(...)` bridge cleanly. Each root entity also implements `replaceVanillaBrain` (`LivingEntity.brain` is `protected`) so profiles can rebuild vanilla `Brain` instances without ATs/Mixins while preserving memories (`ExpirableValue`).
   - `brainProvider()` delegates to `HiveBrainFactory.createProvider(this)`, collecting every `MemoryModuleType<?>` declared by `getSensors()`, default `BrainActivityGroup`s, and `getBrainProfiles()` task overrides, caching them per `Class<?>`.
   - `makeBrain(Dynamic<?>)` binds `this.hiveBrain = HiveBrainFactory.initializeBrain(this, brain)`, registering `getBrainSchedule()`, `getBrainProfiles()`, and `getBrainModules()`.
2. **Tick, Adaptive LOD & CPU Governor, Profiles, Modules & Channel Arbitration (`HiveBrain.tick`):**
   - Applies pending NBT-restored profile if needed, checks `isPaused()` and `shouldTickBrain` (`evaluateStandardLod` + `HiveBrainGovernor.shouldAllowTick` + profile `lodIntervalMultiplier`), measures tick duration into `HiveBrainGovernor.recordTick` (cleaned on `LevelEvent.Unload`), then invokes `onBrainTickStart`.
   - Drains up to `16` queued `HiveBrainSignal`s, decays `HiveSensoryCortex` every `10` ticks, prunes expired `HiveBrainBlackboard` entries every `40` ticks, applies `HiveSynapticWeights.applyHomeostaticDecay` every `200` ticks, ticks enabled `HiveSensor`s, and steps enabled `HiveBrainModule`s (`tactical_btree` and `cortex_htn_planner` on `MycelialMob`).
   - `HiveBehaviour` instances declaring `requireChannels(...)` + `channelPriority(...)` arbitrate exclusive ownership via `HiveResourceArbiter` (preempting lower-priority holders cleanly), while `.interruptOnSignal(...)` immediately stops matching `RUNNING` behaviours when matching signals arrive.
   - `HiveBrainProfile` dynamically swaps priorities, schedule, sensor toggles, LOD cadence, and vanilla `Brain` task groups across `MycelialMob` (`default`/`frenzy`/`desync`), `MycelialBossMob` (`default`/`phase_2`/`phase_3`/`staggered`), and `MycelialChimeraEntity` (`follow`/`patrol`/`wait`).
3. **Sensory Cortex, HTN Planner, Synaptic Inheritance Counterplay & Telemetry:**
   - **Sensory Cortex & HTN Planning (`HiveSensoryCortex`, `HiveTacticalPlanner`):** `MycelialMob` (`cortex_htn_planner` module), `MycelialChimeraEntity`, `ColonySymbiontEntity`, `PurifierDroneEntity`, and `SporeGliderEntity` feed multimodal sensory beliefs (`VISUAL`, `ACOUSTIC`, `TELEPATHIC`, `OLFACTORY`) with velocity prediction; non-boss `MycelialMob`s investigate predicted contacts instead of instant forgetting and select coherent multi-step plans (`SENSORY_SEARCH`, `PINCER_CONVERGENCE`, `BASTION_BREACH`, `TACTICAL_REGROUP`, `PRESSURE_ASSAULT`). Bosses run additive Cortex awareness without touching `BossStateGatedMeleeGoal`/phases.
   - **Interceptable Synaptic Neuroplasticity (`HiveSynapticWeights`, `DamageTelemetryTracker`):** Successful/failed plans reinforce or penalize tactical weights persisted under `"SynapticWeights"`. On non-boss death, `SYNAPTIC_INHERITANCE` transfers blended weights and `SYNAPSE_SPARK` particles to up to `4` nearby same-strain allies (`<= 14m`), **blocked** diegetically by `DESYNC` or active `PurificationPylon` (`PURIFIER_CROSS`/`DESYNC_FRAGMENT`) and **corrupted** while `FalseEngram` deception is active.
   - **2D/3D Context Steering (`HiveContextSteering`):** Drives obstacle/pylon-aware ground approach (`HiveSwarmCoordinator.computeContextApproachVector`) and 3D hazard-clearance flight in `PurifierDroneEntity` and `SporeGliderEntity`.
   - **Signals, Traces & Controls:** `10` `SignalType`s, `16`-entry `HiveBrainTrace` (`9` `EventKind`s), `HiveBrainSnapshot` (`plan`, `sens`, `syn`, `lastTickMicros`), `/mycelial ai [radius|trace|profile|pause|signal|cortex|plan|htn|perf|squad]`, `/mycelial mind [status|predict|campaign]` and `[HiveBrain]` / `[HiveMind]` telemetry in `BioScannerItem` (incl. active HTN root & barrier state).
   - **Three-Layer `HiveBrain 4.5` Execution (`Utility` + `HTN 2.0` + `Squad` + `DeferredPathfinder`):**
     1. **Individual Utility (`HiveBehaviour.getUtility`, `UtilitySelectorBehaviour`):** `+0.15F` default inertia (`RECOMMENDED_INERTIA_BONUS`) prevents thrashing; `.amortized()` / `.evalIntervalTicks(10)` spreads continuous preemption across `(abs(id) + gameTime) % 10 == 0`.
     2. **Strategic Recursive HTN 2.0 (`HiveHtnDomains`, `HiveHtnScorer`, `HiveHtnPlanner`, `HiveHtnPlanModule`, `HiveHtnExecutorBehaviour`, `HiveHtnBehaviours`):** Archetype overlays (`10` non-boss hostile domains incl. `ID_RAPTOR` for `SporeRaptorEntity`) + `COLONY_SYMBIONT` (gated via `HiveHtnGate` with `>100t` stale legacy fallback) + `CHIMERA` (subordinate to `CommandMode`, `WAIT` disables and switches invalidate immediately). Evaluates utility/cost + learned `HiveHtnMethodWeights`, tiers search depth/breadth by `HiveCognitiveBandwidth`, caches `256` discretized signatures (`HiveHtnPlanCache` incl. `habitProfileMask`), caps per-level replans at `6/tick` (`HiveHtnBudget`), executes real `WALK_TARGET`/`ATTACK_TARGET` behaviours (`HiveHtnBehaviours`), and performs suffix `repair()` when `SyncKind.BARRIER` shatters.
     3. **Collective Squad Blackboard & Quorum Counterplay (`HiveSquadBlackboard`, `HiveSquadBarrier`, `HiveDeferredPathfinder`):** Dynamic `SquadTacticalRole` (`VANGUARD`, `FLANKER`, `RANGED_SUPPORT`, `BREACHER`) with continuous `SquadHabitDirective` role-quota shifting, zero-raytrace target sharing in `HiveMindSensor`, geometry-first throttled navigation in `SwarmFlankGoal`/`TacticalShelterGoal` (reading active HTN primitive as non-blocking bias), plus **Disruptable Mycelial Quorum** (`DESYNC`/anchor death triggers `triggerQuorumFracture`, breaking squad `HiveSquadBarrier`s and forcing `solo_*` fallbacks; `MycorrhizalAcousticTracker` decoys & `FalseEngramInjectorItem` poison the squad target).
   - **Macro-Cognitive Layer (`HiveMind 5.0` <-> `HiveBrain 4.5` Bidirectional Loop):** `HivePredictiveCortex` (variable-order Markov over `StimulusType`: `5x5` 1st-order + `25x5` 2nd-order `prev2->prev1->next` within `200t` combo window, salience-scaled reinforcement, `8t` passive DoT debounce, strict separation from `recordConsolidatedStimulus` so `30s` volatile buffers never inject phantom transitions, gated by `HiveCognitiveBandwidth >= 0.85F`, `0.80F`/`1.28F` order-2 multipliers, `FalseEngram` poisoning, and `16m` **Cascading Cognitive Shock**), `HiveCognitiveBandwidth` (`FRAGMENTED`/`REACTIVE`/`PREDICTIVE` from `JGraphT` `SynapticNetworkTopology` with `clusters > 1` island penalty and **Synaptic Lobotomy** counterplay when severing/grafting `criticalNodes`), `7` `PlayerHabit`s (incl. `SHIELD_TURTLE`, `AERIAL_KITER` -> `SporeRaptorEntity` with Mycelial Ballast / Shield Parry `40t` stun / Pylon repulsion / Desync disruption, and `TRAP_ENGINEER`), `HiveHabitProfile` (continuous `0.0F..1.0F` multi-habit intensity from scores `30.0..200.0`), `BossCombatArchitectureEngine` + `MycelialBossMob` (7-habit mapping, live predictive priority, combo cancellation & `+35%` recovery under shock), and `HiveCampaignDirector` (`PROBE_FEINT`, `PINCER_ASSAULT`, `PYLON_ATTRITION`, `SYNAPTIC_CONSOLIDATION`, multi-habit `computeBaseFit`, persistent `HtnFeedbackAccepted`). Top-down `HiveBlackboard.PredictiveSnapshot` feeds `HiveHtnWorldState`, `HiveHtnPlanCache`, `HiveHtnScorer`, `HiveSquadBlackboard`, and `HiveSquadComposer` (multi-habit wave injection + deployment synaptic/HTN priming, inverted under `FalseEngram`); bottom-up `HiveHtnExecutorBehaviour.OutcomeFeedback` feeds throttled micro-outcomes (`recordHtnFieldFeedback`, `40t` cooldown) back to `HiveCampaignDirector`.
