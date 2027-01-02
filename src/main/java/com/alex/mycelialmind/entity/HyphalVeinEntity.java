package com.alex.mycelialmind.entity;

import com.alex.mycelialmind.block.entity.SynapticNodeBlockEntity;
import com.alex.mycelialmind.config.MycelialClientConfig;
import com.alex.mycelialmind.hive.HiveBlackboard;
import com.alex.mycelialmind.hive.HiveDoctrine;
import com.alex.mycelialmind.hive.HiveMindSavedData;
import com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine;
import com.alex.mycelialmind.hive.HyphalMorphology;
import com.alex.mycelialmind.hive.HyphalPhysics;
import com.alex.mycelialmind.hive.HyphalSiegeDirector;
import com.alex.mycelialmind.hive.HyphalVascularNetwork;
import com.alex.mycelialmind.hive.HyphalVerletRope;
import com.alex.mycelialmind.registry.ModAttachments;
import com.alex.mycelialmind.registry.ModBlocks;
import com.alex.mycelialmind.registry.ModEntities;
import com.alex.mycelialmind.registry.ModItems;
import com.alex.mycelialmind.registry.ModParticles;
import com.alex.mycelialmind.registry.ModSounds;
import com.alex.mycelialmind.util.perf.MycelialDirections;
import com.alex.mycelialmind.world.ChunkEpigeneticsData;
import com.alex.mycelialmind.world.PurificationZoneTracker;
import com.alex.mycelialmind.world.SynapticNodeType;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Unified 3D Hyphal Vein entity replacing HyphalVeinBlock and HyphalFilamentEntity.
 * Each entity represents a continuous multi-node classic Verlet strand (2..32 nodes)
 * pinned only at its endpoints, with free interior nodes colliding against solid terrain,
 * organic entity drag/boost, traveling mechanical/seismic waves, fluid turgor pressure,
 * finite-speed literal-trail growth, mid-strand sever splitting + progressive withering,
 * and length-scaled opacity/color (nearly transparent when short -> opaque dark obsidian when long).
 */
public class HyphalVeinEntity extends Entity {
    private static final EntityDataAccessor<BlockPos> DATA_ROOT_ANCHOR =
            SynchedEntityData.defineId(HyphalVeinEntity.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<BlockPos> DATA_TIP_ANCHOR =
            SynchedEntityData.defineId(HyphalVeinEntity.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Boolean> DATA_PIN_START =
            SynchedEntityData.defineId(HyphalVeinEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_PIN_END =
            SynchedEntityData.defineId(HyphalVeinEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_HAS_ROOT =
            SynchedEntityData.defineId(HyphalVeinEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ROUTE_STRAND =
            SynchedEntityData.defineId(HyphalVeinEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_NUTRIENT =
            SynchedEntityData.defineId(HyphalVeinEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_STRENGTH_FLOOR =
            SynchedEntityData.defineId(HyphalVeinEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_TURGOR =
            SynchedEntityData.defineId(HyphalVeinEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_TENSION_RATIO =
            SynchedEntityData.defineId(HyphalVeinEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_WAVE_POS =
            SynchedEntityData.defineId(HyphalVeinEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_WAVE_AMP =
            SynchedEntityData.defineId(HyphalVeinEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_REST_LENGTH =
            SynchedEntityData.defineId(HyphalVeinEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_WITHER_PROGRESS =
            SynchedEntityData.defineId(HyphalVeinEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<CompoundTag> DATA_PACKED_NODES =
            SynchedEntityData.defineId(HyphalVeinEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Byte> DATA_MORPHOLOGY =
            SynchedEntityData.defineId(HyphalVeinEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> DATA_ANASTOMOSED =
            SynchedEntityData.defineId(HyphalVeinEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_CAUTERIZED =
            SynchedEntityData.defineId(HyphalVeinEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_SYMBIOTIC_GRAFT =
            SynchedEntityData.defineId(HyphalVeinEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_PRIMED_TICKS =
            SynchedEntityData.defineId(HyphalVeinEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_SPORANGIAL_CHARGE =
            SynchedEntityData.defineId(HyphalVeinEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_TWIST_ANGLE =
            SynchedEntityData.defineId(HyphalVeinEntity.class, EntityDataSerializers.FLOAT);

    private static final String TAG_ROOT_ANCHOR = "RootAnchor";
    private static final String TAG_TIP_ANCHOR = "TipAnchor";
    private static final String TAG_PIN_START = "PinStart";
    private static final String TAG_PIN_END = "PinEnd";
    private static final String TAG_HAS_ROOT = "HasRoot";
    private static final String TAG_NUTRIENT = "Nutrient";
    private static final String TAG_STRENGTH_FLOOR = "StrengthFloor";
    private static final String TAG_TURGOR = "Turgor";
    private static final String TAG_REST_LENGTH = "RestLength";
    private static final String TAG_WITHER = "WitherProgress";
    private static final String TAG_TRAIL_INDEX = "TrailIndex";
    private static final String TAG_GROWTH_ANCHORS = "GrowthAnchors";
    private static final String TAG_NODES = "Nodes";
    private static final String TAG_VERSION = "Ver";
    private static final String TAG_MORPHOLOGY = "Morphology";
    private static final String TAG_ANASTOMOSED = "Anastomosed";
    private static final String TAG_CAUTERIZED = "Cauterized";
    private static final String TAG_SYMBIOTIC_GRAFT = "SymbioticGraft";
    private static final String TAG_SECONDARY_BRANCH = "SecondaryBranch";
    private static final String TAG_PRIMED_TICKS = "PrimedTicks";
    private static final String TAG_ARTERIAL_BOOST_UNTIL = "ArterialBoostUntil";
    private static final String TAG_CAUTERIZE_PURGE_INFUSIONS = "CauterizePurgeInfusions";
    private static final String TAG_SPORANGIAL_CHARGE = "SporangialCharge";
    private static final String TAG_LAST_FED_TICK = "LastFedTick";
    private static final String TAG_WORK_HARDENING = "WorkHardening";

    public static final double PICK_TOLERANCE = 0.45D;
    public static final int DIALECT_STRAND_IMMUNITY_TICKS = 200;
    public static final int MIN_DIALECT_DAMPENED_NUTRIENT = 2;

    private Vec3[] verletPos = new Vec3[0];
    private Vec3[] verletPrevPos = new Vec3[0];
    private Vec3[] renderPrevPos = new Vec3[0];
    private int localNodeVersion = -1;
    private long lastDialectDisruptedTick = -1000L;
    private int trailIndex = -1;
    private final LongOpenHashSet growthAnchors = new LongOpenHashSet();
    private int freeFallTicks = 0;
    private int waveDirection = 1;
    private long lastWaveTick = -100L;
    private long lastStepWaveTick = -100L;
    private long lastCreakTick = -100L;
    private long nextGrowthTick = 0L;
    private long lastFedTick = -1L;
    private int settleTicks = 0;
    private boolean physicsSleeping = false;
    private int tipContactTicks = 0;
    private int lavaHazardTicks = 0;
    private long lastSeverTick = -100L;
    private int lastMaxStrainSegment = -1;
    private boolean secondaryBranch = false;
    private final HyphalVerletRope.SolverWorkspace solverWorkspace = new HyphalVerletRope.SolverWorkspace();
    private double lastKineticEnergy = 0.0D;
    private double cachedWindAmplitude = 0.0020D;
    private Vec3 cachedTropicDir = Vec3.ZERO;
    private float twistVelocity = 0.0F;
    private float workHardening = 0.0F;

    public float getWorkHardening() {
        return workHardening;
    }

    public float getTwistAngle() {
        return entityData.get(DATA_TWIST_ANGLE);
    }

    private int cachedSplineTick = -1;
    private boolean cachedSplineSafe = true;
    private int cachedSplineSubdivisions = -1;

    @Nullable
    private HyphalMorphology pendingMorphology = null;

    private int pendingMorphologySteps = 0;
    private int lastBolusCycle = -1;
    private long lastSensoryAlertTick = -100L;
    private long lastSnareTick = -100L;
    private long arterialBoostUntilTick = -1L;
    private int cauterizePurgeInfusions = 0;
    private float sporangialCharge = 0.0F;
    private HyphalMorphology visualPrevMorphology = HyphalMorphology.EXPLORATORY;
    private HyphalMorphology visualObservedMorphology = HyphalMorphology.EXPLORATORY;
    private int morphTransitionTicks = 20;

    public boolean isTendonPrimed() {
        return getMorphology() == HyphalMorphology.TENDON
                && entityData.get(DATA_PRIMED_TICKS) > 0
                && !isCauterized()
                && !isSymbioticGraft();
    }

    public int getPrimedTicks() {
        return entityData.get(DATA_PRIMED_TICKS);
    }

    public void primeTendon(int ticks) {
        if (getMorphology() != HyphalMorphology.TENDON
                || !hasRoot()
                || isCauterized()
                || isSymbioticGraft()
                || ticks <= 0) {
            return;
        }
        int current = entityData.get(DATA_PRIMED_TICKS);
        entityData.set(DATA_PRIMED_TICKS, Math.max(current, ticks));
        wakePhysics();
        if (level() instanceof ServerLevel serverLevel && current == 0) {
            Vec3 mid = getMidpointNode();
            serverLevel.sendParticles(
                    ModParticles.HIVE_EMBER.get(), mid.x, mid.y + 0.08D, mid.z, 3, 0.14D, 0.06D, 0.14D, 0.01D);
            serverLevel.playSound(
                    null,
                    mid.x,
                    mid.y,
                    mid.z,
                    ModSounds.SUBTERRANEAN_HYPHAL_CREAK.get(),
                    SoundSource.BLOCKS,
                    0.28F,
                    1.45F);
        }
    }

    public void grantArterialGrowthBoost(long untilTick) {
        this.arterialBoostUntilTick = Math.max(this.arterialBoostUntilTick, untilTick);
    }

    public boolean isArterialGrowthBoosted(long gameTime) {
        return gameTime <= this.arterialBoostUntilTick;
    }

    public boolean receiveArterialPurgeInfusion(ServerLevel serverLevel, int convergingArteries, boolean chunkScarred) {
        if (!isCauterized() || chunkScarred || convergingArteries < 2) {
            cauterizePurgeInfusions = 0;
            return false;
        }
        cauterizePurgeInfusions++;
        if (HyphalPhysics.canPurgeCauterization(convergingArteries, cauterizePurgeInfusions, false)) {
            setCauterized(false);
            cauterizePurgeInfusions = 0;
            setTurgor(Math.max(getTurgor(), 0.55F));
            Vec3 mid = getMidpointNode();
            serverLevel.sendParticles(
                    ModParticles.SYNAPSE_SPARK.get(), mid.x, mid.y + 0.08D, mid.z, 6, 0.16D, 0.08D, 0.16D, 0.02D);
            serverLevel.playSound(
                    null, mid.x, mid.y, mid.z, ModSounds.BIO_SCANNER_PING.get(), SoundSource.BLOCKS, 0.40F, 1.35F);
            HyphalVascularNetwork.reconcileLocalConnectivity(serverLevel, blockPosition(), 18.0D);
            return true;
        }
        return false;
    }

    public HyphalMorphology getVisualPrevMorphology() {
        return visualPrevMorphology;
    }

    public float getMorphTransitionProgress(float partialTick) {
        if (morphTransitionTicks >= 20) {
            return 1.0F;
        }
        return Mth.clamp((morphTransitionTicks + Math.max(0.0F, partialTick)) / 20.0F, 0.0F, 1.0F);
    }

    public float getSporangialCharge() {
        return level().isClientSide() ? entityData.get(DATA_SPORANGIAL_CHARGE) : sporangialCharge;
    }

    public void setSporangialCharge(float charge) {
        float clamped = clamp01(charge);
        this.sporangialCharge = clamped;
        entityData.set(DATA_SPORANGIAL_CHARGE, clamped);
    }

    public void wakePhysics() {
        this.physicsSleeping = false;
        this.settleTicks = 0;
    }

    public boolean isPhysicsSleeping() {
        return physicsSleeping;
    }

    public HyphalMorphology getMorphology() {
        return HyphalMorphology.fromId(entityData.get(DATA_MORPHOLOGY));
    }

    public void setMorphology(HyphalMorphology morphology) {
        entityData.set(DATA_MORPHOLOGY, (byte) (morphology != null ? morphology : HyphalMorphology.EXPLORATORY).id());
    }

    public boolean isAnastomosed() {
        return entityData.get(DATA_ANASTOMOSED);
    }

    public void setAnastomosed(boolean anastomosed) {
        entityData.set(DATA_ANASTOMOSED, anastomosed);
    }

    public boolean isCauterized() {
        return entityData.get(DATA_CAUTERIZED);
    }

    public void setCauterized(boolean cauterized) {
        entityData.set(DATA_CAUTERIZED, cauterized);
    }

    public boolean isSymbioticGraft() {
        return entityData.get(DATA_SYMBIOTIC_GRAFT);
    }

    public void setSymbioticGraft(boolean symbioticGraft) {
        entityData.set(DATA_SYMBIOTIC_GRAFT, symbioticGraft);
    }

    public boolean isSecondaryBranch() {
        return secondaryBranch;
    }

    public void setSecondaryBranch(boolean secondaryBranch) {
        this.secondaryBranch = secondaryBranch;
    }

    public boolean hasActiveBolus() {
        return hasRoot() && !isCauterized() && (getMorphology().hasPeristalsis() || isSymbioticGraft());
    }

    public float getEffectiveBolusPhase(float partialTick) {
        if (!hasActiveBolus()) {
            return -1.0F;
        }
        float raw = ((tickCount + partialTick) + (getId() * 13.0F)) / 40.0F;
        return raw - (float) Math.floor(raw);
    }

    public float getBolusStrength() {
        return hasActiveBolus() ? Mth.clamp(getTurgor(), 0.35F, 1.0F) : 0.0F;
    }

    public HyphalVeinEntity(EntityType<? extends HyphalVeinEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public HyphalVeinEntity(
            Level level, BlockPos rootAnchor, BlockPos tipAnchor, int nodeCount, boolean hasRoot, float turgor) {
        this(ModEntities.HYPHAL_VEIN.get(), level);
        Vec3 pA = computeAnchorVec(level, rootAnchor);
        Vec3 pB = computeAnchorVec(level, tipAnchor);
        double restLen = Math.max(1.0D, pA.distanceTo(pB)) * 1.05D;
        BlockPos midUnder = BlockPos.containing(pA.lerp(pB, 0.5D)).below();
        boolean suspended = level != null
                && level.isLoaded(midUnder)
                && !level.getBlockState(midUnder).blocksMotion();
        Vec3[] init = suspended
                ? HyphalVerletRope.initCatenary(pA, pB, nodeCount, restLen)
                : HyphalVerletRope.initLine(pA, pB, nodeCount);
        configureStrand(
                init,
                rootAnchor,
                tipAnchor,
                true,
                true,
                hasRoot,
                hasRoot ? HyphalPhysics.MAX_NUTRIENT : 0,
                turgor,
                restLen);
    }

    public HyphalVeinEntity(
            Level level,
            List<Vec3> nodePositions,
            BlockPos rootAnchor,
            BlockPos tipAnchor,
            boolean pinStart,
            boolean pinEnd,
            boolean hasRoot,
            int nutrient,
            float turgor) {
        this(ModEntities.HYPHAL_VEIN.get(), level);
        Vec3[] arr = nodePositions.toArray(new Vec3[0]);
        if (arr.length < HyphalVerletRope.MIN_NODE_COUNT) {
            Vec3 pA = computeAnchorVec(level, rootAnchor);
            Vec3 pB = computeAnchorVec(level, tipAnchor);
            arr = HyphalVerletRope.initLine(pA, pB, HyphalVerletRope.MIN_NODE_COUNT);
        }
        double naturalLen = Math.max(0.8D, HyphalVerletRope.computeTotalLength(arr)) * 1.03D;
        configureStrand(arr, rootAnchor, tipAnchor, pinStart, pinEnd, hasRoot, nutrient, turgor, naturalLen);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_ROOT_ANCHOR, BlockPos.ZERO);
        builder.define(DATA_TIP_ANCHOR, BlockPos.ZERO);
        builder.define(DATA_PIN_START, Boolean.TRUE);
        builder.define(DATA_PIN_END, Boolean.TRUE);
        builder.define(DATA_HAS_ROOT, Boolean.TRUE);
        builder.define(DATA_ROUTE_STRAND, Boolean.FALSE);
        builder.define(DATA_NUTRIENT, HyphalPhysics.MAX_NUTRIENT);
        builder.define(DATA_STRENGTH_FLOOR, 0);
        builder.define(DATA_TURGOR, 0.5F);
        builder.define(DATA_TENSION_RATIO, 1.0F);
        builder.define(DATA_WAVE_POS, -1.0F);
        builder.define(DATA_WAVE_AMP, 0.0F);
        builder.define(DATA_REST_LENGTH, 2.0F);
        builder.define(DATA_WITHER_PROGRESS, 0.0F);
        builder.define(DATA_PACKED_NODES, new CompoundTag());
        builder.define(DATA_MORPHOLOGY, (byte) HyphalMorphology.EXPLORATORY.id());
        builder.define(DATA_ANASTOMOSED, Boolean.FALSE);
        builder.define(DATA_CAUTERIZED, Boolean.FALSE);
        builder.define(DATA_SYMBIOTIC_GRAFT, Boolean.FALSE);
        builder.define(DATA_PRIMED_TICKS, 0);
        builder.define(DATA_SPORANGIAL_CHARGE, 0.0F);
        builder.define(DATA_TWIST_ANGLE, 0.0F);
    }

    public void configureStrand(
            Vec3[] nodes,
            BlockPos rootAnchor,
            BlockPos tipAnchor,
            boolean pinStart,
            boolean pinEnd,
            boolean hasRoot,
            int nutrient,
            float turgor,
            double restLength) {
        this.verletPos = nodes.clone();
        this.verletPrevPos = nodes.clone();
        this.renderPrevPos = nodes.clone();
        this.growthAnchors.clear();
        this.growthAnchors.add(rootAnchor.asLong());
        this.growthAnchors.add(tipAnchor.asLong());
        entityData.set(DATA_ROOT_ANCHOR, rootAnchor.immutable());
        entityData.set(DATA_TIP_ANCHOR, tipAnchor.immutable());
        entityData.set(DATA_PIN_START, pinStart);
        entityData.set(DATA_PIN_END, pinEnd);
        entityData.set(DATA_HAS_ROOT, hasRoot);
        entityData.set(DATA_NUTRIENT, Math.max(0, Math.min(HyphalPhysics.MAX_NUTRIENT, nutrient)));
        entityData.set(DATA_TURGOR, clamp01(turgor));
        entityData.set(DATA_REST_LENGTH, (float) Math.max(0.5D, restLength));
        entityData.set(DATA_WITHER_PROGRESS, 0.0F);
        wakePhysics();
        pushNodesToSynchedData();
        recenterEntity();
    }

    private void pushNodesToSynchedData() {
        CompoundTag tag = new CompoundTag();
        int nextVer = Math.max(0, localNodeVersion) + 1;
        tag.putInt(TAG_VERSION, nextVer);
        tag.put(TAG_NODES, serializeVerletNodes());
        this.localNodeVersion = nextVer;
        entityData.set(DATA_PACKED_NODES, tag);
    }

    private ListTag serializeVerletNodes() {
        ListTag list = new ListTag();
        for (Vec3 v : verletPos) {
            list.add(DoubleTag.valueOf(v.x));
            list.add(DoubleTag.valueOf(v.y));
            list.add(DoubleTag.valueOf(v.z));
        }
        return list;
    }

    private void syncNodesFromClientDataIfNeeded() {
        syncNodesFromClientDataIfNeeded(false);
    }

    private void syncNodesFromClientDataIfNeeded(boolean clientTick) {
        // Once initialized, reconcile only after the tick has saved the previous render pose.
        // Culling and rendering also query nodes between ticks and must not jump the strand.
        if (level().isClientSide() && !clientTick && verletPos.length >= HyphalVerletRope.MIN_NODE_COUNT) {
            return;
        }
        CompoundTag tag = entityData.get(DATA_PACKED_NODES);
        if (tag.contains(TAG_VERSION)) {
            int ver = tag.getInt(TAG_VERSION);
            if (ver != localNodeVersion && tag.contains(TAG_NODES, Tag.TAG_LIST)) {
                ListTag list = tag.getList(TAG_NODES, Tag.TAG_DOUBLE);
                int count = list.size() / 3;
                if (count >= HyphalVerletRope.MIN_NODE_COUNT) {
                    Vec3[] loaded = new Vec3[count];
                    for (int i = 0; i < count; i++) {
                        loaded[i] =
                                new Vec3(list.getDouble(i * 3), list.getDouble(i * 3 + 1), list.getDouble(i * 3 + 2));
                    }
                    if (this.verletPos.length == count) {
                        double maxDeltaSq = 0.0D;
                        for (int i = 0; i < count; i++) {
                            maxDeltaSq = Math.max(maxDeltaSq, this.verletPos[i].distanceToSqr(loaded[i]));
                        }
                        if (maxDeltaSq <= 2.25D) {
                            for (int i = 0; i < count; i++) {
                                Vec3 blended = this.verletPos[i].lerp(loaded[i], 0.65D);
                                Vec3 shift = blended.subtract(this.verletPos[i]);
                                this.verletPos[i] = blended;
                                if (this.verletPrevPos.length == count) {
                                    this.verletPrevPos[i] = this.verletPrevPos[i].add(shift);
                                }
                            }
                            this.localNodeVersion = ver;
                            wakePhysics();
                            return;
                        }
                    }
                    Vec3[] growthHistory = level().isClientSide() && clientTick
                            ? HyphalVerletRope.growthRenderHistory(this.renderPrevPos, loaded)
                            : null;
                    this.verletPos = loaded;
                    this.verletPrevPos = loaded.clone();
                    this.renderPrevPos = growthHistory != null ? growthHistory : loaded.clone();
                    this.localNodeVersion = ver;
                    wakePhysics();
                    return;
                }
            }
        }
        if (verletPos.length < HyphalVerletRope.MIN_NODE_COUNT) {
            Vec3 pA = computeAnchorVec(level(), getRootAnchor());
            Vec3 pB = computeAnchorVec(level(), getTipAnchor());
            this.verletPos = HyphalVerletRope.initLine(pA, pB, HyphalVerletRope.DEFAULT_NODE_COUNT);
            this.verletPrevPos = this.verletPos.clone();
            this.renderPrevPos = this.verletPos.clone();
        }
    }

    public static Vec3 computeAnchorVec(Level level, BlockPos anchor) {
        if (level != null && level.isLoaded(anchor)) {
            if (level.getBlockState(anchor).blocksMotion()) {
                return Vec3.atCenterOf(anchor);
            }
            if (level.isLoaded(anchor.below())
                    && level.getBlockState(anchor.below()).blocksMotion()) {
                return new Vec3(anchor.getX() + 0.5D, anchor.getY() + 0.06D, anchor.getZ() + 0.5D);
            }
        }
        return Vec3.atCenterOf(anchor);
    }

    public static boolean isAnchorSupported(Level level, BlockPos anchor) {
        if (!level.isLoaded(anchor)) {
            return true;
        }
        BlockState state = level.getBlockState(anchor);
        if (!state.isAir() && !state.liquid()) {
            return true;
        }
        BlockPos.MutableBlockPos adj = new BlockPos.MutableBlockPos();
        for (Direction dir : MycelialDirections.ALL) {
            adj.setWithOffset(anchor, dir);
            if (level.isLoaded(adj) && level.getBlockState(adj).isFaceSturdy(level, adj, dir.getOpposite())) {
                return true;
            }
        }
        return false;
    }

    public BlockPos getRootAnchor() {
        return entityData.get(DATA_ROOT_ANCHOR);
    }

    public BlockPos getTipAnchor() {
        return entityData.get(DATA_TIP_ANCHOR);
    }

    public boolean isPinStart() {
        return entityData.get(DATA_PIN_START);
    }

    public void setPinStart(boolean pin) {
        entityData.set(DATA_PIN_START, pin);
        wakePhysics();
    }

    public boolean isPinEnd() {
        return entityData.get(DATA_PIN_END);
    }

    public void setPinEnd(boolean pin) {
        entityData.set(DATA_PIN_END, pin);
        wakePhysics();
    }

    public boolean hasRoot() {
        return entityData.get(DATA_HAS_ROOT);
    }

    public void setHasRoot(boolean hasRoot) {
        entityData.set(DATA_HAS_ROOT, hasRoot);
        if (hasRoot) {
            entityData.set(DATA_NUTRIENT, HyphalPhysics.MAX_NUTRIENT);
            entityData.set(DATA_WITHER_PROGRESS, 0.0F);
        }
    }

    public int getNutrient() {
        return entityData.get(DATA_NUTRIENT);
    }

    public void setNutrient(int nutrient) {
        entityData.set(DATA_NUTRIENT, Math.max(0, Math.min(HyphalPhysics.MAX_NUTRIENT, nutrient)));
    }

    public long getLastFedTick() {
        return lastFedTick;
    }

    public void setLastFedTick(long tick) {
        this.lastFedTick = Math.max(0L, tick);
    }

    public int feedFromTraffic(ServerLevel level, boolean isCrouching) {
        if (isRemoved() || !hasRoot() || isCauterized() || isSymbioticGraft()) {
            return getNutrient();
        }
        lastFedTick = level.getGameTime();
        int current = getNutrient();
        int next = HyphalPhysics.computeTrafficFedNutrient(current, isCrouching);
        if (next != current) {
            setNutrient(next);
            recomputeTurgor(level);
            refreshMorphology(level);
            if (current < HyphalPhysics.MIN_ACTIVE_GROWTH_NUTRIENT
                    && next >= HyphalPhysics.MIN_ACTIVE_GROWTH_NUTRIENT) {
                Vec3 mid = getMidpointNode();
                level.sendParticles(
                        ModParticles.SPORE_MOTE.get(), mid.x, mid.y + 0.08D, mid.z, 2, 0.18D, 0.06D, 0.18D, 0.01D);
            }
        }
        return next;
    }

    public int getStrengthFloor() {
        return entityData.get(DATA_STRENGTH_FLOOR);
    }

    public void setStrengthFloor(int strength) {
        entityData.set(DATA_STRENGTH_FLOOR, Math.max(0, Math.min(3, strength)));
    }

    public int getEffectiveStrength() {
        return Math.max(getStrengthFloor(), HyphalVerletRope.strengthForLength(getNodeCount()));
    }

    public boolean isCharged() {
        return HyphalPhysics.chargedForNutrient(getNutrient());
    }

    public float getTurgor() {
        return entityData.get(DATA_TURGOR);
    }

    public void setTurgor(float turgor) {
        entityData.set(DATA_TURGOR, clamp01(turgor));
        wakePhysics();
    }

    public float getTensionRatio() {
        return entityData.get(DATA_TENSION_RATIO);
    }

    public float getWavePos() {
        return entityData.get(DATA_WAVE_POS);
    }

    public float getWaveAmp() {
        return entityData.get(DATA_WAVE_AMP);
    }

    public float getRestLength() {
        return entityData.get(DATA_REST_LENGTH);
    }

    public float getWitherProgress() {
        return entityData.get(DATA_WITHER_PROGRESS);
    }

    public int getTrailIndex() {
        return trailIndex;
    }

    public void setTrailIndex(int trailIndex) {
        this.trailIndex = trailIndex;
        entityData.set(DATA_ROUTE_STRAND, trailIndex >= 0);
    }

    public int getNodeCount() {
        syncNodesFromClientDataIfNeeded();
        return verletPos.length;
    }

    public Vec3[] getNodePositions() {
        syncNodesFromClientDataIfNeeded();
        return verletPos.clone();
    }

    public Vec3[] getInterpolatedNodePositions(float partialTick) {
        syncNodesFromClientDataIfNeeded();
        int n = verletPos.length;
        if (n == 0 || renderPrevPos.length != n) {
            return verletPos.clone();
        }
        float alpha = Math.max(0.0F, Math.min(1.0F, partialTick));
        Vec3[] out = new Vec3[n];
        for (int i = 0; i < n; i++) {
            out[i] = renderPrevPos[i].lerp(verletPos[i], alpha);
        }
        return out;
    }

    public Vec3 getMidpointNode() {
        syncNodesFromClientDataIfNeeded();
        return verletPos[verletPos.length / 2];
    }

    public double getTotalLength() {
        syncNodesFromClientDataIfNeeded();
        return HyphalVerletRope.computeTotalLength(verletPos);
    }

    public AABB getStrandBoundingBox() {
        syncNodesFromClientDataIfNeeded();
        double minX = Double.POSITIVE_INFINITY, minY = Double.POSITIVE_INFINITY, minZ = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY, maxZ = Double.NEGATIVE_INFINITY;
        for (Vec3 v : verletPos) {
            minX = Math.min(minX, v.x);
            minY = Math.min(minY, v.y);
            minZ = Math.min(minZ, v.z);
            maxX = Math.max(maxX, v.x);
            maxY = Math.max(maxY, v.y);
            maxZ = Math.max(maxZ, v.z);
        }
        if (!Double.isFinite(minX)) {
            return getBoundingBox();
        }
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ).inflate(0.35D);
    }

    public boolean touchesBlockPos(BlockPos pos, double radius) {
        syncNodesFromClientDataIfNeeded();
        Vec3 center = Vec3.atCenterOf(pos);
        double rSq = radius * radius;
        for (Vec3 v : verletPos) {
            if (v.distanceToSqr(center) <= rSq) {
                return true;
            }
        }
        return false;
    }

    public boolean extendTipTo(BlockPos newTipAnchor) {
        syncNodesFromClientDataIfNeeded();
        if (verletPos.length >= HyphalVerletRope.MAX_NODE_COUNT
                || growthAnchors.contains(newTipAnchor.asLong())
                || getTipAnchor().distSqr(newTipAnchor) > 3.0D) {
            return false;
        }
        Vec3 newTip = computeAnchorVec(level(), newTipAnchor);
        Vec3 oldTip = verletPos[verletPos.length - 1];
        if (oldTip.distanceToSqr(newTip) < 0.04D) {
            return false;
        }
        // Growth follows the trail between anchors. Temporary solver stretching or an
        // entity impulse must not permanently add the whole stretched rope to its rest length.
        double addedLen = computeAnchorVec(level(), getTipAnchor()).distanceTo(newTip);
        this.verletPos = HyphalVerletRope.extendRope(this.verletPos, newTip, HyphalVerletRope.MAX_NODE_COUNT);
        this.verletPrevPos = HyphalVerletRope.extendRope(this.verletPrevPos, newTip, HyphalVerletRope.MAX_NODE_COUNT);
        this.renderPrevPos = this.verletPos.clone();
        entityData.set(DATA_TIP_ANCHOR, newTipAnchor.immutable());
        growthAnchors.add(newTipAnchor.asLong());
        entityData.set(DATA_PIN_END, Boolean.TRUE);
        entityData.set(DATA_REST_LENGTH, (float) Math.max(0.5D, getRestLength() + addedLen * 1.03D));
        wakePhysics();
        pushNodesToSynchedData();
        recenterEntity();
        return true;
    }

    private void recenterEntity() {
        if (verletPos.length > 0) {
            Vec3 mid = verletPos[verletPos.length / 2];
            setPos(mid.x, mid.y, mid.z);
            setBoundingBox(getStrandBoundingBox());
        }
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getStrandBoundingBox().inflate(0.5D);
    }

    public boolean injectWave(int startNodeIndex, float amplitude) {
        if (!Float.isFinite(amplitude) || amplitude < HyphalPhysics.WAVE_MIN_AMPLITUDE) {
            return false;
        }
        float effectiveAmp = amplitude;
        if (isSymbioticGraft()) {
            effectiveAmp *= 0.25F;
            if (effectiveAmp < HyphalPhysics.WAVE_MIN_AMPLITUDE) {
                if (level() instanceof ServerLevel serverLevel) {
                    Vec3 mid = getMidpointNode();
                    serverLevel.sendParticles(
                            ModParticles.SYNAPSE_SPARK.get(),
                            mid.x,
                            mid.y + 0.06D,
                            mid.z,
                            2,
                            0.08D,
                            0.04D,
                            0.08D,
                            0.01D);
                }
                return false;
            }
        }
        long now = level().getGameTime();
        if ((now - lastWaveTick) < HyphalPhysics.WAVE_COOLDOWN_TICKS && effectiveAmp <= getWaveAmp()) {
            return false;
        }
        syncNodesFromClientDataIfNeeded();
        int clampedIdx = Math.max(0, Math.min(verletPos.length - 1, startNodeIndex));
        this.waveDirection = clampedIdx >= (verletPos.length / 2) ? -1 : 1;
        this.lastWaveTick = now;
        entityData.set(DATA_WAVE_POS, (float) clampedIdx);
        entityData.set(DATA_WAVE_AMP, Math.min(1.0F, effectiveAmp));
        wakePhysics();
        if (effectiveAmp >= 0.65F && level() instanceof ServerLevel serverLevel) {
            Vec3 origin = verletPos[clampedIdx];
            serverLevel.playSound(
                    null,
                    origin.x,
                    origin.y,
                    origin.z,
                    ModSounds.MYCORRHIZAL_TREMOR.get(),
                    SoundSource.BLOCKS,
                    0.35F,
                    1.30F);
        }
        return true;
    }

    public boolean injectWaveNear(Vec3 worldPos, float amplitude) {
        syncNodesFromClientDataIfNeeded();
        int idx = HyphalVerletRope.findClosestNodeIndex(verletPos, worldPos);
        return idx >= 0 && injectWave(idx, amplitude);
    }

    /**
     * Dampens seismic wave amplitude and drains nutrient reserves (e.g. via Colony Dialect calls),
     * subject to per-strand cooldown immunity and a grounded nutrient floor.
     */
    public boolean dampenWaveAndNutrient(float waveScale, int nutrientDrain) {
        long now = level().getGameTime();
        if ((now - lastDialectDisruptedTick) < DIALECT_STRAND_IMMUNITY_TICKS) {
            return false;
        }
        float safeScale = Math.max(0.0F, Math.min(1.0F, waveScale));
        float currentAmp = getWaveAmp();
        float nextAmp = currentAmp * safeScale;
        if (nextAmp < 0.05F) {
            nextAmp = 0.0F;
        }
        int currentNutrient = getNutrient();
        int floor = hasRoot() ? MIN_DIALECT_DAMPENED_NUTRIENT : 0;
        int nextNutrient = currentNutrient <= floor
                ? currentNutrient
                : Math.max(floor, currentNutrient - Math.max(0, nutrientDrain));
        boolean changed = (nextAmp != currentAmp) || (nextNutrient != currentNutrient);
        if (!changed) {
            return false;
        }
        entityData.set(DATA_WAVE_AMP, nextAmp);
        setNutrient(nextNutrient);
        lastDialectDisruptedTick = now;
        return true;
    }

    public void interactWithEntity(Entity entity) {
        if (entity == this || entity instanceof HyphalVeinEntity || entity.isSpectator() || !entity.isAlive()) {
            return;
        }
        syncNodesFromClientDataIfNeeded();
        AABB bb = entity.getBoundingBox();
        HyphalVerletRope.applyEntityBoxImpulse(
                verletPos,
                verletPrevPos,
                bb.minX,
                bb.minY,
                bb.minZ,
                bb.maxX,
                bb.maxY,
                bb.maxZ,
                entity.getDeltaMovement(),
                isPinStart(),
                isPinEnd());
        wakePhysics();

        int strength = getEffectiveStrength();
        float turgor = getTurgor();
        boolean isMycelial = entity instanceof MycelialMob || entity instanceof MycelialChimeraEntity;
        boolean isColonyAlly = entity instanceof ColonySymbiontEntity;
        boolean wearingChitinBoots = entity instanceof LivingEntity living
                && living.getItemBySlot(EquipmentSlot.FEET).is(ModItems.CHITIN_BOOTS.get());
        boolean crouching = entity.isCrouching();

        float drag = HyphalPhysics.computeEntityDragFactor(
                strength,
                turgor,
                getMorphology(),
                isSymbioticGraft(),
                isMycelial,
                isColonyAlly,
                wearingChitinBoots,
                crouching);
        Vec3 vel = entity.getDeltaMovement();
        if (drag > 1.0F) {
            double hSq = vel.x * vel.x + vel.z * vel.z;
            if (hSq > 1.0E-4D && hSq < 0.20D) {
                double nx = Math.max(-0.45D, Math.min(0.45D, vel.x * drag));
                double nz = Math.max(-0.45D, Math.min(0.45D, vel.z * drag));
                entity.setDeltaMovement(nx, vel.y, nz);
            }
        } else if (drag < 1.0F) {
            entity.setDeltaMovement(vel.x * drag, vel.y, vel.z * drag);
        }

        if (level() instanceof ServerLevel serverLevel
                && !isSymbioticGraft()
                && !isMycelial
                && !isColonyAlly
                && !crouching
                && !wearingChitinBoots
                && entity instanceof LivingEntity living) {
            double hSq = vel.x * vel.x + vel.z * vel.z;
            long now = serverLevel.getGameTime();
            if (isTendonPrimed()) {
                entityData.set(DATA_PRIMED_TICKS, 0);
                deformClosestNodeToward(living.position(), 0.14D);
                living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 45, 2, false, true));
                Vec3 pull = getMidpointNode().subtract(living.position());
                Vec3 horizPull = new Vec3(pull.x, 0.0D, pull.z);
                if (horizPull.lengthSqr() > 1.0E-4D) {
                    horizPull = horizPull.normalize().scale(0.18D);
                } else {
                    horizPull = Vec3.ZERO;
                }
                living.setDeltaMovement(vel.x * 0.25D + horizPull.x, vel.y, vel.z * 0.25D + horizPull.z);
                injectWaveNear(living.position(), 0.95F);
                Vec3 lp = living.position();
                serverLevel.playSound(
                        null,
                        lp.x,
                        lp.y,
                        lp.z,
                        ModSounds.SUBTERRANEAN_HYPHAL_CREAK.get(),
                        SoundSource.BLOCKS,
                        0.65F,
                        1.65F);
                serverLevel.sendParticles(
                        ModParticles.CHITIN_SHARD.get(), lp.x, lp.y + 0.15D, lp.z, 6, 0.16D, 0.10D, 0.16D, 0.03D);
            } else if (getMorphology().snaresSprintingIntruders()
                    && !isCauterized()
                    && (living.isSprinting() || hSq > 0.045D)
                    && (now - lastSnareTick) >= 30L) {
                lastSnareTick = now;
                deformClosestNodeToward(living.position(), 0.10D);
                living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 35, 1, false, true));
                living.setDeltaMovement(vel.x * 0.35D, vel.y, vel.z * 0.35D);
                injectWaveNear(living.position(), 0.85F);
                Vec3 lp = living.position();
                serverLevel.playSound(
                        null,
                        lp.x,
                        lp.y,
                        lp.z,
                        ModSounds.SUBTERRANEAN_HYPHAL_CREAK.get(),
                        SoundSource.BLOCKS,
                        0.55F,
                        1.55F);
                serverLevel.sendParticles(
                        ModParticles.CHITIN_SHARD.get(), lp.x, lp.y + 0.15D, lp.z, 4, 0.14D, 0.08D, 0.14D, 0.02D);
            }
            double speedSqThresh = getMorphology() == HyphalMorphology.EXPLORATORY ? 0.003D : 0.008D;
            float waveAmp = getMorphology() == HyphalMorphology.EXPLORATORY ? 0.58F : 0.45F;
            if ((hSq > speedSqThresh || entity.fallDistance > 0.5F) && (now - lastStepWaveTick) >= 10L) {
                lastStepWaveTick = now;
                injectWaveNear(entity.position(), waveAmp);
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        // Preserve the last rendered shape before applying authoritative node updates.
        // Otherwise reconciliation is instantaneous instead of interpolated over this tick.
        updateRenderPrevPositions();
        syncNodesFromClientDataIfNeeded(true);
        if (verletPos.length < HyphalVerletRope.MIN_NODE_COUNT) {
            if (!level().isClientSide()) {
                discard();
            }
            return;
        }
        BlockPos rootA = getRootAnchor();
        BlockPos tipB = getTipAnchor();
        if (!level().isClientSide()) {
            checkServerAnchorSupports(rootA, tipB);
        }
        boolean pinA = isPinStart();
        boolean pinB = isPinEnd();
        float currentTurgor = getTurgor();
        double restLen = HyphalVerletRope.effectiveRestLength(
                getRestLength(), entityData.get(DATA_ROUTE_STRAND), pinA && pinB, getMorphology());
        interactWithTouchingEntities();
        if (!pinA
                || !pinB
                || getWaveAmp() >= HyphalPhysics.WAVE_MIN_AMPLITUDE
                || (hasActiveBolus() && tickCount % 4 == 0)
                || (tickCount % 20 == 0 && !level().isClientSide())) {
            wakePhysics();
        }
        HyphalVerletRope.StepOutcome outcome = null;
        if (physicsSleeping
                && (tickCount + getId()) % 10 == 0
                && getMorphology().isSporangial()
                && !isCauterized()
                && getSporangialCharge() >= 0.20F) {
            wakePhysics();
        }
        if (!physicsSleeping) {
            outcome = stepRopeVerlet(rootA, tipB, pinA, pinB, restLen, currentTurgor);
            this.lastMaxStrainSegment = outcome.maxStrainSegmentIndex();
            this.lastKineticEnergy = outcome.kineticEnergy();
            if (!level().isClientSide()) {
                this.workHardening = HyphalVerletRope.stepWorkHardening(
                        this.workHardening, outcome.maxSegmentStrain(), isCauterized(), outcome.inHazardFluid());
                float curTwist = getTwistAngle();
                var nextTwist = HyphalVerletRope.stepCosseratTwist(
                        curTwist,
                        twistVelocity,
                        outcome.maxSegmentStrain(),
                        getMorphology(),
                        isTendonPrimed(),
                        isCauterized());
                this.twistVelocity = nextTwist.velocity();
                if (Math.abs(nextTwist.angle() - curTwist) >= 0.04F
                        || (nextTwist.angle() == 0.0F && curTwist != 0.0F)) {
                    entityData.set(DATA_TWIST_ANGLE, nextTwist.angle());
                }
            }
            recenterEntity();
            if (pinA
                    && pinB
                    && !outcome.inFluid()
                    && getWaveAmp() < HyphalPhysics.WAVE_MIN_AMPLITUDE
                    && Math.abs(getTwistAngle()) < 0.04F
                    && outcome.kineticEnergy() < 1.0E-5D) {
                settleTicks++;
                if (settleTicks >= 15) {
                    physicsSleeping = true;
                }
            } else {
                settleTicks = 0;
            }
        }
        boolean touchedSolid = outcome != null && outcome.touchedSolid();
        if (handleFreeFallCheck(pinA, pinB, touchedSolid)) {
            return;
        }
        if (level().isClientSide()) {
            tickClientVeinEffects(currentTurgor);
            return;
        }
        if (level() instanceof ServerLevel serverLevel) {
            tickServerVeinState(serverLevel, pinA, pinB, restLen, outcome);
        }
    }

    private void updateRenderPrevPositions() {
        if (this.renderPrevPos.length != this.verletPos.length) {
            this.renderPrevPos = this.verletPos.clone();
        } else {
            System.arraycopy(this.verletPos, 0, this.renderPrevPos, 0, this.verletPos.length);
        }
    }

    private void checkServerAnchorSupports(BlockPos rootA, BlockPos tipB) {
        boolean unpinned = false;
        if (isPinStart() && !isAnchorSupported(level(), rootA)) {
            setPinStart(false);
            unpinned = true;
            playAnchorLostCreak(rootA);
        }
        if (isPinEnd() && !isAnchorSupported(level(), tipB)) {
            setPinEnd(false);
            unpinned = true;
            playAnchorLostCreak(tipB);
        }
        if (unpinned) {
            pushNodesToSynchedData();
        }
    }

    private void playAnchorLostCreak(BlockPos anchor) {
        Vec3 lost = computeAnchorVec(level(), anchor);
        level().playSound(
                        null,
                        lost.x,
                        lost.y,
                        lost.z,
                        ModSounds.SUBTERRANEAN_HYPHAL_CREAK.get(),
                        SoundSource.BLOCKS,
                        0.40F,
                        1.15F);
    }

    private void interactWithTouchingEntities() {
        AABB strandBox = getStrandBoundingBox();
        for (LivingEntity living : level().getEntitiesOfClass(LivingEntity.class, strandBox.inflate(0.35D))) {
            if (living.isSpectator() || !living.isAlive()) {
                continue;
            }
            Vec3 lp = living.position();
            int closest = HyphalVerletRope.findClosestNodeIndex(verletPos, lp);
            if (closest >= 0 && verletPos[closest].distanceToSqr(lp) <= 1.21D) {
                interactWithEntity(living);
            }
        }
    }

    /**
     * Resolves Catmull-Rom visual spline nodes, caching collider clearance per tick so
     * multi-pass/high-FPS rendering avoids redundant {@code level.clip()} raycasts.
     */
    public Vec3[] resolveVisualSplineNodes(Vec3[] physicalNodes, int subdivisions) {
        if (physicalNodes.length < 3 || subdivisions <= 1) {
            return physicalNodes;
        }
        if (tickCount != cachedSplineTick || subdivisions != cachedSplineSubdivisions) {
            BlockPos rootA = getRootAnchor();
            BlockPos tipB = getTipAnchor();
            boolean pinA = isPinStart();
            boolean pinB = isPinEnd();
            Vec3[] checked = HyphalVerletRope.safeCatmullRomVisualNodes(
                    physicalNodes, subdivisions, PICK_TOLERANCE * 0.5D, (start, end) -> {
                        HitResult hit = level().clip(new ClipContext(
                                start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
                        if (hit.getType() == HitResult.Type.MISS) {
                            return true;
                        }
                        if (hit instanceof BlockHitResult bhr) {
                            BlockPos hp = bhr.getBlockPos();
                            return (pinA && hp.equals(rootA)) || (pinB && hp.equals(tipB));
                        }
                        return false;
                    });
            cachedSplineSafe = (checked.length > physicalNodes.length);
            cachedSplineTick = tickCount;
            cachedSplineSubdivisions = subdivisions;
            return checked;
        }
        return cachedSplineSafe ? HyphalVerletRope.catmullRomVisualNodes(physicalNodes, subdivisions) : physicalNodes;
    }

    private HyphalVerletRope.StepOutcome stepRopeVerlet(
            BlockPos rootA, BlockPos tipB, boolean pinA, boolean pinB, double restLen, float currentTurgor) {
        Vec3 pA = computeAnchorVec(level(), rootA);
        Vec3 pB = computeAnchorVec(level(), tipB);
        HyphalMorphology morph = getMorphology();
        double segLen = Math.max(
                0.08D,
                (restLen * HyphalVerletRope.computePrimedRestLengthFactor(morph, isTendonPrimed()))
                        / (double) (verletPos.length - 1));
        if (!pinB
                && morph == HyphalMorphology.EXPLORATORY
                && !isCauterized()
                && cachedTropicDir.lengthSqr() > 1.0E-6D) {
            HyphalVerletRope.applyDistalTropicCurl(
                    verletPos,
                    verletPrevPos,
                    cachedTropicDir,
                    HyphalVerletRope.EXPLORATORY_TROPIC_CURL_STRENGTH,
                    pinA,
                    pinB);
        }
        double phase = (tickCount + getId() * 7) * 0.08D;
        if (tickCount == 1 || tickCount % 20 == 0) {
            BlockPos midBp = BlockPos.containing(getMidpointNode());
            boolean sky = level().isLoaded(midBp) && level().canSeeSky(midBp);
            this.cachedWindAmplitude =
                    !sky ? 0.0018D : (level().isThundering() ? 0.0095D : (level().isRaining() ? 0.0062D : 0.0032D));
        }
        int substeps = (!pinA
                        || !pinB
                        || getWaveAmp() >= HyphalPhysics.WAVE_MIN_AMPLITUDE
                        || lastKineticEnergy > 0.008D
                        || lavaHazardTicks > 0)
                ? 2
                : 1;
        float sacCharge = (morph.isSporangial() && !isCauterized())
                ? HyphalVerletRope.effectiveSporangialBreathingLoad(getSporangialCharge(), tickCount)
                : 0.0F;
        HyphalVerletRope.VerletV5StepParams params = HyphalVerletRope.VerletV5StepParams.forMorphology(
                morph,
                currentTurgor,
                isCauterized(),
                pA,
                pB,
                pinA,
                pinB,
                segLen,
                phase,
                cachedWindAmplitude,
                substeps,
                getEffectiveBolusPhase(0.0F),
                getBolusStrength(),
                sacCharge,
                this.workHardening);
        return HyphalVerletRope.stepVerletV5(
                verletPos,
                verletPrevPos,
                params,
                (x, y, z, out) -> resolveVoxelCollision(rootA, tipB, pinA, pinB, x, y, z, out),
                this::sampleFluidAt,
                solverWorkspace);
    }

    private boolean resolveVoxelCollision(
            BlockPos rootA, BlockPos tipB, boolean pinA, boolean pinB, double x, double y, double z, double[] out) {
        BlockPos bp = BlockPos.containing(x, y, z);
        return resolveVoxelBoxAt(bp, rootA, tipB, pinA, pinB, x, y, z, out)
                || ((y - bp.getY()) <= 0.06D && resolveVoxelBoxAt(bp.below(), rootA, tipB, pinA, pinB, x, y, z, out));
    }

    private boolean resolveVoxelBoxAt(
            BlockPos bp,
            BlockPos rootA,
            BlockPos tipB,
            boolean pinA,
            boolean pinB,
            double x,
            double y,
            double z,
            double[] out) {
        if ((pinA && bp.equals(rootA)) || (pinB && bp.equals(tipB)) || !level().isLoaded(bp)) {
            return false;
        }
        VoxelShape shape = level().getBlockState(bp).getCollisionShape(level(), bp);
        if (shape.isEmpty()) {
            return false;
        }
        final double skin = 0.04D;
        final double[] bestPen = {Double.MAX_VALUE};
        final double[] bestPos = {x, y, z};
        final boolean[] hit = {false};

        shape.forAllBoxes((bMinX, bMinY, bMinZ, bMaxX, bMaxY, bMaxZ) -> {
            double minX = bp.getX() + bMinX - skin;
            double minY = bp.getY() + bMinY - skin;
            double minZ = bp.getZ() + bMinZ - skin;
            double maxX = bp.getX() + bMaxX + skin;
            double maxY = bp.getY() + bMaxY + skin;
            double maxZ = bp.getZ() + bMaxZ + skin;

            if (x > minX && x < maxX && y > minY && y <= maxY + 0.005D && z > minZ && z < maxZ) {
                double penTop = Math.max(0.0D, maxY - y);
                double penBot = y - minY;
                double penEast = maxX - x;
                double penWest = x - minX;
                double penSouth = maxZ - z;
                double penNorth = z - minZ;

                double minPen = penTop - 0.03D;
                double rx = x;
                double ry = maxY;
                double rz = z;

                if (penBot < minPen) {
                    minPen = penBot;
                    rx = x;
                    ry = minY - 0.01D;
                    rz = z;
                }
                if (penEast < minPen) {
                    minPen = penEast;
                    rx = maxX + 0.01D;
                    ry = y;
                    rz = z;
                }
                if (penWest < minPen) {
                    minPen = penWest;
                    rx = minX - 0.01D;
                    ry = y;
                    rz = z;
                }
                if (penSouth < minPen) {
                    minPen = penSouth;
                    rx = x;
                    ry = y;
                    rz = maxZ + 0.01D;
                }
                if (penNorth < minPen) {
                    minPen = penNorth;
                    rx = x;
                    ry = y;
                    rz = minZ - 0.01D;
                }

                if (minPen < bestPen[0]) {
                    bestPen[0] = minPen;
                    bestPos[0] = rx;
                    bestPos[1] = ry;
                    bestPos[2] = rz;
                    hit[0] = true;
                }
            }
        });

        if (hit[0]) {
            out[0] = bestPos[0];
            out[1] = bestPos[1];
            out[2] = bestPos[2];
            out[3] = 0.55D;
            return true;
        }
        return false;
    }

    private boolean sampleFluidAt(double x, double y, double z, double[] out) {
        BlockPos bp = BlockPos.containing(x, y, z);
        if (!level().isLoaded(bp)) {
            return false;
        }
        FluidState fs = level().getFluidState(bp);
        if (fs.isEmpty()) {
            return false;
        }
        double fluidTop = bp.getY() + fs.getHeight(level(), bp);
        if (y > fluidTop + 0.05D) {
            return false;
        }
        Vec3 flow = fs.getFlow(level(), bp);
        out[0] = flow.x;
        out[1] = flow.y;
        out[2] = flow.z;
        if (fs.is(FluidTags.LAVA)) {
            out[3] = 0.015D;
            out[4] = 0.72D;
            out[5] = 1.0D;
        } else {
            out[3] = 0.028D;
            out[4] = 0.84D;
            out[5] = 0.0D;
        }
        return true;
    }

    private boolean handleFreeFallCheck(boolean pinA, boolean pinB, boolean touchedSolid) {
        if (pinA || pinB) {
            freeFallTicks = 0;
            return false;
        }
        freeFallTicks++;
        if (!level().isClientSide() && ((freeFallTicks >= 3 && touchedSolid) || freeFallTicks >= 40)) {
            disintegrateWithSpores();
            return true;
        }
        return false;
    }

    private void tickClientVeinEffects(float currentTurgor) {
        HyphalMorphology currentMorph = getMorphology();
        if (currentMorph != visualObservedMorphology) {
            visualPrevMorphology = visualObservedMorphology;
            visualObservedMorphology = currentMorph;
            morphTransitionTicks = 0;
        } else if (morphTransitionTicks < 20) {
            morphTransitionTicks++;
        }
        float waveAmp = getWaveAmp();
        float wavePos = getWavePos();
        if (waveAmp >= HyphalPhysics.WAVE_MIN_AMPLITUDE
                && wavePos >= 0.0F
                && tickCount % HyphalPhysics.WAVE_STEP_TICKS == 0) {
            HyphalVerletRope.applyTransverseWaveImpulse(
                    verletPos, verletPrevPos, wavePos, waveAmp, waveDirection, isPinStart(), isPinEnd());
            wakePhysics();
        }
        if (currentTurgor < 0.70F || !hasRoot() || verletPos.length < HyphalVerletRope.MIN_NODE_COUNT) {
            return;
        }
        double densityScale = MycelialClientConfig.particleDensityScale();
        if (random.nextDouble() < 0.035D * densityScale) {
            Vec3 n = verletPos[random.nextInt(verletPos.length)];
            level().addParticle(
                            ModParticles.SPORE_MOTE.get(),
                            n.x + (random.nextDouble() - 0.5D) * 0.08D,
                            n.y - 0.04D,
                            n.z + (random.nextDouble() - 0.5D) * 0.08D,
                            0.0D,
                            -0.025D,
                            0.0D);
        }
        if (random.nextDouble() < 0.004D * densityScale) {
            Vec3 mid = getMidpointNode();
            level().playLocalSound(
                            mid.x,
                            mid.y,
                            mid.z,
                            ModSounds.CAVERN_SPORE_DRIP.get(),
                            SoundSource.BLOCKS,
                            0.18F,
                            1.1F + random.nextFloat() * 0.3F,
                            false);
        }
    }

    private void tickServerVeinState(
            ServerLevel serverLevel,
            boolean pinA,
            boolean pinB,
            double restLen,
            @Nullable HyphalVerletRope.StepOutcome outcome) {
        if (outcome != null && outcome.inHazardFluid()) {
            lavaHazardTicks++;
            if (lavaHazardTicks % 5 == 0) {
                setTurgor(getTurgor() - 0.10F);
                Vec3 mid = getMidpointNode();
                serverLevel.sendParticles(
                        ModParticles.SPORE_MOTE.get(), mid.x, mid.y + 0.1D, mid.z, 2, 0.1D, 0.08D, 0.1D, 0.02D);
            }
            if (lavaHazardTicks >= 25) {
                disintegrateWithSpores();
                return;
            }
        } else {
            lavaHazardTicks = 0;
        }
        if (tickServerTensionAndSnap(serverLevel, pinA, pinB, restLen)) {
            return;
        }
        // Traveling mechanical/seismic wave step every WAVE_STEP_TICKS
        float waveAmp = getWaveAmp();
        float wavePos = getWavePos();
        if (waveAmp >= HyphalPhysics.WAVE_MIN_AMPLITUDE
                && wavePos >= 0.0F
                && tickCount % HyphalPhysics.WAVE_STEP_TICKS == 0) {
            tickTravelingWaveStep(serverLevel, waveAmp, wavePos);
        }
        int primed = entityData.get(DATA_PRIMED_TICKS);
        if (primed > 0) {
            if (getMorphology() != HyphalMorphology.TENDON || isCauterized() || isSymbioticGraft()) {
                entityData.set(DATA_PRIMED_TICKS, 0);
                wakePhysics();
            } else {
                int nextPrimed = primed - 1;
                entityData.set(DATA_PRIMED_TICKS, nextPrimed);
                if (nextPrimed == 0) {
                    wakePhysics();
                }
            }
        }
        if (hasActiveBolus()) {
            tickArterialBolusDelivery(serverLevel);
        }
        if (getMorphology().isSporangial() && hasRoot() && !isCauterized()) {
            tickSporangialSac(serverLevel);
        } else if (sporangialCharge > 0.0F) {
            setSporangialCharge(0.0F);
        }
        if ((tickCount + getId()) % 10 == 0) {
            tickExploratorySensoryAntenna(serverLevel);
            refreshDistalTropicDirection(serverLevel);
        }
        // Periodic turgor, cauterization & morphology recalculation (every 20 ticks, staggered per entity)
        if ((tickCount + getId()) % 20 == 0) {
            recomputeTurgor(serverLevel);
            checkThermalAndPhotophobicCauterization(serverLevel);
            refreshMorphology(serverLevel, !isSymbioticGraft() && !isAnastomosed());
        }
        tickRootWitherOrGrowth(serverLevel);
        tickThigmotropicReanchor(serverLevel, outcome);
    }

    public void cauterizeStrand() {
        if (isCauterized()) {
            return;
        }
        setCauterized(true);
        setSporangialCharge(0.0F);
        setTurgor(getTurgor() - 0.35F);
        wakePhysics();
        if (level() instanceof ServerLevel serverLevel) {
            Vec3 tip = verletPos.length > 0 ? verletPos[verletPos.length - 1] : position();
            serverLevel.sendParticles(
                    ModParticles.HIVE_EMBER.get(), tip.x, tip.y + 0.08D, tip.z, 5, 0.12D, 0.08D, 0.12D, 0.02D);
            serverLevel.playSound(
                    null, tip.x, tip.y, tip.z, ModSounds.SPORE_VENT_PUFF.get(), SoundSource.BLOCKS, 0.35F, 1.60F);
            HyphalVascularNetwork.reconcileLocalConnectivity(serverLevel, blockPosition(), 18.0D);
        }
    }

    public void checkThermalAndPhotophobicCauterization(ServerLevel serverLevel) {
        if (isCauterized() || !hasRoot()) {
            return;
        }
        BlockPos mid = BlockPos.containing(getMidpointNode());
        BlockPos tip = getTipAnchor();
        if ((sampleWaterAndHeatNearby(serverLevel, mid) & 2) != 0
                || (sampleWaterAndHeatNearby(serverLevel, tip) & 2) != 0) {
            cauterizeStrand();
            return;
        }
        if (!isSymbioticGraft() && getMorphology() == HyphalMorphology.EXPLORATORY && serverLevel.isLoaded(tip)) {
            int effectiveLight = Math.max(
                    serverLevel.getBrightness(LightLayer.BLOCK, tip),
                    HyphalSiegeDirector.measureEffectiveBlockLight(serverLevel, tip));
            if (effectiveLight >= HyphalPhysics.PHOTOPHOBIC_CAUTERIZE_LIGHT) {
                cauterizeStrand();
            }
        }
    }

    public void refreshMorphology(ServerLevel serverLevel) {
        refreshMorphology(serverLevel, false);
    }

    public void refreshMorphology(ServerLevel serverLevel, boolean applyHysteresis) {
        HiveMindSavedData hive = HiveMindSavedData.get(serverLevel);
        double span = computeAnchorVec(serverLevel, getRootAnchor())
                .distanceTo(computeAnchorVec(serverLevel, getTipAnchor()));
        HiveDoctrine doctrine = HiveDoctrine.evaluate(hive, serverLevel.getGameTime(), false);
        float sporeSat = 0.0F;
        float trauma = 0.0F;
        var chunk = serverLevel.getChunkAt(blockPosition());
        if (chunk.hasData(ModAttachments.CHUNK_EPIGENETICS)) {
            ChunkEpigeneticsData epi = chunk.getData(ModAttachments.CHUNK_EPIGENETICS);
            sporeSat = epi.getSporeSaturation();
            trauma = epi.getPurificationTrauma();
        }
        boolean feedsNode = hive.getBlindSpotSite(getTipAnchor()) != null
                || (serverLevel.isLoaded(getTipAnchor())
                        && serverLevel.getBlockEntity(getTipAnchor()) instanceof SynapticNodeBlockEntity);
        boolean nearSporangial = hasAdjacentSporangialAnchor(serverLevel, getRootAnchor())
                || hasAdjacentSporangialAnchor(serverLevel, getTipAnchor());
        HyphalMorphology target = HyphalPhysics.resolveMorphology(
                isPinStart(),
                isPinEnd(),
                isAnastomosed(),
                feedsNode,
                isSymbioticGraft(),
                getEffectiveStrength(),
                getNutrient(),
                getTurgor(),
                span,
                doctrine,
                sporeSat,
                trauma,
                nearSporangial);
        HyphalPhysics.MorphologyTransition transition = HyphalPhysics.stepMorphologyHysteresis(
                getMorphology(), pendingMorphology, pendingMorphologySteps, target, !applyHysteresis);
        this.pendingMorphology = transition.pending();
        this.pendingMorphologySteps = transition.pendingCount();
        if (transition.changed()) {
            HyphalMorphology next = transition.active();
            setMorphology(next);
            emitMorphogenesisCue(serverLevel, next);
        }
    }

    private void emitMorphogenesisCue(ServerLevel serverLevel, HyphalMorphology next) {
        Vec3 mid = getMidpointNode();
        switch (next) {
            case TENDON -> {
                serverLevel.sendParticles(
                        ModParticles.CHITIN_SHARD.get(), mid.x, mid.y + 0.08D, mid.z, 5, 0.14D, 0.08D, 0.14D, 0.02D);
                serverLevel.playSound(
                        null,
                        mid.x,
                        mid.y,
                        mid.z,
                        ModSounds.SUBTERRANEAN_HYPHAL_CREAK.get(),
                        SoundSource.BLOCKS,
                        0.32F,
                        1.25F);
            }
            case ARTERIAL -> {
                serverLevel.sendParticles(
                        ModParticles.SYNAPSE_SPARK.get(), mid.x, mid.y + 0.08D, mid.z, 5, 0.14D, 0.08D, 0.14D, 0.02D);
                serverLevel.playSound(
                        null,
                        mid.x,
                        mid.y,
                        mid.z,
                        ModSounds.MYCORRHIZAL_TREMOR.get(),
                        SoundSource.BLOCKS,
                        0.24F,
                        1.45F);
            }
            case EXPLORATORY -> serverLevel.sendParticles(
                    ModParticles.SPORE_MOTE.get(), mid.x, mid.y + 0.08D, mid.z, 4, 0.12D, 0.06D, 0.12D, 0.01D);
            case SPORANGIAL -> {
                serverLevel.sendParticles(
                        ModParticles.SPORE_MOTE.get(), mid.x, mid.y + 0.08D, mid.z, 6, 0.14D, 0.08D, 0.14D, 0.02D);
                serverLevel.playSound(
                        null, mid.x, mid.y, mid.z, ModSounds.SPORE_VENT_PUFF.get(), SoundSource.BLOCKS, 0.28F, 1.15F);
            }
        }
    }

    private static boolean hasAdjacentSporangialAnchor(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return false;
        }
        if (isSporangialAnchorBlock(level.getBlockState(pos))) {
            return true;
        }
        BlockPos.MutableBlockPos adj = new BlockPos.MutableBlockPos();
        for (Direction dir : MycelialDirections.ALL) {
            adj.setWithOffset(pos, dir);
            if (level.isLoaded(adj) && isSporangialAnchorBlock(level.getBlockState(adj))) {
                return true;
            }
        }
        return false;
    }

    private static boolean isSporangialAnchorBlock(BlockState state) {
        Block block = state.getBlock();
        return block == ModBlocks.SPORE_VENT.get()
                || block == ModBlocks.SPORE_BULB.get()
                || block == ModBlocks.RECLAIMED_BLOOM.get();
    }

    private void deformClosestNodeToward(Vec3 targetPos, double magnitude) {
        if (verletPos.length < 3 || verletPrevPos.length != verletPos.length) {
            return;
        }
        int idx = HyphalVerletRope.findClosestNodeIndex(verletPos, targetPos);
        if (idx <= 0 || idx >= verletPos.length - 1) {
            return;
        }
        Vec3 delta = targetPos.subtract(verletPos[idx]);
        if (delta.lengthSqr() > 1.0E-4D) {
            verletPrevPos[idx] = verletPrevPos[idx].subtract(delta.normalize().scale(magnitude));
            wakePhysics();
        }
    }

    private void tickSporangialSac(ServerLevel serverLevel) {
        float prev = sporangialCharge;
        if (prev < 1.0F) {
            float next = Math.min(1.0F, prev + HyphalPhysics.SPORANGIAL_MATURATION_STEP);
            sporangialCharge = next;
            if (tickCount % 5 == 0
                    || (prev < HyphalPhysics.SPORANGIAL_HARVEST_THRESHOLD
                            && next >= HyphalPhysics.SPORANGIAL_HARVEST_THRESHOLD)
                    || next >= 1.0F) {
                entityData.set(DATA_SPORANGIAL_CHARGE, next);
            }
        }
        if ((tickCount + getId()) % 10 != 0
                || !HyphalPhysics.canBurstSporangialCloud(
                        getMorphology(), hasRoot(), isCauterized(), sporangialCharge)) {
            return;
        }
        Vec3 center = getMidpointNode();
        AABB cloudBox = new AABB(center, center).inflate(4.0D);
        if (isSymbioticGraft()) {
            boolean healedAny = false;
            for (LivingEntity ally : serverLevel.getEntitiesOfClass(LivingEntity.class, cloudBox)) {
                if (!ally.isAlive() || !(ally instanceof Player || ally instanceof ColonySymbiontEntity)) {
                    continue;
                }
                if (ally.getHealth() < ally.getMaxHealth()
                        || ally.hasEffect(MobEffects.POISON)
                        || ally.hasEffect(MobEffects.WEAKNESS)) {
                    ally.heal(2.0F);
                    ally.removeEffect(MobEffects.POISON);
                    ally.removeEffect(MobEffects.WEAKNESS);
                    healedAny = true;
                }
            }
            if (healedAny) {
                setSporangialCharge(0.0F);
                serverLevel.sendParticles(
                        ModParticles.SYNAPSE_SPARK.get(),
                        center.x,
                        center.y + 0.15D,
                        center.z,
                        8,
                        0.55D,
                        0.25D,
                        0.55D,
                        0.03D);
                serverLevel.playSound(
                        null,
                        center.x,
                        center.y,
                        center.z,
                        ModSounds.SPORE_VENT_PUFF.get(),
                        SoundSource.BLOCKS,
                        0.45F,
                        1.35F);
            }
            return;
        }
        boolean hitIntruder = false;
        for (LivingEntity intruder : serverLevel.getEntitiesOfClass(LivingEntity.class, cloudBox)) {
            if (intruder.isSpectator()
                    || !intruder.isAlive()
                    || intruder instanceof MycelialMob
                    || intruder instanceof MycelialChimeraEntity
                    || intruder instanceof ColonySymbiontEntity
                    || intruder.isCrouching()
                    || intruder.getItemBySlot(EquipmentSlot.FEET).is(ModItems.CHITIN_BOOTS.get())) {
                continue;
            }
            intruder.addEffect(new MobEffectInstance(MobEffects.GLOWING, 80, 0, false, true));
            intruder.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, true));
            hitIntruder = true;
        }
        if (hitIntruder) {
            setSporangialCharge(0.0F);
            serverLevel.sendParticles(
                    ModParticles.SPORE_MOTE.get(),
                    center.x,
                    center.y + 0.15D,
                    center.z,
                    10,
                    0.65D,
                    0.30D,
                    0.65D,
                    0.04D);
            serverLevel.playSound(
                    null,
                    center.x,
                    center.y,
                    center.z,
                    ModSounds.SPORE_VENT_PUFF.get(),
                    SoundSource.BLOCKS,
                    0.50F,
                    0.90F);
            HiveBlackboard.getInfluenceMap(serverLevel).addInfluence(BlockPos.containing(center), 0.10F, 0.25F, 0.22F);
        }
    }

    private void refreshDistalTropicDirection(ServerLevel serverLevel) {
        if (!hasRoot()
                || isCauterized()
                || isPinEnd()
                || getMorphology() != HyphalMorphology.EXPLORATORY
                || verletPos.length < HyphalVerletRope.MIN_NODE_COUNT) {
            cachedTropicDir = Vec3.ZERO;
            return;
        }
        BlockPos tipBp = BlockPos.containing(verletPos[verletPos.length - 1]);
        if (!serverLevel.isLoaded(tipBp)) {
            cachedTropicDir = Vec3.ZERO;
            return;
        }
        int tipLight = serverLevel.getBrightness(LightLayer.BLOCK, tipBp);
        BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();
        if (tipLight >= HyphalAdaptiveArchitectureEngine.PHOTOPHOBIC_STALL_LIGHT) {
            int darkest = tipLight;
            Direction bestDir = null;
            for (Direction dir : MycelialDirections.ALL) {
                probe.setWithOffset(tipBp, dir);
                if (!serverLevel.isLoaded(probe)) {
                    continue;
                }
                int neighborLight = serverLevel.getBrightness(LightLayer.BLOCK, probe);
                if (neighborLight < darkest) {
                    darkest = neighborLight;
                    bestDir = dir;
                }
            }
            cachedTropicDir = bestDir != null ? Vec3.atLowerCornerOf(bestDir.getNormal()) : Vec3.ZERO;
            return;
        }
        for (int dist = 1; dist <= 2; dist++) {
            for (Direction dir : MycelialDirections.ALL) {
                probe.setWithOffset(tipBp, dir.getStepX() * dist, dir.getStepY() * dist, dir.getStepZ() * dist);
                if (serverLevel.isLoaded(probe) && isAnchorSupported(serverLevel, probe)) {
                    cachedTropicDir = Vec3.atLowerCornerOf(dir.getNormal());
                    return;
                }
            }
        }
        cachedTropicDir = Vec3.ZERO;
    }

    private void tickExploratorySensoryAntenna(ServerLevel serverLevel) {
        HyphalMorphology morph = getMorphology();
        double radius = morph.sensoryRadius();
        if (radius <= 0.0D
                || !hasRoot()
                || isCauterized()
                || isSymbioticGraft()
                || verletPos.length < HyphalVerletRope.MIN_NODE_COUNT) {
            return;
        }
        long now = serverLevel.getGameTime();
        if ((now - lastSensoryAlertTick) < 40L) {
            return;
        }
        Vec3 tipVec = verletPos[verletPos.length - 1];
        AABB sensorBox = new AABB(tipVec, tipVec).inflate(radius);
        for (LivingEntity living : serverLevel.getEntitiesOfClass(LivingEntity.class, sensorBox)) {
            if (living.isSpectator()
                    || !living.isAlive()
                    || living instanceof MycelialMob
                    || living instanceof MycelialChimeraEntity
                    || living instanceof ColonySymbiontEntity
                    || living.isCrouching()
                    || living.getItemBySlot(EquipmentSlot.FEET).is(ModItems.CHITIN_BOOTS.get())) {
                continue;
            }
            lastSensoryAlertTick = now;
            injectWave(verletPos.length - 1, 0.52F);
            if (!isPinEnd()) {
                Vec3 toward = living.position().subtract(tipVec);
                if (toward.lengthSqr() > 1.0E-4D) {
                    Vec3 nudge = toward.normalize().scale(0.035D);
                    verletPrevPos[verletPos.length - 1] = verletPrevPos[verletPos.length - 1].subtract(nudge);
                    wakePhysics();
                }
            }
            serverLevel.sendParticles(
                    ModParticles.SYNAPSE_SPARK.get(),
                    tipVec.x,
                    tipVec.y + 0.08D,
                    tipVec.z,
                    3,
                    0.10D,
                    0.05D,
                    0.10D,
                    0.01D);
            HiveBlackboard.getInfluenceMap(serverLevel).addInfluence(BlockPos.containing(tipVec), 0.06F, 0.18F, 0.16F);
            primeNearbyTendons(serverLevel, tipVec, HyphalPhysics.TENDON_PRIMED_TICKS);
            return;
        }
    }

    private void primeNearbyTendons(ServerLevel serverLevel, Vec3 tipVec, int ticks) {
        AABB box = new AABB(tipVec, tipVec).inflate(5.0D);
        for (HyphalVeinEntity neighbor : serverLevel.getEntitiesOfClass(HyphalVeinEntity.class, box)) {
            if (neighbor != this
                    && !neighbor.isRemoved()
                    && neighbor.hasRoot()
                    && neighbor.getMorphology() == HyphalMorphology.TENDON
                    && !neighbor.isCauterized()
                    && !neighbor.isSymbioticGraft()) {
                neighbor.primeTendon(ticks);
            }
        }
    }

    private void tickArterialBolusDelivery(ServerLevel serverLevel) {
        if (verletPos.length < HyphalVerletRope.MIN_NODE_COUNT) {
            return;
        }
        int cycle = Math.floorDiv(tickCount + getId() * 13, 40);
        if (lastBolusCycle < 0) {
            lastBolusCycle = cycle;
            return;
        }
        if (cycle <= lastBolusCycle) {
            return;
        }
        lastBolusCycle = cycle;
        Vec3 tipVec = verletPos[verletPos.length - 1];
        HyphalVascularNetwork.relayArterialBolus(serverLevel, this, tipVec);
        AABB healBox = new AABB(tipVec, tipVec).inflate(3.5D);
        if (isSymbioticGraft()) {
            for (ColonySymbiontEntity symbiont : serverLevel.getEntitiesOfClass(ColonySymbiontEntity.class, healBox)) {
                if (symbiont.isAlive() && symbiont.getHealth() < symbiont.getMaxHealth()) {
                    symbiont.heal(1.0F);
                    serverLevel.sendParticles(
                            ModParticles.SYNAPSE_SPARK.get(),
                            symbiont.getX(),
                            symbiont.getY() + 0.6D,
                            symbiont.getZ(),
                            3,
                            0.12D,
                            0.12D,
                            0.12D,
                            0.01D);
                    return;
                }
            }
            return;
        }
        for (MycelialMob mob : serverLevel.getEntitiesOfClass(MycelialMob.class, healBox)) {
            if (mob.isAlive() && mob.getHealth() < mob.getMaxHealth()) {
                mob.heal(1.0F);
                serverLevel.sendParticles(
                        ModParticles.SPORE_MOTE.get(),
                        mob.getX(),
                        mob.getY() + 0.6D,
                        mob.getZ(),
                        3,
                        0.12D,
                        0.12D,
                        0.12D,
                        0.01D);
                return;
            }
        }
    }

    private void tickThigmotropicReanchor(ServerLevel serverLevel, @Nullable HyphalVerletRope.StepOutcome outcome) {
        if (!hasRoot()
                || isCauterized()
                || !isPinStart()
                || isPinEnd()
                || verletPos.length < HyphalVerletRope.MIN_NODE_COUNT
                || (serverLevel.getGameTime() - lastSeverTick) < 30L) {
            tipContactTicks = 0;
            return;
        }
        if (outcome != null && outcome.tipTouchedSolid()) {
            tipContactTicks++;
        } else {
            tipContactTicks = 0;
            return;
        }
        if (tipContactTicks < 12) {
            return;
        }
        Vec3 tipVec = verletPos[verletPos.length - 1];
        BlockPos candidate = BlockPos.containing(tipVec);
        BlockPos rootAnchor = getRootAnchor();
        if (!serverLevel.isLoaded(candidate)
                || candidate.equals(rootAnchor)
                || candidate.distSqr(rootAnchor) < 1.5D
                || !isAnchorSupported(serverLevel, candidate)
                || PurificationZoneTracker.get(serverLevel).isProtected(candidate)) {
            return;
        }
        Vec3 tipAnchorVec = computeAnchorVec(serverLevel, candidate);
        Vec3 rootAnchorVec = computeAnchorVec(serverLevel, rootAnchor);
        verletPos[verletPos.length - 1] = tipAnchorVec;
        verletPrevPos[verletPos.length - 1] = tipAnchorVec;
        double newRest = Math.max(
                0.8D,
                Math.max(HyphalVerletRope.computeTotalLength(verletPos), rootAnchorVec.distanceTo(tipAnchorVec))
                        * 1.12D);

        entityData.set(DATA_TIP_ANCHOR, candidate.immutable());
        setPinEnd(true);
        entityData.set(DATA_REST_LENGTH, (float) newRest);
        tipContactTicks = 0;
        wakePhysics();
        pushNodesToSynchedData();
        serverLevel.playSound(
                null,
                tipVec.x,
                tipVec.y,
                tipVec.z,
                ModSounds.SUBTERRANEAN_HYPHAL_CREAK.get(),
                SoundSource.BLOCKS,
                0.25F,
                1.35F);
        serverLevel.sendParticles(
                ModParticles.SPORE_MOTE.get(), tipVec.x, tipVec.y + 0.05D, tipVec.z, 3, 0.08D, 0.05D, 0.08D, 0.01D);
        HyphalVascularNetwork.tryAnastomoseTip(serverLevel, this);
        refreshMorphology(serverLevel);
    }

    private boolean tickServerTensionAndSnap(ServerLevel serverLevel, boolean pinA, boolean pinB, double restLen) {
        double tension = HyphalVerletRope.computeTensionRatio(verletPos, restLen);
        entityData.set(DATA_TENSION_RATIO, (float) tension);
        if (pinA && pinB && tension > 1.25D) {
            long now = serverLevel.getGameTime();
            if ((now - lastCreakTick) >= 50L) {
                lastCreakTick = now;
                Vec3 mid = getMidpointNode();
                float creakPitch = 0.95F + (float) Math.min(0.45D, (tension - 1.25D) * 0.4D);
                serverLevel.playSound(
                        null,
                        mid.x,
                        mid.y,
                        mid.z,
                        ModSounds.SUBTERRANEAN_HYPHAL_CREAK.get(),
                        SoundSource.BLOCKS,
                        0.30F,
                        creakPitch);
            }
        }
        if (pinA && pinB && HyphalVerletRope.shouldSnap(tension, getMorphology().maxTensionRatio())) {
            int idx = (lastMaxStrainSegment >= 0 && lastMaxStrainSegment < verletPos.length - 1)
                    ? lastMaxStrainSegment
                    : (verletPos.length / 2);
            Vec3 snapPoint = verletPos.length >= 2 ? verletPos[idx].lerp(verletPos[idx + 1], 0.5D) : getMidpointNode();
            float whiplash = HyphalPhysics.computeTendonWhiplashDamage(
                    getMorphology(), isCauterized(), isSymbioticGraft(), tension);
            if (whiplash > 0.0F) {
                AABB whipBox = new AABB(snapPoint, snapPoint).inflate(HyphalPhysics.TENDON_WHIPLASH_RADIUS);
                for (LivingEntity target : serverLevel.getEntitiesOfClass(LivingEntity.class, whipBox)) {
                    if (target.isSpectator()
                            || !target.isAlive()
                            || target instanceof MycelialMob
                            || target instanceof MycelialChimeraEntity
                            || target instanceof ColonySymbiontEntity) {
                        continue;
                    }
                    target.hurt(serverLevel.damageSources().generic(), whiplash);
                    Vec3 push = target.position().subtract(snapPoint);
                    Vec3 horiz = new Vec3(push.x, 0.0D, push.z);
                    if (horiz.lengthSqr() > 1.0E-4D) {
                        horiz = horiz.normalize().scale(0.35D);
                        target.setDeltaMovement(
                                target.getDeltaMovement().x + horiz.x,
                                target.getDeltaMovement().y + 0.12D,
                                target.getDeltaMovement().z + horiz.z);
                    }
                }
                serverLevel.sendParticles(
                        ModParticles.CHITIN_SHARD.get(),
                        snapPoint.x,
                        snapPoint.y + 0.1D,
                        snapPoint.z,
                        8,
                        0.25D,
                        0.15D,
                        0.25D,
                        0.05D);
                serverLevel.playSound(
                        null,
                        snapPoint.x,
                        snapPoint.y,
                        snapPoint.z,
                        ModSounds.SUBTERRANEAN_HYPHAL_CREAK.get(),
                        SoundSource.BLOCKS,
                        0.75F,
                        1.70F);
            }
            if (verletPos.length >= 4 && hasRoot()) {
                severAt(snapPoint, null, ItemStack.EMPTY);
            } else {
                disintegrateWithSpores();
            }
            return true;
        }
        return false;
    }

    private void tickTravelingWaveStep(ServerLevel serverLevel, float waveAmp, float wavePos) {
        int idx = Math.max(0, Math.min(verletPos.length - 1, Math.round(wavePos)));
        HyphalVerletRope.applyTransverseWaveImpulse(
                verletPos, verletPrevPos, wavePos, waveAmp, waveDirection, isPinStart(), isPinEnd());
        wakePhysics();
        Vec3 nodeVec = verletPos[idx];
        BlockPos nodeBlock = BlockPos.containing(nodeVec);
        if (HyphalPhysics.shouldDetachFromWave(waveAmp, getEffectiveStrength(), getTurgor(), getMorphology())) {
            setPinStart(false);
            setPinEnd(false);
            entityData.set(DATA_WAVE_AMP, 0.0F);
            entityData.set(DATA_WAVE_POS, -1.0F);
            return;
        }
        int color = waveAmp >= 0.65F ? 0xFFE68A1E : 0xFF7B3FE4;
        serverLevel.sendParticles(
                ColorParticleOption.create(ModParticles.HIVE_DUST.get(), color),
                nodeVec.x,
                nodeVec.y + 0.08D,
                nodeVec.z,
                waveAmp >= 0.65F ? 5 : 2,
                0.18D,
                0.08D,
                0.18D,
                0.02D);
        alertHiveNearWaveNode(serverLevel, nodeBlock, waveAmp);
        float nextAmp = HyphalPhysics.nextWaveAmplitude(waveAmp);
        int nextIdx = idx + waveDirection;
        if (nextAmp < HyphalPhysics.WAVE_MIN_AMPLITUDE) {
            entityData.set(DATA_WAVE_AMP, 0.0F);
            entityData.set(DATA_WAVE_POS, -1.0F);
        } else if (nextIdx < 0 || nextIdx >= verletPos.length) {
            propagateWaveToNeighbors(serverLevel, nodeBlock, nodeVec, nextAmp);
            entityData.set(DATA_WAVE_AMP, 0.0F);
            entityData.set(DATA_WAVE_POS, -1.0F);
        } else {
            entityData.set(DATA_WAVE_POS, (float) nextIdx);
            entityData.set(DATA_WAVE_AMP, nextAmp);
        }
    }

    private void propagateWaveToNeighbors(ServerLevel serverLevel, BlockPos nodeBlock, Vec3 nodeVec, float nextAmp) {
        // Hand off wave to adjacent HyphalVeinEntity strands
        for (HyphalVeinEntity neighbor :
                serverLevel.getEntitiesOfClass(HyphalVeinEntity.class, new AABB(nodeBlock).inflate(1.8D))) {
            if (neighbor != this) {
                neighbor.injectWaveNear(nodeVec, nextAmp);
            }
        }
    }

    private void tickRootWitherOrGrowth(ServerLevel serverLevel) {
        // Progressive withering when disconnected from root (<= 60 ticks)
        if (!hasRoot()) {
            setNutrient(0);
            float nextWither = getWitherProgress() + (1.0F / 60.0F);
            entityData.set(DATA_WITHER_PROGRESS, Math.min(1.0F, nextWither));
            if (tickCount % 10 == 0) {
                Vec3 mid = getMidpointNode();
                serverLevel.sendParticles(
                        ModParticles.SPORE_MOTE.get(), mid.x, mid.y + 0.08D, mid.z, 3, 0.25D, 0.10D, 0.25D, 0.02D);
            }
            if (nextWither >= 1.0F) {
                disintegrateWithSpores();
            }
            return;
        }
        long now = serverLevel.getGameTime();
        if (!isSymbioticGraft()) {
            if (lastFedTick < 0L) {
                lastFedTick = now;
            }
            long ticksSinceFed = Math.max(0L, now - lastFedTick);
            if (HyphalPhysics.shouldWitherFromAbandonment(ticksSinceFed, false, isAnastomosed())) {
                setHasRoot(false);
                return;
            }
            if (tickCount % HyphalPhysics.NUTRIENT_DECAY_INTERVAL_TICKS == 0L) {
                int current = getNutrient();
                int decayed = HyphalPhysics.computeDecayedTrafficNutrient(current, ticksSinceFed);
                if (decayed != current) {
                    setNutrient(decayed);
                    recomputeTurgor(serverLevel);
                    refreshMorphology(serverLevel);
                }
            }
        }
        if (verletPos.length < HyphalVerletRope.MAX_NODE_COUNT
                && !isCauterized()
                && !isSymbioticGraft()
                && trailIndex >= 0
                && getNutrient() >= HyphalPhysics.MIN_ACTIVE_GROWTH_NUTRIENT
                && now >= nextGrowthTick) {
            boolean grew = HyphalSiegeDirector.growStrandOneStep(serverLevel, this);
            long interval = Math.max(
                    4L,
                    Math.round(HyphalPhysics.getGrowthIntervalTicks()
                            * getMorphology().growthIntervalFactor()
                            * HyphalPhysics.computeArterialGrowthIntervalFactor(isArterialGrowthBoosted(now))));
            nextGrowthTick = now + interval;
            if (!grew) {
                nextGrowthTick = now + interval * 2L;
            }
        }
    }

    private void alertHiveNearWaveNode(ServerLevel level, BlockPos nodePos, float waveAmp) {
        if (isSymbioticGraft()) {
            return;
        }
        for (BlockPos p : BlockPos.betweenClosed(nodePos.offset(-2, -1, -2), nodePos.offset(2, 1, 2))) {
            if (!level.isLoaded(p)) {
                continue;
            }
            if (level.getBlockEntity(p) instanceof SynapticNodeBlockEntity node
                    && node.getNodeType() != SynapticNodeType.SYMBIOTIC) {
                node.triggerAlert(120);
                HiveBlackboard.getInfluenceMap(level).addInfluence(nodePos, 0.10F, 0.25F * waveAmp, 0.20F);
                return;
            }
        }
        var mobs = level.getEntitiesOfClass(MycelialMob.class, new AABB(nodePos).inflate(4.0D));
        if (!mobs.isEmpty()) {
            HiveBlackboard.getInfluenceMap(level).addInfluence(nodePos, 0.08F, 0.20F * waveAmp, 0.25F);
        }
    }

    public void recomputeTurgor(ServerLevel level) {
        BlockPos midPos = BlockPos.containing(getMidpointNode());
        boolean wet = level.isRainingAt(midPos);
        boolean hot = level.dimension() == Level.NETHER;
        if (!wet || !hot) {
            int flags = sampleWaterAndHeatNearby(level, midPos);
            wet = wet || (flags & 1) != 0;
            hot = hot || (flags & 2) != 0;
        }
        float next = HyphalPhysics.computeTurgor(getNutrient(), wet, hot);
        if (Math.abs(next - getTurgor()) >= 0.05F) {
            setTurgor(next);
        }
    }

    private static int sampleWaterAndHeatNearby(Level level, BlockPos pos) {
        int flags = 0;
        if (level.getFluidState(pos).is(FluidTags.WATER)) {
            flags |= 1;
        }
        BlockPos.MutableBlockPos adj = new BlockPos.MutableBlockPos();
        for (Direction dir : MycelialDirections.ALL) {
            adj.setWithOffset(pos, dir);
            var fluid = level.getFluidState(adj);
            if ((flags & 1) == 0 && fluid.is(FluidTags.WATER)) {
                flags |= 1;
            }
            if ((flags & 2) == 0) {
                if (fluid.is(FluidTags.LAVA)) {
                    flags |= 2;
                } else {
                    BlockState st = level.getBlockState(adj);
                    if (st.is(Blocks.FIRE) || st.is(Blocks.SOUL_FIRE) || st.is(Blocks.MAGMA_BLOCK)) {
                        flags |= 2;
                    }
                }
            }
            if (flags == 3) {
                break;
            }
        }
        return flags;
    }

    /**
     * Severs this strand near {@code hitPos}. If long enough (>= 4 nodes) and rooted,
     * splits into a rooted surviving strand and a disconnected strand that hangs loose
     * and withers within <= 100 ticks. Triggers pressurized spore spray if turgor >= 0.65.
     */
    public int severAt(Vec3 hitPos, @Nullable Player player, ItemStack tool) {
        if (!(level() instanceof ServerLevel serverLevel)) {
            return 0;
        }
        syncNodesFromClientDataIfNeeded();
        this.lastSeverTick = serverLevel.getGameTime();
        this.tipContactTicks = 0;
        wakePhysics();
        boolean interruptedWave = getWavePos() >= 0.0F && getWaveAmp() >= HyphalPhysics.WAVE_MIN_AMPLITUDE;
        if (interruptedWave) {
            entityData.set(DATA_WAVE_AMP, 0.0F);
            entityData.set(DATA_WAVE_POS, -1.0F);
        }
        if (interruptedWave
                && player instanceof net.minecraft.server.level.ServerPlayer
                && !(player instanceof net.neoforged.neoforge.common.util.FakePlayer)) {
            com.alex.mycelialmind.hive.HiveCampaignProgressData.get(serverLevel)
                    .record(com.alex.mycelialmind.hive.HiveCampaignProgressData.Evidence.SIGNAL_INTERRUPTED);
        }
        boolean severingTool = tool.is(Items.SHEARS)
                || HyphalSiegeDirector.isSeveringTool(tool)
                || HyphalSiegeDirector.isRightClickSeveringTool(tool);
        int arterialBonus = HyphalPhysics.computeSeverBiomassBonus(
                getMorphology(), hasRoot(), isCauterized(), getTurgor(), severingTool);
        if (!isCauterized() && HyphalPhysics.isPressurizedForSpray(getTurgor())) {
            HyphalSiegeDirector.triggerPressurizedSpray(serverLevel, BlockPos.containing(hitPos), getTurgor());
        }

        serverLevel.sendParticles(
                ModParticles.SPORE_MOTE.get(), hitPos.x, hitPos.y + 0.05D, hitPos.z, 5, 0.14D, 0.10D, 0.14D, 0.04D);
        serverLevel.playSound(
                null, hitPos.x, hitPos.y, hitPos.z, ModSounds.SPORE_VENT_PUFF.get(), SoundSource.BLOCKS, 0.45F, 1.25F);

        int splitIdx = HyphalVerletRope.findClosestNodeIndex(verletPos, hitPos);
        HyphalVerletRope.SplitResult split = HyphalVerletRope.splitRope(verletPos, splitIdx);
        if (split != null && hasRoot()) {
            BlockPos oldRoot = getRootAnchor();
            BlockPos oldTip = getTipAnchor();
            boolean oldPinStart = isPinStart();
            boolean oldPinEnd = isPinEnd();
            float oldTurgor = getTurgor();
            LongOpenHashSet oldGrowthAnchors = new LongOpenHashSet(growthAnchors);

            // Rooted half remains alive, cut end hangs free with outward snapback recoil
            BlockPos newRootTip = BlockPos.containing(split.rootSegment()[split.rootSegment().length - 1]);
            configureStrand(
                    split.rootSegment(),
                    oldRoot,
                    newRootTip,
                    oldPinStart,
                    false,
                    true,
                    HyphalPhysics.MAX_NUTRIENT,
                    oldTurgor,
                    Math.max(0.6D, HyphalVerletRope.computeTotalLength(split.rootSegment())) * 1.03D);
            growthAnchors.addAll(oldGrowthAnchors);
            double recoilBonus = 1.0D + HyphalVerletRope.computeTwistSeverRecoilBonus(getTwistAngle());
            HyphalVerletRope.applySeverRecoil(this.verletPos, this.verletPrevPos, true, hitPos, 0.14D * recoilBonus);
            this.twistVelocity = 0.0F;
            entityData.set(DATA_TWIST_ANGLE, 0.0F);
            pushNodesToSynchedData();

            // Disconnected half spawns unrooted with cut end free and withers progressively
            BlockPos severedStart = BlockPos.containing(split.severedSegment()[0]);
            HyphalVeinEntity severedHalf = new HyphalVeinEntity(
                    serverLevel,
                    List.of(split.severedSegment()),
                    severedStart,
                    oldTip,
                    false,
                    oldPinEnd,
                    false,
                    0,
                    oldTurgor * 0.5F);
            severedHalf.applyCutRecoil(false, hitPos, 0.16D);
            serverLevel.addFreshEntity(severedHalf);
            if (arterialBonus > 0 || serverLevel.random.nextFloat() < 0.35F) {
                Block.popResource(
                        serverLevel,
                        BlockPos.containing(hitPos),
                        new ItemStack(ModItems.MYCELIAL_BIOMASS.get(), Math.max(1, arterialBonus)));
            }
            HyphalVascularNetwork.reconcileLocalConnectivity(serverLevel, BlockPos.containing(hitPos), 18.0D);
            return split.severedSegment().length;
        }

        int count = verletPos.length;
        if (arterialBonus > 0 || serverLevel.random.nextFloat() < 0.35F) {
            Block.popResource(
                    serverLevel,
                    BlockPos.containing(hitPos),
                    new ItemStack(ModItems.MYCELIAL_BIOMASS.get(), Math.max(1, arterialBonus)));
        }
        HiveMindSavedData.get(serverLevel).severHyphalVein(getRootAnchor(), 0.0, serverLevel.getGameTime());
        disintegrateWithSpores();
        return Math.max(1, count);
    }

    public void disintegrateWithSpores() {
        if (level() instanceof ServerLevel serverLevel) {
            syncNodesFromClientDataIfNeeded();
            int particleCount = HyphalPhysics.isPressurizedForSpray(getTurgor()) ? 6 : 3;
            for (int i = 0; i < verletPos.length; i += Math.max(1, verletPos.length / 4)) {
                Vec3 node = verletPos[i];
                serverLevel.sendParticles(
                        ModParticles.SPORE_MOTE.get(),
                        node.x,
                        node.y + 0.08D,
                        node.z,
                        particleCount,
                        0.16D,
                        0.12D,
                        0.16D,
                        0.03D);
            }
            Vec3 mid = getMidpointNode();
            serverLevel.playSound(
                    null,
                    mid.x,
                    mid.y,
                    mid.z,
                    ModSounds.EPHEMERAL_CHITIN_CRUMBLE.get(),
                    SoundSource.BLOCKS,
                    0.55F,
                    1.30F);
        }
        discard();
        if (level() instanceof ServerLevel serverLevel) {
            HyphalVascularNetwork.reconcileLocalConnectivity(serverLevel, blockPosition(), 18.0D);
        }
    }

    public void applyCutRecoil(boolean atEnd, Vec3 cutPoint, double magnitude) {
        syncNodesFromClientDataIfNeeded();
        HyphalVerletRope.applySeverRecoil(this.verletPos, this.verletPrevPos, atEnd, cutPoint, magnitude);
        wakePhysics();
        pushNodesToSynchedData();
    }

    @Nullable
    public HyphalVerletRope.RaycastHit raycastFromPlayer(Player player) {
        syncNodesFromClientDataIfNeeded();
        return HyphalVerletRope.raycastClosestSegment(
                this.verletPos, player.getEyePosition(), player.getLookAngle(), 6.0D, PICK_TOLERANCE);
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        HyphalVerletRope.RaycastHit hit = raycastFromPlayer(player);
        if (hit == null) {
            return InteractionResult.PASS;
        }
        if (held.is(ModItems.BIO_SCANNER.get())) {
            if (level() instanceof ServerLevel serverLevel) {
                HiveMindSavedData hive = HiveMindSavedData.get(serverLevel);
                BlockPos pos = getRootAnchor();
                net.minecraft.world.level.ChunkPos cp = new net.minecraft.world.level.ChunkPos(pos);
                player.sendSystemMessage(net.minecraft.network.chat.Component.translatable(
                                "message.mycelialmind.scanner_hyphal_vein_inspect",
                                String.format("%.1f", hive.getHyphalDensity(cp)),
                                hive.getHyphalTraversalCount(cp),
                                net.minecraft.network.chat.Component.translatable(
                                        hive.isTrackedHyphalVein(pos)
                                                ? "message.mycelialmind.yes"
                                                : "message.mycelialmind.no"))
                        .withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE));
                String stateKey = isSymbioticGraft()
                        ? "status.mycelialmind.hyphal_state_symbiotic"
                        : (isCauterized()
                                ? "status.mycelialmind.hyphal_state_cauterized"
                                : (isTendonPrimed()
                                        ? "status.mycelialmind.hyphal_state_primed"
                                        : (getMorphology().isSporangial()
                                                        && getSporangialCharge()
                                                                >= HyphalPhysics.SPORANGIAL_HARVEST_THRESHOLD
                                                ? "status.mycelialmind.hyphal_state_sporangial_ready"
                                                : (isAnastomosed()
                                                        ? "status.mycelialmind.hyphal_state_anastomosed"
                                                        : "status.mycelialmind.hyphal_state_active"))));
                player.sendSystemMessage(net.minecraft.network.chat.Component.translatable(
                                "message.mycelialmind.scanner_hyphal_vein_morphology",
                                net.minecraft.network.chat.Component.translatable(
                                        getMorphology().translationKey()),
                                Math.round(getTurgor() * 100.0F),
                                Math.round(getTensionRatio() * 100.0F),
                                net.minecraft.network.chat.Component.translatable(stateKey))
                        .withStyle(net.minecraft.ChatFormatting.AQUA));
                Vec3 hp = hit.hitPoint();
                serverLevel.playSound(
                        null, hp.x, hp.y, hp.z, ModSounds.BIO_SCANNER_PING.get(), SoundSource.PLAYERS, 0.7F, 1.45F);
            }
            return InteractionResult.sidedSuccess(level().isClientSide());
        }
        if ((held.is(ModItems.ROOT_SAP_VIAL.get()) || held.is(ModItems.TRUCE_PHEROMONE.get()))
                && !isSymbioticGraft()
                && hasRoot()) {
            if (level() instanceof ServerLevel serverLevel) {
                setSymbioticGraft(true);
                setCauterized(false);
                setHasRoot(true);
                refreshMorphology(serverLevel);
                if (!player.isCreative() && !player.getAbilities().instabuild) {
                    held.shrink(1);
                }
                Vec3 hp = hit.hitPoint();
                serverLevel.playSound(
                        null, hp.x, hp.y, hp.z, ModSounds.BIO_SCANNER_PING.get(), SoundSource.PLAYERS, 0.7F, 1.25F);
                serverLevel.sendParticles(
                        ModParticles.SYNAPSE_SPARK.get(), hp.x, hp.y + 0.06D, hp.z, 6, 0.14D, 0.08D, 0.14D, 0.02D);
            }
            return InteractionResult.sidedSuccess(level().isClientSide());
        }
        if (held.is(Items.SHEARS) || HyphalSiegeDirector.isRightClickSeveringTool(held)) {
            if (level() instanceof ServerLevel serverLevel) {
                if (HyphalPhysics.canHarvestSporangialSac(
                        getMorphology(), hasRoot(), isCauterized(), getSporangialCharge(), held.is(Items.SHEARS))) {
                    setSporangialCharge(0.0F);
                    Vec3 hp = hit.hitPoint();
                    Block.popResource(serverLevel, BlockPos.containing(hp), new ItemStack(ModItems.LATENT_SPORE.get()));
                    held.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
                    serverLevel.sendParticles(
                            ModParticles.SPORE_MOTE.get(), hp.x, hp.y + 0.08D, hp.z, 6, 0.14D, 0.08D, 0.14D, 0.03D);
                    serverLevel.playSound(
                            null, hp.x, hp.y, hp.z, ModSounds.SPORE_VENT_PUFF.get(), SoundSource.BLOCKS, 0.45F, 1.35F);
                    return InteractionResult.sidedSuccess(false);
                }
                int severed = severAt(hit.hitPoint(), player, held);
                if (severed > 0) {
                    held.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
                    HiveMindSavedData.get(serverLevel)
                            .severHyphalVein(
                                    getRootAnchor(),
                                    HyphalSiegeDirector.isSpecializedMycelialTool(held) ? 18.0D : 12.0D,
                                    serverLevel.getGameTime());
                }
            }
            return InteractionResult.sidedSuccess(level().isClientSide());
        }
        return super.interact(player, hand);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isInvulnerableTo(source)) {
            return false;
        }
        Vec3 hitPos;
        if (source.getEntity() instanceof Player player && source.isDirect()) {
            HyphalVerletRope.RaycastHit hit = raycastFromPlayer(player);
            if (hit == null) {
                return false;
            }
            hitPos = hit.hitPoint();
        } else {
            hitPos = source.getSourcePosition() != null ? source.getSourcePosition() : getMidpointNode();
        }
        if (level() instanceof ServerLevel serverLevel) {
            Player player = source.getEntity() instanceof Player p ? p : null;
            ItemStack tool = player != null ? player.getMainHandItem() : ItemStack.EMPTY;
            if (source.is(DamageTypeTags.IS_FIRE)) {
                cauterizeStrand();
                if (amount < 2.0F) {
                    return true;
                }
            }
            boolean isSeveringTool = tool.is(Items.SHEARS)
                    || HyphalSiegeDirector.isSeveringTool(tool)
                    || HyphalSiegeDirector.isRightClickSeveringTool(tool);
            if (player != null
                    && HyphalPhysics.canTendonResistHit(
                            getMorphology(), isSymbioticGraft(), isCauterized(), amount, isSeveringTool)) {
                injectWaveNear(hitPos, 0.75F);
                HyphalVerletRope.applyTransverseWaveImpulse(
                        verletPos, verletPrevPos, verletPos.length * 0.5F, 0.85F, 1, isPinStart(), isPinEnd());
                wakePhysics();
                pushNodesToSynchedData();
                serverLevel.playSound(
                        null,
                        hitPos.x,
                        hitPos.y,
                        hitPos.z,
                        ModSounds.SUBTERRANEAN_HYPHAL_CREAK.get(),
                        SoundSource.BLOCKS,
                        0.60F,
                        1.45F);
                return true;
            }
            severAt(hitPos, player, tool);
        }
        return true;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 80.0D * 80.0D;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        BlockPos r = tag.contains(TAG_ROOT_ANCHOR) ? BlockPos.of(tag.getLong(TAG_ROOT_ANCHOR)) : blockPosition();
        BlockPos t = tag.contains(TAG_TIP_ANCHOR) ? BlockPos.of(tag.getLong(TAG_TIP_ANCHOR)) : blockPosition();
        boolean pStart = !tag.contains(TAG_PIN_START) || tag.getBoolean(TAG_PIN_START);
        boolean pEnd = !tag.contains(TAG_PIN_END) || tag.getBoolean(TAG_PIN_END);
        boolean root = !tag.contains(TAG_HAS_ROOT) || tag.getBoolean(TAG_HAS_ROOT);
        int nutr = tag.contains(TAG_NUTRIENT) ? tag.getInt(TAG_NUTRIENT) : (root ? HyphalPhysics.MAX_NUTRIENT : 0);
        int sFloor = tag.getInt(TAG_STRENGTH_FLOOR);
        float turg = tag.contains(TAG_TURGOR) ? tag.getFloat(TAG_TURGOR) : 0.5F;
        float rLen = tag.contains(TAG_REST_LENGTH) ? tag.getFloat(TAG_REST_LENGTH) : 2.0F;
        float wither = tag.getFloat(TAG_WITHER);
        trailIndex = tag.contains(TAG_TRAIL_INDEX) ? tag.getInt(TAG_TRAIL_INDEX) : -1;
        entityData.set(DATA_ROUTE_STRAND, trailIndex >= 0);

        Vec3[] nodes = null;
        if (tag.contains(TAG_NODES, Tag.TAG_LIST)) {
            ListTag list = tag.getList(TAG_NODES, Tag.TAG_DOUBLE);
            int count = list.size() / 3;
            if (count >= HyphalVerletRope.MIN_NODE_COUNT) {
                nodes = new Vec3[count];
                for (int i = 0; i < count; i++) {
                    nodes[i] = new Vec3(list.getDouble(i * 3), list.getDouble(i * 3 + 1), list.getDouble(i * 3 + 2));
                }
            }
        }
        if (nodes == null) {
            nodes = HyphalVerletRope.initLine(
                    Vec3.atCenterOf(r), Vec3.atCenterOf(t), HyphalVerletRope.DEFAULT_NODE_COUNT);
        }
        // Older route strands could ratchet transient stretching into a huge rest
        // length. Only repair impossible route growth; other saved ropes retain their shape.
        if (root && trailIndex >= 0 && rLen > (nodes.length - 1) * 2.2F) {
            Vec3 rootPoint = computeAnchorVec(level(), r);
            Vec3 tipPoint = computeAnchorVec(level(), t);
            nodes = HyphalVerletRope.initLine(rootPoint, tipPoint, nodes.length);
            rLen = (float) (Math.max(1.0D, rootPoint.distanceTo(tipPoint)) * 1.05D);
        }
        configureStrand(nodes, r, t, pStart, pEnd, root, nutr, turg, rLen);
        if (tag.contains(TAG_GROWTH_ANCHORS, Tag.TAG_LONG_ARRAY)) {
            for (long anchor : tag.getLongArray(TAG_GROWTH_ANCHORS)) {
                growthAnchors.add(anchor);
            }
        }
        setStrengthFloor(sFloor);
        entityData.set(DATA_WITHER_PROGRESS, clamp01(wither));
        if (tag.contains(TAG_MORPHOLOGY)) {
            setMorphology(HyphalMorphology.fromId(tag.getByte(TAG_MORPHOLOGY)));
        }
        setAnastomosed(tag.getBoolean(TAG_ANASTOMOSED));
        setCauterized(tag.getBoolean(TAG_CAUTERIZED));
        setSymbioticGraft(tag.getBoolean(TAG_SYMBIOTIC_GRAFT));
        this.secondaryBranch = tag.getBoolean(TAG_SECONDARY_BRANCH);
        if (tag.contains(TAG_PRIMED_TICKS)) {
            entityData.set(DATA_PRIMED_TICKS, Math.max(0, tag.getInt(TAG_PRIMED_TICKS)));
        }
        if (tag.contains(TAG_ARTERIAL_BOOST_UNTIL)) {
            this.arterialBoostUntilTick = tag.getLong(TAG_ARTERIAL_BOOST_UNTIL);
        }
        if (tag.contains(TAG_CAUTERIZE_PURGE_INFUSIONS)) {
            this.cauterizePurgeInfusions = Math.max(0, tag.getInt(TAG_CAUTERIZE_PURGE_INFUSIONS));
        }
        if (tag.contains(TAG_SPORANGIAL_CHARGE)) {
            setSporangialCharge(tag.getFloat(TAG_SPORANGIAL_CHARGE));
        }
        this.lastFedTick = tag.contains(TAG_LAST_FED_TICK) ? Math.max(0L, tag.getLong(TAG_LAST_FED_TICK)) : -1L;
        this.workHardening = tag.contains(TAG_WORK_HARDENING) ? clamp01(tag.getFloat(TAG_WORK_HARDENING)) : 0.0F;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        syncNodesFromClientDataIfNeeded();
        tag.putLong(TAG_ROOT_ANCHOR, getRootAnchor().asLong());
        tag.putLong(TAG_TIP_ANCHOR, getTipAnchor().asLong());
        tag.putBoolean(TAG_PIN_START, isPinStart());
        tag.putBoolean(TAG_PIN_END, isPinEnd());
        tag.putBoolean(TAG_HAS_ROOT, hasRoot());
        tag.putInt(TAG_NUTRIENT, getNutrient());
        tag.putInt(TAG_STRENGTH_FLOOR, getStrengthFloor());
        tag.putFloat(TAG_TURGOR, getTurgor());
        tag.putFloat(TAG_REST_LENGTH, getRestLength());
        tag.putFloat(TAG_WITHER, getWitherProgress());
        tag.putInt(TAG_TRAIL_INDEX, trailIndex);
        tag.putLongArray(TAG_GROWTH_ANCHORS, growthAnchors.toLongArray());
        tag.put(TAG_NODES, serializeVerletNodes());
        tag.putByte(TAG_MORPHOLOGY, (byte) getMorphology().id());
        tag.putBoolean(TAG_ANASTOMOSED, isAnastomosed());
        tag.putBoolean(TAG_CAUTERIZED, isCauterized());
        tag.putBoolean(TAG_SYMBIOTIC_GRAFT, isSymbioticGraft());
        tag.putBoolean(TAG_SECONDARY_BRANCH, secondaryBranch);
        tag.putInt(TAG_PRIMED_TICKS, getPrimedTicks());
        tag.putLong(TAG_ARTERIAL_BOOST_UNTIL, arterialBoostUntilTick);
        tag.putInt(TAG_CAUTERIZE_PURGE_INFUSIONS, cauterizePurgeInfusions);
        tag.putFloat(TAG_SPORANGIAL_CHARGE, sporangialCharge);
        if (lastFedTick >= 0L) {
            tag.putLong(TAG_LAST_FED_TICK, lastFedTick);
        }
        if (workHardening > 1.0E-4F) {
            tag.putFloat(TAG_WORK_HARDENING, workHardening);
        }
    }

    private static float clamp01(float v) {
        return Float.isFinite(v) ? Math.max(0.0F, Math.min(1.0F, v)) : 0.0F;
    }
}
