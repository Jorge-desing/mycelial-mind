package com.alex.mycelialmind.block;

import com.alex.mycelialmind.registry.ModParticles;
import com.alex.mycelialmind.registry.ModSounds;
import com.alex.mycelialmind.util.MycelialRedstoneTelemetry;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Shared base for regenerative bioluminescent flora blocks with MATURE state, comparator signal, and fertilization. */
public abstract class AbstractRegenerativeFloraBlock extends Block {
    public static final BooleanProperty MATURE = BooleanProperty.create("mature");
    private final VoxelShape shape;

    protected AbstractRegenerativeFloraBlock(Properties properties, VoxelShape shape) {
        super(properties);
        this.shape = shape;
        this.registerDefaultState(this.stateDefinition.any().setValue(MATURE, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(MATURE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape;
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return !state.getValue(MATURE);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return MycelialRedstoneTelemetry.regenerativeFloraSignal(state.getValue(MATURE));
    }

    protected final void fertilizeMature(
            BlockState state,
            ServerLevel serverLevel,
            BlockPos pos,
            Player player,
            ItemStack stack,
            double particleYOffset,
            int particleCount,
            double spread,
            double speed,
            float volume,
            float pitch,
            @Nullable Runnable onServerFertilized) {
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        serverLevel.setBlockAndUpdate(pos, state.setValue(MATURE, true));
        serverLevel.updateNeighbourForOutputSignal(pos, this);
        serverLevel.sendParticles(
                ModParticles.BIO_LUME.get(),
                pos.getX() + 0.5,
                pos.getY() + particleYOffset,
                pos.getZ() + 0.5,
                particleCount,
                spread,
                Math.min(0.5, spread),
                spread,
                speed);
        serverLevel.playSound(null, pos, ModSounds.BLOCK_MYCELIUM_PLACE.get(), SoundSource.BLOCKS, volume, pitch);
        if (onServerFertilized != null) {
            onServerFertilized.run();
        }
    }
}
