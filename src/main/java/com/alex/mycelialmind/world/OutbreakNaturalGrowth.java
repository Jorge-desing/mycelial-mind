package com.alex.mycelialmind.world;

import com.alex.mycelialmind.block.entity.SynapticNodeBlockEntity;
import com.alex.mycelialmind.config.MycelialConfig;
import com.alex.mycelialmind.event.MycelialOutbreakEvent;
import com.alex.mycelialmind.hive.AdaptationTrait;
import com.alex.mycelialmind.hive.HiveBlackboard;
import com.alex.mycelialmind.hive.HiveDoctrine;
import com.alex.mycelialmind.hive.HiveMindSavedData;
import com.alex.mycelialmind.hive.HyphalSiegeDirector;
import com.alex.mycelialmind.registry.ModBlocks;
import com.alex.mycelialmind.registry.ModDataMaps;
import com.alex.mycelialmind.registry.ModParticles;
import com.alex.mycelialmind.registry.ModSounds;
import com.alex.mycelialmind.util.perf.MycelialDirections;
import com.alex.mycelialmind.world.EdaphicPropagationEngine.EdaphicProfile;
import com.alex.mycelialmind.world.EdaphicPropagationEngine.LocalEnvironment;
import com.alex.mycelialmind.world.EdaphicPropagationEngine.PedogenesisOutcome;
import com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor;
import com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Advances an underground outbreak through 3D porous soil strata and exposed cave floors,
 * guided by hydrology, porosity, nutrients, epigenetics, and thermal desiccation.
 */
public final class OutbreakNaturalGrowth {
    private static final int MAX_FALLBACK_VISITED = 256;
    private static final int MAX_FRONTIER_SAMPLES = 8;
    private static final int MAX_DISTANCE = 32;
    private static final int MAX_VERTICAL_DISTANCE = 72;

    private record Candidate(
            BlockPos pos, BlockState state, EdaphicProfile profile, LocalEnvironment env, float score) {}

    private OutbreakNaturalGrowth() {}

    public static float computeGrowthAdvanceChance(StratumMode stratumMode, HiveDoctrine doctrine) {
        if (stratumMode == StratumMode.CAUTERIZED_SCAR) {
            return 0.25F;
        }
        return 1.0F;
    }

    public static int computeMaxGrowthSteps(StratumMode stratumMode, HiveDoctrine doctrine) {
        if (stratumMode == StratumMode.CAUTERIZED_SCAR) {
            return 1;
        }
        if (stratumMode == StratumMode.HYPER_SATURATED || doctrine == HiveDoctrine.SIEGE_ASSAULT) {
            return 2;
        }
        return 1;
    }

    public static boolean pulse(ServerLevel level, BlockPos source, RandomSource random) {
        SynapticNodeBlockEntity node = level.getBlockEntity(source) instanceof SynapticNodeBlockEntity be ? be : null;
        return pulse(level, source, node, random);
    }

    public static boolean pulse(
            ServerLevel level, BlockPos source, @Nullable SynapticNodeBlockEntity node, RandomSource random) {
        StratumMode stratumMode = StratumMode.BALANCED;
        if (MycelialConfig.readBooleanSafe(MycelialConfig.CHUNK_EPIGENETICS_ENABLED) && level.hasChunkAt(source)) {
            stratumMode = EpigeneticStratumProcessor.resolveStratumMode(
                    ChunkEpigeneticsData.get(level, source), level.getGameTime());
        }
        HiveDoctrine doctrine = HiveBlackboard.getDoctrine(level);
        float chance = computeGrowthAdvanceChance(stratumMode, doctrine);
        if (chance < 1.0F && random.nextFloat() >= chance) {
            return false;
        }
        EdaphicProfile seedProfile = level.hasChunkAt(source.below())
                ? resolveProfile(level.getBlockState(source.below()))
                : EdaphicProfile.DEFAULT_SUBSTRATE;
        LocalEnvironment seedEnv = sampleEnvironment(level, source.below(), source, stratumMode);
        float seedMoisture = EdaphicPropagationEngine.computeEffectiveMoisture(seedProfile, seedEnv);
        int steps = stratumMode == StratumMode.CAUTERIZED_SCAR
                ? 1
                : EdaphicPropagationEngine.computeMaxGrowthSteps(
                        stratumMode == StratumMode.HYPER_SATURATED, doctrine, seedMoisture);
        boolean grew = false;
        for (int i = 0; i < steps; i++) {
            if (grow(level, source, node, random) != null) {
                grew = true;
            }
        }
        return grew;
    }

    @Nullable
    public static BlockPos grow(ServerLevel level, BlockPos source, RandomSource random) {
        SynapticNodeBlockEntity node = level.getBlockEntity(source) instanceof SynapticNodeBlockEntity be ? be : null;
        return grow(level, source, node, random);
    }

    @Nullable
    public static BlockPos grow(
            ServerLevel level, BlockPos source, @Nullable SynapticNodeBlockEntity node, RandomSource random) {
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        BlockPos seed = source.below();
        if (tracker.isProtected(source) || !level.hasChunkAt(seed)) {
            return null;
        }
        StratumMode stratumMode = StratumMode.BALANCED;
        if (MycelialConfig.readBooleanSafe(MycelialConfig.CHUNK_EPIGENETICS_ENABLED)) {
            stratumMode = EpigeneticStratumProcessor.resolveStratumMode(
                    ChunkEpigeneticsData.get(level, source), level.getGameTime());
        }
        HiveDoctrine doctrine = HiveBlackboard.getDoctrine(level);

        BlockState seedState = level.getBlockState(seed);
        if (!isColonizedConductiveBlock(seedState)) {
            if (tracker.isProtected(seed)
                    || level.getBlockEntity(seed) != null
                    || !level.getFluidState(seed).isEmpty()) {
                return null;
            }
            EdaphicProfile profile = resolveProfile(seedState);
            LocalEnvironment env = sampleEnvironment(level, seed, source, stratumMode);
            if (!EdaphicPropagationEngine.canPenetrateSubsoil(profile, env)) {
                return null;
            }
            BlockPos placed =
                    trySpreadToTarget(level, seed, source, node, seedState, profile, env, doctrine, random, true);
            if (placed != null && node != null) {
                node.enqueueEdaphicFrontier(placed);
            }
            return placed;
        }

        Candidate chosen =
                node != null ? selectFromFrontier(level, source, node, tracker, stratumMode, doctrine, random) : null;
        if (chosen == null) {
            chosen = selectFromLocalFallback(level, source, seed, tracker, stratumMode, doctrine, random);
        }
        if (chosen == null) {
            return null;
        }
        BlockPos placed = trySpreadToTarget(
                level,
                chosen.pos(),
                source,
                node,
                chosen.state(),
                chosen.profile(),
                chosen.env(),
                doctrine,
                random,
                false);
        if (placed != null && node != null) {
            node.enqueueEdaphicFrontier(placed);
        }
        return placed;
    }

    @Nullable
    private static Candidate selectFromFrontier(
            ServerLevel level,
            BlockPos source,
            SynapticNodeBlockEntity node,
            PurificationZoneTracker tracker,
            StratumMode stratumMode,
            HiveDoctrine doctrine,
            RandomSource random) {
        if (node.getEdaphicFrontierSize() == 0) {
            node.enqueueEdaphicFrontier(source.below());
        }
        List<Candidate> candidates = new ArrayList<>();
        int checks = Math.min(MAX_FRONTIER_SAMPLES, Math.max(1, node.getEdaphicFrontierSize()));
        for (int i = 0; i < checks; i++) {
            BlockPos frontierPos = node.pollEdaphicFrontier();
            if (frontierPos == null || !level.hasChunkAt(frontierPos) || tracker.isProtected(frontierPos)) {
                continue;
            }
            if (!isColonizedConductiveBlock(level.getBlockState(frontierPos))) {
                continue;
            }
            boolean hasViableNeighbor =
                    collectNeighbors(level, source, frontierPos, tracker, stratumMode, doctrine, candidates);
            if (hasViableNeighbor) {
                node.enqueueEdaphicFrontier(frontierPos);
            }
        }
        return pickWeightedCandidate(candidates, random);
    }

    @Nullable
    private static Candidate selectFromLocalFallback(
            ServerLevel level,
            BlockPos source,
            BlockPos seed,
            PurificationZoneTracker tracker,
            StratumMode stratumMode,
            HiveDoctrine doctrine,
            RandomSource random) {
        ArrayDeque<BlockPos> pending = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();
        pending.add(seed);
        visited.add(seed);
        List<Candidate> candidates = new ArrayList<>();
        int processed = 0;
        while (!pending.isEmpty() && processed++ < MAX_FALLBACK_VISITED) {
            BlockPos current = pending.removeFirst();
            for (Direction dir : MycelialDirections.ALL) {
                BlockPos next = current.relative(dir);
                if (!withinBounds(source, next) || !level.hasChunkAt(next) || !visited.add(next)) {
                    continue;
                }
                if (tracker.isProtected(next)) {
                    continue;
                }
                BlockState state = level.getBlockState(next);
                if (isColonizedConductiveBlock(state)) {
                    pending.addLast(next);
                } else {
                    tryAddCandidate(level, source, next, state, stratumMode, doctrine, candidates);
                }
            }
            if (dirAllowsSlopeStep(level, current)) {
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    for (int dy : new int[] {1, -1}) {
                        BlockPos diag = current.relative(dir).offset(0, dy, 0);
                        if (!withinBounds(source, diag)
                                || !level.hasChunkAt(diag)
                                || !visited.add(diag)
                                || tracker.isProtected(diag)) {
                            continue;
                        }
                        BlockState state = level.getBlockState(diag);
                        if (isColonizedConductiveBlock(state)) {
                            pending.addLast(diag);
                        } else {
                            tryAddCandidate(level, source, diag, state, stratumMode, doctrine, candidates);
                        }
                    }
                }
            }
        }
        return pickWeightedCandidate(candidates, random);
    }

    private static boolean collectNeighbors(
            ServerLevel level,
            BlockPos source,
            BlockPos origin,
            PurificationZoneTracker tracker,
            StratumMode stratumMode,
            HiveDoctrine doctrine,
            List<Candidate> out) {
        boolean foundAny = false;
        for (Direction dir : MycelialDirections.ALL) {
            BlockPos next = origin.relative(dir);
            if (!withinBounds(source, next) || !level.hasChunkAt(next) || tracker.isProtected(next)) {
                continue;
            }
            BlockState state = level.getBlockState(next);
            if (!isColonizedConductiveBlock(state)
                    && tryAddCandidate(level, source, next, state, stratumMode, doctrine, out)) {
                foundAny = true;
            }
        }
        if (dirAllowsSlopeStep(level, origin)) {
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                for (int dy : new int[] {1, -1}) {
                    BlockPos diag = origin.relative(dir).offset(0, dy, 0);
                    if (!withinBounds(source, diag) || !level.hasChunkAt(diag) || tracker.isProtected(diag)) {
                        continue;
                    }
                    BlockState state = level.getBlockState(diag);
                    if (!isColonizedConductiveBlock(state)
                            && tryAddCandidate(level, source, diag, state, stratumMode, doctrine, out)) {
                        foundAny = true;
                    }
                }
            }
        }
        return foundAny;
    }

    private static boolean tryAddCandidate(
            ServerLevel level,
            BlockPos source,
            BlockPos target,
            BlockState state,
            StratumMode stratumMode,
            HiveDoctrine doctrine,
            List<Candidate> out) {
        if (level.isOutsideBuildHeight(target)
                || state.is(ModBlocks.HIVE_PROTECTED_BLOCKS)
                || state.is(ModBlocks.MYCELIAL_ARCH_BRICK.get())
                || state.is(ModBlocks.REINFORCED_BIO_BARRIER.get())
                || level.getBlockEntity(target) != null
                || !level.getFluidState(target).isEmpty()) {
            return false;
        }
        EdaphicProfile profile = resolveProfile(state);
        LocalEnvironment env = sampleEnvironment(level, target, source, stratumMode);
        if (!EdaphicPropagationEngine.canPenetrateSubsoil(profile, env)) {
            return false;
        }
        float score = EdaphicPropagationEngine.scoreEdaphicCandidate(profile, env, doctrine);
        if (score <= 0.0F) {
            return false;
        }
        out.add(new Candidate(target.immutable(), state, profile, env, score));
        return true;
    }

    @Nullable
    private static Candidate pickWeightedCandidate(List<Candidate> candidates, RandomSource random) {
        if (candidates.isEmpty()) {
            return null;
        }
        List<Candidate> preferred = new ArrayList<>();
        for (Candidate c : candidates) {
            if (c.env().walkableCaveHeadroom()) {
                preferred.add(c);
            }
        }
        List<Candidate> pool = preferred.isEmpty() ? candidates : preferred;
        float total = 0.0F;
        for (Candidate c : pool) {
            total += c.score();
        }
        if (total <= 0.0F) {
            return pool.get(random.nextInt(pool.size()));
        }
        float pick = random.nextFloat() * total;
        float acc = 0.0F;
        for (Candidate c : pool) {
            acc += c.score();
            if (pick <= acc) {
                return c;
            }
        }
        return pool.get(pool.size() - 1);
    }

    private static boolean withinBounds(BlockPos source, BlockPos pos) {
        return Math.abs(pos.getX() - source.getX()) <= MAX_DISTANCE
                && Math.abs(pos.getZ() - source.getZ()) <= MAX_DISTANCE
                && Math.abs(pos.getY() - source.getY()) <= MAX_VERTICAL_DISTANCE;
    }

    private static boolean dirAllowsSlopeStep(ServerLevel level, BlockPos floor) {
        return !level.isOutsideBuildHeight(floor.above(2))
                && level.getBlockState(floor.above()).isAir()
                && level.getBlockState(floor.above(2)).isAir();
    }

    public static boolean isColonizedConductiveBlock(BlockState state) {
        return state.is(ModBlocks.CREEPING_MYCELIUM.get())
                || state.is(ModBlocks.MYCELIAL_STONE.get())
                || state.is(ModBlocks.ROOT_SAP_MOSS.get());
    }

    public static EdaphicProfile resolveProfile(BlockState state) {
        boolean defaultReplaceable = state.is(ModBlocks.OUTBREAK_REPLACEABLE_SUBSTRATES)
                && !state.is(ModBlocks.HIVE_PROTECTED_BLOCKS)
                && !state.is(ModBlocks.MYCELIAL_ARCH_BRICK.get())
                && !state.is(ModBlocks.REINFORCED_BIO_BARRIER.get());
        ModDataMaps.OutbreakSubstrateData data = state.getBlockHolder().getData(ModDataMaps.OUTBREAK_SUBSTRATE);
        if (data != null) {
            return data.toEdaphicProfile();
        }
        if (!defaultReplaceable) {
            return EdaphicProfile.IMPERMEABLE;
        }
        return EdaphicProfile.DEFAULT_SUBSTRATE;
    }

    public static LocalEnvironment sampleEnvironment(
            ServerLevel level, BlockPos pos, BlockPos source, StratumMode fallbackStratum) {
        int water = 0;
        int heat = 0;
        boolean exposed = false;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (Direction dir : MycelialDirections.ALL) {
            cursor.setWithOffset(pos, dir);
            if (!level.hasChunkAt(cursor)) {
                continue;
            }
            var fluid = level.getFluidState(cursor);
            if (fluid.is(FluidTags.WATER)) {
                water++;
            } else if (fluid.is(FluidTags.LAVA)) {
                heat++;
            }
            BlockState adj = level.getBlockState(cursor);
            if (adj.is(Blocks.MAGMA_BLOCK) || adj.is(Blocks.FIRE) || adj.is(Blocks.SOUL_FIRE)) {
                heat++;
            }
            if (adj.isAir()) {
                exposed = true;
            }
        }
        boolean walkable = !level.isOutsideBuildHeight(pos.above(2))
                && level.getBlockState(pos.above()).isAir()
                && level.getBlockState(pos.above(2)).isAir();
        int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ());
        int depth = Math.max(0, surfaceY - pos.getY());
        boolean raining = depth <= 4 && level.isRainingAt(pos.above());
        float spore = 0.0F;
        float trauma = 0.0F;
        boolean scar = fallbackStratum == StratumMode.CAUTERIZED_SCAR;
        if (MycelialConfig.readBooleanSafe(MycelialConfig.CHUNK_EPIGENETICS_ENABLED) && level.hasChunkAt(pos)) {
            ChunkEpigeneticsData epi = ChunkEpigeneticsData.get(level, pos);
            spore = epi.getSporeSaturation();
            trauma = epi.getPurificationTrauma();
            scar = epi.isCauterizedScar();
        }
        boolean thermotolerant = HiveMindSavedData.get(level).hasTrait(AdaptationTrait.FIRE_RESISTANT);
        return new LocalEnvironment(
                exposed,
                walkable,
                water,
                heat,
                raining,
                depth,
                pos.getY() - source.getY(),
                spore,
                trauma,
                scar,
                thermotolerant);
    }

    @Nullable
    private static BlockPos trySpreadToTarget(
            ServerLevel level,
            BlockPos target,
            BlockPos source,
            @Nullable SynapticNodeBlockEntity node,
            BlockState originalState,
            EdaphicProfile profile,
            LocalEnvironment env,
            HiveDoctrine doctrine,
            RandomSource random,
            boolean isDirectSeed) {
        if (!isDirectSeed
                && (profile.growthMultiplier() <= 0.0F
                        || (profile.growthMultiplier() < 1.0F && random.nextFloat() >= profile.growthMultiplier()))) {
            return null;
        }
        PedogenesisOutcome outcome = isDirectSeed
                ? PedogenesisOutcome.CREEPING_MYCELIUM
                : EdaphicPropagationEngine.resolvePedogenesisOutcome(profile, env, doctrine);
        if (outcome == PedogenesisOutcome.NONE) {
            return null;
        }
        if (NeoForge.EVENT_BUS
                .post(new MycelialOutbreakEvent.Growth(
                        level, target, source, originalState, profile.growthMultiplier()))
                .isCanceled()) {
            return null;
        }
        BlockState nextState =
                switch (outcome) {
                    case MYCELIAL_STONE -> ModBlocks.MYCELIAL_STONE.get().defaultBlockState();
                    case ROOT_SAP_MOSS -> ModBlocks.ROOT_SAP_MOSS.get().defaultBlockState();
                    default -> ModBlocks.CREEPING_MYCELIUM.get().defaultBlockState();
                };
        if (!level.setBlockAndUpdate(target, nextState)) {
            return null;
        }
        float moisture = EdaphicPropagationEngine.computeEffectiveMoisture(profile, env);
        float sporeDelta = EdaphicPropagationEngine.computeSporeSaturationDelta(profile, moisture);
        ChunkEpigeneticsData.recordSporeActivity(level, target, sporeDelta);
        if (node != null) {
            float nutrientGain = EdaphicPropagationEngine.computeNodeNutrientGain(profile, moisture);
            node.addEdaphicNutrients(nutrientGain);
        }
        if (env.exposedToAir()) {
            level.sendParticles(
                    outcome == PedogenesisOutcome.ROOT_SAP_MOSS
                            ? ModParticles.BIO_LUME.get()
                            : ModParticles.SPORE_MOTE.get(),
                    target.getX() + 0.5D,
                    target.getY() + 0.8D,
                    target.getZ() + 0.5D,
                    4,
                    0.25D,
                    0.2D,
                    0.25D,
                    0.02D);
            level.playSound(null, target, ModSounds.BLOCK_MYCELIUM_PLACE.get(), SoundSource.BLOCKS, 0.35F, 0.9F);
            BlockPos airAnchor = target.above();
            if (!isDirectSeed
                    && level.hasChunkAt(airAnchor)
                    && level.getBlockState(airAnchor).isAir()) {
                int blockLight = level.getBrightness(LightLayer.BLOCK, airAnchor);
                if (EdaphicPropagationEngine.canSproutExploratoryHyphalVein(profile, env, blockLight, false)) {
                    HyphalSiegeDirector.trySproutExploratoryEdaphicVein(level, target, airAnchor);
                }
            }
        }
        return target;
    }
}
