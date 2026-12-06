package com.alex.mycelialmind.world.structure;

import com.alex.mycelialmind.entity.ColonyWardenEntity;
import com.alex.mycelialmind.hive.EvolutionRank;
import com.alex.mycelialmind.registry.ModEntities;
import com.alex.mycelialmind.world.PurificationZoneTracker;
import com.alex.mycelialmind.world.SynapticNodeType;
import com.alex.mycelialmind.world.TerrainPlacementPolicy;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Shared bounded placement and synaptic-node registration helpers for structure pieces.
 */
public final class StructurePieceSupport {
    private StructurePieceSupport() {}

    public static void setIfInside(WorldGenLevel level, BoundingBox box, BlockPos pos, BlockState state) {
        if (box.isInside(pos)) {
            level.setBlock(pos, state, 2);
        }
    }

    public static void registerNodeIfInside(WorldGenLevel level, BoundingBox box, BlockPos pos, SynapticNodeType type) {
        if (box.isInside(pos) && level.getLevel() instanceof ServerLevel serverLevel) {
            PurificationZoneTracker.get(serverLevel).addNode(pos, type);
        }
    }

    public static void saveCenterAndGuardians(CompoundTag tag, BlockPos center, boolean spawnedGuardians) {
        tag.putInt("CenterX", center.getX());
        tag.putInt("CenterY", center.getY());
        tag.putInt("CenterZ", center.getZ());
        tag.putBoolean("SpawnedGuardians", spawnedGuardians);
    }

    public static BlockPos loadCenter(CompoundTag tag) {
        return new BlockPos(tag.getInt("CenterX"), tag.getInt("CenterY"), tag.getInt("CenterZ"));
    }

    public static boolean loadGuardians(CompoundTag tag) {
        return tag.getBoolean("SpawnedGuardians");
    }

    public static Optional<BlockPos> findCavernCenter(
            Structure.GenerationContext context,
            int minY,
            int maxY,
            int minSlopeSamples,
            int maxDelta,
            int minClearanceAbove,
            int minFloorThickness,
            int minAnchorY) {
        int x = context.chunkPos().getMiddleBlockX();
        int z = context.chunkPos().getMiddleBlockZ();
        OptionalInt floorY = TerrainPlacementPolicy.findCavernPlacementY(
                context.chunkGenerator(),
                context.heightAccessor(),
                context.randomState(),
                x,
                z,
                minY,
                maxY,
                minSlopeSamples,
                maxDelta,
                minClearanceAbove,
                minFloorThickness);
        if (floorY.isEmpty()) {
            return Optional.empty();
        }
        int anchorY = Math.max(minAnchorY, floorY.getAsInt());
        return Optional.of(new BlockPos(x, anchorY + 1, z));
    }

    public static void spawnMutatedWarden(
            ServerLevel serverLevel, BlockPos center, double offsetX, double offsetY, double offsetZ, float yaw) {
        ColonyWardenEntity warden = ModEntities.COLONY_WARDEN.get().create(serverLevel);
        if (warden != null) {
            warden.moveTo(center.getX() + offsetX, center.getY() + offsetY, center.getZ() + offsetZ, yaw, 0.0F);
            warden.finalizeSpawn(serverLevel, serverLevel.getCurrentDifficultyAt(center), MobSpawnType.STRUCTURE, null);
            warden.promoteRank(EvolutionRank.MUTATED);
            warden.setPersistenceRequired();
            serverLevel.addFreshEntity(warden);
        }
    }
}
