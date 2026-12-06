package com.alex.mycelialmind.test;

import com.alex.mycelialmind.block.entity.SovereignNexusBlockEntity;
import com.alex.mycelialmind.block.entity.SynapticBenchBlockEntity;
import com.alex.mycelialmind.colony.SovereignColonySavedData;
import com.alex.mycelialmind.config.MycelialConfig;
import com.alex.mycelialmind.entity.MycelialMob;
import com.alex.mycelialmind.entity.projectile.AcidSpitProjectile;
import com.alex.mycelialmind.hive.HiveMindSavedData;
import com.alex.mycelialmind.registry.ModBlocks;
import com.alex.mycelialmind.world.DimensionalHomeostasisSavedData;
import com.alex.mycelialmind.world.PurificationZoneTracker;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.LockSupport;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Reusable arena chunk-forcing, state reset, and probe helpers shared across NeoForge GameTest suites.
 */
final class MycelialGameTestSupport {

    private static final Map<Long, Integer> ARENA_CHUNK_REFS = new HashMap<>();
    private static final TicketType<ChunkPos> ARENA_ENTITY_TICKET =
            TicketType.create("mycelial_gametest_arena", Comparator.comparingLong(ChunkPos::toLong));

    private MycelialGameTestSupport() {}

    static HiveMindSavedData resetHive(ServerLevel level) {
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        hive.resetAll();
        com.alex.mycelialmind.entity.ai.brain.core.HiveHtnBudget.clearLevel(level);
        return hive;
    }

    static double stimulusForScore(double score) {
        return score / MycelialConfig.LEARNING_MULTIPLIER.get();
    }

    static BlockPos insetInChunk(BlockPos pos, int margin) {
        ChunkPos chunk = new ChunkPos(pos);
        int x = Math.clamp(pos.getX() - chunk.getMinBlockX(), margin, 15 - margin);
        int z = Math.clamp(pos.getZ() - chunk.getMinBlockZ(), margin, 15 - margin);
        return chunk.getBlockAt(x, pos.getY(), z);
    }

    static List<ChunkPos> forceArenaChunks(GameTestHelper helper, int minX, int maxX, int minZ, int maxZ) {
        ServerLevel level = helper.getLevel();
        BlockPos minPos = helper.absolutePos(new BlockPos(minX, 0, minZ));
        BlockPos maxPos = helper.absolutePos(new BlockPos(maxX, 0, maxZ));
        int minCx = Math.min(minPos.getX(), maxPos.getX()) >> 4;
        int maxCx = Math.max(minPos.getX(), maxPos.getX()) >> 4;
        int minCz = Math.min(minPos.getZ(), maxPos.getZ()) >> 4;
        int maxCz = Math.max(minPos.getZ(), maxPos.getZ()) >> 4;
        List<ChunkPos> tracked = new ArrayList<>();
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                ChunkPos cp = new ChunkPos(cx, cz);
                long key = cp.toLong();
                int refs = ARENA_CHUNK_REFS.getOrDefault(key, 0);
                if (refs > 0) {
                    ARENA_CHUNK_REFS.put(key, refs + 1);
                } else {
                    level.getChunkSource().addRegionTicket(ARENA_ENTITY_TICKET, cp, 3, cp, true);
                    level.getChunk(cx, cz);
                    ARENA_CHUNK_REFS.put(key, 1);
                }
                tracked.add(cp);
            }
        }
        return tracked;
    }

    static boolean entityChunksReady(ServerLevel level, BlockPos center, int radius) {
        ChunkPos min = new ChunkPos(center.offset(-radius, 0, -radius));
        ChunkPos max = new ChunkPos(center.offset(radius, 0, radius));
        for (int chunkX = min.x; chunkX <= max.x; chunkX++) {
            for (int chunkZ = min.z; chunkZ <= max.z; chunkZ++) {
                ChunkPos chunk = new ChunkPos(chunkX, chunkZ);
                if (!level.isPositionEntityTicking(chunk.getWorldPosition())
                        || !level.areEntitiesLoaded(chunk.toLong())) {
                    LockSupport.parkNanos(2_000_000L);
                    return false;
                }
            }
        }
        return true;
    }

    static void releaseArenaChunks(ServerLevel level, List<ChunkPos> forcedChunks) {
        for (ChunkPos cp : forcedChunks) {
            long key = cp.toLong();
            int refs = ARENA_CHUNK_REFS.getOrDefault(key, 0);
            if (refs <= 1) {
                ARENA_CHUNK_REFS.remove(key);
                level.getChunkSource().removeRegionTicket(ARENA_ENTITY_TICKET, cp, 3, cp, true);
            } else {
                ARENA_CHUNK_REFS.put(key, refs - 1);
            }
        }
    }

    static boolean hasAcidShot(GameTestHelper helper, MycelialMob owner) {
        return !helper.getLevel()
                .getEntitiesOfClass(
                        AcidSpitProjectile.class, owner.getBoundingBox().inflate(20), shot -> shot.getOwner() == owner)
                .isEmpty();
    }

    static void clearAcidShots(GameTestHelper helper, MycelialMob owner) {
        helper.getLevel()
                .getEntitiesOfClass(
                        AcidSpitProjectile.class, owner.getBoundingBox().inflate(20), shot -> shot.getOwner() == owner)
                .forEach(AcidSpitProjectile::discard);
    }

    static void resetHomeostasisChunks(DimensionalHomeostasisSavedData data, ChunkPos center, int radius) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                data.resetChunk(new ChunkPos(center.x + dx, center.z + dz));
            }
        }
    }

    static BlockPos homeostasisTestPos(GameTestHelper helper, int slot, BlockPos relativePos) {
        // GameTest batches run concurrently and homeostasis state is keyed by chunk.
        // Keep each scenario's live blocks in a separate chunk strip (3 chunks / 48 blocks apart along X).
        int separation = slot * 48;
        return helper.absolutePos(relativePos).offset(separation, 0, 0);
    }

    static void fillBlocks(ServerLevel level, BlockPos from, BlockPos to, BlockState state) {
        int minX = Math.min(from.getX(), to.getX());
        int maxX = Math.max(from.getX(), to.getX());
        int minY = Math.min(from.getY(), to.getY());
        int maxY = Math.max(from.getY(), to.getY());
        int minZ = Math.min(from.getZ(), to.getZ());
        int maxZ = Math.max(from.getZ(), to.getZ());
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int y = minY; y <= maxY; y++) {
                    cursor.set(x, y, z);
                    if (!level.getBlockState(cursor).equals(state)) {
                        level.setBlock(cursor, state, flags);
                    }
                }
            }
        }
    }

    static void fillPlatform(
            ServerLevel level, BlockPos origin, int minX, int maxX, int minZ, int maxZ, int yOffset, BlockState state) {
        fillBlocks(level, origin.offset(minX, yOffset, minZ), origin.offset(maxX, yOffset, maxZ), state);
    }

    static void clearAirBox(ServerLevel level, BlockPos from, BlockPos to) {
        fillBlocks(level, from, to, Blocks.AIR.defaultBlockState());
    }

    static void fillBoxByYOffset(
            ServerLevel level,
            BlockPos origin,
            int minX,
            int maxX,
            int minZ,
            int maxZ,
            int minY,
            int maxY,
            int splitY,
            BlockState belowState,
            BlockState aboveOrEqualState) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        for (int dx = minX; dx <= maxX; dx++) {
            int wx = origin.getX() + dx;
            for (int dz = minZ; dz <= maxZ; dz++) {
                int wz = origin.getZ() + dz;
                for (int dy = minY; dy <= maxY; dy++) {
                    int wy = origin.getY() + dy;
                    cursor.set(wx, wy, wz);
                    BlockState target = dy < splitY ? belowState : aboveOrEqualState;
                    if (!level.getBlockState(cursor).equals(target)) {
                        level.setBlock(cursor, target, flags);
                    }
                }
            }
        }
    }

    static <T extends Entity> void discardEntities(ServerLevel level, Class<T> entityClass, AABB area) {
        for (T entity : level.getEntitiesOfClass(entityClass, area)) {
            entity.discard();
        }
    }

    static void discardAll(Collection<? extends Entity> entities) {
        for (Entity entity : entities) {
            if (entity != null && !entity.isRemoved()) {
                entity.discard();
            }
        }
    }

    static void removeBlocks(ServerLevel level, Collection<BlockPos> positions) {
        for (BlockPos pos : positions) {
            level.removeBlock(pos, false);
        }
    }

    static void clearBoundingBox(ServerLevel level, BoundingBox box) {
        for (BlockPos pos :
                BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (!level.getBlockState(pos).isAir()) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 18);
            }
        }
    }

    static void loadSynapticBenchInputs(
            SynapticBenchBlockEntity bench, ItemStack sample, ItemStack biomass, ItemStack catalyst) {
        var inv = bench.getInventory();
        inv.setStackInSlot(SynapticBenchBlockEntity.SLOT_SAMPLE, sample);
        inv.setStackInSlot(SynapticBenchBlockEntity.SLOT_BIOMASS, biomass);
        inv.setStackInSlot(SynapticBenchBlockEntity.SLOT_CATALYST, catalyst);
    }

    static SynapticBenchBlockEntity.SynthesisResult computeSynapticDetailsWithInputs(
            SynapticBenchBlockEntity bench, ItemStack sample, ItemStack biomass, ItemStack catalyst) {
        loadSynapticBenchInputs(bench, sample, biomass, catalyst);
        return bench.computeSynthesisDetails();
    }

    static void useItemOnBlock(ServerLevel level, Player player, BlockPos pos, ItemStack heldItem) {
        player.setItemInHand(InteractionHand.MAIN_HAND, heldItem);
        level.getBlockState(pos)
                .useItemOn(
                        player.getMainHandItem(),
                        level,
                        player,
                        InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    static AABB boxAabb(BoundingBox box, double inflate) {
        return new AABB(box.minX(), box.minY(), box.minZ(), box.maxX() + 1, box.maxY() + 1, box.maxZ() + 1)
                .inflate(inflate);
    }

    static void placePylonAndTurret(ServerLevel level, BlockPos pylonPos, BlockPos turretPos) {
        level.setBlockAndUpdate(pylonPos.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pylonPos, ModBlocks.PURIFICATION_PYLON.get().defaultBlockState());
        level.setBlockAndUpdate(turretPos.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(turretPos, ModBlocks.PURIFICATION_TURRET.get().defaultBlockState());
    }

    static ColonySnapshotHarness beginColonyHarness(ServerLevel level, boolean recordMatriarchDefeat) {
        ServerLevel overworld = level.getServer().overworld();
        HiveMindSavedData owHive = HiveMindSavedData.get(overworld);
        HiveMindSavedData levelHive = HiveMindSavedData.get(level);
        SovereignColonySavedData colonies = SovereignColonySavedData.get(level);
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        CompoundTag owSnap = owHive.save(new CompoundTag(), overworld.registryAccess());
        CompoundTag levelSnap = overworld == level ? null : levelHive.save(new CompoundTag(), level.registryAccess());
        CompoundTag colonySnap = colonies.save(new CompoundTag(), level.registryAccess());
        owHive.resetAll();
        if (levelSnap != null) {
            levelHive.resetAll();
        }
        colonies.resetAll();
        if (recordMatriarchDefeat) {
            owHive.recordMatriarchDefeat(overworld.getGameTime());
        }
        return new ColonySnapshotHarness(
                level, overworld, owHive, levelHive, colonies, tracker, owSnap, levelSnap, colonySnap);
    }

    record ColonySnapshotHarness(
            ServerLevel level,
            ServerLevel overworld,
            HiveMindSavedData owHive,
            HiveMindSavedData levelHive,
            SovereignColonySavedData colonies,
            PurificationZoneTracker tracker,
            CompoundTag owSnapshot,
            @Nullable CompoundTag levelHiveSnapshot,
            CompoundTag colonySnapshot) {

        SovereignNexusBlockEntity placeNexus(BlockPos nexusPos) {
            level.setBlockAndUpdate(nexusPos, ModBlocks.SOVEREIGN_NEXUS.get().defaultBlockState());
            return (SovereignNexusBlockEntity) level.getBlockEntity(nexusPos);
        }

        void restore() {
            colonies.restoreFromSnapshot(colonySnapshot, level.registryAccess());
            if (levelHiveSnapshot != null) {
                levelHive.restoreFromSnapshot(levelHiveSnapshot, level.registryAccess());
            }
            owHive.restoreFromSnapshot(owSnapshot, overworld.registryAccess());
        }
    }
}
