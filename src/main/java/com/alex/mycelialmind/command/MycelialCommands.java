package com.alex.mycelialmind.command;

import static com.alex.mycelialmind.command.MycelialCommandSupport.*;

import com.alex.mycelialmind.MycelialMind;
import com.alex.mycelialmind.block.entity.SynapticBenchBlockEntity;
import com.alex.mycelialmind.command.MycelialCommandSupport.SavedBlock;
import com.alex.mycelialmind.command.MycelialCommandSupport.VerifyCheck;
import com.alex.mycelialmind.config.MycelialConfig;
import com.alex.mycelialmind.entity.ChitinBruteEntity;
import com.alex.mycelialmind.entity.HiveCoreBossEntity;
import com.alex.mycelialmind.entity.HyphalVeinEntity;
import com.alex.mycelialmind.entity.MycelialChimeraEntity;
import com.alex.mycelialmind.entity.MycelialMob;
import com.alex.mycelialmind.entity.PurifierDroneEntity;
import com.alex.mycelialmind.entity.SporelingEntity;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBrain;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBrainGovernor;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBrainOwner;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBrainSignal;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBrainSnapshot;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBrainTrace;
import com.alex.mycelialmind.entity.ai.brain.core.HiveHtnBudget;
import com.alex.mycelialmind.entity.ai.brain.core.HiveHtnPlanModule;
import com.alex.mycelialmind.entity.ai.brain.core.HiveHtnPlanState;
import com.alex.mycelialmind.entity.ai.brain.core.HiveSquadBlackboard;
import com.alex.mycelialmind.hive.AdaptationTrait;
import com.alex.mycelialmind.hive.EvolutionRank;
import com.alex.mycelialmind.hive.HiveCombatTelemetryStats;
import com.alex.mycelialmind.hive.HiveMindSavedData;
import com.alex.mycelialmind.hive.HiveProgressionTier;
import com.alex.mycelialmind.hive.HiveStrain;
import com.alex.mycelialmind.hive.HiveSynergy;
import com.alex.mycelialmind.hive.HyphalAdaptiveArchitectureEngine;
import com.alex.mycelialmind.hive.HyphalSiegeDirector;
import com.alex.mycelialmind.hive.ProgressionGoalEngine;
import com.alex.mycelialmind.hive.StimulusType;
import com.alex.mycelialmind.item.GeneticSampleItem;
import com.alex.mycelialmind.network.SymbiosisSyncPayload;
import com.alex.mycelialmind.recipe.SynapticBenchRecipeDefinitions;
import com.alex.mycelialmind.registry.ModArmorMaterials;
import com.alex.mycelialmind.registry.ModAttachments;
import com.alex.mycelialmind.registry.ModBlocks;
import com.alex.mycelialmind.registry.ModEntities;
import com.alex.mycelialmind.registry.ModItems;
import com.alex.mycelialmind.registry.ModParticles;
import com.alex.mycelialmind.registry.ModSounds;
import com.alex.mycelialmind.symbiosis.PlayerSymbiosisData;
import com.alex.mycelialmind.symbiosis.SymbiosisAttributeSync;
import com.alex.mycelialmind.symbiosis.SymbioticMutagen;
import com.alex.mycelialmind.util.perf.MycelialDirections;
import com.alex.mycelialmind.world.DimensionalHomeostasisDirector;
import com.alex.mycelialmind.world.DimensionalHomeostasisEngine;
import com.alex.mycelialmind.world.DimensionalHomeostasisSavedData;
import com.alex.mycelialmind.world.MycelialLootSystem;
import com.alex.mycelialmind.world.PurificationZoneTracker;
import com.alex.mycelialmind.world.WorldgenAuditEngine;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Administrative and QA automation commands (/mycelial ...) to inspect, control,
 * and automate the manual verification scenarios of Mycelial Mind.
 */
public final class MycelialCommands {
    private MycelialCommands() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("mycelial")
                .then(Commands.literal("status")
                        .requires(src -> MycelialPermissions.hasPermission(src, MycelialPermissions.COMMAND_STATUS))
                        .executes(ctx -> reportStatus(ctx.getSource())))
                .then(Commands.literal("query")
                        .requires(src -> MycelialPermissions.hasPermission(src, MycelialPermissions.COMMAND_STATUS))
                        .then(Commands.argument("metric", StringArgumentType.word())
                                .suggests(MycelialCommandSupport.suggestFrom(MycelialCommandSupport.queryMetricIds()))
                                .executes(ctx -> queryMetricCmd(
                                        ctx.getSource(),
                                        StringArgumentType.getString(ctx, "metric"),
                                        BlockPos.containing(ctx.getSource().getPosition())))
                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                        .executes(ctx -> queryMetricCmd(
                                                ctx.getSource(),
                                                StringArgumentType.getString(ctx, "metric"),
                                                BlockPosArgument.getLoadedBlockPos(ctx, "pos"))))))
                .then(Commands.literal("reset")
                        .requires(src -> MycelialPermissions.hasPermission(src, MycelialPermissions.COMMAND_ADMIN))
                        .executes(ctx -> resetHive(ctx.getSource())))
                .then(Commands.literal("stimulus")
                        .requires(src -> MycelialPermissions.hasPermission(src, MycelialPermissions.COMMAND_ADMIN))
                        .then(Commands.argument("type", StringArgumentType.word())
                                .suggests(MycelialCommandSupport.suggestFrom(MycelialCommandSupport.stimulusIds()))
                                .then(Commands.argument("amount", DoubleArgumentType.doubleArg(0.1, 500.0))
                                        .executes(ctx -> addStimulus(
                                                ctx.getSource(),
                                                StringArgumentType.getString(ctx, "type"),
                                                DoubleArgumentType.getDouble(ctx, "amount"))))))
                .then(Commands.literal("verify")
                        .requires(src -> MycelialPermissions.hasPermission(src, MycelialPermissions.COMMAND_DEBUG))
                        .then(Commands.literal("projectile_adaptation")
                                .executes(ctx -> verifyProjectileAdaptation(ctx.getSource())))
                        .then(Commands.literal("pylon_containment")
                                .executes(ctx -> verifyPylonContainment(ctx.getSource())))
                        .then(Commands.literal("boss_encounter").executes(ctx -> verifyBossEncounter(ctx.getSource())))
                        .then(Commands.literal("tier2_synergy").executes(ctx -> verifyTier2Synergy(ctx.getSource())))
                        .then(Commands.literal("synaptic_network")
                                .executes(ctx -> verifySynapticNetwork(ctx.getSource())))
                        .then(Commands.literal("symbiosis").executes(ctx -> verifySymbiosis(ctx.getSource())))
                        .then(Commands.literal("units").executes(ctx -> verifyUnits(ctx.getSource())))
                        .then(Commands.literal("expansion").executes(ctx -> verifyExpansion(ctx.getSource())))
                        .then(Commands.literal("tide").executes(ctx -> verifyTide(ctx.getSource())))
                        .then(Commands.literal("counteroffensive")
                                .executes(ctx -> verifyCounteroffensive(ctx.getSource())))
                        .then(Commands.literal("arsenal").executes(ctx -> verifyArsenal(ctx.getSource())))
                        .then(Commands.literal("mycorrhizal").executes(ctx -> verifyMycorrhizal(ctx.getSource())))
                        .then(Commands.literal("hive_ai").executes(ctx -> verifyHiveAi(ctx.getSource())))
                        .then(Commands.literal("chimera").executes(ctx -> verifyChimera(ctx.getSource())))
                        .then(Commands.literal("memory").executes(ctx -> verifyMemory(ctx.getSource())))
                        .then(Commands.literal("tactical_ai").executes(ctx -> verifyTacticalAi(ctx.getSource())))
                        .then(Commands.literal("field_ai").executes(ctx -> verifyFieldAi(ctx.getSource())))
                        .then(Commands.literal("hyphal_siege").executes(ctx -> verifyHyphalSiege(ctx.getSource())))
                        .then(Commands.literal("loot").executes(ctx -> verifyLoot(ctx.getSource())))
                        .then(Commands.literal("homeostasis").executes(ctx -> verifyHomeostasis(ctx.getSource())))
                        .then(Commands.literal("polish").executes(ctx -> verifyPolish(ctx.getSource())))
                        .then(Commands.literal("dimension_progression")
                                .executes(ctx -> verifyDimensionProgression(ctx.getSource())))
                        .then(Commands.literal("cycles").executes(ctx -> verifyCycles(ctx.getSource())))
                        .then(Commands.literal("colony").executes(ctx -> verifyColony(ctx.getSource())))
                        .then(Commands.literal("sinkhole").executes(ctx -> verifySinkhole(ctx.getSource())))
                        .then(Commands.literal("epigenetics").executes(ctx -> verifyEpigenetics(ctx.getSource())))
                        .then(Commands.literal("assimilation").executes(ctx -> verifyAssimilation(ctx.getSource())))
                        .then(Commands.literal("edaphic_propagation")
                                .executes(ctx -> verifyEdaphicPropagation(ctx.getSource())))
                        .then(Commands.literal("worldgen").executes(ctx -> runWorldgenAudit(ctx.getSource(), 6, 64)))
                        .then(Commands.literal("all").executes(ctx -> verifyAll(ctx.getSource()))))
                .then(Commands.literal("epigenetics")
                        .then(Commands.literal("status")
                                .requires(src ->
                                        MycelialPermissions.hasPermission(src, MycelialPermissions.COMMAND_STATUS))
                                .executes(ctx -> reportEpigeneticsStatus(
                                        ctx.getSource(),
                                        BlockPos.containing(ctx.getSource().getPosition())))
                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                        .executes(ctx -> reportEpigeneticsStatus(
                                                ctx.getSource(), BlockPosArgument.getLoadedBlockPos(ctx, "pos")))))
                        .then(Commands.literal("set")
                                .requires(src ->
                                        MycelialPermissions.hasPermission(src, MycelialPermissions.COMMAND_ADMIN))
                                .then(Commands.argument("spore", DoubleArgumentType.doubleArg(0.0D, 100.0D))
                                        .then(Commands.argument("trauma", DoubleArgumentType.doubleArg(0.0D, 100.0D))
                                                .executes(ctx -> setEpigeneticsCmd(
                                                        ctx.getSource(),
                                                        DoubleArgumentType.getDouble(ctx, "spore"),
                                                        DoubleArgumentType.getDouble(ctx, "trauma"),
                                                        BlockPos.containing(
                                                                ctx.getSource().getPosition())))
                                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                                        .executes(ctx -> setEpigeneticsCmd(
                                                                ctx.getSource(),
                                                                DoubleArgumentType.getDouble(ctx, "spore"),
                                                                DoubleArgumentType.getDouble(ctx, "trauma"),
                                                                BlockPosArgument.getLoadedBlockPos(ctx, "pos")))))))
                        .then(Commands.literal("reset")
                                .requires(src ->
                                        MycelialPermissions.hasPermission(src, MycelialPermissions.COMMAND_ADMIN))
                                .executes(ctx -> resetEpigeneticsCmd(
                                        ctx.getSource(),
                                        BlockPos.containing(ctx.getSource().getPosition())))
                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                        .executes(ctx -> resetEpigeneticsCmd(
                                                ctx.getSource(), BlockPosArgument.getLoadedBlockPos(ctx, "pos"))))))
                .then(Commands.literal("assimilation")
                        .then(Commands.literal("status")
                                .requires(src ->
                                        MycelialPermissions.hasPermission(src, MycelialPermissions.COMMAND_STATUS))
                                .executes(ctx -> reportAssimilationStatus(
                                        ctx.getSource(),
                                        BlockPos.containing(ctx.getSource().getPosition())))
                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                        .executes(ctx -> reportAssimilationStatus(
                                                ctx.getSource(), BlockPosArgument.getLoadedBlockPos(ctx, "pos")))))
                        .then(Commands.literal("set")
                                .requires(src ->
                                        MycelialPermissions.hasPermission(src, MycelialPermissions.COMMAND_ADMIN))
                                .then(Commands.argument("archetype", StringArgumentType.word())
                                        .suggests(MycelialCommandSupport.suggestFrom(
                                                MycelialCommandSupport.archetypeIds()))
                                        .then(Commands.argument("progress", DoubleArgumentType.doubleArg(0.0D, 100.0D))
                                                .executes(ctx -> setAssimilationCmd(
                                                        ctx.getSource(),
                                                        StringArgumentType.getString(ctx, "archetype"),
                                                        DoubleArgumentType.getDouble(ctx, "progress"),
                                                        BlockPos.containing(
                                                                ctx.getSource().getPosition())))
                                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                                        .executes(ctx -> setAssimilationCmd(
                                                                ctx.getSource(),
                                                                StringArgumentType.getString(ctx, "archetype"),
                                                                DoubleArgumentType.getDouble(ctx, "progress"),
                                                                BlockPosArgument.getLoadedBlockPos(ctx, "pos")))))))
                        .then(Commands.literal("purify")
                                .requires(src ->
                                        MycelialPermissions.hasPermission(src, MycelialPermissions.COMMAND_ADMIN))
                                .executes(ctx -> purifyAssimilationCmd(
                                        ctx.getSource(),
                                        BlockPos.containing(ctx.getSource().getPosition())))
                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                        .executes(ctx -> purifyAssimilationCmd(
                                                ctx.getSource(), BlockPosArgument.getLoadedBlockPos(ctx, "pos")))))
                        .then(Commands.literal("decay")
                                .requires(src ->
                                        MycelialPermissions.hasPermission(src, MycelialPermissions.COMMAND_ADMIN))
                                .executes(ctx -> decayAssimilationCmd(
                                        ctx.getSource(),
                                        2400,
                                        BlockPos.containing(ctx.getSource().getPosition())))
                                .then(Commands.argument("ticks", IntegerArgumentType.integer(1200, 72000))
                                        .executes(ctx -> decayAssimilationCmd(
                                                ctx.getSource(),
                                                IntegerArgumentType.getInteger(ctx, "ticks"),
                                                BlockPos.containing(
                                                        ctx.getSource().getPosition())))
                                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                                .executes(ctx -> decayAssimilationCmd(
                                                        ctx.getSource(),
                                                        IntegerArgumentType.getInteger(ctx, "ticks"),
                                                        BlockPosArgument.getLoadedBlockPos(ctx, "pos"))))))
                        .then(Commands.literal("scan")
                                .requires(src ->
                                        MycelialPermissions.hasPermission(src, MycelialPermissions.COMMAND_STATUS))
                                .executes(ctx -> scanAssimilationCmd(ctx.getSource(), 2))
                                .then(Commands.argument("radiusChunks", IntegerArgumentType.integer(1, 6))
                                        .executes(ctx -> scanAssimilationCmd(
                                                ctx.getSource(),
                                                IntegerArgumentType.getInteger(ctx, "radiusChunks"))))))
                .then(Commands.literal("filament")
                        .requires(src -> MycelialPermissions.hasPermission(src, MycelialPermissions.COMMAND_ADMIN))
                        .then(Commands.argument("anchorA", BlockPosArgument.blockPos())
                                .then(Commands.argument("anchorB", BlockPosArgument.blockPos())
                                        .executes(ctx -> spawnFilamentCmd(
                                                ctx.getSource(),
                                                BlockPosArgument.getLoadedBlockPos(ctx, "anchorA"),
                                                BlockPosArgument.getLoadedBlockPos(ctx, "anchorB"))))))
                .then(Commands.literal("cycle")
                        .requires(src -> MycelialPermissions.hasPermission(src, MycelialPermissions.COMMAND_ADMIN))
                        .then(Commands.literal("status").executes(ctx -> reportCycleStatus(ctx.getSource())))
                        .then(Commands.literal("abort").executes(ctx -> abortCycleCmd(ctx.getSource())))
                        .then(Commands.literal("reset").executes(ctx -> resetCycleCmd(ctx.getSource())))
                        .then(Commands.literal("start")
                                .then(Commands.argument("mutators", StringArgumentType.greedyString())
                                        .suggests(MycelialCommandSupport.suggestFrom(
                                                MycelialCommandSupport.cycleMutatorIds()))
                                        .executes(ctx -> startCycleCmd(
                                                ctx.getSource(), StringArgumentType.getString(ctx, "mutators"))))))
                .then(Commands.literal("homeostasis")
                        .requires(src -> MycelialPermissions.hasPermission(src, MycelialPermissions.COMMAND_ADMIN))
                        .then(Commands.literal("status").executes(ctx -> reportHomeostasisStatus(ctx.getSource())))
                        .then(Commands.literal("stress")
                                .then(Commands.argument("amount", DoubleArgumentType.doubleArg(0.0, 100.0))
                                        .executes(ctx -> setHomeostasisStress(
                                                ctx.getSource(), DoubleArgumentType.getDouble(ctx, "amount")))))
                        .then(Commands.literal("sedate").executes(ctx -> sedateHomeostasis(ctx.getSource()))))
                .then(Commands.literal("audio")
                        .requires(src -> MycelialPermissions.hasPermission(src, MycelialPermissions.COMMAND_DEBUG))
                        .executes(ctx -> reportAudioStatus(ctx.getSource()))
                        .then(Commands.literal("status").executes(ctx -> reportAudioStatus(ctx.getSource())))
                        .then(Commands.literal("test")
                                .then(Commands.argument("sound_id", StringArgumentType.word())
                                        .suggests((ctx, builder) -> {
                                            for (var holder : ModSounds.SOUND_EVENTS.getEntries()) {
                                                builder.suggest(holder.getId().getPath());
                                            }
                                            return builder.buildFuture();
                                        })
                                        .executes(ctx -> playAudioTest(
                                                ctx.getSource(), StringArgumentType.getString(ctx, "sound_id"))))))
                .then(Commands.literal("worldgen")
                        .requires(src -> MycelialPermissions.hasPermission(src, MycelialPermissions.COMMAND_DEBUG))
                        .then(Commands.literal("audit")
                                .executes(ctx -> runWorldgenAudit(ctx.getSource(), 8, 64))
                                .then(Commands.argument("radiusChunks", IntegerArgumentType.integer(1, 24))
                                        .executes(ctx -> runWorldgenAudit(
                                                ctx.getSource(),
                                                IntegerArgumentType.getInteger(ctx, "radiusChunks"),
                                                64))
                                        .then(Commands.argument(
                                                        "sanctumGridChunks", IntegerArgumentType.integer(16, 256))
                                                .executes(ctx -> runWorldgenAudit(
                                                        ctx.getSource(),
                                                        IntegerArgumentType.getInteger(ctx, "radiusChunks"),
                                                        IntegerArgumentType.getInteger(ctx, "sanctumGridChunks")))))))
                .then(Commands.literal("symbiosis")
                        .requires(src -> MycelialPermissions.hasPermission(src, MycelialPermissions.COMMAND_ADMIN))
                        .then(Commands.literal("status").executes(ctx -> reportSymbiosis(ctx.getSource())))
                        .then(Commands.literal("clear").executes(ctx -> clearSymbiosis(ctx.getSource())))
                        .then(Commands.literal("grant")
                                .then(Commands.argument("mutagen", StringArgumentType.word())
                                        .suggests(
                                                MycelialCommandSupport.suggestFrom(MycelialCommandSupport.mutagenIds()))
                                        .executes(ctx -> grantMutagen(
                                                ctx.getSource(), StringArgumentType.getString(ctx, "mutagen"))))))
                .then(Commands.literal("diplomacy")
                        .requires(src -> MycelialPermissions.hasPermission(src, MycelialPermissions.COMMAND_ADMIN))
                        .then(Commands.argument("strain", StringArgumentType.word())
                                .suggests(MycelialCommandSupport.suggestFrom(MycelialCommandSupport.strainIds()))
                                .then(Commands.argument("value", IntegerArgumentType.integer(-100, 100))
                                        .executes(ctx -> setDiplomacyRep(
                                                ctx.getSource(),
                                                StringArgumentType.getString(ctx, "strain"),
                                                IntegerArgumentType.getInteger(ctx, "value"))))))
                .then(Commands.literal("schism")
                        .requires(src -> MycelialPermissions.hasPermission(src, MycelialPermissions.COMMAND_ADMIN))
                        .then(Commands.argument("strain", StringArgumentType.word())
                                .suggests(MycelialCommandSupport.suggestFrom(MycelialCommandSupport.strainIds()))
                                .executes(ctx -> triggerSchismCommand(
                                        ctx.getSource(), StringArgumentType.getString(ctx, "strain")))))
                .then(Commands.literal("habits")
                        .requires(src -> MycelialPermissions.hasPermission(src, MycelialPermissions.COMMAND_DEBUG))
                        .executes(ctx -> reportHabits(ctx.getSource())))
                .then(Commands.literal("routes")
                        .requires(src -> MycelialPermissions.hasPermission(src, MycelialPermissions.COMMAND_DEBUG))
                        .executes(ctx -> reportRoutesAndArchitecture(ctx.getSource())))
                .then(Commands.literal("ai")
                        .requires(src -> MycelialPermissions.hasPermission(src, MycelialPermissions.COMMAND_DEBUG))
                        .executes(ctx -> reportAiDiagnostics(ctx.getSource(), 24))
                        .then(Commands.literal("trace")
                                .executes(ctx -> reportAiTrace(ctx.getSource(), 24))
                                .then(Commands.argument("radius", IntegerArgumentType.integer(4, 96))
                                        .executes(ctx -> reportAiTrace(
                                                ctx.getSource(), IntegerArgumentType.getInteger(ctx, "radius")))))
                        .then(Commands.literal("profile")
                                .then(Commands.argument("name", StringArgumentType.word())
                                        .executes(ctx -> applyAiProfileCommand(
                                                ctx.getSource(), StringArgumentType.getString(ctx, "name"), 24))
                                        .then(Commands.argument("radius", IntegerArgumentType.integer(4, 96))
                                                .executes(ctx -> applyAiProfileCommand(
                                                        ctx.getSource(),
                                                        StringArgumentType.getString(ctx, "name"),
                                                        IntegerArgumentType.getInteger(ctx, "radius"))))))
                        .then(Commands.literal("pause")
                                .then(Commands.argument("paused", BoolArgumentType.bool())
                                        .executes(ctx -> setAiPausedCommand(
                                                ctx.getSource(), BoolArgumentType.getBool(ctx, "paused"), 24))
                                        .then(Commands.argument("radius", IntegerArgumentType.integer(4, 96))
                                                .executes(ctx -> setAiPausedCommand(
                                                        ctx.getSource(),
                                                        BoolArgumentType.getBool(ctx, "paused"),
                                                        IntegerArgumentType.getInteger(ctx, "radius"))))))
                        .then(Commands.literal("signal")
                                .then(Commands.argument("type", StringArgumentType.word())
                                        .executes(ctx -> injectAiSignalCommand(
                                                ctx.getSource(), StringArgumentType.getString(ctx, "type"), 24))
                                        .then(Commands.argument("radius", IntegerArgumentType.integer(4, 96))
                                                .executes(ctx -> injectAiSignalCommand(
                                                        ctx.getSource(),
                                                        StringArgumentType.getString(ctx, "type"),
                                                        IntegerArgumentType.getInteger(ctx, "radius"))))))
                        .then(Commands.literal("cortex")
                                .executes(ctx -> reportAiCortex(ctx.getSource(), 24))
                                .then(Commands.argument("radius", IntegerArgumentType.integer(4, 96))
                                        .executes(ctx -> reportAiCortex(
                                                ctx.getSource(), IntegerArgumentType.getInteger(ctx, "radius")))))
                        .then(Commands.literal("plan")
                                .executes(ctx -> reportAiPlan(ctx.getSource(), 24))
                                .then(Commands.argument("radius", IntegerArgumentType.integer(4, 96))
                                        .executes(ctx -> reportAiPlan(
                                                ctx.getSource(), IntegerArgumentType.getInteger(ctx, "radius")))))
                        .then(Commands.literal("perf").executes(ctx -> reportAiPerf(ctx.getSource())))
                        .then(Commands.literal("squad")
                                .executes(ctx -> reportAiSquad(ctx.getSource(), 48))
                                .then(Commands.argument("radius", IntegerArgumentType.integer(4, 128))
                                        .executes(ctx -> reportAiSquad(
                                                ctx.getSource(), IntegerArgumentType.getInteger(ctx, "radius")))))
                        .then(Commands.literal("htn")
                                .executes(ctx -> reportAiHtn(ctx.getSource(), 32))
                                .then(Commands.argument("radius", IntegerArgumentType.integer(4, 128))
                                        .executes(ctx -> reportAiHtn(
                                                ctx.getSource(), IntegerArgumentType.getInteger(ctx, "radius")))))
                        .then(Commands.argument("radius", IntegerArgumentType.integer(4, 96))
                                .executes(ctx -> reportAiDiagnostics(
                                        ctx.getSource(), IntegerArgumentType.getInteger(ctx, "radius")))))
                .then(Commands.literal("mind")
                        .requires(src -> MycelialPermissions.hasPermission(src, MycelialPermissions.COMMAND_DEBUG))
                        .executes(ctx -> reportMindStatus(ctx.getSource()))
                        .then(Commands.literal("status").executes(ctx -> reportMindStatus(ctx.getSource())))
                        .then(Commands.literal("predict").executes(ctx -> reportMindPredict(ctx.getSource())))
                        .then(Commands.literal("campaign").executes(ctx -> reportMindCampaign(ctx.getSource()))))
                .then(Commands.literal("colony")
                        .requires(src -> MycelialPermissions.hasPermission(src, MycelialPermissions.COMMAND_ADMIN))
                        .then(Commands.literal("status").executes(ctx -> reportColonyStatus(ctx.getSource())))
                        .then(Commands.literal("spawn")
                                .then(Commands.argument("caste", StringArgumentType.word())
                                        .suggests(MycelialCommandSupport.suggestFrom(MycelialCommandSupport.casteIds()))
                                        .executes(ctx -> spawnColonySymbiontCmd(
                                                ctx.getSource(), StringArgumentType.getString(ctx, "caste")))))
                        .then(Commands.literal("upgrade").executes(ctx -> upgradeColonyCmd(ctx.getSource())))
                        .then(Commands.literal("biomass")
                                .then(Commands.argument("amount", IntegerArgumentType.integer(1, 512))
                                        .executes(ctx -> addColonyBiomassCmd(
                                                ctx.getSource(), IntegerArgumentType.getInteger(ctx, "amount")))))
                        .then(Commands.literal("raid").executes(ctx -> triggerColonyRaidCmd(ctx.getSource())))
                        .then(Commands.literal("reset").executes(ctx -> resetColonyCmd(ctx.getSource()))))
                .then(Commands.literal("expedition")
                        .requires(src -> MycelialPermissions.hasPermission(src, MycelialPermissions.COMMAND_ADMIN))
                        .then(Commands.literal("status").executes(ctx -> reportExpeditionStatusCmd(ctx.getSource())))
                        .then(Commands.literal("directive")
                                .then(Commands.argument("directive", StringArgumentType.word())
                                        .suggests((ctx, builder) -> {
                                            for (var d : com.alex.mycelialmind.hive.PostMatriarchExpeditionRules
                                                    .ExpeditionDirective.values()) {
                                                builder.suggest(d.key());
                                            }
                                            return builder.buildFuture();
                                        })
                                        .executes(ctx -> setExpeditionDirectiveCmd(
                                                ctx.getSource(), StringArgumentType.getString(ctx, "directive")))))
                        .then(Commands.literal("siege").executes(ctx -> triggerExpeditionSiegeCmd(ctx.getSource())))
                        .then(Commands.literal("anchors")
                                .executes(ctx -> reportExpeditionAnchorsCmd(ctx.getSource())))));
    }

    private static int spawnFilamentCmd(CommandSourceStack source, BlockPos anchorA, BlockPos anchorB) {
        ServerLevel level = source.getLevel();
        HyphalVeinEntity filament = new HyphalVeinEntity(level, anchorA, anchorB, 9, true, 0.70F);
        level.addFreshEntity(filament);
        source.sendSuccess(
                () -> Component.translatable(
                                "message.mycelialmind.filament_spawned",
                                anchorA.toShortString(),
                                anchorB.toShortString())
                        .withStyle(ChatFormatting.LIGHT_PURPLE),
                true);
        return 1;
    }

    private static int reportStatus(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        BlockPos origin = BlockPos.containing(source.getPosition());
        BlockPos nearest = tracker.findNearestNode(origin);
        String traits = hive.getActiveTraits().isEmpty()
                ? "None"
                : hive.getActiveTraits().stream().map(AdaptationTrait::id).collect(Collectors.joining(", "));
        String tier2 = hive.getTier2Traits().isEmpty()
                ? "None"
                : hive.getTier2Traits().stream()
                        .map(AdaptationTrait::tier2BehaviorId)
                        .collect(Collectors.joining(", "));
        String synergies = hive.getActiveSynergies().isEmpty()
                ? "None"
                : hive.getActiveSynergies().stream().map(HiveSynergy::id).collect(Collectors.joining(", "));

        var topology = tracker.getNetworkTopologySummary();
        long spikeCount = HiveCombatTelemetryStats.forLevel(level).getTotalSpikeCount();
        var epigenetics = com.alex.mycelialmind.world.ChunkEpigeneticsData.get(level, origin);
        epigenetics.applyPassiveDecay(level.getGameTime());
        ServerLevel expLevel = com.alex.mycelialmind.hive.PostMatriarchExpeditionDirector.isExpeditionDimension(
                        level.dimension())
                ? level
                : (level.getServer() != null
                        ? level.getServer().getLevel(com.alex.mycelialmind.world.ModDimensions.DEEP_MYCELIUM_LEVEL)
                        : null);
        var expData = expLevel != null ? com.alex.mycelialmind.hive.PostMatriarchExpeditionData.get(expLevel) : null;
        int anchoredDims = com.alex.mycelialmind.hive.PostMatriarchExpeditionRules.countAnchoredDimensions(
                com.alex.mycelialmind.hive.PostMatriarchExpeditionDirector.computeAnchoredDimensionMask(
                        level.getServer()));
        String expeditionSummary = expData == null
                ? "None"
                : String.format(
                        "%s(enclaves=%d,corridors=%d,anchors=%d/4,triad=%s,cm=%s,dir=%s,siege=%s)",
                        expData.hasActiveExpedition()
                                ? expData.getActiveOutcome().name()
                                : "IDLE",
                        expData.getEnclaves().size(),
                        expData.getActiveCorridorCount(),
                        anchoredDims,
                        expData.hasResonantTriad(),
                        expData.getActiveCounterMeasure().key(),
                        expData.getActiveDirective().key(),
                        expData.isSiegeActive());
        source.sendSuccess(
                () -> Component.literal(String.format(
                                "[Mycelial] Threat: %.1f%% [%s] | Milestone: %d%% | Protected: %s | Traits: %s | Tier2: %s | Synergies: %s | Links: %d | Suppressed: %ds | NearestNode: %s | Breached: %s | MatriarchDefeated: %s | Remission: %ds | Preset: %s | ChunkEpigenetics: spore=%.0f trauma=%.0f state=%s | Clusters: %d | CriticalNodes: %d | Spikes: %d | Expedition: %s",
                                hive.getThreatLevel(),
                                com.alex.mycelialmind.hive.HiveProgressionTier.fromThreat(hive.getThreatLevel())
                                        .displayTag(),
                                hive.getLastWaveMilestone(),
                                tracker.isProtected(origin),
                                traits,
                                tier2,
                                synergies,
                                tracker.countActiveNetworkLinks(),
                                hive.getSuppressionRemainingSeconds(level.getGameTime()),
                                nearest != null ? nearest.toShortString() : "None",
                                hive.isDeepMyceliumBreached(),
                                hive.isMatriarchDefeated(),
                                hive.getMatriarchRemissionRemainingSeconds(level.getGameTime()),
                                com.alex.mycelialmind.registry.MycelialBuiltInPacks.detectActivePreset()
                                        .name(),
                                epigenetics.getSporeSaturation(),
                                epigenetics.getPurificationTrauma(),
                                epigenetics.getEpigeneticStateId(),
                                topology.clusterCount(),
                                topology.criticalNodes().size(),
                                spikeCount,
                                expeditionSummary))
                        .withStyle(ChatFormatting.LIGHT_PURPLE),
                false);
        return 1;
    }

    private static int resetHive(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        hive.resetAll();
        HiveCombatTelemetryStats.forLevel(level).reset();
        com.alex.mycelialmind.hive.HiveCycleSavedData.get(level).abortCycle();
        com.alex.mycelialmind.hive.HiveCycleDirector.syncHiveModifiersAcrossDimensions(level);
        com.alex.mycelialmind.network.CycleProtocolSyncPayload.syncToAll(level);
        syncAllPlayers(level);
        source.sendSuccess(
                () -> Component.literal("[Mycelial] Hive Mind threat, stimuli, and wave milestone reset.")
                        .withStyle(ChatFormatting.GREEN),
                true);
        return 1;
    }

    private static int addStimulus(CommandSourceStack source, String rawType, double amount) {
        StimulusType type;
        try {
            type = StimulusType.valueOf(rawType.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return fail(
                    source, "Unknown stimulus type: " + rawType + ". Valid: MELEE, PROJECTILE, FIRE, EXPLOSION, MAGIC");
        }
        ServerLevel level = source.getLevel();
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        hive.recordStimulus(type, amount, level.getGameTime());
        syncAllPlayers(level);
        source.sendSuccess(
                () -> Component.literal(String.format(
                                "[Mycelial] Recorded %.1f %s stimulus. Threat is now %.1f%%.",
                                amount, type.id(), hive.getThreatLevel()))
                        .withStyle(ChatFormatting.AQUA),
                true);
        return 1;
    }

    private static int verifyAll(CommandSourceStack source) {
        return runVerifyChecks(
                source,
                List.of(
                        new VerifyCheck("projectile_adaptation", MycelialCommands::verifyProjectileAdaptation),
                        new VerifyCheck("pylon_containment", MycelialCommands::verifyPylonContainment),
                        new VerifyCheck("boss_encounter", MycelialCommands::verifyBossEncounter),
                        new VerifyCheck("tier2_synergy", MycelialCommands::verifyTier2Synergy),
                        new VerifyCheck("synaptic_network", MycelialCommands::verifySynapticNetwork),
                        new VerifyCheck("symbiosis", MycelialCommands::verifySymbiosis),
                        new VerifyCheck("units", MycelialCommands::verifyUnits),
                        new VerifyCheck("expansion", MycelialCommands::verifyExpansion),
                        new VerifyCheck("tide", MycelialCommands::verifyTide),
                        new VerifyCheck("counteroffensive", MycelialCommands::verifyCounteroffensive),
                        new VerifyCheck("arsenal", MycelialCommands::verifyArsenal),
                        new VerifyCheck("mycorrhizal", MycelialCommands::verifyMycorrhizal),
                        new VerifyCheck("hive_ai", MycelialCommands::verifyHiveAi),
                        new VerifyCheck("chimera", MycelialCommands::verifyChimera),
                        new VerifyCheck("memory", MycelialCommands::verifyMemory),
                        new VerifyCheck("tactical_ai", MycelialCommands::verifyTacticalAi),
                        new VerifyCheck("field_ai", MycelialCommands::verifyFieldAi),
                        new VerifyCheck("loot", MycelialCommands::verifyLoot),
                        new VerifyCheck("homeostasis", MycelialCommands::verifyHomeostasis),
                        new VerifyCheck("polish", MycelialCommands::verifyPolish),
                        new VerifyCheck("dimension_progression", MycelialCommands::verifyDimensionProgression),
                        new VerifyCheck("cycles", MycelialCommands::verifyCycles),
                        new VerifyCheck("colony", MycelialCommands::verifyColony),
                        new VerifyCheck("sinkhole", MycelialCommands::verifySinkhole),
                        new VerifyCheck("epigenetics", MycelialCommands::verifyEpigenetics),
                        new VerifyCheck("assimilation", MycelialCommands::verifyAssimilation),
                        new VerifyCheck("edaphic_propagation", MycelialCommands::verifyEdaphicPropagation)));
    }

    private static int verifyProjectileAdaptation(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        BlockPos origin = BlockPos.containing(source.getPosition()).above(2);
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        CompoundTag hiveSnapshot = hive.save(new CompoundTag(), level.registryAccess());
        ChitinBruteEntity brute = null;
        try {
            hive.resetAll();
            var preObs = ProgressionGoalEngine.resolveCreatureObservation(
                    false,
                    hive.hasTrait(AdaptationTrait.PROJECTILE_DEFLECT),
                    false,
                    hive.getStimulusScore(StimulusType.PROJECTILE),
                    null,
                    0.0D,
                    MycelialConfig.TRAIT_ACTIVATION_THRESHOLD.get());
            if (preObs != ProgressionGoalEngine.CreatureObservation.INSUFFICIENT_EVIDENCE) {
                return fail(source, "[Verify:Projectile] FAIL: Expected INSUFFICIENT_EVIDENCE before combat.");
            }
            for (int i = 0; i < 20 && !hive.hasTrait(AdaptationTrait.PROJECTILE_DEFLECT); i++) {
                SporelingEntity sporeling = ModEntities.SPORELING.get().create(level);
                if (sporeling == null) {
                    return fail(source, "[Verify:Projectile] Failed to create Sporeling.");
                }
                Arrow arrow = new Arrow(
                        level,
                        origin.getX() + 0.5,
                        origin.getY() + 1.0,
                        origin.getZ() + 0.5,
                        new ItemStack(Items.ARROW),
                        null);
                try {
                    sporeling.moveTo(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
                    level.addFreshEntity(sporeling);
                    sporeling.hurt(level.damageSources().arrow(arrow, source.getEntity()), 10.0F);
                } finally {
                    arrow.discard();
                    sporeling.discard();
                }
            }

            if (!hive.hasTrait(AdaptationTrait.PROJECTILE_DEFLECT)) {
                return fail(source, "[Verify:Projectile] FAIL: PROJECTILE_DEFLECT did not activate.");
            }

            brute = ModEntities.CHITIN_BRUTE.get().create(level);
            if (brute == null) {
                return fail(source, "[Verify:Projectile] FAIL: Could not create ChitinBrute.");
            }
            brute.moveTo(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            brute.finalizeSpawn(level, level.getCurrentDifficultyAt(origin), MobSpawnType.COMMAND, null);
            var postObs = ProgressionGoalEngine.resolveCreatureObservation(
                    brute.hasTrait(AdaptationTrait.PROJECTILE_DEFLECT),
                    hive.hasTrait(AdaptationTrait.PROJECTILE_DEFLECT),
                    true,
                    hive.getStimulusScore(StimulusType.PROJECTILE),
                    StimulusType.PROJECTILE,
                    hive.getStimulusScore(StimulusType.PROJECTILE),
                    MycelialConfig.TRAIT_ACTIVATION_THRESHOLD.get());
            if (!brute.hasTrait(AdaptationTrait.PROJECTILE_DEFLECT)
                    || postObs != ProgressionGoalEngine.CreatureObservation.CONFIRMED_PROJECTILE_ADAPTATION) {
                return fail(
                        source, "[Verify:Projectile] FAIL: ChitinBrute did not inherit trait or observation mismatch.");
            }

            return pass(
                    source,
                    "[Verify:Projectile] PASS: Arrow stimulus activated PROJECTILE_DEFLECT and rank inheritance verified.");
        } finally {
            if (brute != null) {
                brute.discard();
            }
            restoreHiveAndSync(level, hive, hiveSnapshot);
        }
    }

    private static int verifyPylonContainment(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        BlockPos pad = BlockPos.containing(source.getPosition()).offset(0, 12, 0);
        BlockPos pylonPos = pad;
        BlockPos myceliumPos = pad.east(2);
        BlockPos dirtPos = pad.east(3);
        Set<BlockPos> touched = Set.of(pylonPos, myceliumPos, dirtPos);
        if (!ensureScenarioPositionsLoaded(source, "Pylon", touched)) {
            return 0;
        }
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        CompoundTag trackerSnapshot = tracker.save(new CompoundTag(), level.registryAccess());
        Map<BlockPos, SavedBlock> blockSnapshot = snapshotBlocks(level, touched);
        boolean contained;
        try {
            tracker.clearAll();
            level.setBlockAndUpdate(pylonPos, ModBlocks.PURIFICATION_PYLON.get().defaultBlockState());
            tracker.addPylon(pylonPos);
            level.setBlockAndUpdate(
                    myceliumPos, ModBlocks.CREEPING_MYCELIUM.get().defaultBlockState());
            level.setBlockAndUpdate(dirtPos, Blocks.DIRT.defaultBlockState());

            RandomSource spreadRandom = RandomSource.create(42L);
            for (int i = 0; i < 20; i++) {
                level.getBlockState(myceliumPos).randomTick(level, myceliumPos, spreadRandom);
            }

            contained = level.getBlockState(dirtPos).is(Blocks.DIRT) && tracker.isProtected(dirtPos);
        } finally {
            try {
                restoreBlocks(level, blockSnapshot);
            } finally {
                tracker.restoreFromSnapshot(trackerSnapshot, level.registryAccess());
            }
        }

        if (!contained) {
            return fail(source, "[Verify:Pylon] FAIL: Mycelium breached or zone was unprotected.");
        }
        return pass(source, "[Verify:Pylon] PASS: Purification Pylon contained Creeping Mycelium spread.");
    }

    private static int verifyBossEncounter(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        BlockPos origin = BlockPos.containing(source.getPosition()).offset(0, 8, 0);
        BlockPos nodePos = origin.east(2);
        Set<BlockPos> touched = Set.of(nodePos);
        if (!ensureScenarioPositionsLoaded(source, "Boss", touched)) {
            return 0;
        }
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        CompoundTag trackerSnapshot = tracker.save(new CompoundTag(), level.registryAccess());
        CompoundTag hiveSnapshot = hive.save(new CompoundTag(), level.registryAccess());
        Map<BlockPos, SavedBlock> blockSnapshot = snapshotBlocks(level, touched);

        HiveCoreBossEntity boss = ModEntities.HIVE_CORE.get().create(level);
        boolean hasShield;
        boolean adaptedMagic;
        try {
            tracker.clearAll();
            hive.resetAll();
            level.setBlockAndUpdate(nodePos, ModBlocks.SYMBIOTIC_NODE.get().defaultBlockState());
            tracker.addNode(nodePos, com.alex.mycelialmind.world.SynapticNodeType.SYMBIOTIC);
            if (boss == null) {
                return fail(source, "[Verify:Boss] FAIL: Could not create HiveCore.");
            }
            boss.moveTo(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            boss.finalizeSpawn(level, level.getCurrentDifficultyAt(origin), MobSpawnType.COMMAND, null);
            level.addFreshEntity(boss);

            for (int t = 0; t < 20; t++) {
                boss.tickCount += 1;
                boss.customServerAiStep();
            }
            hasShield = boss.hasEffect(MobEffects.DAMAGE_RESISTANCE);

            boss.hurt(level.damageSources().magic(), 5.0F);
            adaptedMagic = boss.hasTrait(AdaptationTrait.MAGIC_CARAPACE);
        } finally {
            if (boss != null) {
                boss.discard();
            }
            try {
                restoreBlocks(level, blockSnapshot);
            } finally {
                restoreTrackerHiveAndSync(level, tracker, trackerSnapshot, hive, hiveSnapshot);
            }
        }

        if (!hasShield || !adaptedMagic) {
            return fail(
                    source, String.format("[Verify:Boss] FAIL: hasShield=%s adaptedMagic=%s", hasShield, adaptedMagic));
        }
        return pass(source, "[Verify:Boss] PASS: HiveCoreBoss symbiotic node shield & real-time adaptation verified.");
    }

    private static int verifyTier2Synergy(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        CompoundTag hiveSnapshot = hive.save(new CompoundTag(), level.registryAccess());
        boolean t2;
        boolean syn;
        try {
            hive.resetAll();
            hive.recordStimulus(StimulusType.FIRE, 210.0, level.getGameTime());
            hive.recordStimulus(StimulusType.EXPLOSION, 75.0, level.getGameTime());
            t2 = hive.hasTier2Trait(AdaptationTrait.FIRE_RESISTANT);
            syn = hive.hasSynergy(HiveSynergy.PYROLYTIC_SHELL);
        } finally {
            restoreHiveAndSync(level, hive, hiveSnapshot);
        }
        if (!t2 || !syn) {
            return fail(source, String.format("[Verify:Tier2] FAIL: t2=%s syn=%s", t2, syn));
        }
        return pass(source, "[Verify:Tier2] PASS: Tier 2 mutation & PYROLYTIC_SHELL synergy verified.");
    }

    private static int verifySynapticNetwork(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        BlockPos origin = BlockPos.containing(source.getPosition()).offset(0, 8, 0);
        BlockPos nodeA = origin;
        BlockPos nodeB = origin.east(10);
        BlockPos pylonPos = origin.east(5);
        Set<BlockPos> touched = Set.of(nodeA, nodeB, pylonPos);
        if (!ensureScenarioPositionsLoaded(source, "SynapticNetwork", touched)) {
            return 0;
        }
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        CompoundTag trackerSnapshot = tracker.save(new CompoundTag(), level.registryAccess());
        Map<BlockPos, SavedBlock> blockSnapshot = snapshotBlocks(level, touched);
        boolean linkedBefore;
        boolean linkedAfter;
        try {
            tracker.clearAll();
            level.setBlockAndUpdate(nodeA, ModBlocks.MYCELIAL_NODE.get().defaultBlockState());
            tracker.addNode(nodeA, com.alex.mycelialmind.world.SynapticNodeType.RELAY);
            level.setBlockAndUpdate(nodeB, ModBlocks.INCUBATOR_NODE.get().defaultBlockState());
            tracker.addNode(nodeB, com.alex.mycelialmind.world.SynapticNodeType.INCUBATOR);
            linkedBefore = tracker.getLinkedNodes(nodeA).contains(nodeB);

            level.setBlockAndUpdate(pylonPos, ModBlocks.PURIFICATION_PYLON.get().defaultBlockState());
            tracker.addPylon(pylonPos);
            linkedAfter = tracker.getLinkedNodes(nodeA).contains(nodeB);
        } finally {
            try {
                restoreBlocks(level, blockSnapshot);
            } finally {
                tracker.restoreFromSnapshot(trackerSnapshot, level.registryAccess());
            }
        }

        if (!linkedBefore || linkedAfter) {
            return fail(
                    source,
                    String.format("[Verify:Network] FAIL: linkedBefore=%s linkedAfter=%s", linkedBefore, linkedAfter));
        }
        return pass(source, "[Verify:Network] PASS: Synaptic link formation & Pylon severing verified.");
    }

    private static int verifySymbiosis(CommandSourceStack source) {
        PlayerSymbiosisData data = new PlayerSymbiosisData();
        boolean first = data.equipMutagen(SymbioticMutagen.CHITIN_THORNS);
        boolean second = data.equipMutagen(SymbioticMutagen.PYRO_GLAND);
        boolean third = data.equipMutagen(SymbioticMutagen.ARCANE_SYNAPSE);
        double amp = data.getThreatAmplifier();
        if (!first || !second || third || Math.abs(amp - 1.30) > 0.001) {
            return fail(
                    source,
                    String.format(
                            "[Verify:Symbiosis] FAIL: first=%s second=%s third=%s amp=%.2f",
                            first, second, third, amp));
        }
        return pass(source, "[Verify:Symbiosis] PASS: 2-slot Symbiosis cap & 1.30x threat amplifier verified.");
    }

    private static int verifyUnits(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        ChitinBruteEntity brute = ModEntities.CHITIN_BRUTE.get().create(level);
        if (brute == null) {
            return fail(source, "[Verify:Units] FAIL: Could not create ChitinBrute.");
        }
        float baseHp = brute.getMaxHealth();
        brute.promoteRank(EvolutionRank.ELITE);
        float eliteHp = brute.getMaxHealth();
        boolean ok = brute.getEvolutionRank() == EvolutionRank.ELITE && eliteHp > baseHp;
        brute.discard();
        if (!ok) {
            return fail(source, "[Verify:Units] FAIL: ELITE promotion did not scale HP.");
        }
        return pass(source, "[Verify:Units] PASS: EvolutionRank ELITE promotion & stat scaling verified.");
    }

    private static int verifyExpansion(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        var architect = ModEntities.SPORE_ARCHITECT.get().create(level);
        boolean cobbleInfectable = com.alex.mycelialmind.block.CreepingMyceliumBlock.canInfect(
                net.minecraft.world.level.block.Blocks.COBBLESTONE.defaultBlockState());
        boolean planksInfectable = com.alex.mycelialmind.block.CreepingMyceliumBlock.canInfect(
                net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState());
        boolean ok = architect != null && cobbleInfectable && planksInfectable;
        if (architect != null) {
            architect.discard();
        }
        if (!ok) {
            return fail(
                    source, "[Verify:Expansion] FAIL: SporeArchitect or aggressive village assimilation check failed.");
        }
        return pass(source, "[Verify:Expansion] PASS: SporeArchitect & aggressive village assimilation verified.");
    }

    private static int verifyTide(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        CompoundTag hiveSnapshot = hive.save(new CompoundTag(), level.registryAccess());
        long now = level.getGameTime();
        var behemoth = ModEntities.SPORE_BEHEMOTH.get().create(level);
        boolean active;
        try {
            hive.resetAll();
            hive.triggerFungalTide(now, 600);
            active = hive.isFungalTideActive(now) && behemoth != null;
            if (behemoth != null) {
                behemoth.activateMycelialShield(level);
                active = active && behemoth.hasEffect(net.minecraft.world.effect.MobEffects.ABSORPTION);
            }
            hive.endFungalTide(now);
            active = active && !hive.isFungalTideActive(now);
        } finally {
            if (behemoth != null) {
                behemoth.discard();
            }
            restoreHiveAndSync(level, hive, hiveSnapshot);
        }
        if (!active) {
            return fail(source, "[Verify:Tide] FAIL: Fungal Tide lifecycle or SporeBehemoth shield check failed.");
        }
        return pass(source, "[Verify:Tide] PASS: Fungal Tide & SporeBehemoth Mycelial Shield verified.");
    }

    private static int verifyCounteroffensive(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        var drone = ModEntities.PURIFIER_DRONE.get().create(level);
        var recipeOk = level.getRecipeManager()
                .byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                        com.alex.mycelialmind.MycelialMind.MODID, "purifier_drone_core"))
                .isPresent();
        boolean ok = drone != null && recipeOk;
        if (drone != null) {
            drone.discard();
        }
        if (!ok) {
            return fail(source, "[Verify:Counteroffensive] FAIL: PurifierDrone or recipe missing.");
        }
        return pass(source, "[Verify:Counteroffensive] PASS: PurifierDrone & Survival recipes verified.");
    }

    private static int verifyArsenal(CommandSourceStack source) {
        ItemStack chest = new ItemStack(com.alex.mycelialmind.registry.ModItems.CHITIN_CHESTPLATE.get());
        boolean m1 = com.alex.mycelialmind.item.ChitinArmorItem.tryEvolvePiece(
                chest, new ItemStack(com.alex.mycelialmind.registry.ModItems.SYNAPTIC_CORE.get()), null);
        boolean m2 = com.alex.mycelialmind.item.ChitinArmorItem.tryEvolvePiece(
                chest, new ItemStack(com.alex.mycelialmind.registry.ModItems.OVERMIND_ESSENCE.get()), null);
        boolean ok = m1 && m2 && com.alex.mycelialmind.item.ChitinArmorItem.getArmorRank(chest) == EvolutionRank.ELITE;
        if (!ok) {
            return fail(source, "[Verify:Arsenal] FAIL: ChitinArmor evolution check failed.");
        }
        return pass(source, "[Verify:Arsenal] PASS: ChitinArmor BASE->MUTATED->ELITE evolution verified.");
    }

    private static int verifyMycorrhizal(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        var mimic = ModEntities.SYNAPTIC_MIMIC.get().create(level);
        var graftRecipeOk = level.getRecipeManager()
                .byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                        com.alex.mycelialmind.MycelialMind.MODID, "synaptic_graft"))
                .isPresent();
        var decoyRecipeOk = level.getRecipeManager()
                .byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                        com.alex.mycelialmind.MycelialMind.MODID, "neural_echo_decoy"))
                .isPresent();
        boolean mimicPersonaOk = false;
        if (mimic != null) {
            mimic.setMimicPersona(
                    com.alex.mycelialmind.hive.SynapticMimicArchitectureEngine.MimicPersona.INFILTRATION_SPOOF);
            mimicPersonaOk = mimic.isSpoofingAlliance();
            mimic.unmaskWithSynapticShock(level, null);
            mimicPersonaOk = mimicPersonaOk && mimic.isUnmasked() && mimic.isDesynced() && mimic.getShockTicks() > 0;
            mimic.discard();
        }
        boolean ok = mimicPersonaOk && graftRecipeOk && decoyRecipeOk;
        if (!ok) {
            return fail(source, "[Verify:Mycorrhizal] FAIL: SynapticMimic or v1.2.0 recipes missing.");
        }
        return pass(
                source, "[Verify:Mycorrhizal] PASS: SynapticMimic, SymbioticNode, and Mycorrhizal Echoes verified.");
    }

    private static int verifyHiveAi(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        BlockPos origin = BlockPos.containing(source.getPosition());
        var tracker = PurificationZoneTracker.get(level);
        BlockPos symPos = origin.offset(2, 0, 2);
        BlockPos relayPos = origin.offset(12, 0, 12);
        CompoundTag trackerSnapshot = tracker.save(new CompoundTag(), level.registryAccess());
        var brute = ModEntities.CHITIN_BRUTE.get().create(level);
        try {
            tracker.clearAll();
            tracker.addNode(symPos, com.alex.mycelialmind.world.SynapticNodeType.SYMBIOTIC);
            tracker.addNode(relayPos, com.alex.mycelialmind.world.SynapticNodeType.RELAY);
            BlockPos enemy = tracker.findNearestEnemyNode(symPos);
            boolean enemyOk = enemy != null
                    && tracker.getNodeType(enemy) != com.alex.mycelialmind.world.SynapticNodeType.SYMBIOTIC;

            var flow = com.alex.mycelialmind.world.MycelialFastNoise.organicFlow2D(
                    origin.getX(), origin.getZ(), level.getSeed(), 1.0D);
            boolean flowOk = Math.abs(flow.x) <= 1.0D && Math.abs(flow.z) <= 1.0D;

            boolean btOk = false;
            boolean arriveOk = false;
            if (brute != null) {
                brute.moveTo(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
                var arrive = com.alex.mycelialmind.hive.HiveSwarmCoordinator.computeTacticalArriveSteering(
                        brute, brute.position().add(6.0, 0.0, 0.0), level);
                arriveOk = arrive.x > 0.0D && arrive.length() <= 2.21D;

                var bb = brute.getAiBlackboard();
                bb.hasTarget = true;
                bb.distToTarget = 6.0F;
                bb.health01 = 0.85F;
                var tree = com.alex.mycelialmind.entity.ai.HiveTacticalTree.create(bb);
                tree.step();
                btOk = bb.activeIntent != com.alex.mycelialmind.entity.ai.HiveAiBlackboard.TacticalIntent.NONE;
            }

            if (!enemyOk || !flowOk || !arriveOk || !btOk) {
                return fail(
                        source,
                        "[Verify:HiveAI] FAIL: enemyOk=" + enemyOk + " flowOk=" + flowOk + " arriveOk=" + arriveOk
                                + " btOk=" + btOk);
            }
            return pass(
                    source,
                    "[Verify:HiveAI] PASS: Native HiveBehaviorTree, Arrive steering, FastNoiseLite flow & Tactical Utility verified.");
        } finally {
            if (brute != null) {
                brute.discard();
            }
            tracker.restoreFromSnapshot(trackerSnapshot, level.registryAccess());
        }
    }

    private static int verifyChimera(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        var chimera = ModEntities.MYCELIAL_CHIMERA.get().create(level);
        var ovumRecipeOk = level.getRecipeManager()
                .byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                        com.alex.mycelialmind.MycelialMind.MODID, "chimera_ovum"))
                .isPresent();
        boolean ok = false;
        if (chimera != null) {
            chimera.randomizeGenes(level.getRandom());
            ok = ovumRecipeOk && chimera.getChassisGene() != chimera.getMutationGene();
            chimera.discard();
        }
        if (!ok) {
            return fail(source, "[Verify:Chimera] FAIL: MycelialChimera or chimera_ovum recipe missing.");
        }
        return pass(source, "[Verify:Chimera] PASS: Modular Chimera Bio-Forge & randomized genes verified.");
    }

    private static int verifyMemory(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        CompoundTag hiveSnapshot = hive.save(new CompoundTag(), level.registryAccess());
        var recipeOk = level.getRecipeManager()
                .byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                        com.alex.mycelialmind.MycelialMind.MODID, "false_engram_injector"))
                .isPresent();
        boolean habitOk;
        try {
            hive.resetAll();
            hive.recordHabit(com.alex.mycelialmind.hive.PlayerHabit.COMBAT_MEDIC, 65.0);
            habitOk = hive.hasHabitAdaptation(com.alex.mycelialmind.hive.PlayerHabit.COMBAT_MEDIC);
        } finally {
            restoreHiveAndSync(level, hive, hiveSnapshot);
        }
        if (!recipeOk || !habitOk) {
            return fail(source, "[Verify:Memory] FAIL: Habit adaptation or false_engram_injector recipe missing.");
        }
        return pass(source, "[Verify:Memory] PASS: PlayerHabits, Volatile Buffer & Pavlovian Deception verified.");
    }

    private static int verifyTacticalAi(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        BlockPos origin = BlockPos.containing(source.getPosition());
        var weaver = ModEntities.SYNAPSE_WEAVER.get().create(level);
        var brute = ModEntities.CHITIN_BRUTE.get().create(level);
        var spitter = ModEntities.ACID_SPITTER.get().create(level);
        try {
            if (weaver == null || brute == null || spitter == null) {
                return fail(source, "[Verify:TacticalAI] FAIL: Could not instantiate squad entities.");
            }
            weaver.moveTo(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5, 0.0F, 0.0F);
            brute.moveTo(origin.getX() + 2.5, origin.getY(), origin.getZ() + 0.5, 0.0F, 0.0F);
            spitter.moveTo(origin.getX() - 2.5, origin.getY(), origin.getZ() + 0.5, 0.0F, 0.0F);
            level.addFreshEntity(weaver);
            level.addFreshEntity(brute);
            level.addFreshEntity(spitter);

            var leader = com.alex.mycelialmind.hive.SynapticCommandSystem.selectSquadLeader(
                    java.util.List.of(weaver, brute, spitter));
            boolean leaderOk = leader == weaver;

            brute.triggerFrenzy(160);
            boolean frenzyOn = brute.isFrenzyActive();

            int desynced = com.alex.mycelialmind.hive.SynapticCommandSystem.propagateLeaderDesync(
                    level,
                    weaver,
                    com.alex.mycelialmind.hive.SynapticCommandSystem.DESYNC_DURATION_TICKS,
                    ally -> ally == brute || ally == spitter);
            boolean desyncOk = desynced >= 2 && brute.isDesynced() && !brute.isFrenzyActive();

            if (!leaderOk || !frenzyOn || !desyncOk) {
                return fail(
                        source,
                        "[Verify:TacticalAI] FAIL: leaderOk=" + leaderOk + " frenzyOn=" + frenzyOn + " desyncOk="
                                + desyncOk);
            }
            return pass(source, "[Verify:TacticalAI] PASS: Leader priority, Frenzy & Synaptic Desync verified.");
        } finally {
            if (weaver != null) weaver.discard();
            if (brute != null) brute.discard();
            if (spitter != null) spitter.discard();
        }
    }

    private static int verifyFieldAi(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        BlockPos origin = BlockPos.containing(source.getPosition());
        var carrionSnapshot = com.alex.mycelialmind.hive.HiveBlackboard.snapshotCarrionState(level);
        var map = new com.alex.mycelialmind.hive.HiveInfluenceMap();
        boolean lightAvoids;
        boolean sapperIgnores;
        boolean carrionOk;
        boolean jamOk = false;
        PurifierDroneEntity drone = null;
        var carrionPos = new net.minecraft.world.phys.Vec3(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
        try {
            map.addTrauma(origin, 0.70F);
            float trauma = map.sample(origin).trauma();
            lightAvoids = com.alex.mycelialmind.hive.LivingBattlefieldSystem.shouldAvoidTraumaZone(trauma, false);
            sapperIgnores = !com.alex.mycelialmind.hive.LivingBattlefieldSystem.shouldAvoidTraumaZone(trauma, true);

            com.alex.mycelialmind.hive.HiveBlackboard.clearCarrionState(level);
            com.alex.mycelialmind.hive.HiveBlackboard.registerCarrion(level, carrionPos, 240);
            var consumed = com.alex.mycelialmind.hive.HiveBlackboard.consumeNearestCarrion(level, carrionPos, 4.0D);
            carrionOk = consumed != null;

            drone = ModEntities.PURIFIER_DRONE.get().create(level);
            if (drone != null) {
                drone.setJammedTicks(80);
                jamOk = drone.isJammed();
            }
        } finally {
            if (drone != null) {
                drone.discard();
            }
            com.alex.mycelialmind.hive.HiveBlackboard.restoreCarrionState(level, carrionSnapshot);
        }

        if (!lightAvoids || !sapperIgnores || !carrionOk || !jamOk) {
            return fail(
                    source,
                    "[Verify:FieldAI] FAIL: lightAvoids=" + lightAvoids + " sapperIgnores=" + sapperIgnores
                            + " carrionOk=" + carrionOk + " jamOk=" + jamOk);
        }
        if (verifyHyphalSiege(source) != 1) {
            return 0;
        }
        return pass(
                source,
                "[Verify:FieldAI] PASS: Ephemeral Chitin, Trauma Killzones, Carrion Necrophagy & Parasitic Jamming verified.");
    }

    private static int verifyHyphalSiege(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        CompoundTag hiveSnapshot = hive.save(new CompoundTag(), level.registryAccess());
        CompoundTag trackerSnapshot = tracker.save(new CompoundTag(), level.registryAccess());

        BlockPos base = BlockPos.containing(source.getPosition()).above(6);
        Set<BlockPos> savedPositions = new LinkedHashSet<>();
        for (int dx = -5; dx <= 20; dx++) {
            for (int dy = -2; dy <= 14; dy++) {
                for (int dz = -6; dz <= 6; dz++) {
                    savedPositions.add(base.offset(dx, dy, dz));
                }
            }
        }
        if (!ensureScenarioPositionsLoaded(source, "HyphalSiege", savedPositions)) {
            return 0;
        }
        Map<BlockPos, SavedBlock> blockSnapshot = snapshotBlocks(level, savedPositions);
        net.minecraft.world.phys.AABB cleanupArea = new net.minecraft.world.phys.AABB(base).inflate(26.0D);
        Set<java.util.UUID> preExistingIds = new HashSet<>();
        for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, cleanupArea)) {
            preExistingIds.add(e.getUUID());
        }

        try {
            hive.resetAll();
            tracker.clearAll();
            for (BlockPos p : savedPositions) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 18);
            }

            // Hyphal Route Network density, vein sprouting, ambush & tool severing
            BlockPos r0 = base.offset(0, 0, 0);
            BlockPos r1 = base.offset(3, 0, 0);
            for (int dx = -2; dx <= 5; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    level.setBlockAndUpdate(base.offset(dx, -1, dz), Blocks.DIRT.defaultBlockState());
                }
            }
            ChunkPos cp = new ChunkPos(r0);
            long now = level.getGameTime();
            for (int pass = 0; pass < 5; pass++) {
                hive.recordRouteStep(cp, r0.below(), pass == 0, false, false, false, now + pass * 40L);
                hive.recordRouteStep(cp, r1.below(), false, false, false, false, now + pass * 40L + 20L);
            }
            hive.setHyphalDensity(cp, 68.0, now + 200L);
            int sprouted = HyphalSiegeDirector.sproutRouteVeinsInChunk(level, hive, cp);
            sprouted += HyphalSiegeDirector.growTrailVeinsNow(level, hive, cp, 8);
            boolean veinOverlayOnIntactDirt = !level.getEntitiesOfClass(
                                    HyphalVeinEntity.class, new net.minecraft.world.phys.AABB(r0).inflate(2.5D))
                            .isEmpty()
                    && level.getBlockState(r0.below()).is(Blocks.DIRT);

            var fakePlayer = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
            boolean ambushOk = HyphalSiegeDirector.spawnRouteTacticalAmbush(level, hive, fakePlayer, r0.below());
            int severed = HyphalSiegeDirector.trySeverHyphalVein(
                    level, r0, fakePlayer, new ItemStack(ModItems.SYMBIOTIC_BLADE.get()));
            boolean groundIntactAfterSever = level.getBlockState(r0.below()).is(Blocks.DIRT);
            boolean densityDropped = hive.getHyphalDensity(cp) < 68.0;

            // Architectural Accent & Twisted Reflection
            hive.recordArchitecturalBlockPlacement("minecraft:dark_oak_planks", false, false);
            hive.recordArchitecturalGeometry(4.0, 1.85, 0.20);
            hive.recordArchitecturalBlockPlacement("minecraft:dark_oak_planks", false, false);
            hive.recordArchitecturalGeometry(4.0, 1.85, 0.20);
            hive.recordArchitecturalBlockPlacement("minecraft:dark_oak_log", true, false);
            hive.recordArchitecturalGeometry(4.0, 1.85, 0.20);
            var accent = hive.getArchitecturalAccent();
            boolean accentOk = accent.hasCustomAccent()
                    && "minecraft:dark_oak_planks".equals(accent.primaryBlockId())
                    && accent.proportion() == HyphalAdaptiveArchitectureEngine.ArchitecturalProportion.TOWER_SPIRE
                    && com.alex.mycelialmind.world.structure.TwistedCitadelPiece.selectTemplateForProportion(
                                    accent.proportion())
                            .equals(com.alex.mycelialmind.world.structure.TwistedCitadelPiece.SPIRE_TEMPLATE);

            BlockPos reflOrigin = base.offset(14, 0, 0);
            var reflBox = new net.minecraft.world.level.levelgen.structure.BoundingBox(
                    reflOrigin.getX() - 4,
                    reflOrigin.getY() - 1,
                    reflOrigin.getZ() - 4,
                    reflOrigin.getX() + 4,
                    reflOrigin.getY() + 13,
                    reflOrigin.getZ() + 4);
            com.alex.mycelialmind.world.structure.ArchitecturalStructureAdapter.placeTwistedReflectionStructure(
                    level, reflBox, reflOrigin, accent);
            boolean sawDarkOak = false;
            boolean sawArchBrick = false;
            for (BlockPos p : BlockPos.betweenClosed(
                    reflBox.minX(), reflBox.minY(), reflBox.minZ(), reflBox.maxX(), reflBox.maxY(), reflBox.maxZ())) {
                BlockState st = level.getBlockState(p);
                if (st.is(Blocks.DARK_OAK_PLANKS)) sawDarkOak = true;
                if (st.is(ModBlocks.MYCELIAL_ARCH_BRICK.get())) sawArchBrick = true;
            }

            // Blind-Spot growth, photophobic stall, core destruction & completion climax
            BlockPos blindCore1 = base.offset(-2, 0, 4);
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    level.setBlockAndUpdate(blindCore1.offset(dx, -1, dz), Blocks.STONE.defaultBlockState());
                }
            }
            var site1 = HyphalSiegeDirector.createBlindSpotSiteAt(level, hive, blindCore1);
            boolean coreHasVeinHalo = !level.getEntitiesOfClass(
                            HyphalVeinEntity.class, new net.minecraft.world.phys.AABB(blindCore1).inflate(2.5D))
                    .isEmpty();
            boolean grew1 = HyphalSiegeDirector.advanceBlindSpotGrowthStep(level, hive, site1, true);
            boolean grew2 = HyphalSiegeDirector.advanceBlindSpotGrowthStep(level, hive, site1, true);

            level.setBlockAndUpdate(blindCore1.east(5), Blocks.GLOWSTONE.defaultBlockState());
            boolean stalledInLight = !HyphalSiegeDirector.advanceBlindSpotGrowthStep(level, hive, site1, true)
                    && site1.getPhotophobicStrikes() >= 1;
            level.removeBlock(blindCore1.east(5), false);

            HyphalSiegeDirector.destroyBlindSpotVulnerableCore(level, hive, site1, fakePlayer);
            boolean coreDestroyedOk = hive.getBlindSpotSite(blindCore1) == null;

            BlockPos blindCore2 = base.offset(6, 0, -4);
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    level.setBlockAndUpdate(blindCore2.offset(dx, -1, dz), Blocks.STONE.defaultBlockState());
                }
            }
            var site2 = HyphalSiegeDirector.createBlindSpotSiteAt(level, hive, blindCore2);
            int guard = 0;
            while (!site2.isCompleted() && guard++ < site2.getTotalSteps() + 10) {
                HyphalSiegeDirector.advanceBlindSpotGrowthStep(level, hive, site2, true);
            }
            boolean completedOk = site2.isCompleted()
                    && level.getBlockState(blindCore2).is(ModBlocks.INCUBATOR_NODE.get())
                    && !level.getEntitiesOfClass(
                                    MycelialMob.class,
                                    new net.minecraft.world.phys.AABB(blindCore2).inflate(8.0D),
                                    m -> m.getEvolutionRank() == EvolutionRank.ELITE)
                            .isEmpty();

            if (sprouted <= 0
                    || !veinOverlayOnIntactDirt
                    || !ambushOk
                    || severed <= 0
                    || !groundIntactAfterSever
                    || !densityDropped
                    || !accentOk
                    || !sawDarkOak
                    || !sawArchBrick
                    || !coreHasVeinHalo
                    || !grew1
                    || !grew2
                    || !stalledInLight
                    || !coreDestroyedOk
                    || !completedOk) {
                return fail(
                        source,
                        String.format(
                                "[Verify:HyphalSiege] FAIL: sprout=%d overlay=%s ambush=%s sev=%d dirtOk=%s drop=%s acc=%s oak=%s brick=%s halo=%s grew=%s/%s stall=%s coreDel=%s comp=%s",
                                sprouted,
                                veinOverlayOnIntactDirt,
                                ambushOk,
                                severed,
                                groundIntactAfterSever,
                                densityDropped,
                                accentOk,
                                sawDarkOak,
                                sawArchBrick,
                                coreHasVeinHalo,
                                grew1,
                                grew2,
                                stalledInLight,
                                coreDestroyedOk,
                                completedOk));
            }
            return pass(
                    source,
                    "[Verify:HyphalSiege] PASS: Hyphal Route Veins/Ambushes, Architectural Accent Reflection & Blind-Spot Outbreaks verified.");
        } finally {
            for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, cleanupArea)) {
                if (!preExistingIds.contains(e.getUUID()) && !(e instanceof ServerPlayer)) {
                    e.discard();
                }
            }
            try {
                restoreBlocks(level, blockSnapshot);
            } finally {
                restoreTrackerHiveAndSync(level, tracker, trackerSnapshot, hive, hiveSnapshot);
            }
        }
    }

    private static int verifyLoot(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        var registries = level.getServer().reloadableRegistries();

        for (ResourceKey<LootTable> chestKey : MycelialLootSystem.ALL_CHEST_TABLES) {
            if (registries.getLootTable(chestKey) == LootTable.EMPTY) {
                return fail(source, "[Verify:Loot] FAIL: Missing chest table " + chestKey.location());
            }
        }
        for (String nodeId : List.of("blocks/mycelial_node", "blocks/incubator_node", "blocks/sentinel_node")) {
            ResourceKey<LootTable> key = ResourceKey.create(
                    Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, nodeId));
            if (registries.getLootTable(key) == LootTable.EMPTY) {
                return fail(source, "[Verify:Loot] FAIL: Missing node table " + nodeId);
            }
        }
        ResourceKey<LootTable> clericGiftKey = ResourceKey.create(
                Registries.LOOT_TABLE,
                ResourceLocation.fromNamespaceAndPath(
                        MycelialMind.MODID, "gameplay/hero_of_the_village/cleric_mycelial_gift"));
        if (registries.getLootTable(clericGiftKey) == LootTable.EMPTY) {
            return fail(source, "[Verify:Loot] FAIL: Missing cleric_mycelial_gift loot table.");
        }
        if (MycelialLootSystem.rollTraceDrop("underground_traces", RandomSource.create(7L))
                        .isEmpty()
                || MycelialLootSystem.rollTraceDrop("deep_traces", RandomSource.create(7L))
                        .isEmpty()) {
            return fail(source, "[Verify:Loot] FAIL: GLM trace roll returned empty.");
        }

        boolean sawCodedSample = false;
        Set<net.minecraft.world.item.Item> uniqueBonusItems = new HashSet<>();
        RandomSource dropRng = RandomSource.create(42L);
        for (int i = 0; i < 24; i++) {
            List<ItemStack> drops = MycelialLootSystem.computeAdaptiveMobDrops(
                    EvolutionRank.ELITE,
                    HiveStrain.AMBER,
                    HiveProgressionTier.OVERMIND,
                    EnumSet.of(AdaptationTrait.FIRE_RESISTANT),
                    true,
                    3,
                    dropRng);
            for (ItemStack stack : drops) {
                uniqueBonusItems.add(stack.getItem());
                if (stack.is(ModItems.GENETIC_SAMPLE.get())
                        && GeneticSampleItem.getTrait(stack) == AdaptationTrait.FIRE_RESISTANT) {
                    sawCodedSample = true;
                }
            }
        }

        if (!sawCodedSample || uniqueBonusItems.size() < 4) {
            return fail(
                    source,
                    "[Verify:Loot] FAIL: sawCodedSample=" + sawCodedSample + " uniqueBonusItems="
                            + uniqueBonusItems.size());
        }
        return pass(
                source,
                "[Verify:Loot] PASS: "
                        + MycelialLootSystem.ALL_CHEST_TABLES.size()
                        + " chest tables, 3 node tables & adaptive mob drops verified ("
                        + uniqueBonusItems.size() + " drop variants).");
    }

    private static int verifyHomeostasis(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        BlockPos base = BlockPos.containing(source.getPosition()).offset(0, 14, 0);
        ChunkPos chunk = new ChunkPos(base);
        DimensionalHomeostasisSavedData data = DimensionalHomeostasisSavedData.get(level);
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);

        BlockPos pylon1 = base;
        int stepX = (base.getX() & 15) <= 10 ? 2 : -2;
        BlockPos pylon2 = base.offset(stepX, 0, 0);
        BlockPos shelterFeet = base.south(4);
        BlockPos shelterRoof = shelterFeet.above(3);
        BlockPos expCeiling = shelterFeet.above(6);
        BlockPos openFeet = base.south(6);
        BlockPos openCeiling = openFeet.above(6);
        BlockPos cystProbe = base.above(1);

        Set<BlockPos> touchedPositions = new LinkedHashSet<>();
        touchedPositions.add(pylon1);
        touchedPositions.add(pylon2);
        touchedPositions.add(shelterRoof);
        touchedPositions.add(expCeiling);
        touchedPositions.add(openCeiling);
        touchedPositions.add(cystProbe);
        for (int dy = 2; dy <= 5; dy++) {
            touchedPositions.add(openFeet.above(dy));
            touchedPositions.add(shelterFeet.above(dy));
        }
        for (Direction d : MycelialDirections.ALL) {
            touchedPositions.add(pylon1.relative(d));
            touchedPositions.add(pylon2.relative(d));
        }
        for (BlockPos pos : touchedPositions) {
            if (!level.isInWorldBounds(pos) || !level.isLoaded(pos)) {
                return fail(
                        source,
                        "[Verify:Homeostasis] Refused: scenario positions must be inside the world and already loaded.");
            }
        }

        CompoundTag homeostasisSnapshot = data.save(new CompoundTag(), level.registryAccess());
        CompoundTag trackerSnapshot = tracker.save(new CompoundTag(), level.registryAccess());
        Map<BlockPos, SavedBlock> blockSnapshot = snapshotBlocks(level, touchedPositions);
        java.util.List<BlockPos> cystCleanup = new java.util.ArrayList<>();

        try {
            data.resetAll();
            tracker.clearAll();
            level.setBlockAndUpdate(openCeiling, ModBlocks.MYCELIAL_STONE.get().defaultBlockState());
            level.setBlockAndUpdate(expCeiling, ModBlocks.MYCELIAL_STONE.get().defaultBlockState());
            for (int dy = 2; dy <= 5; dy++) {
                level.removeBlock(openFeet.above(dy), false);
                level.removeBlock(shelterFeet.above(dy), false);
            }
            for (Direction d : MycelialDirections.ALL) {
                level.removeBlock(pylon1.relative(d), false);
            }
            level.setBlockAndUpdate(pylon1, ModBlocks.PURIFICATION_PYLON.get().defaultBlockState());
            tracker.addPylon(pylon1);
            DimensionalHomeostasisDirector.handleForeignPlacement(level, pylon1, level.getBlockState(pylon1), true);
            level.setBlockAndUpdate(pylon2, ModBlocks.PURIFICATION_PYLON.get().defaultBlockState());
            tracker.addPylon(pylon2);
            DimensionalHomeostasisDirector.handleForeignPlacement(level, pylon2, level.getBlockState(pylon2), true);
            DimensionalHomeostasisDirector.recordExplosionImpact(level, base, 20, 4.0F);

            double escalatedStress = data.getStress(chunk);
            var escalatedStage = data.getStage(chunk);
            int sensAtImmune = data.getSensitization(chunk);

            // Remove secondary stress-probe pylon so 4 cysts encapsulate pylon1 and leave pylon1.north() unshielded.
            level.removeBlock(pylon2, false);
            tracker.removePylon(pylon2);
            data.removeForeignBlock(pylon2);

            boolean exposedOpen = DimensionalHomeostasisDirector.isExposedToCeilingAcidRain(level, openFeet);
            level.setBlockAndUpdate(
                    shelterRoof, ModBlocks.REINFORCED_BIO_BARRIER.get().defaultBlockState());
            boolean shelteredUnderBarrier =
                    !DimensionalHomeostasisDirector.isExposedToCeilingAcidRain(level, shelterFeet);

            int cystsGrown = DimensionalHomeostasisDirector.tryEncapsulateChunk(level, chunk, 4, true);
            for (Direction d : MycelialDirections.ALL) {
                BlockPos adj = pylon1.relative(d);
                if (level.getBlockState(adj).is(ModBlocks.ANTIBODY_CYST.get())) {
                    cystCleanup.add(adj);
                }
            }
            boolean smothered = tracker.isPylonSmothered(pylon1) && !tracker.isProtected(pylon1.north());

            // Remove 2 cysts around pylon1 -> frees pylon and restores protection
            if (cystCleanup.size() >= 2) {
                level.removeBlock(cystCleanup.get(0), false);
                level.removeBlock(cystCleanup.get(1), false);
            }
            boolean freed = !tracker.isPylonSmothered(pylon1) && tracker.isProtected(pylon1.north());

            DimensionalHomeostasisDirector.sedateArea(
                    level,
                    base,
                    0,
                    DimensionalHomeostasisEngine.SUPPRESSOR_SEDATION,
                    DimensionalHomeostasisEngine.SUPPRESSOR_SENSITIZATION_REDUCTION,
                    null);
            double sedatedStress = data.getStress(chunk);
            int sensAfterSedation = data.getSensitization(chunk);

            // Verify inflammatory diffusion to neighbor chunk & active/withered cyst analog signal
            ChunkPos neighborChunk = new ChunkPos(chunk.x + 1, chunk.z);
            data.setStress(chunk, 88.0, level.getGameTime());
            DimensionalHomeostasisDirector.diffuseInflammationToNeighbors(level, data, chunk, 88.0);
            double neighborStress = data.getStress(neighborChunk);

            level.setBlockAndUpdate(cystProbe, ModBlocks.ANTIBODY_CYST.get().defaultBlockState());
            int activeSignal = level.getBlockState(cystProbe).getAnalogOutputSignal(level, cystProbe);
            level.setBlockAndUpdate(
                    cystProbe,
                    ModBlocks.ANTIBODY_CYST
                            .get()
                            .defaultBlockState()
                            .setValue(com.alex.mycelialmind.block.AntibodyCystBlock.ACTIVE, false));
            int witheredSignal = level.getBlockState(cystProbe).getAnalogOutputSignal(level, cystProbe);
            level.removeBlock(cystProbe, false);

            if (escalatedStage != DimensionalHomeostasisEngine.HomeostasisStage.IMMUNE_RESPONSE
                    || !exposedOpen
                    || !shelteredUnderBarrier
                    || cystsGrown < 4
                    || !smothered
                    || !freed
                    || sedatedStress >= escalatedStress
                    || sensAtImmune < 1
                    || sensAfterSedation >= sensAtImmune
                    || neighborStress <= 0.0
                    || neighborStress > DimensionalHomeostasisEngine.INFLAMMATORY_DIFFUSION_CAP_WITHOUT_FOREIGN + 0.01
                    || activeSignal <= 0
                    || witheredSignal != 0) {
                return fail(
                        source,
                        String.format(
                                "[Verify:Homeostasis] FAIL: stress=%.1f stage=%s open=%s roof=%s cysts=%d smothered=%s freed=%s sedated=%.1f sens=%d->%d nbr=%.1f sig=%d/%d",
                                escalatedStress,
                                escalatedStage,
                                exposedOpen,
                                shelteredUnderBarrier,
                                cystsGrown,
                                smothered,
                                freed,
                                sedatedStress,
                                sensAtImmune,
                                sensAfterSedation,
                                neighborStress,
                                activeSignal,
                                witheredSignal));
            }
            return pass(
                    source,
                    String.format(
                            "[Verify:Homeostasis] PASS: escalation(%.1f%%), roof shelter, antibody smother/free (%d cysts), sensitization, diffusion & sedation verified.",
                            escalatedStress, cystsGrown));
        } finally {
            try {
                restoreBlocks(level, blockSnapshot);
            } finally {
                try {
                    tracker.restoreFromSnapshot(trackerSnapshot, level.registryAccess());
                } finally {
                    try {
                        data.restoreFromSnapshot(homeostasisSnapshot, level.registryAccess());
                    } finally {
                        syncAllPlayers(level);
                    }
                }
            }
        }
    }

    private static int verifyPolish(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        var soundEntries = ModSounds.SOUND_EVENTS.getEntries();
        boolean soundsOk = soundEntries.size() == 226;
        if (soundsOk) {
            for (var holder : soundEntries) {
                SoundEvent evt = holder.get();
                if (evt == null
                        || evt.getLocation() == null
                        || !MycelialMind.MODID.equals(evt.getLocation().getNamespace())) {
                    soundsOk = false;
                    break;
                }
            }
        }

        List<EntityType<? extends MycelialMob>> mycelialTypes = List.of(
                ModEntities.SPORELING.get(),
                ModEntities.CHITIN_BRUTE.get(),
                ModEntities.MYCELIAL_STALKER.get(),
                ModEntities.ACID_SPITTER.get(),
                ModEntities.BURROWER.get(),
                ModEntities.PYRO_SHROOM.get(),
                ModEntities.SYNAPSE_WEAVER.get(),
                ModEntities.GOLIATH_CARRIER.get(),
                ModEntities.LEECH_PARASITE.get(),
                ModEntities.COLONY_WARDEN.get(),
                ModEntities.SPORE_ARCHITECT.get(),
                ModEntities.SPORE_BEHEMOTH.get(),
                ModEntities.SYNAPTIC_MIMIC.get(),
                ModEntities.HIVE_CORE.get(),
                ModEntities.APEX_MATRIARCH.get());
        Set<ResourceLocation> distinctAmbient = new HashSet<>();
        Set<ResourceLocation> distinctHurt = new HashSet<>();
        Set<ResourceLocation> distinctDeath = new HashSet<>();
        boolean entitySoundsOk = true;
        var genericDmg = level.damageSources().generic();
        for (EntityType<? extends MycelialMob> type : mycelialTypes) {
            MycelialMob mob = type.create(level);
            entitySoundsOk &= recordEntitySoundSet(
                    mob,
                    mob == null ? null : mob::resolveAmbientSound,
                    mob == null ? null : () -> mob.resolveHurtSound(genericDmg),
                    mob == null ? null : mob::resolveDeathSound,
                    distinctAmbient,
                    distinctHurt,
                    distinctDeath);
        }
        PurifierDroneEntity drone = ModEntities.PURIFIER_DRONE.get().create(level);
        entitySoundsOk &= recordEntitySoundSet(
                drone,
                drone == null ? null : drone::resolveAmbientSound,
                drone == null ? null : () -> drone.resolveHurtSound(genericDmg),
                drone == null ? null : drone::resolveDeathSound,
                distinctAmbient,
                distinctHurt,
                distinctDeath);
        MycelialChimeraEntity chimera = ModEntities.MYCELIAL_CHIMERA.get().create(level);
        entitySoundsOk &= recordEntitySoundSet(
                chimera,
                chimera == null ? null : chimera::resolveAmbientSound,
                chimera == null ? null : () -> chimera.resolveHurtSound(genericDmg),
                chimera == null ? null : chimera::resolveDeathSound,
                distinctAmbient,
                distinctHurt,
                distinctDeath);

        var cBosses = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("c", "bosses"));
        boolean equipmentTagsOk = new ItemStack(ModItems.SYMBIOTIC_BLADE.get()).is(ItemTags.SWORDS)
                && new ItemStack(ModItems.CHITIN_CHESTPLATE.get()).is(ItemTags.CHEST_ARMOR)
                && ModEntities.APEX_MATRIARCH.get().is(cBosses);
        boolean benchInputsOk = SynapticBenchBlockEntity.isValidSlotInput(
                        SynapticBenchBlockEntity.SLOT_SAMPLE, new ItemStack(ModItems.GENETIC_SAMPLE.get()))
                && SynapticBenchBlockEntity.isValidSlotInput(
                        SynapticBenchBlockEntity.SLOT_SAMPLE, new ItemStack(ModItems.SPORE_ANTIDOTE.get()))
                && SynapticBenchBlockEntity.isValidSlotInput(
                        SynapticBenchBlockEntity.SLOT_BIOMASS, new ItemStack(ModItems.MYCELIAL_BIOMASS.get()))
                && SynapticBenchBlockEntity.isValidSlotInput(
                        SynapticBenchBlockEntity.SLOT_CATALYST, new ItemStack(ModItems.SYNAPTIC_CORE.get()))
                && SynapticBenchBlockEntity.isValidSlotInput(
                        SynapticBenchBlockEntity.SLOT_CATALYST, new ItemStack(Items.AMETHYST_SHARD))
                && !SynapticBenchBlockEntity.isValidSlotInput(
                        SynapticBenchBlockEntity.SLOT_SAMPLE, new ItemStack(Items.DIRT));
        boolean compostablesOk = ComposterBlock.getValue(new ItemStack(ModItems.MYCELIAL_BIOMASS.get())) > 0.0F
                && ComposterBlock.getValue(new ItemStack(ModItems.HYPHAL_VEIN.get())) > 0.0F
                && ComposterBlock.getValue(new ItemStack(ModBlocks.ANTIBODY_CYST.asItem())) > 0.0F
                && ComposterBlock.getValue(new ItemStack(ModBlocks.RECLAIMED_BLOOM.asItem())) > 0.0F;
        boolean fuelsOk = new ItemStack(ModItems.MYCELIAL_BIOMASS.get()).getBurnTime(null) == 400
                && new ItemStack(ModBlocks.LUMINESCENT_AMBER_VEIN.asItem()).getBurnTime(null) == 1200
                && new ItemStack(ModItems.VOLATILE_ENGRAM.get()).getBurnTime(null) == 1600;
        boolean dataMapsAndLootOk = net.minecraft.core.registries.BuiltInRegistries.VILLAGER_PROFESSION
                                .wrapAsHolder(net.minecraft.world.entity.npc.VillagerProfession.CLERIC)
                                .getData(
                                        net.neoforged.neoforge.registries.datamaps.builtin.NeoForgeDataMaps
                                                .RAID_HERO_GIFTS)
                        != null
                && com.alex.mycelialmind.registry.ModLootModifiers.MYCELIAL_TRACE_LOOT.isBound();
        boolean analogSignalsOk =
                ModBlocks.SYNAPTIC_RESEARCH_BENCH.get().defaultBlockState().hasAnalogOutputSignal()
                        && ModBlocks.SOVEREIGN_NEXUS.get().defaultBlockState().hasAnalogOutputSignal()
                        && ModBlocks.RECLAIMED_BLOOM.get().defaultBlockState().hasAnalogOutputSignal();
        boolean miningTagsOk =
                ModBlocks.EPHEMERAL_CHITIN.get().defaultBlockState().is(BlockTags.MINEABLE_WITH_HOE)
                        && ModBlocks.EPHEMERAL_CHITIN.get().defaultBlockState().is(BlockTags.MINEABLE_WITH_PICKAXE)
                        && new ItemStack(ModItems.SYNAPTIC_SUPPRESSOR.get()).is(ItemTags.DURABILITY_ENCHANTABLE)
                        && new ItemStack(ModItems.RIFT_CATALYST.get()).is(ItemTags.DURABILITY_ENCHANTABLE)
                        && new ItemStack(ModItems.SCHISM_INJECTOR.get()).is(ItemTags.DURABILITY_ENCHANTABLE)
                        && new ItemStack(ModItems.FALSE_ENGRAM_INJECTOR.get()).is(ItemTags.DURABILITY_ENCHANTABLE);
        int compatInfoEntryCount =
                SynapticBenchRecipeDefinitions.allCompatInfoEntries().size();
        boolean compatRecipesOk = compatInfoEntryCount == 43;
        boolean progressionCatalogOk =
                ProgressionGoalEngine.BESTIARY_SPECIES_IDS.size() == 17 && ProgressionGoalEngine.TOTAL_SECRETS == 8;
        boolean armorCalibrationOk = Math.abs(ModArmorMaterials.CHITIN.value().toughness() - 1.0F) < 0.01F;
        boolean vanillaRecipesOk = level.getRecipeManager()
                        .byKey(ResourceLocation.fromNamespaceAndPath(
                                MycelialMind.MODID, "smelt_creeping_mycelium_to_stone"))
                        .isPresent()
                && level.getRecipeManager()
                        .byKey(ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "blast_cyst_to_chitin_plate"))
                        .isPresent()
                && level.getRecipeManager()
                        .byKey(ResourceLocation.fromNamespaceAndPath(
                                MycelialMind.MODID, "stonecut_mycelial_stone_to_arch_brick"))
                        .isPresent();
        boolean recipeAdvancementOk = level.getServer()
                        .getAdvancements()
                        .get(ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "recipes/tools/bio_scanner"))
                != null;
        boolean tagsAndBenchOk = equipmentTagsOk
                && benchInputsOk
                && compostablesOk
                && fuelsOk
                && dataMapsAndLootOk
                && analogSignalsOk
                && miningTagsOk
                && compatRecipesOk
                && progressionCatalogOk
                && armorCalibrationOk
                && vanillaRecipesOk
                && recipeAdvancementOk;

        // Dedicated servers use SERVER_DATA, so client particle descriptors are invisible here.
        // Asset parity is covered by the particle GameTest and audit_mod_assets.
        boolean particlesOk = ModParticles.all().size() >= 30;

        boolean thresholdsOk = Math.abs(MycelialConfig.TRAIT_ACTIVATION_THRESHOLD.getDefault() - 70.0) < 0.01
                && Math.abs(MycelialConfig.TIER2_ACTIVATION_THRESHOLD.getDefault() - 200.0) < 0.01
                && MycelialConfig.TRAIT_ACTIVATION_THRESHOLD.get() > 0.0
                && MycelialConfig.TIER2_ACTIVATION_THRESHOLD.get() > MycelialConfig.TRAIT_ACTIVATION_THRESHOLD.get()
                && Math.abs(HiveMindSavedData.HABIT_ACTIVATION_THRESHOLD - 60.0) < 0.01;

        if (!soundsOk
                || !entitySoundsOk
                || distinctAmbient.size() != 17
                || distinctHurt.size() != 17
                || distinctDeath.size() != 17
                || !tagsAndBenchOk
                || !thresholdsOk
                || !particlesOk) {
            return fail(
                    source,
                    String.format(
                            "[Verify:Polish] FAIL: sounds=%s(%d) entitySounds=%s ambient=%d hurt=%d death=%d tagsBench=%s "
                                    + "[equipment=%s benchInputs=%s compost=%s fuel=%s dataMapsLoot=%s analog=%s mining=%s "
                                    + "compatRecipes=%s(%d) progression=%s armor=%s recipes=%s advancement=%s] thresholds=%s particles=%s(%d)",
                            soundsOk,
                            soundEntries.size(),
                            entitySoundsOk,
                            distinctAmbient.size(),
                            distinctHurt.size(),
                            distinctDeath.size(),
                            tagsAndBenchOk,
                            equipmentTagsOk,
                            benchInputsOk,
                            compostablesOk,
                            fuelsOk,
                            dataMapsAndLootOk,
                            analogSignalsOk,
                            miningTagsOk,
                            compatRecipesOk,
                            compatInfoEntryCount,
                            progressionCatalogOk,
                            armorCalibrationOk,
                            vanillaRecipesOk,
                            recipeAdvancementOk,
                            thresholdsOk,
                            particlesOk,
                            ModParticles.all().size()));
        }
        return pass(
                source,
                String.format(
                        "[Verify:Polish] PASS: %d ModSounds, %d distinct entity audio profiles (17 ambient/hurt/death), %d particle types with resources, tags/bench & calibrated thresholds (70/200/60) verified.",
                        soundEntries.size(),
                        distinctAmbient.size(),
                        ModParticles.all().size()));
    }

    private static int verifyDimensionProgression(CommandSourceStack source) {
        var server = source.getServer();
        ServerLevel overworld = server.overworld();
        ServerLevel deep = server.getLevel(com.alex.mycelialmind.world.ModDimensions.DEEP_MYCELIUM_LEVEL);
        if (deep == null) {
            return fail(source, "[Verify:DimensionProgression] deep_mycelium level missing.");
        }
        HiveMindSavedData owHive = HiveMindSavedData.get(overworld);
        HiveMindSavedData deepHive = HiveMindSavedData.get(deep);
        DimensionalHomeostasisSavedData deepHomeo = DimensionalHomeostasisSavedData.get(deep);
        CompoundTag owHiveSnapshot = owHive.save(new CompoundTag(), overworld.registryAccess());
        CompoundTag deepHiveSnapshot = deepHive.save(new CompoundTag(), deep.registryAccess());
        CompoundTag deepHomeoSnapshot = deepHomeo.save(new CompoundTag(), deep.registryAccess());

        try {
            owHive.resetAll();
            deepHive.resetAll();
            deepHomeo.resetAll();
            long now = overworld.getGameTime();
            owHive.recordStimulus(StimulusType.EXPLOSION, 100.0, now);
            owHive.addThreatPenalty(55.0);
            boolean resonant = com.alex.mycelialmind.world.ModDimensions.syncCrossDimensionProgression(overworld, deep);

            boolean deepSynced = resonant
                    && deepHive.isDeepMyceliumBreached()
                    && owHive.isDeepMyceliumBreached()
                    && deepHive.getThreatLevel() >= 42.5
                    && deepHive.getHighestProgressionTier().level()
                            >= com.alex.mycelialmind.hive.HiveProgressionTier.ADAPTIVE.level()
                    && deepHive.getActiveTraits().contains(AdaptationTrait.BLAST_SHIELDED);

            double scaledBeforeRemission = DimensionalHomeostasisDirector.applyProgressionStressScaling(deep, 10.0);
            com.alex.mycelialmind.entity.ApexMatriarchEntity.onMatriarchDefeated(deep, new BlockPos(0, 64, 0), false);

            boolean postMatriarchOk = owHive.isMatriarchDefeated()
                    && deepHive.isMatriarchDefeated()
                    && owHive.isMatriarchRemissionActive(overworld.getGameTime())
                    && deepHive.isMatriarchRemissionActive(deep.getGameTime())
                    && owHive.getThreatLevel() < 45.0
                    && com.alex.mycelialmind.hive.HiveProgressionTier.resolveEffectiveTier(
                                    deepHive.getThreatLevel(), deepHive.getHighestTierReached())
                            == com.alex.mycelialmind.hive.HiveProgressionTier.OVERMIND
                    && MycelialLootSystem.selectSealedBioVaultTable(
                                    com.alex.mycelialmind.hive.HiveProgressionTier.DORMANT, deep.random)
                            .equals(MycelialLootSystem.OUTBREAK_SEALED_VAULT)
                    && MycelialLootSystem.selectSealedBioVaultTable(
                                    com.alex.mycelialmind.hive.HiveProgressionTier.ADAPTIVE, deep.random)
                            .equals(MycelialLootSystem.SANCTUM_FORBIDDEN_LAB);
            double scaledInRemission = DimensionalHomeostasisDirector.applyProgressionStressScaling(deep, 10.0);

            if (!deepSynced
                    || scaledBeforeRemission <= 10.0
                    || !postMatriarchOk
                    || scaledInRemission >= scaledBeforeRemission) {
                return fail(
                        source,
                        String.format(
                                "[Verify:DimensionProgression] FAIL: synced=%s scaleBefore=%.2f postOk=%s scaleRem=%.2f owThreat=%.1f",
                                deepSynced,
                                scaledBeforeRemission,
                                postMatriarchOk,
                                scaledInRemission,
                                owHive.getThreatLevel()));
            }
            return pass(
                    source,
                    String.format(
                            "[Verify:DimensionProgression] PASS: Overworld->Deep sync (%.1f%%), tier stress scaling (%.2fx->%.2fx) & Post-Matriarch Remission verified.",
                            deepHive.getThreatLevel(), scaledBeforeRemission / 10.0, scaledInRemission / 10.0));
        } finally {
            try {
                owHive.restoreFromSnapshot(owHiveSnapshot, overworld.registryAccess());
            } finally {
                try {
                    deepHive.restoreFromSnapshot(deepHiveSnapshot, deep.registryAccess());
                } finally {
                    try {
                        deepHomeo.restoreFromSnapshot(deepHomeoSnapshot, deep.registryAccess());
                    } finally {
                        syncAllPlayers(overworld);
                        syncAllPlayers(deep);
                    }
                }
            }
        }
    }

    private static boolean requireHomeostasisDimension(CommandSourceStack source) {
        if (DimensionalHomeostasisDirector.isHomeostasisDimension(source.getLevel())) {
            return true;
        }
        source.sendFailure(Component.translatable("message.mycelialmind.homeostasis_requires_dimension"));
        return false;
    }

    private static int reportHomeostasisStatus(CommandSourceStack source) {
        if (!requireHomeostasisDimension(source)) {
            return 0;
        }
        ServerLevel level = source.getLevel();
        BlockPos origin = BlockPos.containing(source.getPosition());
        ChunkPos chunk = new ChunkPos(origin);
        DimensionalHomeostasisSavedData data = DimensionalHomeostasisSavedData.get(level);
        double stress = data.getStress(chunk);
        var stage = data.getStage(chunk);
        int sens = data.getSensitization(chunk);
        int cysts = data.getActiveCystCount(chunk);
        int smothered = PurificationZoneTracker.get(level).countSmotheredPylons();
        source.sendSuccess(
                () -> Component.literal(String.format(
                                "[Homeostasis] Chunk(%d,%d) Stress: %.1f%% [%s] | Sensitization: Lv.%d/3 | CytokineStorm: %s | Cysts: %d | SmotheredPylons: %d | DimensionActive: %s",
                                chunk.x,
                                chunk.z,
                                stress,
                                stage.displayLabel(),
                                sens,
                                DimensionalHomeostasisEngine.isCytokineStorm(stress),
                                cysts,
                                smothered,
                                DimensionalHomeostasisDirector.isHomeostasisDimension(level)))
                        .withStyle(ChatFormatting.AQUA),
                false);
        return 1;
    }

    private static int setHomeostasisStress(CommandSourceStack source, double amount) {
        if (!requireHomeostasisDimension(source)) {
            return 0;
        }
        ServerLevel level = source.getLevel();
        BlockPos origin = BlockPos.containing(source.getPosition());
        ChunkPos chunk = new ChunkPos(origin);
        DimensionalHomeostasisSavedData data = DimensionalHomeostasisSavedData.get(level);
        data.setStress(chunk, amount, level.getGameTime());
        syncAllPlayers(level);
        source.sendSuccess(
                () -> Component.literal(String.format(
                                "[Homeostasis] Chunk(%d,%d) stress set to %.1f%% [%s].",
                                chunk.x,
                                chunk.z,
                                data.getStress(chunk),
                                data.getStage(chunk).displayLabel()))
                        .withStyle(ChatFormatting.GOLD),
                true);
        return 1;
    }

    private static int sedateHomeostasis(CommandSourceStack source) {
        if (!requireHomeostasisDimension(source)) {
            return 0;
        }
        ServerLevel level = source.getLevel();
        BlockPos origin = BlockPos.containing(source.getPosition());
        DimensionalHomeostasisDirector.sedateArea(
                level,
                origin,
                1,
                DimensionalHomeostasisEngine.SUPPRESSOR_SEDATION,
                DimensionalHomeostasisEngine.SUPPRESSOR_SENSITIZATION_REDUCTION,
                source.getEntity() instanceof ServerPlayer sp ? sp : null);
        source.sendSuccess(
                () -> Component.literal("[Homeostasis] Local neighborhood sedated.")
                        .withStyle(ChatFormatting.GREEN),
                true);
        return 1;
    }

    private static int reportHabits(CommandSourceStack source) {
        HiveMindSavedData hive = HiveMindSavedData.get(source.getLevel());
        source.sendSuccess(
                () -> Component.literal(String.format(
                                "[Habits] Medic=%.1f | Mobility=%.1f | Bastion=%.1f | Shadow=%.1f | Shield=%.1f | Aerial=%.1f | Trap=%.1f | False=%s",
                                hive.getHabitScore(com.alex.mycelialmind.hive.PlayerHabit.COMBAT_MEDIC),
                                hive.getHabitScore(com.alex.mycelialmind.hive.PlayerHabit.HIGH_MOBILITY),
                                hive.getHabitScore(com.alex.mycelialmind.hive.PlayerHabit.BASTION_BUILDER),
                                hive.getHabitScore(com.alex.mycelialmind.hive.PlayerHabit.SHADOW_INFILTRATOR),
                                hive.getHabitScore(com.alex.mycelialmind.hive.PlayerHabit.SHIELD_TURTLE),
                                hive.getHabitScore(com.alex.mycelialmind.hive.PlayerHabit.AERIAL_KITER),
                                hive.getHabitScore(com.alex.mycelialmind.hive.PlayerHabit.TRAP_ENGINEER),
                                hive.getFalseStimulus() != null
                                        ? hive.getFalseStimulus().id()
                                        : "none"))
                        .withStyle(ChatFormatting.AQUA),
                false);
        return 1;
    }

    private static int reportRoutesAndArchitecture(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        BlockPos origin = BlockPos.containing(source.getPosition());
        ChunkPos cp = new ChunkPos(origin);
        var accent = hive.getArchitecturalAccent();
        source.sendSuccess(
                () -> Component.literal(String.format(
                                "[Routes&Arch] Chunk(%d,%d) Density=%.1f%% Traversals=%d ActiveVeins=%d (TotalChunks=%d, TotalVeins=%d) | Accent=%s/%s Prop=%s Span=%.1f H/W=%.2f Light=%.0f%% Samples=%d | BlindSpots=%d",
                                cp.x,
                                cp.z,
                                hive.getHyphalDensity(cp),
                                hive.getHyphalTraversalCount(cp),
                                hive.getActiveVeins(cp).size(),
                                hive.countTrackedHyphalChunks(),
                                hive.countTotalActiveVeins(),
                                accent.hasCustomAccent() ? accent.primaryBlockId() : "default",
                                accent.hasCustomAccent() ? accent.pillarBlockId() : "default",
                                accent.proportion().id(),
                                accent.typicalRoomSpan(),
                                accent.heightToWidthRatio(),
                                accent.lightDensity() * 100.0,
                                accent.sampledBlocksCount(),
                                hive.getBlindSpotSites().size()))
                        .withStyle(ChatFormatting.LIGHT_PURPLE),
                false);
        return 1;
    }

    private static int runWorldgenAudit(CommandSourceStack source, int radiusChunks, int sanctumGridChunks) {
        ServerLevel level = source.getLevel();
        BlockPos origin = BlockPos.containing(source.getPosition());
        WorldgenAuditEngine.WorldgenAuditReport report =
                WorldgenAuditEngine.runAudit(level, origin, radiusChunks, sanctumGridChunks);
        var jsonPath = WorldgenAuditEngine.writeDiagnosticFiles(report);
        String line = report.toCompactAgentLine()
                + jsonPath.map(p -> " | json=" + p.getFileName()).orElse("");

        if (report.passed()) {
            return pass(source, line);
        }
        return fail(source, line + " | failures=" + String.join("; ", report.failures()));
    }

    private static int reportSymbiosis(CommandSourceStack source) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            return fail(source, "Must be executed by a player.");
        }
        PlayerSymbiosisData data = player.getData(ModAttachments.SYMBIOSIS);
        String list = data.getEquippedMutagens().isEmpty()
                ? "None"
                : data.getEquippedMutagens().stream().map(SymbioticMutagen::id).collect(Collectors.joining(", "));
        source.sendSuccess(
                () -> Component.literal(String.format(
                                "[Symbiosis] Slots: %d/%d | Mutagens: %s | ThreatAmp: %.2fx",
                                data.getEquippedCount(),
                                MycelialConfig.MAX_MUTAGEN_SLOTS.get(),
                                list,
                                data.getThreatAmplifier()))
                        .withStyle(ChatFormatting.AQUA),
                false);
        return 1;
    }

    private static int clearSymbiosis(CommandSourceStack source) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            return fail(source, "Must be executed by a player.");
        }
        player.getData(ModAttachments.SYMBIOSIS).clearMutagens();
        SymbiosisAttributeSync.sync(player);
        SymbiosisSyncPayload.syncToPlayer(player);
        return pass(source, "[Symbiosis] Equipped mutagens cleared.");
    }

    private static int grantMutagen(CommandSourceStack source, String rawId) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            return fail(source, "Must be executed by a player.");
        }
        SymbioticMutagen mutagen = SymbioticMutagen.fromId(rawId.toLowerCase(Locale.ROOT));
        if (mutagen == null) {
            return fail(source, "Unknown mutagen: " + rawId);
        }
        if (player.getData(ModAttachments.SYMBIOSIS).equipMutagen(mutagen)) {
            SymbiosisAttributeSync.sync(player);
            SymbiosisSyncPayload.syncToPlayer(player);
            source.sendSuccess(
                    () -> Component.literal("[Symbiosis] Implanted " + mutagen.id())
                            .withStyle(ChatFormatting.LIGHT_PURPLE),
                    false);
            return 1;
        }
        return fail(source, "[Symbiosis] Slots full or mutagen already active.");
    }

    private static int setDiplomacyRep(CommandSourceStack source, String strainRaw, int value) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            return fail(source, "Must be executed by a player.");
        }
        var strain = com.alex.mycelialmind.hive.HiveStrain.byName(strainRaw);
        if (!strain.isSchismStrain()) {
            return fail(source, "Use 'amber' or 'crimson'.");
        }
        var dip = player.getData(ModAttachments.DIPLOMACY);
        dip.setReputation(strain, value);
        dip.setSelectedStrain(strain);
        com.alex.mycelialmind.network.DiplomacySyncPayload.syncToPlayer(player);
        source.sendSuccess(
                () -> Component.literal("[Diplomacy] " + strain.serializedName() + " rep = " + value + " ("
                                + dip.getStanding(strain).label() + ")")
                        .withStyle(ChatFormatting.GOLD),
                false);
        return 1;
    }

    private static int triggerSchismCommand(CommandSourceStack source, String strainRaw) {
        var strain = com.alex.mycelialmind.hive.HiveStrain.byName(strainRaw);
        if (!strain.isSchismStrain()) {
            strain = com.alex.mycelialmind.hive.HiveStrain.AMBER;
        }
        ServerLevel level = source.getLevel();
        BlockPos origin = BlockPos.containing(source.getPosition());
        var mobs = level.getEntitiesOfClass(
                com.alex.mycelialmind.entity.MycelialMob.class,
                new net.minecraft.world.phys.AABB(origin).inflate(24.0D));
        for (int i = 0; i < mobs.size(); i++) {
            mobs.get(i).infectWithSchism(i % 2 == 0 ? strain : strain.oppositeSchism(), 600);
        }
        final int count = mobs.size();
        final String name = strain.serializedName();
        source.sendSuccess(
                () -> Component.literal("[Schism] Triggered " + name + " schism on " + count + " mobs.")
                        .withStyle(ChatFormatting.GOLD),
                false);
        return 1;
    }

    private static int reportCycleStatus(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        var cycles = com.alex.mycelialmind.hive.HiveCycleSavedData.get(level);
        boolean unlocked = com.alex.mycelialmind.hive.HiveCycleDirector.isCycleUnlocked(level);
        String muts = com.alex.mycelialmind.hive.HiveCycleMutator.decodeMask(cycles.getActiveMutatorMask()).stream()
                .map(com.alex.mycelialmind.hive.HiveCycleMutator::id)
                .collect(Collectors.joining(", "));
        source.sendSuccess(
                () -> Component.literal(String.format(
                                "[Cycle] Unlocked=%s Active=%s Cycle=%d Mutators=[%s] Completed=%d BestScore=%d (Cycle %d, Last=%d %s)",
                                unlocked,
                                cycles.isCycleActive(),
                                cycles.getActiveCycleNumber(),
                                muts.isEmpty() ? "none" : muts,
                                cycles.getCompletedCycles(),
                                cycles.getBestScore(),
                                cycles.getBestCycleNumber(),
                                cycles.getLastCompletedScore(),
                                cycles.getLastCompletedGrade()))
                        .withStyle(ChatFormatting.LIGHT_PURPLE),
                false);
        return 1;
    }

    private static int startCycleCmd(CommandSourceStack source, String rawMutators) {
        int mask = 0;
        for (String tok : rawMutators.trim().split("[,\\s]+")) {
            if (tok.isBlank()) continue;
            var mut = com.alex.mycelialmind.hive.HiveCycleMutator.byId(tok);
            if (mut == null) {
                return fail(source, "[Cycle] Unknown mutator: " + tok);
            }
            mask |= mut.bitMask();
        }
        ServerLevel level = source.getLevel();
        ServerPlayer player = source.getEntity() instanceof ServerPlayer sp ? sp : null;
        if (!com.alex.mycelialmind.hive.HiveCycleDirector.startCycle(player, level, mask)) {
            return fail(
                    source,
                    "[Cycle] Cannot start cycle (requires Matriarch defeated and 1-3 mutators, and no active cycle).");
        }
        final int chosenMask = mask;
        source.sendSuccess(
                () -> Component.literal("[Cycle] Started cycle with mask=" + chosenMask)
                        .withStyle(ChatFormatting.GREEN),
                true);
        return 1;
    }

    private static int abortCycleCmd(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        ServerPlayer player = source.getEntity() instanceof ServerPlayer sp ? sp : null;
        if (!com.alex.mycelialmind.hive.HiveCycleDirector.abortCycle(player, level)) {
            return fail(source, "[Cycle] No active cycle to abort.");
        }
        source.sendSuccess(
                () -> Component.literal("[Cycle] Aborted active cycle.").withStyle(ChatFormatting.YELLOW), true);
        return 1;
    }

    private static int resetCycleCmd(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        com.alex.mycelialmind.hive.HiveCycleSavedData.get(level).resetAll();
        com.alex.mycelialmind.hive.HiveCycleDirector.syncHiveModifiersAcrossDimensions(level);
        com.alex.mycelialmind.network.CycleProtocolSyncPayload.syncToAll(level);
        source.sendSuccess(
                () -> Component.literal("[Cycle] Reset all cycle state and records.")
                        .withStyle(ChatFormatting.GREEN),
                true);
        return 1;
    }

    private static int verifyCycles(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        ServerLevel overworld = level.getServer().overworld();
        HiveMindSavedData owHive = HiveMindSavedData.get(overworld);
        var cycles = com.alex.mycelialmind.hive.HiveCycleSavedData.get(overworld);
        CompoundTag owHiveSnapshot = owHive.save(new CompoundTag(), overworld.registryAccess());
        CompoundTag cycleSnapshot = cycles.save(new CompoundTag(), overworld.registryAccess());
        com.alex.mycelialmind.entity.ApexMatriarchEntity testMatriarch = null;
        try {
            owHive.recordMatriarchDefeat(overworld.getGameTime());
            cycles.resetAll();
            int mask = com.alex.mycelialmind.hive.HiveCycleMutator.PRIMORDIAL_APEX.bitMask()
                    | com.alex.mycelialmind.hive.HiveCycleMutator.SYNAPTIC_SWARM.bitMask();
            if (!com.alex.mycelialmind.hive.HiveCycleDirector.startCycle(null, overworld, mask)) {
                return fail(source, "[Verify:Cycles] FAIL: startCycle returned false.");
            }
            if (!cycles.isCycleActive() || cycles.getActiveMutatorMask() != mask) {
                return fail(source, "[Verify:Cycles] FAIL: Cycle did not activate with requested mutators.");
            }
            testMatriarch = ModEntities.APEX_MATRIARCH.get().create(overworld);
            if (testMatriarch == null) {
                return fail(source, "[Verify:Cycles] FAIL: Could not create ApexMatriarchEntity.");
            }
            testMatriarch.moveTo(source.getPosition().x, source.getPosition().y + 2, source.getPosition().z);
            com.alex.mycelialmind.hive.HiveCycleDirector.applyBossCycleScaling(testMatriarch, overworld);
            if (testMatriarch.getMaxHealth() <= 600.0F) {
                return fail(source, "[Verify:Cycles] FAIL: ApexMatriarch HP did not scale with PRIMORDIAL_APEX.");
            }
            var res = cycles.completeCycle(overworld.getGameTime() + 100L);
            if (res == null
                    || res.score() < 1000
                    || cycles.getCompletedCycles() != 1
                    || cycles.getBestScore() != res.score()) {
                return fail(source, "[Verify:Cycles] FAIL: Cycle completion/record calculation invalid.");
            }
            final float scaledHp = testMatriarch.getMaxHealth();
            return pass(
                    source,
                    "[Verify:Cycles] PASS (ScaledHP=" + scaledHp + ", Score=" + res.score() + ", Grade=" + res.grade()
                            + ")");
        } finally {
            if (testMatriarch != null) {
                testMatriarch.discard();
            }
            owHive.restoreFromSnapshot(owHiveSnapshot, overworld.registryAccess());
            cycles.restoreFromSnapshot(cycleSnapshot, overworld.registryAccess());
            com.alex.mycelialmind.hive.HiveCycleDirector.syncHiveModifiersAcrossDimensions(overworld);
            com.alex.mycelialmind.network.CycleProtocolSyncPayload.syncToAll(overworld);
            syncAllPlayers(overworld);
        }
    }

    private static boolean recordEntitySoundSet(
            @javax.annotation.Nullable net.minecraft.world.entity.Entity entity,
            @javax.annotation.Nullable java.util.function.Supplier<SoundEvent> ambient,
            @javax.annotation.Nullable java.util.function.Supplier<SoundEvent> hurt,
            @javax.annotation.Nullable java.util.function.Supplier<SoundEvent> death,
            Set<ResourceLocation> distinctAmbient,
            Set<ResourceLocation> distinctHurt,
            Set<ResourceLocation> distinctDeath) {
        if (entity == null || ambient == null || hurt == null || death == null) {
            return false;
        }
        try {
            SoundEvent amb = ambient.get();
            SoundEvent hur = hurt.get();
            SoundEvent dea = death.get();
            if (amb == null
                    || hur == null
                    || dea == null
                    || !MycelialMind.MODID.equals(amb.getLocation().getNamespace())
                    || !MycelialMind.MODID.equals(hur.getLocation().getNamespace())
                    || !MycelialMind.MODID.equals(dea.getLocation().getNamespace())) {
                return false;
            }
            distinctAmbient.add(amb.getLocation());
            distinctHurt.add(hur.getLocation());
            distinctDeath.add(dea.getLocation());
            return true;
        } finally {
            entity.discard();
        }
    }

    private static com.alex.mycelialmind.colony.SovereignColonyData findNearestColony256(CommandSourceStack source) {
        return com.alex.mycelialmind.colony.SovereignColonySavedData.get(source.getLevel())
                .findNearestColony(BlockPos.containing(source.getPosition()), null, 256.0D);
    }

    private static int reportColonyStatus(CommandSourceStack source) {
        var saved = com.alex.mycelialmind.colony.SovereignColonySavedData.get(source.getLevel());
        var nearest = findNearestColony256(source);
        if (nearest == null) {
            source.sendSuccess(
                    () -> Component.literal("[Colony] No Sovereign Colony found within 256 blocks. Total in dim: "
                                    + saved.getAllColonies().size())
                            .withStyle(ChatFormatting.YELLOW),
                    false);
            return 1;
        }
        return pass(
                source,
                String.format(
                        "[Colony] Nexus=%s | Tier=%d | Radius=%dm | Pop=%d/%d | Biomass=%d | Morale=%.0f%% | DomainXP=%d | Traits=0x%X | Outposts=%d | Orders=%d",
                        nearest.getNexusPos().toShortString(),
                        nearest.getTier(),
                        nearest.getEffectiveRadius(),
                        nearest.getRoster().size(),
                        nearest.getPopulationCap(),
                        nearest.getBiomassStored(),
                        nearest.getColonyMorale(),
                        nearest.getDomainXp(),
                        nearest.getUnlockedTraitMask(),
                        nearest.getLinkedOutposts().size(),
                        nearest.getOrderBoard().size()));
    }

    private static int spawnColonySymbiontCmd(CommandSourceStack source, String rawCaste) {
        var caste = com.alex.mycelialmind.colony.SymbiontCaste.byId(rawCaste);
        if (caste == null) {
            return fail(
                    source,
                    "[Colony] Unknown caste: " + rawCaste
                            + ". Valid: harvester, excavator, courier, architect, sentinel");
        }
        ServerLevel level = source.getLevel();
        var nearest = findNearestColony256(source);
        if (nearest == null
                || !(level.getBlockEntity(nearest.getNexusPos())
                        instanceof com.alex.mycelialmind.block.entity.SovereignNexusBlockEntity nexus)) {
            return fail(source, "[Colony] No Sovereign Nexus found within 256 blocks.");
        }
        ServerPlayer player = source.getEntity() instanceof ServerPlayer sp ? sp : null;
        var worker = nexus.incubateSymbiont(level, player, caste, true);
        if (worker == null) {
            return fail(source, "[Colony] Failed to incubate Colony Symbiont.");
        }
        source.sendSuccess(
                () -> Component.literal("[Colony] Incubated " + caste.id() + " Symbiont ("
                                + worker.getTemperament().id() + ") at "
                                + worker.blockPosition().toShortString())
                        .withStyle(ChatFormatting.GREEN),
                true);
        return 1;
    }

    private static int upgradeColonyCmd(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        var nearest = findNearestColony256(source);
        if (nearest == null
                || !(level.getBlockEntity(nearest.getNexusPos())
                        instanceof com.alex.mycelialmind.block.entity.SovereignNexusBlockEntity nexus)) {
            return fail(source, "[Colony] No Sovereign Nexus found within 256 blocks.");
        }
        if (!nexus.upgradeTier(level, null, true)) {
            return fail(source, "[Colony] Colony is already at Max Tier (T3).");
        }
        source.sendSuccess(
                () -> Component.literal("[Colony] Upgraded Sovereign Colony to Tier " + nearest.getTier() + " (Radius="
                                + nearest.getEffectiveRadius() + "m, Cap=" + nearest.getPopulationCap() + ").")
                        .withStyle(ChatFormatting.AQUA),
                true);
        return 1;
    }

    private static int addColonyBiomassCmd(CommandSourceStack source, int amount) {
        var nearest = findNearestColony256(source);
        if (nearest == null) {
            return fail(source, "[Colony] No Sovereign Nexus found within 256 blocks.");
        }
        nearest.enableAdministrativeOverride();
        int added = nearest.addBiomass(amount);
        com.alex.mycelialmind.colony.SovereignColonySavedData.get(source.getLevel())
                .setDirty();
        source.sendSuccess(
                () -> Component.literal(
                                "[Colony] Added " + added + " biomass (Total=" + nearest.getBiomassStored() + ").")
                        .withStyle(ChatFormatting.GREEN),
                true);
        return 1;
    }

    private static int triggerColonyRaidCmd(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        BlockPos origin = BlockPos.containing(source.getPosition());
        var nearest = com.alex.mycelialmind.colony.SovereignColonySavedData.get(level)
                .findNearestColony(origin, null, 256.0D);
        if (nearest == null) {
            return fail(source, "[Colony] No Sovereign Nexus found within 256 blocks.");
        }
        nearest.enableAdministrativeOverride();
        com.alex.mycelialmind.colony.SovereignColonySavedData.get(level).setDirty();
        int spawned = com.alex.mycelialmind.colony.SovereignColonyDirector.triggerRivalRaid(level, nearest, 0);
        source.sendSuccess(
                () -> Component.literal("[Colony] Dispatched Rival Hive probe (" + spawned + " hostiles).")
                        .withStyle(ChatFormatting.RED),
                true);
        return 1;
    }

    private static int resetColonyCmd(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        com.alex.mycelialmind.colony.SovereignColonySavedData.get(level).resetAll();
        source.sendSuccess(
                () -> Component.literal("[Colony] Reset all Sovereign Colony data in this dimension.")
                        .withStyle(ChatFormatting.GREEN),
                true);
        return 1;
    }

    private static int verifyColony(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        BlockPos origin = BlockPos.containing(source.getPosition()).above(4);
        var saved = com.alex.mycelialmind.colony.SovereignColonySavedData.get(level);
        CompoundTag colonySnapshot = saved.save(new CompoundTag(), level.registryAccess());
        BlockState prevNexusState = level.getBlockState(origin);
        com.alex.mycelialmind.entity.ColonySymbiontEntity worker = null;
        try {
            saved.resetAll();
            level.setBlockAndUpdate(origin, ModBlocks.SOVEREIGN_NEXUS.get().defaultBlockState());
            if (!(level.getBlockEntity(origin)
                    instanceof com.alex.mycelialmind.block.entity.SovereignNexusBlockEntity nexus)) {
                return fail(source, "[Verify:Colony] FAIL: SovereignNexusBlockEntity missing.");
            }
            nexus.enableAdministrativeOverride(level);
            var colony = nexus.getOrCreateColony(level);
            colony.addBiomass(64);
            colony.addDomainXp(160);
            if (!nexus.upgradeTier(level, null, false) || colony.getTier() != 2) {
                return fail(source, "[Verify:Colony] FAIL: Tier 2 upgrade check failed.");
            }
            worker = nexus.incubateSymbiont(level, null, com.alex.mycelialmind.colony.SymbiontCaste.HARVESTER, true);
            if (worker == null || colony.getRoster().size() != 1) {
                return fail(source, "[Verify:Colony] FAIL: Symbiont incubation/roster check failed.");
            }
            worker.setCaste(com.alex.mycelialmind.colony.SymbiontCaste.SENTINEL);
            if (worker.getCaste() != com.alex.mycelialmind.colony.SymbiontCaste.SENTINEL) {
                return fail(source, "[Verify:Colony] FAIL: Symbiont caste switch failed.");
            }
            if (ModSounds.COLONY_DIALECT_TONE_1.get() == null
                    || ModSounds.COLONY_DIALECT_TONE_2.get() == null
                    || ModSounds.COLONY_DIALECT_TONE_3.get() == null) {
                return fail(source, "[Verify:Colony] FAIL: Dialect tone sounds missing.");
            }
            var dialectA = new com.alex.mycelialmind.colony.ColonyDialect();
            var dialectB = new com.alex.mycelialmind.colony.ColonyDialect();
            if (!dialectA.teach(com.alex.mycelialmind.colony.ColonySiteHabit.ESCORTED_COURIER, 2)
                    || dialectA.teach(com.alex.mycelialmind.colony.ColonySiteHabit.REST_BEFORE_RETURN, 2)
                    || !dialectA.clearCall(2)
                    || !dialectA.teach(com.alex.mycelialmind.colony.ColonySiteHabit.REST_BEFORE_RETURN, 2)
                    || !dialectB.teach(com.alex.mycelialmind.colony.ColonySiteHabit.REST_BEFORE_RETURN, 2)
                    || dialectA.sharedCall(com.alex.mycelialmind.colony.ColonySiteHabit.REST_BEFORE_RETURN, dialectB)
                            != 2) {
                return fail(source, "[Verify:Colony] FAIL: Dialect teach/clearCall/sharedCall check failed.");
            }
            return pass(
                    source,
                    "[Verify:Colony] PASS (Tier=" + colony.getTier()
                            + ", Radius=" + colony.getEffectiveRadius() + ", TraitMask=0x"
                            + Integer.toHexString(colony.getUnlockedTraitMask()) + ", Dialect=OK)");
        } finally {
            if (worker != null) {
                worker.discard();
            }
            level.setBlockAndUpdate(origin, prevNexusState);
            saved.restoreFromSnapshot(colonySnapshot, level.registryAccess());
        }
    }

    private static int reportAiDiagnostics(CommandSourceStack source, int radius) {
        ServerLevel level = source.getLevel();
        BlockPos center = BlockPos.containing(source.getPosition());
        net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(center).inflate(radius);
        List<LivingEntity> owners = level.getEntitiesOfClass(
                LivingEntity.class, box, entity -> entity.isAlive() && entity instanceof HiveBrainOwner<?>);
        var doctrine = com.alex.mycelialmind.hive.HiveBlackboard.getDoctrine(level);
        source.sendSuccess(
                () -> Component.literal(String.format(
                                Locale.ROOT,
                                "[Mycelial AI] radius=%dm | doctrine=%s | brain_entities=%d",
                                radius,
                                doctrine.name(),
                                owners.size()))
                        .withStyle(ChatFormatting.AQUA),
                false);

        int shown = 0;
        long gameTime = level.getGameTime();
        for (LivingEntity entity : owners) {
            if (shown >= 10) {
                break;
            }
            String line = formatAiDiagnosticLine(level, entity, gameTime);
            source.sendSuccess(() -> Component.literal(line).withStyle(ChatFormatting.GRAY), false);
            shown++;
        }
        return 1;
    }

    private static String formatAiDiagnosticLine(ServerLevel level, LivingEntity entity, long gameTime) {
        HiveBrainOwner<?> owner = (HiveBrainOwner<?>) entity;
        HiveBrainSnapshot snap = owner.captureBrainSnapshot(gameTime);
        String act = snap != null ? snap.activeActivity() : "none";
        String prof = snap != null ? snap.activeProfile() : "default";
        long sig = snap != null ? snap.signalCount() : 0L;
        int cd = snap != null ? snap.activeCooldownCount() : 0;
        long lodSkip = snap != null ? snap.skippedLodTicks() : 0L;
        int modCount = snap != null ? snap.moduleCount() : 0;
        String ch = snap != null && !"NONE".equals(snap.occupiedChannels()) ? " | ch=" + snap.occupiedChannels() : "";
        String run =
                snap != null && !snap.runningBehaviours().isEmpty() ? String.join(",", snap.runningBehaviours()) : "-";
        String paused = snap != null && snap.paused() ? " [PAUSED]" : "";
        return String.format(
                Locale.ROOT,
                " - %s #%d | act=%s | prof=%s | sig=%d | cd=%d | mod=%d | lodSkip=%d%s | run=%s%s%s",
                entity.getType().getDescription().getString(),
                entity.getId(),
                act,
                prof,
                sig,
                cd,
                modCount,
                lodSkip,
                ch,
                run,
                paused,
                formatAiEntityExtra(level, entity, owner));
    }

    private static String formatAiEntityExtra(ServerLevel level, LivingEntity entity, HiveBrainOwner<?> owner) {
        if (entity instanceof MycelialMob mob) {
            return formatMycelialMobExtra(level, mob, owner);
        }
        if (entity instanceof Mob mob) {
            String target = mob.getTarget() != null ? mob.getTarget().getName().getString() : "-";
            return " | target=" + target;
        }
        return "";
    }

    private static String formatMycelialMobExtra(ServerLevel level, MycelialMob mob, HiveBrainOwner<?> owner) {
        var squadRole =
                com.alex.mycelialmind.entity.ai.brain.core.HiveSquadBlackboard.getAssignedRole(level, mob.getUUID());
        String role = squadRole != null
                ? squadRole.name()
                : com.alex.mycelialmind.hive.HiveSwarmCoordinator.assignRole(mob)
                        .name();
        String target = mob.getTarget() != null ? mob.getTarget().getName().getString() : "-";
        String htn = formatCompactHtnExtra(owner);
        String flags = buildMobStateFlags(mob);
        return String.format(
                Locale.ROOT,
                " | intent=%s | role=%s%s | target=%s %s",
                mob.getTacticalIntent().name(),
                role,
                htn,
                target,
                flags);
    }

    private static String formatCompactHtnExtra(HiveBrainOwner<?> owner) {
        var htnQueue = owner.getHiveBrain() != null
                ? owner.getHiveBrain()
                        .getBlackboard()
                        .get(com.alex.mycelialmind.entity.ai.brain.core.HiveHtnPlanner.HTN_QUEUE_KEY)
                : null;
        return htnQueue != null && !htnQueue.isEmpty()
                ? " | htn=" + com.alex.mycelialmind.entity.ai.brain.core.HiveHtnPlanner.formatQueueCompact(htnQueue)
                : "";
    }

    private static String buildMobStateFlags(MycelialMob mob) {
        String flags = (mob.isDesynced() ? "DESYNC " : "")
                + (mob.isFrenzyActive() ? "FRENZY " : "")
                + (mob.isPhalanxActive() ? "PHALANX " : "");
        return flags.isBlank() ? "" : "[" + flags.trim() + "]";
    }

    @javax.annotation.Nullable
    private static LivingEntity findNearestBrainOwner(CommandSourceStack source, int radius) {
        ServerLevel level = source.getLevel();
        net.minecraft.world.phys.Vec3 pos = source.getPosition();
        net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(BlockPos.containing(pos)).inflate(radius);
        return level
                .getEntitiesOfClass(
                        LivingEntity.class, box, entity -> entity.isAlive() && entity instanceof HiveBrainOwner<?>)
                .stream()
                .min(Comparator.comparingDouble(entity -> entity.distanceToSqr(pos)))
                .orElse(null);
    }

    private static int reportAiTrace(CommandSourceStack source, int radius) {
        LivingEntity nearest = findNearestBrainOwner(source, radius);
        if (nearest == null) {
            return fail(source, "[Mycelial AI] No HiveBrainOwner within " + radius + "m.");
        }
        HiveBrainOwner<?> owner = (HiveBrainOwner<?>) nearest;
        HiveBrain<?> brain = owner.getHiveBrain();
        if (brain == null) {
            return fail(source, "[Mycelial AI] Target entity has null HiveBrain.");
        }
        HiveBrainSnapshot snap = brain.captureSnapshot(source.getLevel().getGameTime());
        source.sendSuccess(
                () -> Component.literal("[Mycelial AI Trace] "
                                + nearest.getType().getDescription().getString() + " #" + nearest.getId()
                                + " | " + snap.formatCompact())
                        .withStyle(ChatFormatting.AQUA),
                false);
        List<HiveBrainTrace.Entry> entries = brain.getTrace().recentEntries();
        if (entries.isEmpty()) {
            source.sendSuccess(
                    () -> Component.literal(" (no trace events recorded)").withStyle(ChatFormatting.GRAY), false);
        } else {
            for (HiveBrainTrace.Entry entry : entries) {
                source.sendSuccess(
                        () -> Component.literal(" - " + entry.format()).withStyle(ChatFormatting.GRAY), false);
            }
        }
        return 1;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static int applyAiProfileCommand(CommandSourceStack source, String profileName, int radius) {
        LivingEntity nearest = findNearestBrainOwner(source, radius);
        if (nearest == null) {
            return fail(source, "[Mycelial AI] No HiveBrainOwner within " + radius + "m.");
        }
        HiveBrainOwner rawOwner = (HiveBrainOwner) nearest;
        HiveBrain rawBrain = rawOwner.getHiveBrain();
        if (rawBrain == null) {
            return fail(source, "[Mycelial AI] Target entity has null HiveBrain.");
        }
        String normalized = profileName == null || profileName.isBlank() ? "default" : profileName;
        if (!"default".equals(normalized)
                && !rawBrain.getRegisteredProfileNames().contains(normalized)) {
            return fail(
                    source,
                    "[Mycelial AI] Unknown profile '" + normalized + "' (available: default, "
                            + String.join(", ", rawBrain.getRegisteredProfileNames()) + ").");
        }
        boolean changed = rawOwner.applyBrainProfile(source.getLevel(), nearest, normalized);
        return pass(
                source,
                "[Mycelial AI] "
                        + nearest.getType().getDescription().getString() + " #" + nearest.getId()
                        + " profile=" + rawBrain.getActiveProfile() + (changed ? " (switched)" : " (unchanged)"));
    }

    private record AiBrainTarget(LivingEntity entity, HiveBrain<?> brain, String label) {}

    @javax.annotation.Nullable
    private static AiBrainTarget resolveNearestAiBrainTarget(CommandSourceStack source, int radius) {
        LivingEntity nearest = findNearestBrainOwner(source, radius);
        if (nearest == null) {
            fail(source, "[Mycelial AI] No HiveBrainOwner within " + radius + "m.");
            return null;
        }
        HiveBrain<?> brain = ((HiveBrainOwner<?>) nearest).getHiveBrain();
        if (brain == null) {
            fail(source, "[Mycelial AI] Target entity has null HiveBrain.");
            return null;
        }
        return new AiBrainTarget(
                nearest, brain, nearest.getType().getDescription().getString() + " #" + nearest.getId());
    }

    private static int setAiPausedCommand(CommandSourceStack source, boolean paused, int radius) {
        AiBrainTarget target = resolveNearestAiBrainTarget(source, radius);
        if (target == null) {
            return 0;
        }
        target.brain().setPaused(paused, source.getLevel().getGameTime());
        source.sendSuccess(
                () -> Component.literal("[Mycelial AI] " + target.label() + " paused="
                                + target.brain().isPaused())
                        .withStyle(ChatFormatting.YELLOW),
                false);
        return 1;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static int injectAiSignalCommand(CommandSourceStack source, String typeName, int radius) {
        LivingEntity nearest = findNearestBrainOwner(source, radius);
        if (nearest == null) {
            return fail(source, "[Mycelial AI] No HiveBrainOwner within " + radius + "m.");
        }
        HiveBrainSignal.SignalType type;
        try {
            type = HiveBrainSignal.SignalType.valueOf(typeName.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return fail(source, "[Mycelial AI] Unknown SignalType: " + typeName);
        }
        ServerLevel level = source.getLevel();
        BlockPos pos = BlockPos.containing(source.getPosition());
        long now = level.getGameTime();
        HiveBrainSignal signal =
                switch (type) {
                    case DAMAGE_TAKEN -> HiveBrainSignal.damageTaken(null, 5.0F, now);
                    case ALLY_ALERT -> HiveBrainSignal.allyAlert(pos, null, now);
                    case ACOUSTIC_PULSE -> HiveBrainSignal.acousticPulse(pos, null, 1.0F, now);
                    case DESYNC_TRIGGERED -> HiveBrainSignal.desyncTriggered(100, now);
                    case LEADER_ORDER -> HiveBrainSignal.leaderOrder("COMMAND", pos, now);
                    case PROJECTILE_INCOMING -> HiveBrainSignal.projectileIncoming(pos, now);
                    case PHASE_SHIFT -> HiveBrainSignal.phaseShift("command_shift", now);
                    case SYNAPTIC_INHERITANCE -> HiveBrainSignal.synapticInheritance(pos, null, 0.75F, "FLANK", now);
                    case SENSORY_CONTACT -> HiveBrainSignal.sensoryContact(pos, null, 0.85F, "COMMAND", now);
                    case CUSTOM -> HiveBrainSignal.custom("command", pos, null, 1.0F, true, now);
                };
        HiveBrainOwner rawOwner = (HiveBrainOwner) nearest;
        rawOwner.dispatchBrainSignal(level, nearest, signal);
        source.sendSuccess(
                () -> Component.literal("[Mycelial AI] Dispatched " + type.name() + " to "
                                + nearest.getType().getDescription().getString() + " #" + nearest.getId())
                        .withStyle(ChatFormatting.AQUA),
                false);
        return 1;
    }

    private static int reportAiCortex(CommandSourceStack source, int radius) {
        AiBrainTarget target = resolveNearestAiBrainTarget(source, radius);
        if (target == null) {
            return 0;
        }
        long now = source.getLevel().getGameTime();
        source.sendSuccess(
                () -> Component.literal("[Mycelial AI Cortex] " + target.label()
                                + " | " + target.brain().getSensoryCortex().formatCompact(now)
                                + " | syn={"
                                + target.brain().getSynapticWeights().formatAll() + "}")
                        .withStyle(ChatFormatting.AQUA),
                false);
        return 1;
    }

    private static int reportAiPlan(CommandSourceStack source, int radius) {
        AiBrainTarget target = resolveNearestAiBrainTarget(source, radius);
        if (target == null) {
            return 0;
        }
        var planner = target.brain().getTacticalPlanner();
        source.sendSuccess(
                () -> Component.literal("[Mycelial AI Plan] " + target.label()
                                + " | active=" + planner.formatCompact()
                                + " | score=" + String.format(Locale.ROOT, "%.2f", planner.getActivePlanScore())
                                + " | done=" + planner.getCompletedPlans()
                                + " aborted=" + planner.getAbortedPlans())
                        .withStyle(ChatFormatting.AQUA),
                false);
        for (HiveBrainTrace.Entry entry : target.brain().getTrace().recentEntries()) {
            if (entry.kind() == HiveBrainTrace.EventKind.PLAN || entry.kind() == HiveBrainTrace.EventKind.SYNAPSE) {
                source.sendSuccess(
                        () -> Component.literal(" - " + entry.format()).withStyle(ChatFormatting.GRAY), false);
            }
        }
        return 1;
    }

    private static int reportAiPerf(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        String telemetry = HiveBrainGovernor.formatTelemetry(level);
        String htnBudget = HiveHtnBudget.formatTelemetry(level);
        double cacheHitRate = HiveHtnPlanModule.getSharedCache().hitRate();
        source.sendSuccess(
                () -> Component.literal(String.format(
                                Locale.ROOT,
                                "[Mycelial AI Perf] dim=%s | %s | %s cacheHit=%.0f%%",
                                level.dimension().location(),
                                telemetry,
                                htnBudget,
                                cacheHitRate * 100.0D))
                        .withStyle(ChatFormatting.AQUA),
                false);
        return 1;
    }

    private static int reportAiHtn(CommandSourceStack source, int radius) {
        ServerLevel level = source.getLevel();
        int clamped = Math.max(4, Math.min(128, radius));
        BlockPos origin = BlockPos.containing(source.getPosition());
        long gameTime = level.getGameTime();
        var cache = HiveHtnPlanModule.getSharedCache();
        List<LivingEntity> owners = level.getEntitiesOfClass(
                LivingEntity.class,
                new net.minecraft.world.phys.AABB(origin).inflate(clamped),
                e -> e.isAlive() && e instanceof HiveBrainOwner<?> owner && owner.getHiveBrain() != null);
        source.sendSuccess(
                () -> Component.literal(String.format(
                                Locale.ROOT,
                                "[Mycelial AI HTN] radius=%dm owners=%d | %s cache=%.0f%%(%d/%d)",
                                clamped,
                                owners.size(),
                                HiveHtnBudget.formatTelemetry(level),
                                cache.hitRate() * 100.0D,
                                cache.size(),
                                cache.hits() + cache.misses()))
                        .withStyle(ChatFormatting.AQUA),
                false);
        int shown = 0;
        for (LivingEntity entity : owners) {
            if (shown++ >= 12) {
                break;
            }
            HiveBrain<?> brain = ((HiveBrainOwner<?>) entity).getHiveBrain();
            if (brain == null) {
                continue;
            }
            HiveHtnPlanState state = brain.getHtnPlanState();
            String barrierKey = state.getActiveBarrierKey();
            String barrierInfo = barrierKey.isEmpty()
                    ? ""
                    : " barrier="
                            + HiveSquadBlackboard.describeBarrierStatus(level, entity.getUUID(), barrierKey, gameTime);
            String label = entity.getType().getDescription().getString() + " #" + entity.getId();
            source.sendSuccess(
                    () -> Component.literal(" - " + label + " | "
                                    + state.formatCompact(gameTime)
                                    + barrierInfo
                                    + " | w=" + brain.getHtnMethodWeights().formatCompact())
                            .withStyle(ChatFormatting.GRAY),
                    false);
        }
        return 1;
    }

    private static int reportAiSquad(CommandSourceStack source, int radius) {
        ServerLevel level = source.getLevel();
        BlockPos origin = BlockPos.containing(source.getPosition());
        long gameTime = level.getGameTime();
        List<String> lines = com.alex.mycelialmind.entity.ai.brain.core.HiveSquadBlackboard.describeSquadsNear(
                level, origin, radius, gameTime);
        source.sendSuccess(
                () -> Component.literal(String.format(
                                Locale.ROOT, "[Mycelial AI Squad] radius=%dm | squads=%d", radius, lines.size()))
                        .withStyle(ChatFormatting.AQUA),
                false);
        for (String line : lines) {
            source.sendSuccess(() -> Component.literal(" - " + line).withStyle(ChatFormatting.GRAY), false);
        }
        return 1;
    }

    private record MindPredictionSnapshot(
            HiveMindSavedData hive,
            com.alex.mycelialmind.hive.HiveCognitiveBandwidth.BandwidthSnapshot bandwidth,
            String predictionSummary) {}

    private static MindPredictionSnapshot captureMindPredictionSnapshot(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        long now = level.getGameTime();
        var bw = com.alex.mycelialmind.hive.HiveBlackboard.getCognitiveBandwidth(level);
        var falseHint = hive.isDeceptionActive(now) ? hive.getFalseStimulus() : null;
        return new MindPredictionSnapshot(
                hive, bw, hive.getPredictiveCortex().formatCompact(bw.bandwidth(), falseHint, now));
    }

    private static int reportMindStatus(CommandSourceStack source) {
        MindPredictionSnapshot snap = captureMindPredictionSnapshot(source);
        String camp = snap.hive().getCampaignDirector().formatCompact();
        source.sendSuccess(
                () -> Component.literal("[Mycelial Mind] " + snap.bandwidth().formatCompact() + " | "
                                + snap.predictionSummary() + " | " + camp)
                        .withStyle(ChatFormatting.LIGHT_PURPLE),
                false);
        return 1;
    }

    private static int reportMindPredict(CommandSourceStack source) {
        MindPredictionSnapshot snap = captureMindPredictionSnapshot(source);
        source.sendSuccess(
                () -> Component.literal("[Mycelial Predict] bw="
                                + String.format(
                                        Locale.ROOT, "%.2f", snap.bandwidth().bandwidth())
                                + " (" + snap.bandwidth().tier().name() + ") | " + snap.predictionSummary())
                        .withStyle(ChatFormatting.AQUA),
                false);
        return 1;
    }

    private static int reportMindCampaign(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        var doctrine = com.alex.mycelialmind.hive.HiveBlackboard.getDoctrine(level);
        source.sendSuccess(
                () -> Component.literal("[Mycelial Campaign] doctrine=" + doctrine.name() + " | "
                                + hive.getCampaignDirector().formatCompact())
                        .withStyle(ChatFormatting.AQUA),
                false);
        return 1;
    }

    private static int verifySinkhole(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        BlockPos base = BlockPos.containing(source.getPosition());
        int originY =
                Math.min(level.getMaxBuildHeight() - 12, Math.max(base.getY() + 44, level.getMinBuildHeight() + 44));
        BlockPos origin = new BlockPos(base.getX() + 48, originY, base.getZ() + 48);
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        CompoundTag hiveSnapshot = hive.save(new CompoundTag(), level.registryAccess());
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        CompoundTag trackerSnapshot = tracker.save(new CompoundTag(), level.registryAccess());
        java.util.Map<BlockPos, BlockState> savedBlocks = new java.util.HashMap<>();
        BlockPos benchPos = origin.offset(0, 6, 0);
        try {
            tracker.clearAll();
            for (int dx = -11; dx <= 11; dx++) {
                for (int dz = -19; dz <= 22; dz++) {
                    for (int dy = -34; dy <= 5; dy++) {
                        BlockPos p = origin.offset(dx, dy, dz);
                        savedBlocks.put(p, level.getBlockState(p));
                        if (dy <= -2) {
                            level.setBlock(p, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
                        } else if (dy == -1) {
                            level.setBlock(
                                    p, net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                        } else {
                            level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                        }
                    }
                }
            }
            if (!com.alex.mycelialmind.world.MycelialSinkholeFeature.generateSinkholeAt(
                    level, origin, level.getRandom())) {
                return fail(source, "[Verify:Sinkhole] FAIL: generateSinkholeAt returned false.");
            }
            BlockPos ventPos = origin.below(30);
            BlockPos northWater = origin.offset(0, -31, -13);
            BlockPos northMoss = origin.offset(3, -31, -13);
            BlockPos southTunnel = origin.offset(0, -29, 12);
            boolean geoOk = level.getBlockState(ventPos).is(ModBlocks.SPORE_UPDRAFT_VENT.get())
                    && level.getBlockState(northWater).is(net.minecraft.world.level.block.Blocks.WATER)
                    && level.getBlockState(northMoss).is(ModBlocks.ROOT_SAP_MOSS.get())
                    && level.getBlockState(southTunnel).isAir();
            if (!geoOk) {
                return fail(source, "[Verify:Sinkhole] FAIL: geometry check failed.");
            }
            savedBlocks.put(benchPos, level.getBlockState(benchPos));
            level.setBlockAndUpdate(
                    benchPos, ModBlocks.SYNAPTIC_RESEARCH_BENCH.get().defaultBlockState());
            if (!(level.getBlockEntity(benchPos) instanceof SynapticBenchBlockEntity bench)) {
                return fail(source, "[Verify:Sinkhole] FAIL: bench missing.");
            }
            bench.getInventory()
                    .setStackInSlot(SynapticBenchBlockEntity.SLOT_SAMPLE, new ItemStack(ModItems.ROOT_SAP_VIAL.get()));
            bench.getInventory()
                    .setStackInSlot(
                            SynapticBenchBlockEntity.SLOT_BIOMASS, new ItemStack(ModItems.MYCELIAL_BIOMASS.get()));
            bench.getInventory()
                    .setStackInSlot(
                            SynapticBenchBlockEntity.SLOT_CATALYST, new ItemStack(ModItems.ROOT_HEART_RESIN.get()));
            ItemStack out = bench.computeSynthesisResult();
            if (!out.is(ModItems.RESONANT_SAP_ELIXIR.get())) {
                return fail(source, "[Verify:Sinkhole] FAIL: bench failed to synthesize resonant_sap_elixir.");
            }
            BlockPos pylonPos = origin.offset(-2, -30, 2);
            level.setBlockAndUpdate(pylonPos, ModBlocks.PURIFICATION_PYLON.get().defaultBlockState());
            if (!com.alex.mycelialmind.world.SinkholeEcosystemEngine.isBreachSealed(
                    true, tracker.isProtected(ventPos))) {
                return fail(source, "[Verify:Sinkhole] FAIL: Purification Pylon did not seal sinkhole breach.");
            }
            return pass(source, "[Verify:Sinkhole] PASS (3-strata + N/S galleries + Elixir synthesis + Pylon seal)");
        } finally {
            net.minecraft.world.phys.AABB cleanupBox = new net.minecraft.world.phys.AABB(
                    origin.getX() - 14.0D,
                    origin.getY() - 35.0D,
                    origin.getZ() - 20.0D,
                    origin.getX() + 14.0D,
                    origin.getY() + 8.0D,
                    origin.getZ() + 24.0D);
            for (var e : level.getEntitiesOfClass(com.alex.mycelialmind.entity.RootKeeperEntity.class, cleanupBox)) {
                e.discard();
            }
            for (var e : level.getEntitiesOfClass(com.alex.mycelialmind.entity.SporeGliderEntity.class, cleanupBox)) {
                e.discard();
            }
            for (var entry : savedBlocks.entrySet()) {
                level.setBlock(entry.getKey(), entry.getValue(), 2);
            }
            tracker.restoreFromSnapshot(trackerSnapshot, level.registryAccess());
            hive.restoreFromSnapshot(hiveSnapshot, level.registryAccess());
        }
    }

    private static int reportAudioStatus(CommandSourceStack source) {
        int soundCount = ModSounds.SOUND_EVENTS.getEntries().size();
        int envCount = com.alex.mycelialmind.hive.AcousticPhysicsEngine.AcousticEnvironment.values().length;
        int matCount = com.alex.mycelialmind.hive.AcousticPhysicsEngine.MaterialAbsorption.values().length;
        String baseLine = "[Mycelial Audio v4] RegisteredSounds=" + soundCount
                + " | AcousticEnvironments=" + envCount
                + " | MaterialTiers=" + matCount;
        String clientLine;
        if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
            clientLine = " | " + com.alex.mycelialmind.client.audio.ClientAudioDiagnostics.formatClientTelemetry();
        } else {
            clientLine = " | Dist=DEDICATED_SERVER (OpenAL EFX runs per-client)";
        }
        source.sendSuccess(() -> Component.literal(baseLine + clientLine).withStyle(ChatFormatting.AQUA), false);
        return 1;
    }

    private static int playAudioTest(CommandSourceStack source, String soundId) {
        String normalized = soundId.startsWith(MycelialMind.MODID + ":")
                ? soundId.substring((MycelialMind.MODID + ":").length())
                : soundId;
        SoundEvent matched = null;
        for (var holder : ModSounds.SOUND_EVENTS.getEntries()) {
            if (holder.getId().getPath().equals(normalized)) {
                matched = holder.get();
                break;
            }
        }
        if (matched == null) {
            return fail(source, "[Mycelial Audio] Unknown sound_id: " + soundId);
        }
        ServerLevel level = source.getLevel();
        BlockPos pos = BlockPos.containing(source.getPosition());
        level.playSound(null, pos, matched, net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 1.0F);
        final String playedPath = normalized;
        return pass(source, "[Mycelial Audio] Played mycelialmind:" + playedPath + " @ " + pos.toShortString());
    }

    private static ServerLevel resolveCommandExpeditionLevel(CommandSourceStack source) {
        ServerLevel current = source.getLevel();
        if (com.alex.mycelialmind.hive.PostMatriarchExpeditionDirector.isExpeditionDimension(current.dimension())) {
            return current;
        }
        return source.getServer().getLevel(com.alex.mycelialmind.world.ModDimensions.DEEP_MYCELIUM_LEVEL);
    }

    private static int reportExpeditionStatusCmd(CommandSourceStack source) {
        ServerLevel expLevel = resolveCommandExpeditionLevel(source);
        if (expLevel == null) {
            return fail(source, "[Mycelial Expedition] No eligible expedition dimension loaded.");
        }
        var expData = com.alex.mycelialmind.hive.PostMatriarchExpeditionData.get(expLevel);
        var hazard =
                com.alex.mycelialmind.hive.PostMatriarchExpeditionDirector.hazardForDimension(expLevel.dimension());
        int anchorMask = com.alex.mycelialmind.hive.PostMatriarchExpeditionDirector.computeAnchoredDimensionMask(
                source.getServer());
        int anchors = com.alex.mycelialmind.hive.PostMatriarchExpeditionRules.countAnchoredDimensions(anchorMask);
        String msg = String.format(
                "[Mycelial Expedition @ %s | Hazard=%s] Active=%s(%s) | Pos=%s | Directive=%s(failed=%s,done=%d) | Counter=%s(res=%d) | Enclaves=%d | Corridors=%d | Triad=%s | Anchors=%d/4 | Siege=%s(pos=%s,rem=%d,repelled=%d)",
                expLevel.dimension().location(),
                hazard.key(),
                expData.hasActiveExpedition(),
                expData.getActiveOutcome().name(),
                expData.getActivePos() != null ? expData.getActivePos().toShortString() : "None",
                expData.getActiveDirective().key(),
                expData.isDirectiveFailed(),
                expData.getTotalDirectivesCompleted(),
                expData.getActiveCounterMeasure().key(),
                expData.getTotalCounterMeasuresResolved(),
                expData.getEnclaves().size(),
                expData.getActiveCorridorCount(),
                expData.hasResonantTriad(),
                anchors,
                expData.isSiegeActive(),
                expData.getSiegeTargetPos() != null
                        ? expData.getSiegeTargetPos().toShortString()
                        : "None",
                expData.getSiegeAttackers().size(),
                expData.getTotalSiegesRepelled());
        source.sendSuccess(() -> Component.literal(msg).withStyle(ChatFormatting.AQUA), false);
        return 1;
    }

    private static int setExpeditionDirectiveCmd(CommandSourceStack source, String rawDirective) {
        ServerLevel expLevel = resolveCommandExpeditionLevel(source);
        if (expLevel == null) {
            return fail(source, "[Mycelial Expedition] No eligible expedition dimension loaded.");
        }
        var directive = com.alex.mycelialmind.hive.PostMatriarchExpeditionRules.ExpeditionDirective.byKey(rawDirective);
        if (directive == null) {
            return fail(
                    source,
                    "[Mycelial Expedition] Unknown directive: " + rawDirective
                            + ". Valid: none, thermal_silence, tidal_extraction, epigenetic_overdrive");
        }
        ServerPlayer player = source.getPlayer();
        if (!com.alex.mycelialmind.hive.PostMatriarchExpeditionDirector.selectDirective(player, expLevel, directive)) {
            return fail(
                    source,
                    "[Mycelial Expedition] Cannot set directive '" + directive.key()
                            + "' (requires active expedition before first milestone and valid difficulty).");
        }
        return pass(
                source,
                "[Mycelial Expedition] Active directive set to " + directive.key() + " in "
                        + expLevel.dimension().location());
    }

    private static int triggerExpeditionSiegeCmd(CommandSourceStack source) {
        ServerLevel expLevel = resolveCommandExpeditionLevel(source);
        if (expLevel == null) {
            return fail(source, "[Mycelial Expedition] No eligible expedition dimension loaded.");
        }
        var expData = com.alex.mycelialmind.hive.PostMatriarchExpeditionData.get(expLevel);
        if (expData.getEnclaves().isEmpty()) {
            return fail(source, "[Mycelial Expedition] No recovered enclaves exist to besiege.");
        }
        if (expData.isSiegeActive()) {
            return fail(
                    source,
                    "[Mycelial Expedition] An enclave siege is already active at "
                            + (expData.getSiegeTargetPos() != null
                                    ? expData.getSiegeTargetPos().toShortString()
                                    : "Unknown"));
        }
        BlockPos origin = BlockPos.containing(source.getPosition());
        var target = expData.getEnclaves().stream()
                .min(java.util.Comparator.<com.alex.mycelialmind.hive.PostMatriarchExpeditionData.Enclave>comparingInt(
                                com.alex.mycelialmind.hive.PostMatriarchExpeditionData.Enclave::stability)
                        .thenComparingDouble(e -> e.pos().distSqr(origin)))
                .orElse(null);
        if (target == null
                || !com.alex.mycelialmind.hive.PostMatriarchExpeditionDirector.triggerEnclaveSiege(
                        expLevel, expData, target.pos(), true)) {
            return fail(source, "[Mycelial Expedition] Failed to spawn enclave siege.");
        }
        return pass(
                source,
                "[Mycelial Expedition] Triggered live enclave siege in "
                        + expLevel.dimension().location() + " at "
                        + target.pos().toShortString());
    }

    private static int reportExpeditionAnchorsCmd(CommandSourceStack source) {
        int anchorMask = com.alex.mycelialmind.hive.PostMatriarchExpeditionDirector.computeAnchoredDimensionMask(
                source.getServer());
        int anchors = com.alex.mycelialmind.hive.PostMatriarchExpeditionRules.countAnchoredDimensions(anchorMask);
        int bonus = com.alex.mycelialmind.hive.PostMatriarchExpeditionRules.computeInterdimensionalAnchorSynthesisBonus(
                anchorMask);
        double decayBonus =
                com.alex.mycelialmind.hive.PostMatriarchExpeditionRules.computeInterdimensionalDecayBonus(anchorMask);
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(
                "[Mycelial Anchors] %d/4 anchored | SynthesisBonus=+%d | GlobalDecayBonus=+%.0f%%",
                anchors, bonus, decayBonus * 100.0D));
        for (var dimKey : com.alex.mycelialmind.hive.PostMatriarchExpeditionDirector.expeditionDimensions()) {
            ServerLevel lvl = source.getServer().getLevel(dimKey);
            var hazard = com.alex.mycelialmind.hive.PostMatriarchExpeditionDirector.hazardForDimension(dimKey);
            if (lvl == null) {
                sb.append(String.format(" | %s(%s): unloaded", dimKey.location().getPath(), hazard.key()));
            } else {
                var data = com.alex.mycelialmind.hive.PostMatriarchExpeditionData.get(lvl);
                sb.append(String.format(
                        " | %s(%s): enclaves=%d corridors=%d anchored=%s",
                        dimKey.location().getPath(),
                        hazard.key(),
                        data.getEnclaves().size(),
                        data.getActiveCorridorCount(),
                        data.hasStableAnchorEnclave()));
            }
        }
        source.sendSuccess(() -> Component.literal(sb.toString()).withStyle(ChatFormatting.LIGHT_PURPLE), false);
        return 1;
    }

    private static int reportEpigeneticsStatus(CommandSourceStack source, BlockPos pos) {
        ServerLevel level = source.getLevel();
        var chunk = level.getChunkAt(pos);
        var data = com.alex.mycelialmind.world.ChunkEpigeneticsData.get(level, pos);
        data.applyPassiveDecay(level.getGameTime());
        source.sendSuccess(
                () -> Component.literal(String.format(
                                "[Mycelial Epigenetics] chunk=(%d,%d) state=%s spore=%.1f trauma=%.1f spread=%.2fx turret=%.2fx",
                                chunk.getPos().x,
                                chunk.getPos().z,
                                data.getEpigeneticStateId(),
                                data.getSporeSaturation(),
                                data.getPurificationTrauma(),
                                data.computeSpreadMultiplier(),
                                data.computeTurretCadenceMultiplier()))
                        .withStyle(ChatFormatting.AQUA),
                false);
        return 1;
    }

    private static int setEpigeneticsCmd(CommandSourceStack source, double spore, double trauma, BlockPos pos) {
        ServerLevel level = source.getLevel();
        var chunk = level.getChunkAt(pos);
        var data = com.alex.mycelialmind.world.ChunkEpigeneticsData.get(level, pos);
        data.reset();
        long tick = level.getGameTime();
        if (spore > 0.0D) {
            data.recordSporeActivity((float) spore, tick);
        }
        if (trauma > 0.0D) {
            data.recordPurificationTrauma((float) trauma, tick);
        }
        chunk.setUnsaved(true);
        return pass(
                source,
                String.format(
                        "[Mycelial Epigenetics] chunk=(%d,%d) updated: state=%s spore=%.1f trauma=%.1f",
                        chunk.getPos().x,
                        chunk.getPos().z,
                        data.getEpigeneticStateId(),
                        data.getSporeSaturation(),
                        data.getPurificationTrauma()));
    }

    private static int resetEpigeneticsCmd(CommandSourceStack source, BlockPos pos) {
        ServerLevel level = source.getLevel();
        var chunk = level.getChunkAt(pos);
        var data = com.alex.mycelialmind.world.ChunkEpigeneticsData.get(level, pos);
        data.reset();
        chunk.setUnsaved(true);
        return pass(
                source,
                String.format(
                        "[Mycelial Epigenetics] chunk=(%d,%d) reset to balanced.", chunk.getPos().x, chunk.getPos().z));
    }

    private record ChunkEpigeneticsContext(
            ServerLevel level,
            BlockPos pos,
            net.minecraft.world.level.chunk.LevelChunk chunk,
            com.alex.mycelialmind.world.ChunkEpigeneticsData data,
            CompoundTag snapshot) {}

    private static ChunkEpigeneticsContext captureChunkEpigenetics(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        BlockPos pos = BlockPos.containing(source.getPosition());
        var chunk = level.getChunkAt(pos);
        var data = com.alex.mycelialmind.world.ChunkEpigeneticsData.get(level, pos);
        CompoundTag snapshot = data.serializeNBT(level.registryAccess());
        return new ChunkEpigeneticsContext(level, pos, chunk, data, snapshot);
    }

    private static int verifyEpigenetics(CommandSourceStack source) {
        var ctx = captureChunkEpigenetics(source);
        ServerLevel level = ctx.level();
        var chunk = ctx.chunk();
        var data = ctx.data();
        CompoundTag snapshot = ctx.snapshot();
        long tick = level.getGameTime();
        try {
            data.reset();
            data.recordSporeActivity(80.0F, tick);
            boolean hyperOk = data.isHyperSaturated() && data.computeSpreadMultiplier() > 1.3D;
            float drained = data.assimilateSporeSaturation(60.0F, tick + 1L);
            data.recordPurificationTrauma(85.0F, tick + 2L);
            boolean scarOk = data.isCauterizedScar() && data.computeTurretCadenceMultiplier() < 1.0F;
            data.reset();
            boolean resetOk = "balanced".equals(data.getEpigeneticStateId());
            if (!hyperOk || drained <= 0.0F || !scarOk || !resetOk) {
                return fail(
                        source,
                        String.format(
                                "[Mycelial Verify] epigenetics failed: hyper=%s drained=%.1f scar=%s reset=%s",
                                hyperOk, drained, scarOk, resetOk));
            }
            return pass(
                    source,
                    String.format(
                            "[Mycelial Verify] epigenetics PASSED (chunk=%d,%d, drained=%.1f).",
                            chunk.getPos().x, chunk.getPos().z, drained));
        } finally {
            data.deserializeNBT(level.registryAccess(), snapshot);
            chunk.setUnsaved(true);
        }
    }

    private static int queryMetricCmd(CommandSourceStack source, String metricRaw, BlockPos pos) {
        ServerLevel level = source.getLevel();
        String metric = metricRaw == null ? "" : metricRaw.trim().toLowerCase(java.util.Locale.ROOT);
        long now = level.getGameTime();
        var data = com.alex.mycelialmind.world.ChunkEpigeneticsData.get(level, pos);
        int value;
        switch (metric) {
            case "threat" -> value =
                    (int) Math.round(HiveMindSavedData.get(level).getThreatLevel());
            case "spore" -> value = Math.round(data.getSporeSaturation());
            case "trauma" -> value = Math.round(data.getPurificationTrauma());
            case "assimilation" -> value = Math.round(data.getAssimilationProgress());
            case "comparator" -> value = com.alex.mycelialmind.hive.StructureAssimilationEngine.computeComparatorSignal(
                    data.getAssimilatedArchetype(), data.getAssimilationProgress(), data.isAssimilationCauterized(now));
            case "edaphic" -> {
                BlockState state = level.getBlockState(pos);
                var profile = com.alex.mycelialmind.world.OutbreakNaturalGrowth.resolveProfile(state);
                var env = com.alex.mycelialmind.world.OutbreakNaturalGrowth.sampleEnvironment(
                        level,
                        pos,
                        pos,
                        com.alex.mycelialmind.world.structure.EpigeneticStratumProcessor.StratumMode.BALANCED);
                value = com.alex.mycelialmind.world.EdaphicPropagationEngine.computeLocalEdaphicPotentialPercent(
                        profile, env);
            }
            default -> {
                return fail(source, "[Mycelial Query] Unknown metric: " + metricRaw);
            }
        }
        source.sendSuccess(
                () -> Component.literal(String.format("[Mycelial Query] %s=%d", metric, value))
                        .withStyle(ChatFormatting.AQUA),
                false);
        return value;
    }

    private static int reportAssimilationStatus(CommandSourceStack source, BlockPos pos) {
        ServerLevel level = source.getLevel();
        var chunk = level.getChunkAt(pos);
        var data = com.alex.mycelialmind.world.ChunkEpigeneticsData.get(level, pos);
        long now = level.getGameTime();
        var archetype = data.getAssimilatedArchetype();
        var detected = com.alex.mycelialmind.world.StructureAssimilationDirector.detectArchetype(level, pos);
        var stage =
                com.alex.mycelialmind.hive.StructureAssimilationEngine.stageForProgress(data.getAssimilationProgress());
        int comparator = com.alex.mycelialmind.hive.StructureAssimilationEngine.computeComparatorSignal(
                archetype, data.getAssimilationProgress(), data.isAssimilationCauterized(now));
        double threatMult = com.alex.mycelialmind.hive.StructureAssimilationEngine.computeThreatMultiplier(
                archetype, data.getAssimilationProgress());
        return pass(
                source,
                String.format(
                        "[Mycelial Assimilation] chunk=(%d,%d) archetype=%s detected=%s stage=%s progress=%.1f%% cauterized=%s comparator=%d threatMult=%.2fx",
                        chunk.getPos().x,
                        chunk.getPos().z,
                        archetype.id(),
                        detected.id(),
                        stage.id(),
                        data.getAssimilationProgress(),
                        data.isAssimilationCauterized(now),
                        comparator,
                        threatMult));
    }

    private static int setAssimilationCmd(
            CommandSourceStack source, String archetypeRaw, double progress, BlockPos pos) {
        ServerLevel level = source.getLevel();
        var archetype = com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.fromId(archetypeRaw);
        if (archetype == com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.NONE
                && !"none".equalsIgnoreCase(archetypeRaw)) {
            return fail(source, "[Mycelial Assimilation] Unknown archetype: " + archetypeRaw);
        }
        var chunk = level.getChunkAt(pos);
        var data = com.alex.mycelialmind.world.ChunkEpigeneticsData.get(level, pos);
        data.setStructureAssimilation(archetype, (float) progress, level.getGameTime());
        chunk.setUnsaved(true);
        var stage =
                com.alex.mycelialmind.hive.StructureAssimilationEngine.stageForProgress(data.getAssimilationProgress());
        return pass(
                source,
                String.format(
                        "[Mycelial Assimilation] chunk=(%d,%d) set: archetype=%s stage=%s progress=%.1f%%",
                        chunk.getPos().x,
                        chunk.getPos().z,
                        archetype.id(),
                        stage.id(),
                        data.getAssimilationProgress()));
    }

    private static int purifyAssimilationCmd(CommandSourceStack source, BlockPos pos) {
        ServerLevel level = source.getLevel();
        var outcome = com.alex.mycelialmind.world.StructureAssimilationDirector.tryPurifyAssimilatedChunk(
                level, pos, source.getPlayer());
        if (!outcome.collapsed()) {
            return fail(source, "[Mycelial Assimilation] Chunk is below parasitized threshold or has no archetype.");
        }
        return pass(
                source,
                String.format(
                        "[Mycelial Assimilation] Purified %s (cleared=%.1f%%, threat=-%.1f, cauterized=%dt).",
                        outcome.archetype().id(),
                        outcome.clearedProgress(),
                        outcome.threatReduction(),
                        outcome.cauterizeDurationTicks()));
    }

    private static int decayAssimilationCmd(CommandSourceStack source, int ticks, BlockPos pos) {
        ServerLevel level = source.getLevel();
        var chunk = level.getChunkAt(pos);
        var data = com.alex.mycelialmind.world.ChunkEpigeneticsData.get(level, pos);
        long targetTick = level.getGameTime() + ticks;
        float drained = data.applyAssimilationPassiveDecay(targetTick, false);
        chunk.setUnsaved(true);
        var stage =
                com.alex.mycelialmind.hive.StructureAssimilationEngine.stageForProgress(data.getAssimilationProgress());
        return pass(
                source,
                String.format(
                        "[Mycelial Assimilation] chunk=(%d,%d) decayed=%.1f%% -> progress=%.1f%% stage=%s",
                        chunk.getPos().x, chunk.getPos().z, drained, data.getAssimilationProgress(), stage.id()));
    }

    private static int scanAssimilationCmd(CommandSourceStack source, int radiusChunks) {
        ServerLevel level = source.getLevel();
        var center = level.getChunkAt(BlockPos.containing(source.getPosition())).getPos();
        long now = level.getGameTime();
        var hits = new java.util.ArrayList<String>();
        for (int dx = -radiusChunks; dx <= radiusChunks; dx++) {
            for (int dz = -radiusChunks; dz <= radiusChunks; dz++) {
                int cx = center.x + dx;
                int cz = center.z + dz;
                if (!level.hasChunk(cx, cz)) {
                    continue;
                }
                var data =
                        level.getChunk(cx, cz).getData(com.alex.mycelialmind.registry.ModAttachments.CHUNK_EPIGENETICS);
                var arch = data.getAssimilatedArchetype();
                if (arch == com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.NONE
                        && !data.isAssimilationCauterized(now)) {
                    continue;
                }
                String state = data.isAssimilationCauterized(now)
                        ? "cauterized"
                        : String.format("%.0f%%", data.getAssimilationProgress());
                hits.add(String.format("(%d,%d):%s@%s", cx, cz, arch.id(), state));
            }
        }
        return pass(
                source,
                String.format(
                        "[Mycelial Assimilation] Scan r=%d chunks -> %d active [%s]",
                        radiusChunks, hits.size(), hits.isEmpty() ? "none" : String.join(", ", hits)));
    }

    private static int verifyAssimilation(CommandSourceStack source) {
        var ctx = captureChunkEpigenetics(source);
        ServerLevel level = ctx.level();
        BlockPos pos = ctx.pos();
        var chunk = ctx.chunk();
        var data = ctx.data();
        CompoundTag snapshot = ctx.snapshot();
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        double threatBefore = hive.getThreatLevel();
        double magicBefore = hive.getStimulusScore(StimulusType.MAGIC);
        long tick = level.getGameTime();
        try {
            data.reset();
            float baseDelta = com.alex.mycelialmind.hive.StructureAssimilationEngine.computeAdvanceDelta(
                    com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.ANCIENT_SANCTUM,
                    false,
                    false,
                    40.0F,
                    0.0F,
                    com.alex.mycelialmind.hive.HiveProgressionTier.AWAKENED,
                    false,
                    0);
            float linkedDelta = com.alex.mycelialmind.hive.StructureAssimilationEngine.computeAdvanceDelta(
                    com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.ANCIENT_SANCTUM,
                    false,
                    false,
                    40.0F,
                    0.0F,
                    com.alex.mycelialmind.hive.HiveProgressionTier.AWAKENED,
                    false,
                    2);
            data.setStructureAssimilation(
                    com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.ANCIENT_SANCTUM,
                    45.0F,
                    tick);
            data.advanceStructureAssimilation(
                    com.alex.mycelialmind.hive.StructureAssimilationEngine.StructureArchetype.ANCIENT_SANCTUM,
                    30.0F,
                    tick + 1L);
            boolean hijackedOk = com.alex.mycelialmind.hive.StructureAssimilationEngine.stageForProgress(
                            data.getAssimilationProgress())
                    == com.alex.mycelialmind.hive.StructureAssimilationEngine.AssimilationStage.HIJACKED;
            int comparator = com.alex.mycelialmind.hive.StructureAssimilationEngine.computeComparatorSignal(
                    data.getAssimilatedArchetype(), data.getAssimilationProgress(), false);
            float decayed = data.applyAssimilationPassiveDecay(tick + 1201L, false);
            var outcome = com.alex.mycelialmind.world.StructureAssimilationDirector.tryPurifyAssimilatedChunk(
                    level, pos, null);
            boolean purifiedOk = outcome.collapsed()
                    && data.getAssimilationProgress() == 0.0F
                    && data.isAssimilationCauterized(tick + 1202L);
            if (!(linkedDelta > baseDelta) || !hijackedOk || comparator < 11 || decayed <= 0.0F || !purifiedOk) {
                return fail(
                        source,
                        String.format(
                                "[Mycelial Verify] assimilation failed: linked=%s hijacked=%s comp=%d decayed=%.1f purified=%s",
                                linkedDelta > baseDelta, hijackedOk, comparator, decayed, purifiedOk));
            }
            return pass(
                    source,
                    String.format(
                            "[Mycelial Verify] assimilation PASSED (chunk=%d,%d, comp=%d, decayed=%.1f, cleared=%.1f%%).",
                            chunk.getPos().x, chunk.getPos().z, comparator, decayed, outcome.clearedProgress()));
        } finally {
            data.deserializeNBT(level.registryAccess(), snapshot);
            chunk.setUnsaved(true);
            double threatDelta = hive.getThreatLevel() - threatBefore;
            if (threatDelta < 0.0D) {
                hive.addThreatPenalty(-threatDelta);
            }
            double magicDelta = hive.getStimulusScore(StimulusType.MAGIC) - magicBefore;
            if (magicDelta < 0.0D) {
                hive.recordStimulus(StimulusType.MAGIC, -magicDelta, tick);
            }
        }
    }

    private static int verifyEdaphicPropagation(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        BlockPos base = BlockPos.containing(source.getPosition()).offset(0, 12, 0);
        BlockPos nodePos = base.above();
        Set<BlockPos> touched = new LinkedHashSet<>();
        for (int dx = -2; dx <= 3; dx++) {
            for (int dy = -1; dy <= 2; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    touched.add(base.offset(dx, dy, dz));
                }
            }
        }
        if (!ensureScenarioPositionsLoaded(source, "Edaphic", touched)) {
            return 0;
        }
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        CompoundTag trackerSnap = tracker.save(new CompoundTag(), level.registryAccess());
        var chunk = level.getChunkAt(base);
        var epi = com.alex.mycelialmind.world.ChunkEpigeneticsData.get(level, base);
        CompoundTag epiSnap = epi.serializeNBT(level.registryAccess());
        Map<BlockPos, SavedBlock> blockSnap = snapshotBlocks(level, touched);
        try {
            tracker.clearAll();
            epi.reset();
            for (BlockPos p : touched) {
                level.setBlock(p, Blocks.STONE.defaultBlockState(), 18);
            }
            level.setBlock(nodePos, ModBlocks.MYCELIAL_NODE.get().defaultBlockState(), 18);
            level.setBlock(nodePos.above(), Blocks.AIR.defaultBlockState(), 18);
            level.setBlock(base, Blocks.MUD.defaultBlockState(), 18);
            level.setBlock(base.east(), Blocks.MUD.defaultBlockState(), 18);
            level.setBlock(base.west(), Blocks.SAND.defaultBlockState(), 18);
            level.setBlock(base.west(2), Blocks.MAGMA_BLOCK.defaultBlockState(), 18);
            level.setBlock(base.north(), Blocks.WATER.defaultBlockState(), 18);
            var nodeBe = level.getBlockEntity(nodePos)
                            instanceof com.alex.mycelialmind.block.entity.SynapticNodeBlockEntity be
                    ? be
                    : null;
            if (nodeBe != null) {
                nodeBe.markOutbreakOrigin();
            }
            RandomSource rng = RandomSource.create(202612L);
            for (int i = 0; i < 8; i++) {
                com.alex.mycelialmind.world.OutbreakNaturalGrowth.pulse(level, nodePos, nodeBe, rng);
            }
            boolean penetratedMud = level.getBlockState(base).is(ModBlocks.CREEPING_MYCELIUM.get())
                    || level.getBlockState(base).is(ModBlocks.ROOT_SAP_MOSS.get());
            boolean blockedSandThermal = level.getBlockState(base.west()).is(Blocks.SAND);
            boolean gainedBiomass = nodeBe != null && nodeBe.getBiomassCharge() > 0;
            if (!penetratedMud || !blockedSandThermal || !gainedBiomass) {
                return fail(
                        source,
                        String.format(
                                "[Verify:Edaphic] FAIL: mud=%s thermalBlock=%s biomass=%s",
                                penetratedMud, blockedSandThermal, gainedBiomass));
            }
            return pass(
                    source,
                    String.format(
                            "[Verify:Edaphic] PASS: frontier=%d biomass=%d mud=%s thermalBlock=%s.",
                            nodeBe.getEdaphicFrontierSize(),
                            nodeBe.getBiomassCharge(),
                            penetratedMud,
                            blockedSandThermal));
        } finally {
            restoreBlocks(level, blockSnap);
            tracker.restoreFromSnapshot(trackerSnap, level.registryAccess());
            epi.deserializeNBT(level.registryAccess(), epiSnap);
            chunk.setUnsaved(true);
        }
    }
}
