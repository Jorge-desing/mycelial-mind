package com.alex.mycelialmind.block.entity;

import com.alex.mycelialmind.block.MycelialNodeBlock;
import com.alex.mycelialmind.config.MycelialConfig;
import com.alex.mycelialmind.entity.MycelialMob;
import com.alex.mycelialmind.entity.MycelialSpawnUtil;
import com.alex.mycelialmind.entity.SporeArchitectEntity;
import com.alex.mycelialmind.hive.EvolutionRank;
import com.alex.mycelialmind.hive.HiveMindSavedData;
import com.alex.mycelialmind.hive.HiveSquadComposer;
import com.alex.mycelialmind.hive.HiveStrain;
import com.alex.mycelialmind.hive.PlayerHabit;
import com.alex.mycelialmind.hive.StimulusType;
import com.alex.mycelialmind.registry.ModBlockEntities;
import com.alex.mycelialmind.registry.ModBlocks;
import com.alex.mycelialmind.registry.ModDataMaps;
import com.alex.mycelialmind.registry.ModEntities;
import com.alex.mycelialmind.registry.ModItems;
import com.alex.mycelialmind.registry.ModParticles;
import com.alex.mycelialmind.registry.ModSounds;
import com.alex.mycelialmind.world.PurificationZoneTracker;
import com.alex.mycelialmind.world.SynapticNodeType;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Shared BlockEntity for Relay, Incubator, and Sentinel Synaptic Nodes.
 * Renders network link particles, dispatches tactical squads, and projects sentinel auras.
 */
public class SynapticNodeBlockEntity extends BlockEntity {
    private static final String TAG_OUTBREAK_ORIGIN = "OutbreakOrigin";
    private static final String TAG_ALERT_TICKS = "AlertTicks";
    private static final String TAG_BIOMASS = "BiomassCharge";
    private static final String TAG_STABILITY = "SymbioticStability";
    private static final String TAG_SCHISM_STRAIN = "SchismStrain";
    private static final String TAG_SCHISM_TICKS = "SchismTicks";
    private static final String TAG_VOLATILE_STIM = "VolatileStimuli";
    private static final String TAG_VOLATILE_HABIT = "VolatileHabits";
    private static final String TAG_BUFFER_AGE = "BufferAgeTicks";
    private static final String TAG_BOSS_ANCHOR_OWNER = "BossAnchorOwner";
    private static final String TAG_EDAPHIC_FRONTIER = "EdaphicFrontier";
    private static final String TAG_EDAPHIC_NUTRIENTS = "EdaphicNutrients";
    public static final int MAX_EDAPHIC_FRONTIER = 64;
    public static final int BUFFER_CONSOLIDATION_TICKS = 600; // 30s

    private boolean outbreakOrigin;
    private final ArrayDeque<BlockPos> edaphicFrontier = new ArrayDeque<>();
    private final LongOpenHashSet edaphicFrontierSet = new LongOpenHashSet();
    private float edaphicNutrientPool = 0.0F;
    private int alertTicksRemaining = 0;
    private int biomassCharge = 0;
    private int symbioticStability = 100;
    private int schismStrainId = 0;
    private int schismTicksRemaining = 0;
    private int bufferAgeTicks = 0;
    private UUID bossAnchorOwner;
    private int tickCounter = 0;
    private final EnumMap<StimulusType, Double> volatileStimuli = new EnumMap<>(StimulusType.class);
    private final EnumMap<PlayerHabit, Double> volatileHabits = new EnumMap<>(PlayerHabit.class);

    public SynapticNodeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SYNAPTIC_NODE.get(), pos, state);
    }

    public void markOutbreakOrigin() {
        this.outbreakOrigin = true;
        setChanged();
    }

    public boolean isOutbreakOrigin() {
        return this.outbreakOrigin;
    }

    public int getEdaphicFrontierSize() {
        return this.edaphicFrontier.size();
    }

    public float getEdaphicNutrientPool() {
        return this.edaphicNutrientPool;
    }

    public void enqueueEdaphicFrontier(BlockPos pos) {
        if (pos == null) {
            return;
        }
        long key = pos.asLong();
        if (this.edaphicFrontierSet.contains(key)) {
            return;
        }
        while (this.edaphicFrontier.size() >= MAX_EDAPHIC_FRONTIER) {
            BlockPos evicted = this.edaphicFrontier.pollFirst();
            if (evicted != null) {
                this.edaphicFrontierSet.remove(evicted.asLong());
            }
        }
        BlockPos immutable = pos.immutable();
        this.edaphicFrontier.addLast(immutable);
        this.edaphicFrontierSet.add(key);
        setChanged();
    }

    public BlockPos pollEdaphicFrontier() {
        BlockPos next = this.edaphicFrontier.pollFirst();
        if (next != null) {
            this.edaphicFrontierSet.remove(next.asLong());
            setChanged();
        }
        return next;
    }

    public void addEdaphicNutrients(float amount) {
        if (amount <= 0.0F || Float.isNaN(amount)) {
            return;
        }
        this.edaphicNutrientPool += amount;
        int whole = (int) Math.floor(this.edaphicNutrientPool);
        if (whole >= 1) {
            this.edaphicNutrientPool -= whole;
            addBiomassCharge(whole);
        }
        setChanged();
    }

    public SynapticNodeType getNodeType() {
        return getBlockState().getBlock() instanceof MycelialNodeBlock node ? node.nodeType() : SynapticNodeType.RELAY;
    }

    public int getSymbioticStability() {
        return symbioticStability;
    }

    public void setSymbioticStability(int stability) {
        this.symbioticStability = Math.max(0, Math.min(100, stability));
        setChanged();
        if (this.level instanceof ServerLevel serverLevel) {
            serverLevel.updateNeighbourForOutputSignal(
                    this.worldPosition, getBlockState().getBlock());
        }
    }

    public static int resolveSymbioticStabilityRestore(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        ModDataMaps.SymbioticNutrientData nutrient = stack.getItemHolder().getData(ModDataMaps.SYMBIOTIC_NUTRIENT);
        if (nutrient != null) {
            return nutrient.stabilityRestore();
        }
        return stack.is(ModItems.MYCELIAL_BIOMASS.get()) ? 15 : 0;
    }

    public boolean canRechargeSymbiotic(ItemStack stack) {
        return getNodeType() == SynapticNodeType.SYMBIOTIC
                && resolveSymbioticStabilityRestore(stack) > 0
                && this.symbioticStability < 100;
    }

    public boolean tryRechargeSymbiotic(ItemStack stack, boolean simulate) {
        int restoreAmount = resolveSymbioticStabilityRestore(stack);
        if (getNodeType() != SynapticNodeType.SYMBIOTIC || restoreAmount <= 0 || this.symbioticStability >= 100) {
            return false;
        }
        if (simulate) {
            return true;
        }
        int nextStability = Math.min(100, this.symbioticStability + restoreAmount);
        setSymbioticStability(nextStability);
        if (this.level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(
                    ModParticles.PURIFIER_CROSS.get(),
                    worldPosition.getX() + 0.5,
                    worldPosition.getY() + 0.9,
                    worldPosition.getZ() + 0.5,
                    4,
                    0.35,
                    0.35,
                    0.35,
                    0.04);
            serverLevel.sendParticles(
                    ModParticles.BIO_LUME.get(),
                    worldPosition.getX() + 0.5,
                    worldPosition.getY() + 0.9,
                    worldPosition.getZ() + 0.5,
                    6,
                    0.35,
                    0.35,
                    0.35,
                    0.02);
            serverLevel.playSound(
                    null, worldPosition, ModSounds.SYMBIOTIC_NODE_CHARGE.get(), SoundSource.BLOCKS, 0.85F, 1.15F);
        }
        return true;
    }

    public void triggerAlert(int ticks) {
        this.alertTicksRemaining = Math.max(this.alertTicksRemaining, ticks);
        setChanged();
    }

    public boolean isAlerted() {
        return alertTicksRemaining > 0;
    }

    public void markBossAnchor(UUID owner) {
        if (owner == null) {
            return;
        }
        this.bossAnchorOwner = owner;
        setChanged();
    }

    public boolean isBossAnchorFor(UUID owner) {
        return owner != null && owner.equals(bossAnchorOwner);
    }

    public HiveStrain getSchismStrain() {
        return HiveStrain.byId(schismStrainId);
    }

    public void induceSchism(HiveStrain strain, int durationTicks) {
        if (strain == null || !strain.isSchismStrain()) {
            return;
        }
        this.schismStrainId = strain.id();
        this.schismTicksRemaining = Math.max(this.schismTicksRemaining, durationTicks);
        setChanged();
        if (this.level instanceof ServerLevel serverLevel) {
            AABB box = new AABB(this.worldPosition).inflate(16.0D);
            List<MycelialMob> mobs = serverLevel.getEntitiesOfClass(
                    MycelialMob.class, box, mob -> mob.isAlive() && !mob.isAlliedEscort() && !mob.isBossMob());
            for (int i = 0; i < mobs.size(); i++) {
                MycelialMob mob = mobs.get(i);
                HiveStrain assigned = i % 3 == 2 ? strain.oppositeSchism() : strain;
                mob.infectWithSchism(assigned, durationTicks);
            }
        }
    }

    public int getBiomassCharge() {
        return biomassCharge;
    }

    public void addBiomassCharge(int delta) {
        this.biomassCharge = Math.max(0, Math.min(100, this.biomassCharge + delta));
        setChanged();
    }

    public void addVolatileStimulus(StimulusType type, double amount) {
        if (amount <= 0.0 || getNodeType() == SynapticNodeType.SYMBIOTIC) {
            return;
        }
        volatileStimuli.merge(type, amount, Double::sum);
        setChanged();
    }

    public void addVolatileHabit(PlayerHabit habit, double amount) {
        if (amount <= 0.0 || getNodeType() == SynapticNodeType.SYMBIOTIC) {
            return;
        }
        volatileHabits.merge(habit, amount, Double::sum);
        setChanged();
    }

    public double getVolatileTotal() {
        double sum = 0.0;
        for (double v : volatileStimuli.values()) {
            sum += v;
        }
        for (double v : volatileHabits.values()) {
            sum += v;
        }
        return sum;
    }

    public boolean consolidateVolatileBuffer(ServerLevel level) {
        if (getVolatileTotal() <= 0.0) {
            bufferAgeTicks = 0;
            return false;
        }
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        long now = level.getGameTime();
        for (Map.Entry<StimulusType, Double> entry : volatileStimuli.entrySet()) {
            if (entry.getValue() > 0.0) {
                hive.recordConsolidatedStimulus(entry.getKey(), entry.getValue(), now);
            }
        }
        for (Map.Entry<PlayerHabit, Double> entry : volatileHabits.entrySet()) {
            if (entry.getValue() > 0.0) {
                hive.recordHabit(entry.getKey(), entry.getValue());
            }
        }
        volatileStimuli.clear();
        volatileHabits.clear();
        bufferAgeTicks = 0;
        setChanged();
        level.sendParticles(
                ModParticles.ENGRAM.get(),
                worldPosition.getX() + 0.5,
                worldPosition.getY() + 1.1,
                worldPosition.getZ() + 0.5,
                10,
                0.3,
                0.4,
                0.3,
                0.04);
        return true;
    }

    public double purgeVolatileBuffer(ServerLevel level, BlockPos pos, boolean dropEngram) {
        double total = getVolatileTotal();
        volatileStimuli.clear();
        volatileHabits.clear();
        bufferAgeTicks = 0;
        setChanged();
        if (dropEngram && total >= 10.0) {
            ItemEntity drop = new ItemEntity(
                    level,
                    pos.getX() + 0.5,
                    pos.getY() + 0.8,
                    pos.getZ() + 0.5,
                    new ItemStack(ModItems.VOLATILE_ENGRAM.get()));
            level.addFreshEntity(drop);
        }
        return total;
    }

    public static boolean canIncubatorOperate(
            ServerLevel level, BlockPos pos, HiveMindSavedData hive, boolean alerted) {
        if (alerted) {
            return true;
        }
        if (MycelialMob.isOverworldSurface(level, pos.above()) && level.isDay()) {
            return hive.getThreatLevel() >= 25.0 || hive.isFungalTideActive(level.getGameTime());
        }
        return true;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SynapticNodeBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        be.tickCounter++;
        tickNodeTimers(be);
        if (be.tickCounter % 20 != 0) {
            return;
        }
        if (be.schismTicksRemaining > 0) {
            tickSchismInfection(serverLevel, pos, be);
        }
        PurificationZoneTracker tracker = PurificationZoneTracker.get(serverLevel);
        SynapticNodeType nodeType = be.getNodeType();
        if (nodeType == SynapticNodeType.SYMBIOTIC) {
            tickSymbioticNode(serverLevel, pos, be, tracker);
            return;
        }
        tryOutbreakSpread(serverLevel, pos, be);
        if (be.getVolatileTotal() > 0.0) {
            tickVolatileBuffer(serverLevel, pos, be);
        }
        if (be.tickCounter % 200 == 0 && !tracker.isProtected(pos)) {
            tryShadowInfiltratorReveal(serverLevel, pos, tracker);
        }
        if (tracker.isProtected(pos)) {
            return;
        }
        List<BlockPos> linked = tracker.getLinkedNodes(pos);
        spawnUnprotectedLinkParticles(serverLevel, pos, linked, be.isAlerted());
        tickHostileNodeBehavior(serverLevel, pos, be, tracker, nodeType, linked);
    }

    private static void tickNodeTimers(SynapticNodeBlockEntity be) {
        if (be.alertTicksRemaining > 0) {
            be.alertTicksRemaining--;
            if (be.alertTicksRemaining % 20 == 0) {
                be.setChanged();
            }
        }
        if (be.schismTicksRemaining > 0) {
            be.schismTicksRemaining--;
            if (be.schismTicksRemaining % 20 == 0) {
                if (be.schismTicksRemaining == 0) {
                    be.schismStrainId = 0;
                }
                be.setChanged();
            }
        }
    }

    private static void tickSchismInfection(ServerLevel serverLevel, BlockPos pos, SynapticNodeBlockEntity be) {
        HiveStrain schism = be.getSchismStrain();
        serverLevel.sendParticles(
                ColorParticleOption.create(ModParticles.HIVE_DUST.get(), schism.argbColor()),
                pos.getX() + 0.5,
                pos.getY() + 1.0,
                pos.getZ() + 0.5,
                8,
                0.45,
                0.45,
                0.45,
                0.02);
        for (MycelialMob mob : serverLevel.getEntitiesOfClass(
                MycelialMob.class,
                new AABB(pos).inflate(12.0D),
                mob -> mob.isAlive() && !mob.isAlliedEscort() && !mob.isBossMob())) {
            if (!mob.isSchismActive()) {
                mob.infectWithSchism(schism, Math.min(200, be.schismTicksRemaining));
            }
        }
    }

    private static void tryOutbreakSpread(ServerLevel serverLevel, BlockPos pos, SynapticNodeBlockEntity be) {
        if (!be.outbreakOrigin
                || be.tickCounter % 100 != 0
                || !MycelialConfig.MYCELIUM_SPREAD_ENABLED.get()
                || serverLevel.random.nextDouble() >= MycelialConfig.MYCELIUM_SPREAD_CHANCE.get()) {
            return;
        }
        BlockPos growth =
                com.alex.mycelialmind.world.OutbreakNaturalGrowth.grow(serverLevel, pos, be, serverLevel.random);
        if (growth != null) {
            com.alex.mycelialmind.world.OutbreakSurfaceEmergence.tryEmerge(
                    serverLevel, pos, growth, serverLevel.random);
        }
    }

    private static void tickVolatileBuffer(ServerLevel serverLevel, BlockPos pos, SynapticNodeBlockEntity be) {
        be.bufferAgeTicks += 20;
        be.setChanged();
        serverLevel.sendParticles(
                ModParticles.SYNAPSE_SPARK.get(),
                pos.getX() + 0.5,
                pos.getY() + 1.05,
                pos.getZ() + 0.5,
                3,
                0.3,
                0.3,
                0.3,
                0.02);
        if (be.bufferAgeTicks >= BUFFER_CONSOLIDATION_TICKS) {
            be.consolidateVolatileBuffer(serverLevel);
        }
    }

    private static void tryShadowInfiltratorReveal(
            ServerLevel serverLevel, BlockPos pos, PurificationZoneTracker tracker) {
        HiveMindSavedData hive = HiveMindSavedData.get(serverLevel);
        if (!hive.hasHabitAdaptation(PlayerHabit.SHADOW_INFILTRATOR)) {
            return;
        }
        AABB revealBox = new AABB(pos).inflate(12.0D);
        for (Player p : serverLevel.getEntitiesOfClass(Player.class, revealBox)) {
            if (!p.isCreative() && !p.isSpectator() && !tracker.isProtected(p.blockPosition())) {
                p.addEffect(new MobEffectInstance(MobEffects.GLOWING, 80, 0, false, false));
            }
        }
        serverLevel.sendParticles(
                ModParticles.THERMAL_RETICLE.get(),
                pos.getX() + 0.5,
                pos.getY() + 1.0,
                pos.getZ() + 0.5,
                1,
                0.0,
                0.0,
                0.0,
                0.0);
        serverLevel.sendParticles(
                ModParticles.SYNAPSE_SPARK.get(),
                pos.getX() + 0.5,
                pos.getY() + 1.0,
                pos.getZ() + 0.5,
                6,
                0.6,
                0.3,
                0.6,
                0.02);
    }

    private static void spawnUnprotectedLinkParticles(
            ServerLevel serverLevel, BlockPos pos, List<BlockPos> linked, boolean alerted) {
        // Visual synaptic link beams toward connected nodes (draw once per pair using pos order)
        for (BlockPos other : linked) {
            if (pos.asLong() < other.asLong()) {
                spawnLinkParticles(serverLevel, pos, other, alerted);
            }
        }
    }

    private static void tickHostileNodeBehavior(
            ServerLevel serverLevel,
            BlockPos pos,
            SynapticNodeBlockEntity be,
            PurificationZoneTracker tracker,
            SynapticNodeType nodeType,
            List<BlockPos> linked) {
        if (be.tickCounter % 100 == 0) {
            com.alex.mycelialmind.world.StructureAssimilationDirector.tickHostileNodeAssimilation(
                    serverLevel, pos, be, tracker, linked.size());
        }
        boolean slowedBySymbiotic = tracker.hasNearbySymbioticNode(pos, 32);
        if (nodeType == SynapticNodeType.SENTINEL) {
            tickSentinelNode(serverLevel, pos, be);
        } else if (nodeType == SynapticNodeType.RELAY) {
            tickRelayNode(serverLevel, pos, be, tracker, linked, slowedBySymbiotic);
        } else if (nodeType == SynapticNodeType.INCUBATOR) {
            tickIncubatorNode(serverLevel, pos, be, tracker, linked, slowedBySymbiotic);
        }
    }

    private static void tickSentinelNode(ServerLevel serverLevel, BlockPos pos, SynapticNodeBlockEntity be) {
        AABB auraBox = new AABB(pos).inflate(14.0D);
        for (MycelialMob mob : serverLevel.getEntitiesOfClass(MycelialMob.class, auraBox)) {
            mob.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 50, 0, false, false));
            if (mob.getAbsorptionAmount() < 4.0F) {
                mob.setAbsorptionAmount(4.0F);
            }
        }
        if (be.tickCounter % 60 == 0) {
            serverLevel.sendParticles(
                    ModParticles.ENGRAM.get(),
                    pos.getX() + 0.5,
                    pos.getY() + 1.1,
                    pos.getZ() + 0.5,
                    5,
                    0.4,
                    0.3,
                    0.4,
                    0.02);
        }
    }

    private static void tickRelayNode(
            ServerLevel serverLevel,
            BlockPos pos,
            SynapticNodeBlockEntity be,
            PurificationZoneTracker tracker,
            List<BlockPos> linked,
            boolean slowedBySymbiotic) {
        if (be.tickCounter % 80 == 0) {
            AABB healBox = new AABB(pos).inflate(12.0D);
            for (MycelialMob mob : serverLevel.getEntitiesOfClass(MycelialMob.class, healBox)) {
                if (mob.getHealth() < mob.getMaxHealth()) {
                    mob.heal(1.5F);
                }
            }
        }
        if (!MycelialConfig.AUTONOMOUS_EXPANSION_ENABLED.get()) {
            return;
        }
        HiveMindSavedData hive = HiveMindSavedData.get(serverLevel);
        int tideMult = hive.isFungalTideActive(serverLevel.getGameTime()) ? 2 : 1;
        int gain = computeSymbioticThrottledGain((linked.isEmpty() ? 2 : 4) * tideMult, slowedBySymbiotic);
        be.addBiomassCharge(gain);
        if (be.biomassCharge >= 100 && (!linked.isEmpty() || hive.getThreatLevel() >= 30.0)) {
            matureRelayNode(serverLevel, pos, tracker);
        }
    }

    private static void tickIncubatorNode(
            ServerLevel serverLevel,
            BlockPos pos,
            SynapticNodeBlockEntity be,
            PurificationZoneTracker tracker,
            List<BlockPos> linked,
            boolean slowedBySymbiotic) {
        HiveMindSavedData hive = HiveMindSavedData.get(serverLevel);
        if (!canIncubatorOperate(serverLevel, pos, hive, be.isAlerted())) {
            return;
        }
        int tideMult = hive.isFungalTideActive(serverLevel.getGameTime()) ? 2 : 1;
        int baseGain = (5 + Math.min(10, linked.size() * 3) + (be.isAlerted() ? 10 : 0)) * tideMult;
        be.addBiomassCharge(computeSymbioticThrottledGain(baseGain, slowedBySymbiotic));
        if (be.biomassCharge < 100) {
            return;
        }
        Player nearestPlayer =
                serverLevel.getNearestPlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 48.0, true);
        if (nearestPlayer != null && !nearestPlayer.isCreative() && !nearestPlayer.isSpectator()) {
            if (dispatchIncubatorSquad(serverLevel, pos, nearestPlayer, hive.getThreatLevel(), !linked.isEmpty()) > 0) {
                be.biomassCharge = 0;
                be.setChanged();
            }
            return;
        }
        if (MycelialConfig.AUTONOMOUS_EXPANSION_ENABLED.get()
                && tracker.countNodes() < MycelialConfig.MAX_AUTONOMOUS_NODES.get()) {
            int nearbyArchitects = serverLevel
                    .getEntitiesOfClass(SporeArchitectEntity.class, new AABB(pos).inflate(32.0D))
                    .size();
            if (nearbyArchitects < 2 && dispatchSporeArchitect(serverLevel, pos)) {
                be.biomassCharge = 0;
                be.setChanged();
            }
        }
    }

    private static int computeSymbioticThrottledGain(int gain, boolean slowedBySymbiotic) {
        return slowedBySymbiotic ? Math.max(1, (int) Math.floor(gain * 0.75)) : gain;
    }

    public static SynapticNodeType matureRelayNode(ServerLevel level, BlockPos pos, PurificationZoneTracker tracker) {
        SynapticNodeType targetType = tracker.getRecommendedPromotionType();
        BlockState nextState = targetType == SynapticNodeType.INCUBATOR
                ? ModBlocks.INCUBATOR_NODE.get().defaultBlockState()
                : ModBlocks.SENTINEL_NODE.get().defaultBlockState();
        boolean isOutbreak =
                level.getBlockEntity(pos) instanceof SynapticNodeBlockEntity previous && previous.outbreakOrigin;
        level.setBlockAndUpdate(pos, nextState);
        if (isOutbreak && level.getBlockEntity(pos) instanceof SynapticNodeBlockEntity promoted) {
            promoted.markOutbreakOrigin();
        }
        tracker.addNode(pos, targetType);
        level.sendParticles(
                ModParticles.TIDE_MOTE.get(),
                pos.getX() + 0.5,
                pos.getY() + 0.8,
                pos.getZ() + 0.5,
                28,
                0.4,
                0.5,
                0.4,
                0.06);
        level.playSound(null, pos, ModSounds.SYNAPTIC_NODE_MATURE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        return targetType;
    }

    private static boolean dispatchSporeArchitect(ServerLevel level, BlockPos pos) {
        SporeArchitectEntity architect = ModEntities.SPORE_ARCHITECT.get().create(level);
        if (architect == null) {
            return false;
        }
        BlockPos spawnPos = MycelialSpawnUtil.findOpenGroundPosition(level, architect, pos, 3, 2);
        if (spawnPos == null) {
            return false;
        }
        architect.finalizeSpawn(level, level.getCurrentDifficultyAt(spawnPos), MobSpawnType.SPAWNER, null);
        architect.setOriginNode(pos);
        if (!level.noCollision(architect) || !level.addFreshEntity(architect)) {
            return false;
        }
        level.sendParticles(
                ModParticles.DESYNC_FRAGMENT.get(),
                spawnPos.getX() + 0.5,
                spawnPos.getY() + 1.2,
                spawnPos.getZ() + 0.5,
                12,
                0.3,
                0.4,
                0.3,
                0.04);
        return true;
    }

    private static int dispatchIncubatorSquad(
            ServerLevel level, BlockPos pos, Player target, double threat, boolean hasLinks) {
        var hive = com.alex.mycelialmind.hive.HiveMindSavedData.get(level);
        long now = level.getGameTime();
        var op = com.alex.mycelialmind.hive.HiveBlackboard.getActiveCampaignOperation(level);
        var predSnap = com.alex.mycelialmind.hive.HiveBlackboard.getPredictiveSnapshot(level);
        boolean poisoned = hive.isDeceptionActive(now);
        var pair = com.alex.mycelialmind.hive.HiveSquadComposer.composeIncubatorPair(
                hive,
                com.alex.mycelialmind.hive.HiveBlackboard.getDoctrine(level),
                hasLinks,
                op,
                predSnap.predictedStimulus());
        MycelialMob first = pair.get(0).create(level);
        MycelialMob escort = pair.get(1).create(level);
        int spawned = 0;

        if (first != null) {
            BlockPos spawnPos = MycelialSpawnUtil.findOpenGroundPosition(level, first, pos, 3, 2);
            if (spawnPos != null) {
                first.finalizeSpawn(level, level.getCurrentDifficultyAt(spawnPos), MobSpawnType.SPAWNER, null);
                if (hasLinks) {
                    first.promoteRank(threat >= 65.0 ? EvolutionRank.ELITE : EvolutionRank.MUTATED);
                }
                com.alex.mycelialmind.hive.HiveSquadComposer.applyDeploymentSynapticPriming(
                        first,
                        hasLinks,
                        op,
                        predSnap.predictedStimulus(),
                        predSnap.predictionOrder(),
                        predSnap.dominantHabit(),
                        predSnap.habitProfile(),
                        poisoned);
                first.setTarget(target);
                if (level.noCollision(first) && level.addFreshEntity(first)) {
                    spawned++;
                }
            }
        }
        if (escort != null) {
            BlockPos spawnPos = MycelialSpawnUtil.findOpenGroundPosition(level, escort, pos, 3, 2);
            if (spawnPos != null) {
                escort.finalizeSpawn(level, level.getCurrentDifficultyAt(spawnPos), MobSpawnType.SPAWNER, null);
                if (hasLinks) {
                    escort.promoteRank(EvolutionRank.MUTATED);
                }
                com.alex.mycelialmind.hive.HiveSquadComposer.applyDeploymentSynapticPriming(
                        escort,
                        hasLinks,
                        op,
                        predSnap.predictedStimulus(),
                        predSnap.predictionOrder(),
                        predSnap.dominantHabit(),
                        predSnap.habitProfile(),
                        poisoned);
                escort.setTarget(target);
                if (level.noCollision(escort) && level.addFreshEntity(escort)) {
                    spawned++;
                }
            }
        }
        if (spawned > 0) {
            level.sendParticles(
                    ModParticles.DESYNC_FRAGMENT.get(),
                    pos.getX() + 0.5,
                    pos.getY() + 1.2,
                    pos.getZ() + 0.5,
                    14,
                    0.4,
                    0.4,
                    0.4,
                    0.05);
            level.playSound(null, pos, ModSounds.SYNAPTIC_NODE_MATURE.get(), SoundSource.BLOCKS, 0.85F, 1.15F);
        }
        return spawned;
    }

    private static void spawnLinkParticles(ServerLevel level, BlockPos a, BlockPos b, boolean alerted) {
        spawnParticleBeam(
                level, a, b, 6, alerted ? ModParticles.NECROTIC_MIST.get() : ModParticles.HIVE_PULSE.get(), 0.02);
    }

    private static void spawnParticleBeam(
            ServerLevel level,
            BlockPos a,
            BlockPos b,
            int steps,
            net.minecraft.core.particles.ParticleOptions particle,
            double speed) {
        double ax = a.getX() + 0.5;
        double ay = a.getY() + 0.7;
        double az = a.getZ() + 0.5;
        double dx = (b.getX() + 0.5) - ax;
        double dy = (b.getY() + 0.7) - ay;
        double dz = (b.getZ() + 0.5) - az;
        for (int i = 1; i < steps; i++) {
            double t = (double) i / steps;
            level.sendParticles(particle, ax + dx * t, ay + dy * t, az + dz * t, 1, 0.02, 0.02, 0.02, speed);
        }
    }

    private static void tickSymbioticNode(
            ServerLevel level, BlockPos pos, SynapticNodeBlockEntity be, PurificationZoneTracker tracker) {
        List<BlockPos> linkedSymbiotic =
                tracker.getLinkedSymbioticNodes(pos, MycelialConfig.MYCORRHIZAL_TRAVEL_RANGE.get());
        for (BlockPos other : linkedSymbiotic) {
            if (pos.asLong() < other.asLong()) {
                spawnSymbioticLinkParticles(level, pos, other);
            }
        }
        if (be.tickCounter % 40 == 0) {
            level.sendParticles(
                    ModParticles.BIO_LUME.get(),
                    pos.getX() + 0.5,
                    pos.getY() + 1.0,
                    pos.getZ() + 0.5,
                    3,
                    0.35,
                    0.35,
                    0.35,
                    0.01);
        }

        HiveMindSavedData hive = HiveMindSavedData.get(level);
        if (be.tickCounter % 400 == 0) {
            StimulusType dominant = HiveSquadComposer.findDominantStimulus(hive);
            hive.bleedStimulusRatio(dominant, 0.02, level.getGameTime());
        }

        int hostileCount = level.getEntitiesOfClass(
                        MycelialMob.class, new AABB(pos).inflate(6.0D), mob -> mob.isAlive() && !mob.isAlliedEscort())
                .size();
        int drain = 0;
        if (hostileCount > 0) {
            drain += hostileCount * 4;
        }
        if (hive.isFungalTideActive(level.getGameTime())) {
            drain += 2;
        }
        if (drain > 0) {
            be.setSymbioticStability(be.symbioticStability - drain);
            level.sendParticles(
                    ModParticles.NECROTIC_MIST.get(),
                    pos.getX() + 0.5,
                    pos.getY() + 0.9,
                    pos.getZ() + 0.5,
                    6,
                    0.35,
                    0.35,
                    0.35,
                    0.02);
            if (be.symbioticStability <= 0) {
                level.setBlockAndUpdate(pos, ModBlocks.MYCELIAL_NODE.get().defaultBlockState());
                tracker.addNode(pos, SynapticNodeType.RELAY);
                level.playSound(null, pos, ModSounds.SYNAPTIC_NODE_MATURE.get(), SoundSource.BLOCKS, 1.0F, 0.75F);
                level.sendParticles(
                        ModParticles.DESYNC_FRAGMENT.get(),
                        pos.getX() + 0.5,
                        pos.getY() + 0.8,
                        pos.getZ() + 0.5,
                        20,
                        0.4,
                        0.4,
                        0.4,
                        0.05);
            }
        }
    }

    private static void spawnSymbioticLinkParticles(ServerLevel level, BlockPos a, BlockPos b) {
        spawnParticleBeam(level, a, b, 8, ModParticles.BIO_LUME.get(), 0.0);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean(TAG_OUTBREAK_ORIGIN, outbreakOrigin);
        if (this.edaphicNutrientPool > 0.0F) {
            tag.putFloat(TAG_EDAPHIC_NUTRIENTS, this.edaphicNutrientPool);
        }
        if (!this.edaphicFrontier.isEmpty()) {
            long[] packed = new long[this.edaphicFrontier.size()];
            int idx = 0;
            for (BlockPos p : this.edaphicFrontier) {
                packed[idx++] = p.asLong();
            }
            tag.putLongArray(TAG_EDAPHIC_FRONTIER, packed);
        }
        tag.putInt(TAG_ALERT_TICKS, alertTicksRemaining);
        tag.putInt(TAG_BIOMASS, biomassCharge);
        tag.putInt(TAG_STABILITY, symbioticStability);
        tag.putInt(TAG_SCHISM_STRAIN, schismStrainId);
        tag.putInt(TAG_SCHISM_TICKS, schismTicksRemaining);
        tag.putInt(TAG_BUFFER_AGE, bufferAgeTicks);
        if (bossAnchorOwner != null) {
            tag.putUUID(TAG_BOSS_ANCHOR_OWNER, bossAnchorOwner);
        }
        CompoundTag vStim = new CompoundTag();
        for (Map.Entry<StimulusType, Double> entry : volatileStimuli.entrySet()) {
            vStim.putDouble(entry.getKey().id(), entry.getValue());
        }
        tag.put(TAG_VOLATILE_STIM, vStim);
        CompoundTag vHabit = new CompoundTag();
        for (Map.Entry<PlayerHabit, Double> entry : volatileHabits.entrySet()) {
            vHabit.putDouble(entry.getKey().id(), entry.getValue());
        }
        tag.put(TAG_VOLATILE_HABIT, vHabit);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.outbreakOrigin = tag.getBoolean(TAG_OUTBREAK_ORIGIN);
        this.edaphicNutrientPool = Math.max(0.0F, tag.getFloat(TAG_EDAPHIC_NUTRIENTS));
        this.edaphicFrontier.clear();
        this.edaphicFrontierSet.clear();
        if (tag.contains(TAG_EDAPHIC_FRONTIER)) {
            long[] packed = tag.getLongArray(TAG_EDAPHIC_FRONTIER);
            int limit = Math.min(packed.length, MAX_EDAPHIC_FRONTIER);
            for (int i = 0; i < limit; i++) {
                long key = packed[i];
                if (this.edaphicFrontierSet.add(key)) {
                    this.edaphicFrontier.addLast(BlockPos.of(key));
                }
            }
        }
        this.alertTicksRemaining = Math.max(0, tag.getInt(TAG_ALERT_TICKS));
        this.biomassCharge = Math.max(0, tag.getInt(TAG_BIOMASS));
        this.symbioticStability = tag.contains(TAG_STABILITY) ? Math.clamp(tag.getInt(TAG_STABILITY), 0, 100) : 100;
        this.schismStrainId = tag.getInt(TAG_SCHISM_STRAIN);
        this.schismTicksRemaining = Math.max(0, tag.getInt(TAG_SCHISM_TICKS));
        this.bufferAgeTicks = Math.max(0, tag.getInt(TAG_BUFFER_AGE));
        this.bossAnchorOwner = tag.hasUUID(TAG_BOSS_ANCHOR_OWNER) ? tag.getUUID(TAG_BOSS_ANCHOR_OWNER) : null;
        this.volatileStimuli.clear();
        if (tag.contains(TAG_VOLATILE_STIM)) {
            CompoundTag vStim = tag.getCompound(TAG_VOLATILE_STIM);
            for (StimulusType st : StimulusType.values()) {
                if (vStim.contains(st.id())) {
                    double v = vStim.getDouble(st.id());
                    this.volatileStimuli.put(st, Double.isFinite(v) && v >= 0.0 ? v : 0.0);
                }
            }
        }
        this.volatileHabits.clear();
        if (tag.contains(TAG_VOLATILE_HABIT)) {
            CompoundTag vHabit = tag.getCompound(TAG_VOLATILE_HABIT);
            for (PlayerHabit ph : PlayerHabit.values()) {
                if (vHabit.contains(ph.id())) {
                    double v = vHabit.getDouble(ph.id());
                    this.volatileHabits.put(ph, Double.isFinite(v) && v >= 0.0 ? v : 0.0);
                }
            }
        }
    }
}
