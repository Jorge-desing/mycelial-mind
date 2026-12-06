package com.alex.mycelialmind.world.structure;

import com.alex.mycelialmind.hive.HiveMindSavedData;
import com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine;
import com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalAccentSnapshot;
import com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalLightStyle;
import com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine.ArchitecturalProportion;
import com.alex.mycelialmind.registry.ModBlocks;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Resolves the player's measured Architectural Accent into safe Minecraft BlockStates
 * and generates twisted mycelial architectural reflections scaled to the player's proportions.
 */
public final class ArchitecturalStructureAdapter {
    public record ResolvedPalette(
            BlockState primaryWall,
            BlockState structuralPillar,
            BlockState stairBase,
            BlockState slab,
            BlockState wallOrFence,
            BlockState wallFallback,
            BlockState glowBlock) {
        public static ResolvedPalette defaultPalette() {
            return new ResolvedPalette(
                    Blocks.DEEPSLATE_BRICKS.defaultBlockState(),
                    Blocks.POLISHED_BASALT.defaultBlockState(),
                    Blocks.DEEPSLATE_BRICK_STAIRS.defaultBlockState(),
                    Blocks.DEEPSLATE_BRICK_SLAB.defaultBlockState(),
                    Blocks.DEEPSLATE_BRICK_WALL.defaultBlockState(),
                    Blocks.DEEPSLATE_BRICK_WALL.defaultBlockState(),
                    Blocks.SHROOMLIGHT.defaultBlockState());
        }
    }

    private ArchitecturalStructureAdapter() {}

    public static ArchitecturalAccentSnapshot resolveAccentForLevel(@Nullable WorldGenLevel level) {
        if (level != null && level.getLevel() instanceof ServerLevel serverLevel) {
            ArchitecturalAccentSnapshot local =
                    HiveMindSavedData.get(serverLevel).getArchitecturalAccent();
            if (local.hasCustomAccent()) {
                return local;
            }
            if (serverLevel.getServer() != null) {
                ArchitecturalAccentSnapshot overworld = HiveMindSavedData.get(
                                serverLevel.getServer().overworld())
                        .getArchitecturalAccent();
                if (overworld.hasCustomAccent()) {
                    return overworld;
                }
            }
        }
        return ArchitecturalAccentSnapshot.EMPTY;
    }

    public static ResolvedPalette resolvePalette(@Nullable ArchitecturalAccentSnapshot accent) {
        if (accent == null || !accent.hasCustomAccent()) {
            return ResolvedPalette.defaultPalette();
        }
        BlockState primary = resolveSolidBlock(accent.primaryBlockId(), Blocks.DEEPSLATE_BRICKS);
        String pillarId =
                (accent.pillarBlockId() == null || accent.pillarBlockId().isBlank())
                        ? HyphalAdaptiveArchitectureEngine.resolveCompanionPillarBlockId(accent.primaryBlockId())
                        : accent.pillarBlockId();
        BlockState pillar = resolveSolidBlock(pillarId, primary.getBlock());

        String familyPrefix = extractFamilyPrefix(accent.primaryBlockId());
        BlockState stairs =
                resolveTypedVariant(familyPrefix + "_stairs", StairBlock.class, Blocks.DEEPSLATE_BRICK_STAIRS);
        BlockState slab = resolveTypedVariant(familyPrefix + "_slab", SlabBlock.class, Blocks.DEEPSLATE_BRICK_SLAB);

        BlockState wallOnly = resolveTypedVariant(familyPrefix + "_wall", WallBlock.class, Blocks.DEEPSLATE_BRICK_WALL);
        BlockState wallOrFence = wallOnly;
        if (isWoodFamily(accent.primaryBlockId())) {
            Optional<Block> fence = lookupBlock(familyPrefix + "_fence");
            if (fence.isPresent() && !(fence.get() instanceof EntityBlock)) {
                wallOrFence = fence.get().defaultBlockState();
            }
        }

        BlockState glow =
                switch (accent.lightStyle()) {
                    case SHADOW_CRYPT -> ModBlocks.SPORE_VENT.get().defaultBlockState();
                    case RADIANT_CANOPY -> Blocks.SHROOMLIGHT.defaultBlockState();
                    case BALANCED_GLOW -> Blocks.OCHRE_FROGLIGHT.defaultBlockState();
                };

        return new ResolvedPalette(primary, pillar, stairs, slab, wallOrFence, wallOnly, glow);
    }

    public static BlockState resolveSolidBlock(@Nullable String blockId, Block fallback) {
        Optional<Block> opt = lookupBlock(blockId);
        if (opt.isPresent()) {
            Block b = opt.get();
            if (b != Blocks.AIR
                    && !(b instanceof EntityBlock)
                    && b.defaultBlockState().blocksMotion()) {
                return b.defaultBlockState();
            }
        }
        return fallback.defaultBlockState();
    }

    private static <T extends Block> BlockState resolveTypedVariant(
            String blockId, Class<T> expectedType, Block fallback) {
        Optional<Block> opt = lookupBlock(blockId);
        if (opt.isPresent() && expectedType.isInstance(opt.get())) {
            return opt.get().defaultBlockState();
        }
        return fallback.defaultBlockState();
    }

    private static Optional<Block> lookupBlock(@Nullable String rawId) {
        if (rawId == null || rawId.isBlank()) {
            return Optional.empty();
        }
        ResourceLocation rl = ResourceLocation.tryParse(rawId.trim().toLowerCase());
        if (rl == null) {
            return Optional.empty();
        }
        return BuiltInRegistries.BLOCK.getOptional(rl);
    }

    private static boolean isWoodFamily(@Nullable String blockId) {
        if (blockId == null) {
            return false;
        }
        String lower = blockId.toLowerCase();
        return lower.endsWith("_planks")
                || lower.endsWith("_log")
                || lower.endsWith("_wood")
                || lower.endsWith("_stem");
    }

    private static String extractFamilyPrefix(@Nullable String blockId) {
        if (blockId == null || blockId.isBlank()) {
            return "minecraft:deepslate_brick";
        }
        String lower = blockId.trim().toLowerCase();
        String ns = "minecraft";
        String path = lower;
        int colon = lower.indexOf(':');
        if (colon >= 0) {
            ns = lower.substring(0, colon);
            path = lower.substring(colon + 1);
        }
        for (String suffix :
                new String[] {"_planks", "_logs", "_log", "_wood", "_stem", "_bricks", "_tiles", "_block"}) {
            if (path.endsWith(suffix) && path.length() > suffix.length()) {
                String stem = path.substring(0, path.length() - suffix.length());
                if ("_bricks".equals(suffix)) {
                    stem = stem + "_brick";
                } else if ("_tiles".equals(suffix)) {
                    stem = stem + "_tile";
                }
                return ns + ":" + stem;
            }
        }
        return ns + ":" + path;
    }

    /**
     * Generates a strictly 6-connected twisted mycelial reflection structure using the player's
     * architectural palette, proportion, and lighting density.
     */
    private record ReflectionContext(
            ResolvedPalette palette,
            ArchitecturalProportion proportion,
            ArchitecturalLightStyle lightStyle,
            int halfWidth,
            int bodyHeight,
            BlockState chitinPillar,
            BlockState archBrick,
            BlockState amberVein,
            BlockState mycelialStone) {
        static ReflectionContext create(ArchitecturalAccentSnapshot accent) {
            int[] dims = HyphalAdaptiveArchitectureEngine.computeScaledDimensions(
                    accent.typicalRoomSpan(), accent.heightToWidthRatio());
            int height = dims[1];
            int bodyHeight =
                    switch (accent.proportion()) {
                        case TOWER_SPIRE -> Math.max(7, Math.min(12, height));
                        case BUNKER_VAULT -> Math.max(4, Math.min(6, height));
                        case HALL_GALLERY -> Math.max(5, Math.min(8, height));
                    };
            return new ReflectionContext(
                    resolvePalette(accent),
                    accent.proportion(),
                    accent.lightStyle(),
                    dims[0],
                    bodyHeight,
                    ModBlocks.CHITIN_PILLAR.get().defaultBlockState(),
                    ModBlocks.MYCELIAL_ARCH_BRICK.get().defaultBlockState(),
                    ModBlocks.LUMINESCENT_AMBER_VEIN.get().defaultBlockState(),
                    ModBlocks.MYCELIAL_STONE.get().defaultBlockState());
        }
    }

    public static void placeTwistedReflectionStructure(
            WorldGenLevel level, BoundingBox box, BlockPos origin, ArchitecturalAccentSnapshot accent) {
        ReflectionContext ctx = ReflectionContext.create(accent);
        placeReflectionFoundation(level, box, origin, ctx);
        placeReflectionBody(level, box, origin, ctx);
        placeReflectionRoof(level, box, origin, ctx);
        placeReflectionExtras(level, box, origin, ctx);
    }

    private static void placeReflectionFoundation(
            WorldGenLevel level, BoundingBox box, BlockPos origin, ReflectionContext ctx) {
        BlockState mycelium = ModBlocks.CREEPING_MYCELIUM.get().defaultBlockState();
        int hw = ctx.halfWidth();
        for (int dx = -hw; dx <= hw; dx++) {
            for (int dz = -hw; dz <= hw; dz++) {
                boolean border = Math.abs(dx) == hw || Math.abs(dz) == hw;
                BlockState floorBlock = (!border && (Math.abs(dx) + Math.abs(dz)) % 3 == 0)
                        ? mycelium
                        : ctx.palette().primaryWall();
                setIfInside(level, box, origin.offset(dx, 0, dz), floorBlock);
            }
        }
    }

    private static void placeReflectionBody(
            WorldGenLevel level, BoundingBox box, BlockPos origin, ReflectionContext ctx) {
        int hw = ctx.halfWidth();
        for (int dy = 1; dy <= ctx.bodyHeight(); dy++) {
            for (int dx = -hw; dx <= hw; dx++) {
                for (int dz = -hw; dz <= hw; dz++) {
                    setIfInside(level, box, origin.offset(dx, dy, dz), selectBodyBlock(dx, dy, dz, ctx));
                }
            }
        }
    }

    private static BlockState selectBodyBlock(int dx, int dy, int dz, ReflectionContext ctx) {
        int hw = ctx.halfWidth();
        boolean onWall = Math.abs(dx) == hw || Math.abs(dz) == hw;
        if (!onWall || isDoorwayOpening(dx, dy, dz, hw)) {
            return Blocks.AIR.defaultBlockState();
        }
        if (Math.abs(dx) == hw && Math.abs(dz) == hw) {
            return (dy % 4 == 0) ? ctx.chitinPillar() : ctx.palette().structuralPillar();
        }
        if (dy == ctx.bodyHeight() || (dy % 3 == 0 && (dx == 0 || dz == 0))) {
            boolean radiant = ctx.lightStyle() == ArchitecturalLightStyle.RADIANT_CANOPY
                    && dy == ctx.bodyHeight()
                    && (dx == 0 || dz == 0);
            return radiant ? ctx.palette().glowBlock() : ctx.palette().primaryWall();
        }
        return selectWallFillBlock(dx, dy, dz, ctx);
    }

    private static boolean isDoorwayOpening(int dx, int dy, int dz, int hw) {
        return dz == hw && Math.abs(dx) <= 1 && dy <= 3;
    }

    private static BlockState selectWallFillBlock(int dx, int dy, int dz, ReflectionContext ctx) {
        if (ctx.proportion() == ArchitecturalProportion.HALL_GALLERY
                && dy >= 2
                && dy <= 3
                && (Math.abs(dx) == 1 || Math.abs(dz) == 1)) {
            return ModBlocks.BIO_CHITIN_LATTICE.get().defaultBlockState();
        }
        return ((Math.abs(dx) + Math.abs(dz) + dy) % 5 == 0)
                ? ctx.archBrick()
                : ctx.palette().primaryWall();
    }

    private static void placeReflectionRoof(
            WorldGenLevel level, BoundingBox box, BlockPos origin, ReflectionContext ctx) {
        BlockState tendrils = ModBlocks.MYCELIAL_TENDRILS.get().defaultBlockState();
        int roofBaseY = ctx.bodyHeight() + 1;
        int capRadius = ctx.halfWidth() + 1;
        for (int dx = -capRadius; dx <= capRadius; dx++) {
            for (int dz = -capRadius; dz <= capRadius; dz++) {
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist <= capRadius + 0.35) {
                    placeRoofBlockAndTendril(level, box, origin, dx, dz, roofBaseY, capRadius, dist, tendrils, ctx);
                }
            }
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                setIfInside(
                        level,
                        box,
                        origin.offset(dx, roofBaseY + 1, dz),
                        (dx == 0 && dz == 0) ? ctx.amberVein() : ctx.mycelialStone());
            }
        }
    }

    private static void placeRoofBlockAndTendril(
            WorldGenLevel level,
            BoundingBox box,
            BlockPos origin,
            int dx,
            int dz,
            int roofBaseY,
            int capRadius,
            double dist,
            BlockState tendrils,
            ReflectionContext ctx) {
        boolean outerRim = Math.abs(dx) == capRadius || Math.abs(dz) == capRadius;
        BlockState roofBlock = selectRoofBlock(dx, dz, outerRim, ctx);
        setIfInside(level, box, origin.offset(dx, roofBaseY, dz), roofBlock);
        if (outerRim
                && !(roofBlock.getBlock() instanceof SlabBlock)
                && (Math.abs(dx) + Math.abs(dz)) % 2 == 0
                && dist <= capRadius) {
            BlockPos belowRim = origin.offset(dx, roofBaseY - 1, dz);
            if (box.isInside(belowRim) && level.isEmptyBlock(belowRim)) {
                level.setBlock(belowRim, tendrils, 2);
            }
        }
    }

    private static BlockState selectRoofBlock(int dx, int dz, boolean outerRim, ReflectionContext ctx) {
        if (dx == 0 && dz == 0) {
            return ctx.lightStyle() == ArchitecturalLightStyle.SHADOW_CRYPT
                    ? ctx.archBrick()
                    : ctx.palette().glowBlock();
        }
        if (outerRim) {
            return (Math.abs(dx + dz) % 2 == 0) ? ctx.palette().slab() : ctx.mycelialStone();
        }
        return ((Math.abs(dx) + Math.abs(dz)) % 3 == 0)
                ? ctx.archBrick()
                : ctx.palette().primaryWall();
    }

    private static void placeReflectionExtras(
            WorldGenLevel level, BoundingBox box, BlockPos origin, ReflectionContext ctx) {
        int hw = ctx.halfWidth();
        int roofBaseY = ctx.bodyHeight() + 1;
        List<BlockPos> coilWaypoints = List.of(
                origin.offset(hw, 0, -hw),
                origin.offset(hw, ctx.bodyHeight() / 2, 0),
                origin.offset(hw, ctx.bodyHeight(), hw),
                origin.offset(0, roofBaseY, hw));
        VoxelStructureOps.placeFaceConnectedPath(
                level, box, coilWaypoints, step -> (step % 3 == 0) ? ctx.amberVein() : ctx.chitinPillar());
        if (ctx.proportion() == ArchitecturalProportion.BUNKER_VAULT) {
            BlockState sporeVent = ModBlocks.SPORE_VENT.get().defaultBlockState();
            setIfInside(level, box, origin.offset(-hw + 1, 1, -hw + 1), sporeVent);
            setIfInside(level, box, origin.offset(hw - 1, 1, -hw + 1), sporeVent);
        } else if (ctx.lightStyle() == ArchitecturalLightStyle.RADIANT_CANOPY) {
            VoxelStructureOps.placeAnchoredChain(
                    level,
                    box,
                    origin.offset(0, roofBaseY, 0),
                    1,
                    ctx.archBrick(),
                    ctx.palette().glowBlock());
        }
    }

    /**
     * Builds a strictly 6-connected architectural wing spire inside MatriarchCitadelPiece,
     * reflecting the player's primary block palette, pillar ribs, H/W ratio, and light density.
     */
    public static void placeCitadelReflectionSpire(
            WorldGenLevel level, BoundingBox box, BlockPos anchor, ArchitecturalAccentSnapshot accent) {
        ResolvedPalette palette = resolvePalette(accent);
        ArchitecturalProportion proportion = accent.proportion();
        ArchitecturalLightStyle lightStyle = accent.lightStyle();
        int spireHeight =
                switch (proportion) {
                    case TOWER_SPIRE -> Mth.clamp(
                            (int) Math.round(6.0 + Math.max(0.0, accent.heightToWidthRatio() - 1.35) * 2.5), 6, 9);
                    case BUNKER_VAULT -> 4;
                    case HALL_GALLERY -> 5;
                };

        BlockState chitinPillar = ModBlocks.CHITIN_PILLAR.get().defaultBlockState();
        BlockState archBrick = ModBlocks.MYCELIAL_ARCH_BRICK.get().defaultBlockState();
        BlockState amberVein = ModBlocks.LUMINESCENT_AMBER_VEIN.get().defaultBlockState();
        BlockState mycelium = ModBlocks.CREEPING_MYCELIUM.get().defaultBlockState();

        // Ground plinth at dy = 0 (face-adjacent to Citadel floor at anchor.below())
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                boolean isCorner = Math.abs(dx) == 1 && Math.abs(dz) == 1;
                BlockState base = isCorner
                        ? palette.structuralPillar()
                        : ((dx == 0 && dz == 0) ? mycelium : palette.primaryWall());
                setIfInside(level, box, anchor.offset(dx, 0, dz), base);
            }
        }

        // Central core column + corner ribs rising cleanly from dy = 0
        for (int dy = 1; dy <= spireHeight; dy++) {
            setIfInside(
                    level,
                    box,
                    anchor.above(dy),
                    (dy == spireHeight && lightStyle != ArchitecturalLightStyle.SHADOW_CRYPT)
                            ? palette.glowBlock()
                            : palette.primaryWall());
            if (dy <= spireHeight - 1) {
                for (int sx : new int[] {-1, 1}) {
                    for (int sz : new int[] {-1, 1}) {
                        setIfInside(
                                level,
                                box,
                                anchor.offset(sx, dy, sz),
                                (dy % 3 == 0) ? chitinPillar : palette.structuralPillar());
                    }
                }
            }
            if (dy == spireHeight - 1) {
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    setIfInside(
                            level,
                            box,
                            anchor.relative(d).above(dy),
                            lightStyle == ArchitecturalLightStyle.RADIANT_CANOPY ? palette.glowBlock() : archBrick);
                }
            }
        }
        setIfInside(level, box, anchor.above(spireHeight + 1), amberVein);
    }

    private static void setIfInside(WorldGenLevel level, BoundingBox box, BlockPos pos, BlockState state) {
        StructurePieceSupport.setIfInside(level, box, pos, state);
    }
}
