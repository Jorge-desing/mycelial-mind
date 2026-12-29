package com.alex.mycelialmind.world;

import com.alex.mycelialmind.config.MycelialConfig;
import com.alex.mycelialmind.event.MycelialOutbreakEvent;
import com.alex.mycelialmind.hive.HiveBlackboard;
import com.alex.mycelialmind.hive.HiveDoctrine;
import com.alex.mycelialmind.registry.ModBlocks;
import com.alex.mycelialmind.registry.ModDataMaps;
import com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor;
import com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;

/** Advances a cave outbreak by one exposed, connected floor block per pulse. */
public final class OutbreakNaturalGrowth {
    private static final int MAX_VISITED = 1024;
    private static final int MAX_DISTANCE = 32;
    private static final Direction[] DIRECTIONS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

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
        int steps = computeMaxGrowthSteps(stratumMode, doctrine);
        boolean grew = false;
        for (int i = 0; i < steps; i++) {
            if (grow(level, source, random) != null) {
                grew = true;
            }
        }
        return grew;
    }

    public static BlockPos grow(ServerLevel level, BlockPos source, RandomSource random) {
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        BlockPos seed = source.below();
        if (tracker.isProtected(source) || !level.hasChunkAt(seed)) {
            return null;
        }
        if (!level.getBlockState(seed).is(ModBlocks.CREEPING_MYCELIUM.get())) {
            BlockState original = level.getBlockState(seed);
            if (tracker.isProtected(seed)
                    || level.getBlockEntity(seed) != null
                    || !level.getFluidState(seed).isEmpty()
                    || !isReplaceableSubstrate(original)) {
                return null;
            }
            return trySpreadToTarget(level, seed, source, original, random);
        }

        ArrayDeque<BlockPos> pending = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();
        pending.add(seed);
        visited.add(seed);
        BlockPos chosen = null;
        int candidates = 0;
        int rotation = random.nextInt(DIRECTIONS.length);
        int processed = 0;
        while (!pending.isEmpty() && processed++ < MAX_VISITED) {
            BlockPos floor = pending.removeLast();
            for (int step = 0; step < DIRECTIONS.length; step++) {
                Direction direction = DIRECTIONS[(step + rotation) % DIRECTIONS.length];
                for (int dy : new int[] {0, 1, -1}) {
                    BlockPos next = floor.relative(direction).offset(0, dy, 0);
                    if (Math.abs(next.getX() - source.getX()) > MAX_DISTANCE
                            || Math.abs(next.getZ() - source.getZ()) > MAX_DISTANCE
                            || Math.abs(next.getY() - source.getY()) > 72
                            || !level.hasChunkAt(next)
                            || !visited.add(next)
                            || tracker.isProtected(next)) {
                        continue;
                    }
                    BlockState state = level.getBlockState(next);
                    if (state.is(ModBlocks.CREEPING_MYCELIUM.get())) {
                        pending.addLast(next);
                        continue;
                    }
                    if (level.isOutsideBuildHeight(next.above(2))
                            || level.getBlockEntity(next) != null
                            || !level.getFluidState(next).isEmpty()
                            || !isReplaceableSubstrate(state)
                            || !state.isFaceSturdy(level, next, Direction.UP)
                            || !level.getBlockState(next.above()).isAir()
                            || !level.getBlockState(next.above(2)).isAir()) {
                        continue;
                    }
                    if (dy != 0 && !level.getBlockState(floor.above(3)).isAir()) {
                        continue;
                    }
                    if (random.nextInt(++candidates) == 0) {
                        chosen = next;
                    }
                }
            }
        }
        if (chosen != null) {
            return trySpreadToTarget(level, chosen, source, level.getBlockState(chosen), random);
        }
        return null;
    }

    private static boolean isReplaceableSubstrate(BlockState state) {
        boolean defaultReplaceable = state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(BlockTags.DIRT)
                || state.is(ModBlocks.MYCELIAL_STONE.get());
        ModDataMaps.OutbreakSubstrateData data = state.getBlockHolder().getData(ModDataMaps.OUTBREAK_SUBSTRATE);
        return ModDataMaps.OutbreakSubstrateData.resolveReplaceable(data, defaultReplaceable);
    }

    private static float resolveGrowthMultiplier(BlockState state) {
        ModDataMaps.OutbreakSubstrateData data = state.getBlockHolder().getData(ModDataMaps.OUTBREAK_SUBSTRATE);
        return ModDataMaps.OutbreakSubstrateData.resolveGrowthMultiplier(data);
    }

    private static BlockPos trySpreadToTarget(
            ServerLevel level, BlockPos target, BlockPos source, BlockState originalState, RandomSource random) {
        float growthMultiplier = resolveGrowthMultiplier(originalState);
        if (growthMultiplier <= 0.0F || (growthMultiplier < 1.0F && random.nextFloat() >= growthMultiplier)) {
            return null;
        }
        if (NeoForge.EVENT_BUS
                .post(new MycelialOutbreakEvent.Growth(level, target, source, originalState, growthMultiplier))
                .isCanceled()) {
            return null;
        }
        if (level.setBlockAndUpdate(target, ModBlocks.CREEPING_MYCELIUM.get().defaultBlockState())) {
            ChunkEpigeneticsData.recordSporeActivity(level, target, 1.5F);
            return target;
        }
        return null;
    }
}
