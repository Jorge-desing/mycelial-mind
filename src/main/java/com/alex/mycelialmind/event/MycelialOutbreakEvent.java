package com.alex.mycelialmind.event;

import com.alex.mycelialmind.world.SynapticNodeType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * Base NeoForge event fired on {@link net.neoforged.neoforge.common.NeoForge#EVENT_BUS} during
 * mycelial outbreak generation and natural spread.
 */
public abstract class MycelialOutbreakEvent extends Event {
    private final WorldGenLevel level;
    private final BlockPos pos;

    protected MycelialOutbreakEvent(WorldGenLevel level, BlockPos pos) {
        this.level = level;
        this.pos = pos;
    }

    public WorldGenLevel getLevel() {
        return level;
    }

    public BlockPos getPos() {
        return pos;
    }

    /** Fired before an outbreak node and its surrounding fissure are placed in the world. */
    public static final class PreSpawn extends MycelialOutbreakEvent implements ICancellableEvent {
        private final SynapticNodeType nodeType;
        private final boolean subterranean;

        public PreSpawn(WorldGenLevel level, BlockPos pos, SynapticNodeType nodeType, boolean subterranean) {
            super(level, pos);
            this.nodeType = nodeType;
            this.subterranean = subterranean;
        }

        public SynapticNodeType getNodeType() {
            return nodeType;
        }

        public boolean isSubterranean() {
            return subterranean;
        }
    }

    /** Fired before an existing outbreak spreads {@code creeping_mycelium} onto a substrate block. */
    public static final class Growth extends MycelialOutbreakEvent implements ICancellableEvent {
        private final BlockPos source;
        private final BlockState originalState;
        private final float growthMultiplier;

        public Growth(
                WorldGenLevel level, BlockPos pos, BlockPos source, BlockState originalState, float growthMultiplier) {
            super(level, pos);
            this.source = source;
            this.originalState = originalState;
            this.growthMultiplier = growthMultiplier;
        }

        public BlockPos getSource() {
            return source;
        }

        public BlockState getOriginalState() {
            return originalState;
        }

        public float getGrowthMultiplier() {
            return growthMultiplier;
        }
    }

    /** Fired after an outbreak node, fissure, and optional sealed bio-vault have been placed. */
    public static final class PostSpawn extends MycelialOutbreakEvent {
        private final SynapticNodeType nodeType;
        private final boolean subterranean;
        private final boolean bioVaultPlaced;

        public PostSpawn(
                WorldGenLevel level,
                BlockPos pos,
                SynapticNodeType nodeType,
                boolean subterranean,
                boolean bioVaultPlaced) {
            super(level, pos);
            this.nodeType = nodeType;
            this.subterranean = subterranean;
            this.bioVaultPlaced = bioVaultPlaced;
        }

        public SynapticNodeType getNodeType() {
            return nodeType;
        }

        public boolean isSubterranean() {
            return subterranean;
        }

        public boolean isBioVaultPlaced() {
            return bioVaultPlaced;
        }
    }

    /** Fired before an underground outbreak emerges on the surface as a hive, sinkhole, or fissure. */
    public static final class SurfaceEmergence extends MycelialOutbreakEvent implements ICancellableEvent {
        private final BlockPos source;
        private final boolean sinkhole;

        public SurfaceEmergence(WorldGenLevel level, BlockPos pos, BlockPos source, boolean sinkhole) {
            super(level, pos);
            this.source = source;
            this.sinkhole = sinkhole;
        }

        public BlockPos getSource() {
            return source;
        }

        public boolean isSinkhole() {
            return sinkhole;
        }
    }
}
