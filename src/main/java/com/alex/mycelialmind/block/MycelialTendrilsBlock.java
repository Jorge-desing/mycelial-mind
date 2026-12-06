package com.alex.mycelialmind.block;

import com.alex.mycelialmind.registry.ModEffects;
import com.alex.mycelialmind.registry.ModItems;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Hanging bioluminescent mycelial tendrils that grow from cave ceilings above outbreaks
 * and allow regenerative biomass harvesting with brief Synaptic Insight.
 */
public class MycelialTendrilsBlock extends AbstractRegenerativeFloraBlock {
    private static final VoxelShape SHAPE = Block.box(3.0D, 3.0D, 3.0D, 13.0D, 16.0D, 13.0D);

    public MycelialTendrilsBlock(Properties properties) {
        super(properties, SHAPE);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.above()).isSolid();
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BioluminescentMycelialCapBlock.tryGrowFlora(state, level, pos, pos.above(), MATURE, random, 0.5);
    }

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        return BioluminescentMycelialCapBlock.harvestFlora(
                state,
                level,
                pos,
                player,
                MATURE,
                ModItems.MYCELIAL_BIOMASS.get(),
                ModEffects.SYNAPTIC_INSIGHT,
                160,
                8,
                0.5,
                0.70F,
                1.35F,
                "message.mycelialmind.flora_harvested_tendrils",
                ChatFormatting.LIGHT_PURPLE,
                false);
    }

    @Override
    protected ItemInteractionResult useItemOn(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hitResult) {
        if (!state.getValue(MATURE) && (stack.is(Items.BONE_MEAL) || stack.is(ModItems.LATENT_SPORE.get()))) {
            if (level instanceof ServerLevel serverLevel) {
                fertilizeMature(state, serverLevel, pos, player, stack, 0.5D, 10, 0.3D, 0.02D, 0.8F, 1.15F, null);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }

    @Override
    public void appendHoverText(
            ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.mycelialmind.block.mycelial_tendrils")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
