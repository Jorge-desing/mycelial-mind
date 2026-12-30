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
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Reusable arena chunk-forcing, state reset, and probe helpers shared across NeoForge GameTest suites.
 */
final class MycelialGameTestSupport {

    private record ChunkTicketKey(ResourceKey<Level> dimension, long chunkLong) {}

    private static final int ARENA_TICKET_DISTANCE = 2;
    private static final Map<ChunkTicketKey, Integer> ARENA_CHUNK_REFS = new HashMap<>();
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
        return score / MycelialConfig.readDoubleSafe(MycelialConfig.LEARNING_MULTIPLIER);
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
        ResourceKey<Level> dimension = level.dimension();
        boolean addedNewTicket = false;
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                ChunkPos cp = new ChunkPos(cx, cz);
                ChunkTicketKey key = new ChunkTicketKey(dimension, cp.toLong());
                int refs = ARENA_CHUNK_REFS.getOrDefault(key, 0);
                if (refs > 0) {
                    ARENA_CHUNK_REFS.put(key, refs + 1);
                } else {
                    level.getChunkSource().addRegionTicket(ARENA_ENTITY_TICKET, cp, ARENA_TICKET_DISTANCE, cp, true);
                    ARENA_CHUNK_REFS.put(key, 1);
                    addedNewTicket = true;
                }
                tracked.add(cp);
            }
        }
        if (addedNewTicket) {
            for (int cx = minCx - ARENA_TICKET_DISTANCE; cx <= maxCx + ARENA_TICKET_DISTANCE; cx++) {
                for (int cz = minCz - ARENA_TICKET_DISTANCE; cz <= maxCz + ARENA_TICKET_DISTANCE; cz++) {
                    level.getChunk(cx, cz);
                }
            }
            int polls = 0;
            while (polls < 1024 && level.getChunkSource().pollTask()) {
                polls++;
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
                    return false;
                }
            }
        }
        return true;
    }

    static String describeUnreadyEntityChunks(ServerLevel level, BlockPos center, int radius) {
        ChunkPos min = new ChunkPos(center.offset(-radius, 0, -radius));
        ChunkPos max = new ChunkPos(center.offset(radius, 0, radius));
        ResourceKey<Level> dimension = level.dimension();
        for (int chunkX = min.x; chunkX <= max.x; chunkX++) {
            for (int chunkZ = min.z; chunkZ <= max.z; chunkZ++) {
                ChunkPos chunk = new ChunkPos(chunkX, chunkZ);
                boolean ticking = level.isPositionEntityTicking(chunk.getWorldPosition());
                boolean entitiesLoaded = level.areEntitiesLoaded(chunk.toLong());
                if (!ticking || !entitiesLoaded) {
                    int refs = ARENA_CHUNK_REFS.getOrDefault(new ChunkTicketKey(dimension, chunk.toLong()), 0);
                    boolean chunkLoaded = level.getChunkSource().hasChunk(chunkX, chunkZ);
                    return String.format(
                            "chunk=(%d,%d) entityTicking=%s entitiesLoaded=%s forcedRefs=%d chunkLoaded=%s",
                            chunkX, chunkZ, ticking, entitiesLoaded, refs, chunkLoaded);
                }
            }
        }
        return "all_ready";
    }

    static void releaseArenaChunks(ServerLevel level, List<ChunkPos> forcedChunks) {
        if (forcedChunks.isEmpty()) {
            return;
        }
        ResourceKey<Level> dimension = level.dimension();
        for (ChunkPos cp : forcedChunks) {
            ChunkTicketKey key = new ChunkTicketKey(dimension, cp.toLong());
            int refs = ARENA_CHUNK_REFS.getOrDefault(key, 0);
            if (refs <= 1) {
                ARENA_CHUNK_REFS.remove(key);
                level.getChunkSource().removeRegionTicket(ARENA_ENTITY_TICKET, cp, ARENA_TICKET_DISTANCE, cp, true);
            } else {
                ARENA_CHUNK_REFS.put(key, refs - 1);
            }
        }
        forcedChunks.clear();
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
        int minY = Math.max(level.getMinBuildHeight(), Math.min(from.getY(), to.getY()));
        int maxY = Math.min(level.getMaxBuildHeight() - 1, Math.max(from.getY(), to.getY()));
        int minZ = Math.min(from.getZ(), to.getZ());
        int maxZ = Math.max(from.getZ(), to.getZ());
        if (minY > maxY) {
            return;
        }
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int minCx = minX >> 4;
        int maxCx = maxX >> 4;
        int minCz = minZ >> 4;
        int maxCz = maxZ >> 4;
        for (int cx = minCx; cx <= maxCx; cx++) {
            int xStart = Math.max(minX, cx << 4);
            int xEnd = Math.min(maxX, (cx << 4) + 15);
            for (int cz = minCz; cz <= maxCz; cz++) {
                int zStart = Math.max(minZ, cz << 4);
                int zEnd = Math.min(maxZ, (cz << 4) + 15);
                fillChunkSections(level, level.getChunk(cx, cz), xStart, xEnd, minY, maxY, zStart, zEnd, state, cursor);
            }
        }
    }

    private static void fillChunkSections(
            ServerLevel level,
            LevelChunk chunk,
            int xStart,
            int xEnd,
            int minY,
            int maxY,
            int zStart,
            int zEnd,
            BlockState state,
            BlockPos.MutableBlockPos cursor) {
        boolean targetIsAir = state.isAir();
        LevelChunkSection[] sections = chunk.getSections();
        int minSec = level.getSectionIndex(minY);
        int maxSec = level.getSectionIndex(maxY);
        for (int secIdx = minSec; secIdx <= maxSec; secIdx++) {
            LevelChunkSection section = sections[secIdx];
            if (targetIsAir && section.hasOnlyAir()) {
                continue;
            }
            int secMinY = level.getSectionYFromSectionIndex(secIdx) << 4;
            int yStart = Math.max(minY, secMinY);
            int yEnd = Math.min(maxY, secMinY + 15);
            fillSectionRange(level, section, xStart, xEnd, yStart, yEnd, zStart, zEnd, state, cursor);
        }
    }

    private static void fillSectionRange(
            ServerLevel level,
            LevelChunkSection section,
            int xStart,
            int xEnd,
            int yStart,
            int yEnd,
            int zStart,
            int zEnd,
            BlockState state,
            BlockPos.MutableBlockPos cursor) {
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        for (int x = xStart; x <= xEnd; x++) {
            for (int z = zStart; z <= zEnd; z++) {
                for (int y = yStart; y <= yEnd; y++) {
                    BlockState existing = section.getBlockState(x & 15, y & 15, z & 15);
                    if (!existing.equals(state)) {
                        cursor.set(x, y, z);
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

    static void buildArena(
            GameTestHelper helper,
            int minX,
            int maxX,
            int minZ,
            int maxZ,
            int wallHeight,
            int airHeight,
            BlockState floorState,
            BlockState wallState) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        fillPlatform(level, origin, minX, maxX, minZ, maxZ, 0, floorState);
        if (airHeight > 0) {
            clearAirBox(level, origin.offset(minX, 1, minZ), origin.offset(maxX, airHeight, maxZ));
        }
        if (wallHeight > 0) {
            fillBlocks(level, origin.offset(minX, 1, minZ), origin.offset(minX, wallHeight, maxZ), wallState);
            fillBlocks(level, origin.offset(maxX, 1, minZ), origin.offset(maxX, wallHeight, maxZ), wallState);
            fillBlocks(level, origin.offset(minX, 1, minZ), origin.offset(maxX, wallHeight, minZ), wallState);
            fillBlocks(level, origin.offset(minX, 1, maxZ), origin.offset(maxX, wallHeight, maxZ), wallState);
        }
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
        if (minY < splitY) {
            fillBlocks(
                    level,
                    origin.offset(minX, minY, minZ),
                    origin.offset(maxX, Math.min(maxY, splitY - 1), maxZ),
                    belowState);
        }
        if (maxY >= splitY) {
            fillBlocks(
                    level,
                    origin.offset(minX, Math.max(minY, splitY), minZ),
                    origin.offset(maxX, maxY, maxZ),
                    aboveOrEqualState);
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
        clearAirBox(
                level,
                new BlockPos(box.minX(), box.minY(), box.minZ()),
                new BlockPos(box.maxX(), box.maxY(), box.maxZ()));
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
