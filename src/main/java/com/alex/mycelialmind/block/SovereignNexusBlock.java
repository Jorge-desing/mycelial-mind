package com.alex.mycelialmind.block;

import com.alex.mycelialmind.block.entity.SovereignNexusBlockEntity;
import com.alex.mycelialmind.colony.SovereignColonyData;
import com.alex.mycelialmind.colony.SovereignColonySavedData;
import com.alex.mycelialmind.entity.ColonySymbiontEntity;
import com.alex.mycelialmind.entity.MycelialChimeraEntity;
import com.alex.mycelialmind.hive.EcosystemPurposeEngine;
import com.alex.mycelialmind.hive.EcosystemSynergyEngine;
import com.alex.mycelialmind.hive.HiveMindSavedData;
import com.alex.mycelialmind.network.SovereignColonySyncPayload;
import com.alex.mycelialmind.registry.ModBlockEntities;
import com.alex.mycelialmind.registry.ModEffects;
import com.alex.mycelialmind.registry.ModItems;
import com.alex.mycelialmind.registry.ModParticles;
import com.alex.mycelialmind.registry.ModSounds;
import com.alex.mycelialmind.util.MycelialRedstoneTelemetry;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Endgame Sovereign Hive Nexus block anchoring a player's cooperative colony,
 * worker incubation, biomass reserve, and Symbiotic Node outpost links.
 */
public class SovereignNexusBlock extends Block implements ServerTickingEntityBlock {
    private static final Map<ServerLevel, Map<BlockPos, Long>> LAST_SAP_INFUSION =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<ServerLevel, Map<BlockPos, Long>> LAST_TRUCE_INFUSION =
            Collections.synchronizedMap(new WeakHashMap<>());

    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(0.0D, 0.0D, 0.0D, 16.0D, 3.0D, 16.0D),
            Block.box(2.0D, 3.0D, 2.0D, 14.0D, 12.0D, 14.0D),
            Block.box(0.0D, 3.0D, 0.0D, 4.0D, 13.0D, 4.0D),
            Block.box(12.0D, 3.0D, 0.0D, 16.0D, 13.0D, 4.0D),
            Block.box(0.0D, 3.0D, 12.0D, 4.0D, 13.0D, 16.0D),
            Block.box(12.0D, 3.0D, 12.0D, 16.0D, 13.0D, 16.0D));

    public SovereignNexusBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SovereignNexusBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return ServerTickingEntityBlock.createServerTicker(
                level, type, ModBlockEntities.SOVEREIGN_NEXUS.get(), SovereignNexusBlockEntity::serverTick);
    }

    @Override
    public void setPlacedBy(
            Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide()
                && placer instanceof Player player
                && level.getBlockEntity(pos) instanceof SovereignNexusBlockEntity be) {
            be.setOwner(player);
            level.updateNeighbourForOutputSignal(pos, this);
        }
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return 0;
        }
        SovereignColonyData colony = SovereignColonySavedData.get(serverLevel).getByNexus(pos);
        if (colony == null) {
            return 0;
        }
        return MycelialRedstoneTelemetry.sovereignNexusSignal(
                colony.getTier(), colony.getRoster().size(), colony.getPopulationCap(), colony.getBiomassStored());
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel serverLevel) {
            Map<BlockPos, Long> sap = LAST_SAP_INFUSION.get(serverLevel);
            Map<BlockPos, Long> truce = LAST_TRUCE_INFUSION.get(serverLevel);
            if (sap != null) sap.remove(pos);
            if (truce != null) truce.remove(pos);
            SovereignColonySavedData.get(serverLevel).removeColonyAt(pos);
        }
        super.onRemove(state, level, pos, newState, isMoving);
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
        if (stack.is(ModItems.SOVEREIGN_COMMAND_STAFF.get())) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (stack.is(ModItems.MYCELIAL_BIOMASS.get())) {
            return handleBiomassInsertion(stack, level, pos, player);
        }
        if (isCatalystItem(stack)) {
            return handleCatalystInfusion(stack, level, pos, player);
        }
        if (isBotanicalOrTruceItem(stack)) {
            return handleBotanicalOrTruceInfusion(stack, level, pos, player);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    private static boolean isCatalystItem(ItemStack stack) {
        return stack.is(ModItems.NEURAL_ECHO_CORE.get())
                || stack.is(ModItems.HIVE_HEART.get())
                || stack.is(ModItems.OVERMIND_ESSENCE.get());
    }

    private static boolean isBotanicalOrTruceItem(ItemStack stack) {
        return stack.is(ModItems.ROOT_SAP_VIAL.get())
                || stack.is(ModItems.RESONANT_SAP_ELIXIR.get())
                || stack.is(ModItems.TRUCE_PHEROMONE.get());
    }

    @org.jetbrains.annotations.Nullable
    private static SovereignColonyData prepareColonyInteraction(ServerLevel serverLevel, BlockPos pos, Player player) {
        if (!(serverLevel.getBlockEntity(pos) instanceof SovereignNexusBlockEntity be)) {
            return null;
        }
        if (!SovereignNexusBlockEntity.isColonyActive(serverLevel, pos) && !player.isCreative()) {
            player.displayClientMessage(Component.translatable("message.mycelialmind.sovereign_nexus_locked"), true);
            return null;
        }
        if (player.isCreative()) {
            be.enableAdministrativeOverride(serverLevel);
        }
        return be.getOrCreateColony(serverLevel);
    }

    private void finalizeColonyInfusion(
            ServerLevel serverLevel, BlockPos pos, Player player, SovereignColonyData colony) {
        colony.recalculateMorale();
        SovereignColonySavedData.get(serverLevel).setDirty();
        serverLevel.updateNeighbourForOutputSignal(pos, this);
        if (player instanceof ServerPlayer serverPlayer) {
            SovereignColonySyncPayload.syncToPlayer(serverPlayer, pos, false);
        }
    }

    private ItemInteractionResult withColonyNexus(
            Level level,
            BlockPos pos,
            Player player,
            java.util.function.BiFunction<ServerLevel, SovereignColonyData, ItemInteractionResult> action) {
        if (!(level instanceof ServerLevel serverLevel)
                || !(level.getBlockEntity(pos) instanceof SovereignNexusBlockEntity)) {
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        SovereignColonyData colony = prepareColonyInteraction(serverLevel, pos, player);
        return colony != null ? action.apply(serverLevel, colony) : ItemInteractionResult.CONSUME;
    }

    private ItemInteractionResult handleBiomassInsertion(ItemStack stack, Level level, BlockPos pos, Player player) {
        return withColonyNexus(level, pos, player, (serverLevel, colony) -> {
            int toInsert = player.isSecondaryUseActive() ? Math.min(16, stack.getCount()) : 1;
            int added = colony.addBiomass(toInsert);
            if (added <= 0) {
                player.displayClientMessage(
                        Component.translatable("message.mycelialmind.sovereign_biomass_full")
                                .withStyle(ChatFormatting.YELLOW),
                        true);
                return ItemInteractionResult.sidedSuccess(false);
            }
            if (!player.getAbilities().instabuild) {
                stack.shrink(added);
            }
            finalizeColonyInfusion(serverLevel, pos, player, colony);
            serverLevel.sendParticles(
                    ModParticles.BIO_LUME.get(),
                    pos.getX() + 0.5,
                    pos.getY() + 1.0,
                    pos.getZ() + 0.5,
                    8,
                    0.35,
                    0.35,
                    0.35,
                    0.03);
            serverLevel.playSound(null, pos, ModSounds.SOVEREIGN_NEXUS_PULSE.get(), SoundSource.BLOCKS, 0.85F, 1.2F);
            player.displayClientMessage(
                    Component.translatable(
                                    "message.mycelialmind.sovereign_biomass_added", added, colony.getBiomassStored())
                            .withStyle(ChatFormatting.GREEN),
                    true);
            return ItemInteractionResult.sidedSuccess(false);
        });
    }

    private ItemInteractionResult handleCatalystInfusion(ItemStack stack, Level level, BlockPos pos, Player player) {
        return withColonyNexus(level, pos, player, (serverLevel, colony) -> {
            AABB area = new AABB(pos).inflate(24.0D);
            if (stack.is(ModItems.NEURAL_ECHO_CORE.get())) {
                applyNeuralEchoHarmonization(serverLevel, pos, player, colony, area);
            } else if (stack.is(ModItems.HIVE_HEART.get())) {
                applyHiveHeartPulse(serverLevel, pos, player, colony, area);
            } else {
                applyOvermindEssenceGrace(serverLevel, pos, player, colony, area);
            }
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            serverLevel.playSound(null, pos, ModSounds.SOVEREIGN_NEXUS_PULSE.get(), SoundSource.BLOCKS, 1.0F, 1.2F);
            finalizeColonyInfusion(serverLevel, pos, player, colony);
            return ItemInteractionResult.sidedSuccess(false);
        });
    }

    private static void applyNeuralEchoHarmonization(
            ServerLevel serverLevel, BlockPos pos, Player player, SovereignColonyData colony, AABB area) {
        colony.addBiomass(EcosystemPurposeEngine.NEURAL_ECHO_NEXUS_BIOMASS);
        colony.clearAllDialectCooldowns();
        for (ColonySymbiontEntity worker : serverLevel.getEntitiesOfClass(ColonySymbiontEntity.class, area)) {
            worker.setFatigue(0.0F);
            worker.setMorale(100.0F);
            worker.syncRosterToColony();
        }
        serverLevel.sendParticles(
                ModParticles.SYNAPSE_SPARK.get(),
                pos.getX() + 0.5,
                pos.getY() + 1.1,
                pos.getZ() + 0.5,
                12,
                0.4,
                0.4,
                0.4,
                0.04);
        player.displayClientMessage(
                Component.translatable("message.mycelialmind.sovereign_echo_harmonized")
                        .withStyle(ChatFormatting.AQUA),
                true);
    }

    private static void applyHiveHeartPulse(
            ServerLevel serverLevel, BlockPos pos, Player player, SovereignColonyData colony, AABB area) {
        colony.addBiomass(EcosystemPurposeEngine.HIVE_HEART_NEXUS_BIOMASS);
        for (ColonySymbiontEntity worker : serverLevel.getEntitiesOfClass(ColonySymbiontEntity.class, area)) {
            worker.setHealth(worker.getMaxHealth());
            worker.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1));
            worker.setMorale(100.0F);
            worker.syncRosterToColony();
        }
        for (MycelialChimeraEntity chimera : serverLevel.getEntitiesOfClass(MycelialChimeraEntity.class, area)) {
            chimera.setHealth(chimera.getMaxHealth());
            chimera.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1));
        }
        serverLevel.sendParticles(
                ModParticles.HIVE_PULSE.get(),
                pos.getX() + 0.5,
                pos.getY() + 1.1,
                pos.getZ() + 0.5,
                1,
                0.0,
                0.0,
                0.0,
                0.0);
        player.displayClientMessage(
                Component.translatable("message.mycelialmind.sovereign_heart_pulse")
                        .withStyle(ChatFormatting.GOLD),
                true);
    }

    private static void applyOvermindEssenceGrace(
            ServerLevel serverLevel, BlockPos pos, Player player, SovereignColonyData colony, AABB area) {
        colony.addDomainXp(15);
        for (ColonySymbiontEntity worker : serverLevel.getEntitiesOfClass(ColonySymbiontEntity.class, area)) {
            worker.setFatigue(0.0F);
            worker.setNutrition(100.0F);
            worker.setMorale(100.0F);
            worker.heal(10.0F);
            worker.grantWorkerXp(serverLevel, EcosystemPurposeEngine.OVERMIND_ESSENCE_SYMBIONT_XP);
        }
        player.addEffect(new MobEffectInstance(
                ModEffects.SYNAPTIC_INSIGHT, EcosystemPurposeEngine.OVERMIND_ESSENCE_INSIGHT_TICKS, 0));
        serverLevel.sendParticles(
                ModParticles.BIO_LUME.get(),
                pos.getX() + 0.5,
                pos.getY() + 1.1,
                pos.getZ() + 0.5,
                16,
                0.5,
                0.5,
                0.5,
                0.04);
        player.displayClientMessage(
                Component.translatable("message.mycelialmind.sovereign_overmind_grace")
                        .withStyle(ChatFormatting.LIGHT_PURPLE),
                true);
    }

    private ItemInteractionResult handleBotanicalOrTruceInfusion(
            ItemStack stack, Level level, BlockPos pos, Player player) {
        return withColonyNexus(level, pos, player, (serverLevel, colony) -> {
            long now = serverLevel.getGameTime();
            AABB area = new AABB(pos).inflate(24.0D);
            boolean isSap = stack.is(ModItems.ROOT_SAP_VIAL.get());
            boolean isElixir = stack.is(ModItems.RESONANT_SAP_ELIXIR.get());
            if (isSap || isElixir) {
                if (!tryClaimInfusionCooldown(
                        serverLevel,
                        LAST_SAP_INFUSION,
                        pos,
                        player,
                        now,
                        EcosystemSynergyEngine.SAP_INFUSION_COOLDOWN_TICKS)) {
                    return ItemInteractionResult.CONSUME;
                }
                applySapInfusion(serverLevel, pos, player, stack, colony, area, isElixir);
            } else {
                if (!tryClaimInfusionCooldown(
                        serverLevel,
                        LAST_TRUCE_INFUSION,
                        pos,
                        player,
                        now,
                        EcosystemSynergyEngine.TRUCE_NEXUS_COOLDOWN_TICKS)) {
                    return ItemInteractionResult.CONSUME;
                }
                applyTruceInfusion(serverLevel, pos, player, stack, area);
            }
            finalizeColonyInfusion(serverLevel, pos, player, colony);
            return ItemInteractionResult.sidedSuccess(false);
        });
    }

    private static boolean tryClaimInfusionCooldown(
            ServerLevel serverLevel,
            Map<ServerLevel, Map<BlockPos, Long>> tracker,
            BlockPos pos,
            Player player,
            long now,
            long cooldownTicks) {
        Map<BlockPos, Long> infusions = tracker.computeIfAbsent(serverLevel, ignored -> new ConcurrentHashMap<>());
        long last = infusions.getOrDefault(pos, 0L);
        if (!EcosystemSynergyEngine.canApplyInfusion(last, now, cooldownTicks)) {
            int secLeft = Math.max(1, (int) Math.ceil((cooldownTicks - (now - last)) / 20.0D));
            player.displayClientMessage(
                    Component.translatable("message.mycelialmind.sap_infusion_cooldown", secLeft)
                            .withStyle(ChatFormatting.YELLOW),
                    true);
            return false;
        }
        if (infusions.size() > 2048) {
            infusions.clear();
        }
        infusions.put(pos.immutable(), now);
        return true;
    }

    private static void applySapInfusion(
            ServerLevel serverLevel,
            BlockPos pos,
            Player player,
            ItemStack stack,
            SovereignColonyData colony,
            AABB area,
            boolean isElixir) {
        int biomassGain = isElixir
                ? EcosystemSynergyEngine.RESONANT_ELIXIR_NEXUS_BIOMASS
                : EcosystemSynergyEngine.ROOT_SAP_NEXUS_BIOMASS;
        float nutGain = isElixir
                ? EcosystemSynergyEngine.RESONANT_ELIXIR_WORKER_NUTRITION
                : EcosystemSynergyEngine.ROOT_SAP_WORKER_NUTRITION;
        float fatRelief = isElixir
                ? EcosystemSynergyEngine.RESONANT_ELIXIR_WORKER_FATIGUE_RELIEF
                : EcosystemSynergyEngine.ROOT_SAP_WORKER_FATIGUE_RELIEF;
        float moraleGain = isElixir
                ? EcosystemSynergyEngine.RESONANT_ELIXIR_WORKER_MORALE
                : EcosystemSynergyEngine.ROOT_SAP_WORKER_MORALE;
        colony.addBiomass(biomassGain);
        for (ColonySymbiontEntity worker : serverLevel.getEntitiesOfClass(ColonySymbiontEntity.class, area)) {
            worker.setNutrition(Math.min(100.0F, worker.getNutrition() + nutGain));
            worker.setFatigue(Math.max(0.0F, worker.getFatigue() - fatRelief));
            worker.setMorale(Math.min(100.0F, worker.getMorale() + moraleGain));
            worker.syncRosterToColony();
        }
        MycelialBlockSupport.consumeFlaskAndSpawnBioLume(serverLevel, pos, player, stack, 1.0, 14, 0.45, 0.4);
        serverLevel.playSound(null, pos, ModSounds.SOVEREIGN_NEXUS_PULSE.get(), SoundSource.BLOCKS, 0.95F, 1.30F);
        player.displayClientMessage(
                Component.translatable("message.mycelialmind.sovereign_sap_infused", biomassGain)
                        .withStyle(ChatFormatting.AQUA),
                true);
    }

    private static void applyTruceInfusion(
            ServerLevel serverLevel, BlockPos pos, Player player, ItemStack stack, AABB area) {
        HiveMindSavedData.get(serverLevel).reduceThreat(EcosystemSynergyEngine.TRUCE_NEXUS_THREAT_CALM);
        for (ColonySymbiontEntity worker : serverLevel.getEntitiesOfClass(ColonySymbiontEntity.class, area)) {
            worker.setMorale(Math.min(100.0F, worker.getMorale() + EcosystemSynergyEngine.TRUCE_NEXUS_MORALE_BOOST));
            worker.syncRosterToColony();
        }
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        serverLevel.sendParticles(
                ModParticles.SPORE_MOTE.get(),
                pos.getX() + 0.5,
                pos.getY() + 1.0,
                pos.getZ() + 0.5,
                14,
                0.5,
                0.4,
                0.5,
                0.02);
        serverLevel.playSound(null, pos, ModSounds.TRUCE_PHEROMONE_SPRAY.get(), SoundSource.BLOCKS, 0.9F, 1.1F);
        player.displayClientMessage(
                Component.translatable("message.mycelialmind.sovereign_truce_harmonized")
                        .withStyle(ChatFormatting.GREEN),
                true);
    }

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (level.isClientSide() || !(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.SUCCESS;
        }
        if (!(level.getBlockEntity(pos) instanceof SovereignNexusBlockEntity be)) {
            return InteractionResult.PASS;
        }
        if (!SovereignNexusBlockEntity.isColonyActive(serverLevel, pos) && !player.isCreative()) {
            player.displayClientMessage(
                    Component.translatable("message.mycelialmind.sovereign_nexus_locked")
                            .withStyle(ChatFormatting.DARK_PURPLE),
                    true);
            return InteractionResult.CONSUME;
        }
        if (player.isCreative()) be.enableAdministrativeOverride(serverLevel);
        SovereignColonyData colony = be.getOrCreateColony(serverLevel);
        if (be.getOwnerUuid() == null) {
            be.setOwner(player);
        }
        be.syncLiveWorkers(serverLevel, colony);
        colony.recalculateMorale();
        if (player instanceof ServerPlayer serverPlayer) {
            SovereignColonySyncPayload.syncToPlayer(serverPlayer, pos, true);
        }
        serverLevel.playSound(null, pos, ModSounds.SOVEREIGN_NEXUS_PULSE.get(), SoundSource.BLOCKS, 0.7F, 1.1F);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(
            ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(
                Component.translatable("tooltip.mycelialmind.sovereign_nexus").withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.translatable("tooltip.mycelialmind.sovereign_nexus.hint")
                .withStyle(ChatFormatting.AQUA));
    }
}
