package com.alex.mycelialmind.block;

import com.alex.mycelialmind.world.PurificationZoneTracker;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Shared base for monument focus blocks that register and unregister with PurificationZoneTracker. */
public abstract class AbstractZoneFocusBlock extends Block implements EntityBlock {
    protected AbstractZoneFocusBlock(Properties properties) {
        super(properties);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return MycelialBlockSupport.createMonumentFocus(pos, state);
    }

    protected void onZoneFocusPlaced(ServerLevel serverLevel, BlockPos pos) {
        MycelialBlockSupport.registerZoneNode(serverLevel, pos, null);
    }

    protected void onZoneFocusRemoved(ServerLevel serverLevel, BlockPos pos) {
        PurificationZoneTracker.get(serverLevel).removeNode(pos);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level instanceof ServerLevel serverLevel) {
            onZoneFocusPlaced(serverLevel, pos);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel serverLevel) {
            onZoneFocusRemoved(serverLevel, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
