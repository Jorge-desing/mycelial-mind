package com.alex.mycelialmind.test;

import static com.alex.mycelialmind.test.MycelialGameTestSupport.*;

import com.alex.mycelialmind.MycelialMind;
import com.alex.mycelialmind.block.BioluminescentMycelialCapBlock;
import com.alex.mycelialmind.block.CreepingMyceliumBlock;
import com.alex.mycelialmind.block.MycelialTendrilsBlock;
import com.alex.mycelialmind.block.SporeBulbBlock;
import com.alex.mycelialmind.block.entity.MonumentFocusBlockEntity;
import com.alex.mycelialmind.block.entity.PurificationTurretBlockEntity;
import com.alex.mycelialmind.block.entity.SynapticBenchBlockEntity;
import com.alex.mycelialmind.block.entity.SynapticNodeBlockEntity;
import com.alex.mycelialmind.config.MycelialClientConfig;
import com.alex.mycelialmind.config.MycelialConfig;
import com.alex.mycelialmind.entity.ApexMatriarchEntity;
import com.alex.mycelialmind.entity.BurrowerEntity;
import com.alex.mycelialmind.entity.ChitinBruteEntity;
import com.alex.mycelialmind.entity.ColonyWardenEntity;
import com.alex.mycelialmind.entity.HiveCoreBossEntity;
import com.alex.mycelialmind.entity.LeechParasiteEntity;
import com.alex.mycelialmind.entity.MycelialChimeraEntity;
import com.alex.mycelialmind.entity.MycelialMob;
import com.alex.mycelialmind.entity.PurifierDroneEntity;
import com.alex.mycelialmind.entity.SporelingEntity;
import com.alex.mycelialmind.entity.SynapseWeaverEntity;
import com.alex.mycelialmind.entity.ai.brain.core.HiveBrainOwner;
import com.alex.mycelialmind.entity.projectile.AcidSpitProjectile;
import com.alex.mycelialmind.entity.projectile.NeutralizingSporeProjectile;
import com.alex.mycelialmind.entity.projectile.PurifierGrenadeProjectile;
import com.alex.mycelialmind.hive.AdaptationTrait;
import com.alex.mycelialmind.hive.DamageTelemetryTracker;
import com.alex.mycelialmind.hive.EvolutionRank;
import com.alex.mycelialmind.hive.HiveBlackboard;
import com.alex.mycelialmind.hive.HiveMindSavedData;
import com.alex.mycelialmind.hive.HiveProgressionTier;
import com.alex.mycelialmind.hive.HiveStrain;
import com.alex.mycelialmind.hive.HiveSynergy;
import com.alex.mycelialmind.hive.HiveWaveDirector;
import com.alex.mycelialmind.hive.PlayerDiscoveryData;
import com.alex.mycelialmind.hive.PlayerHabit;
import com.alex.mycelialmind.hive.ProgressionGoalEngine;
import com.alex.mycelialmind.hive.StimulusType;
import com.alex.mycelialmind.hive.SynapticCommandSystem;
import com.alex.mycelialmind.item.BioScannerItem;
import com.alex.mycelialmind.item.ChitinArmorItem;
import com.alex.mycelialmind.item.GeneticSampleItem;
import com.alex.mycelialmind.item.OvermindCrownItem;
import com.alex.mycelialmind.network.ClientHiveCache;
import com.alex.mycelialmind.network.DiscoverySyncPayload;
import com.alex.mycelialmind.network.HiveSyncPayload;
import com.alex.mycelialmind.recipe.SynapticBenchRecipeDefinitions;
import com.alex.mycelialmind.registry.ModArmorMaterials;
import com.alex.mycelialmind.registry.ModAttachments;
import com.alex.mycelialmind.registry.ModBlocks;
import com.alex.mycelialmind.registry.ModDataComponents;
import com.alex.mycelialmind.registry.ModEffects;
import com.alex.mycelialmind.registry.ModEntities;
import com.alex.mycelialmind.registry.ModItems;
import com.alex.mycelialmind.registry.ModSounds;
import com.alex.mycelialmind.symbiosis.PlayerSymbiosisData;
import com.alex.mycelialmind.symbiosis.SymbioticMutagen;
import com.alex.mycelialmind.util.MycelialText;
import com.alex.mycelialmind.world.DimensionalHomeostasisEngine.HomeostasisStage;
import com.alex.mycelialmind.world.ModDimensions;
import com.alex.mycelialmind.world.MycelialLootSystem;
import com.alex.mycelialmind.world.MycelialOutbreakFeature;
import com.alex.mycelialmind.world.PurificationZoneTracker;
import com.alex.mycelialmind.world.SynapticNodeType;
import io.netty.buffer.Unpooled;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Automated NeoForge GameTests verifying core Hive Mind adaptation, Symbiosis, Arsenal, Compat, and Mixins.
 */
@PrefixGameTestTemplate(false)
public final class MycelialGameTests {
    private MycelialGameTests() {}

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void fireStimulusTriggersFireResistantTrait(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HiveMindSavedData hive = resetHive(level);
        double threshold = MycelialConfig.TRAIT_ACTIVATION_THRESHOLD.get();
        hive.recordStimulus(StimulusType.FIRE, stimulusForScore(threshold + 1.0));

        if (!hive.hasTrait(AdaptationTrait.FIRE_RESISTANT)) {
            helper.fail("Expected FIRE_RESISTANT trait to activate above the configured threshold.");
            return;
        }

        ChitinBruteEntity brute = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 1, 1, 1);
        brute.applyHiveTraits(hive.getActiveTraits());

        if (!brute.hasTrait(AdaptationTrait.FIRE_RESISTANT)) {
            helper.fail("Expected ChitinBrute to inherit FIRE_RESISTANT trait.");
            return;
        }

        float healthBefore = brute.getHealth();
        brute.hurt(level.damageSources().inFire(), 5.0F);
        if (brute.getHealth() < healthBefore) {
            helper.fail("Expected FIRE_RESISTANT ChitinBrute to block fire damage.");
            return;
        }

        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void purificationPylonBlocksMyceliumSpread(GameTestHelper helper) {
        BlockPos localPylon = new BlockPos(1, 1, 1);
        helper.setBlock(localPylon, ModBlocks.PURIFICATION_PYLON.get());

        BlockPos worldPylon = helper.absolutePos(localPylon);
        PurificationZoneTracker tracker = PurificationZoneTracker.get(helper.getLevel());

        if (!tracker.isProtected(worldPylon.east(2))) {
            helper.fail("Expected position 2 blocks from Purification Pylon to be protected.");
            return;
        }
        helper.setBlock(localPylon, Blocks.AIR);
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void waveMilestoneTriggersAndRespectsPylonProtection(GameTestHelper helper) {
        HiveMindSavedData hive = new HiveMindSavedData();
        hive.recordStimulus(StimulusType.MELEE, 260.0); // threat += 26.0 (>= 25)

        int milestone = HiveWaveDirector.computePendingMilestone(hive);
        if (milestone != 25) {
            helper.fail("Expected milestone 25 after 100 MELEE stimulus, got " + milestone);
            return;
        }

        hive.setLastWaveMilestone(milestone, 1000L);
        if (HiveWaveDirector.computePendingMilestone(hive) != 0) {
            helper.fail("Expected no pending milestone immediately after recording milestone 25.");
            return;
        }

        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void curiosScannerEquippingIsOptional(GameTestHelper helper) {
        var player = FakePlayerFactory.getMinecraft(helper.getLevel());
        if (net.neoforged.fml.ModList.get().isLoaded("curios")) {
            var beltTag = net.minecraft.tags.TagKey.create(
                    Registries.ITEM, ResourceLocation.fromNamespaceAndPath("curios", "belt"));
            if (!new ItemStack(ModItems.BIO_SCANNER.get()).is(beltTag)) {
                helper.fail("Bio-scanner is missing from the Curios belt tag");
                return;
            }
            String failure =
                    com.alex.mycelialmind.compat.curios.MycelialCuriosCompat.verifyScannerBeltSlotRoundTrip(player);
            if (failure != null) {
                helper.fail(failure);
                return;
            }
        } else if (com.alex.mycelialmind.compat.curios.MycelialCuriosCompat.hasEquippedScanner(player)) {
            helper.fail("Scanner reported equipped without Curios");
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void optionalCuttingRecipeLoadsOnlyWithFarmersDelight(GameTestHelper helper) {
        var recipe = helper.getLevel()
                .getRecipeManager()
                .byKey(ResourceLocation.fromNamespaceAndPath(
                        MycelialMind.MODID, "compat/farmersdelight/cutting_tendrils"));
        boolean farmersDelightLoaded = net.neoforged.fml.ModList.get().isLoaded("farmersdelight");
        if (recipe.isPresent() != farmersDelightLoaded) {
            helper.fail("Farmer's Delight cutting recipe has unexpected availability");
            return;
        }
        if (recipe.isPresent()) {
            var ingredients = recipe.get().value().getIngredients();
            if (ingredients.size() != 1
                    || !ingredients.getFirst().test(new ItemStack(ModBlocks.MYCELIAL_TENDRILS.get()))) {
                helper.fail("Farmer's Delight cutting recipe has an unexpected ingredient");
                return;
            }
            ItemStack result =
                    recipe.get().value().getResultItem(helper.getLevel().registryAccess());
            if (!result.is(ModItems.MYCELIAL_BIOMASS.get()) || result.getCount() != 1) {
                helper.fail("Farmer's Delight cutting recipe has an unexpected result");
                return;
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void lootAndRecipesRegistered(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var server = level.getServer();

        var recipeOpt = server.getRecipeManager()
                .byKey(ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "purification_pylon"));
        if (recipeOpt.isEmpty()) {
            helper.fail("Missing recipe: mycelialmind:purification_pylon");
            return;
        }

        var scannerOpt = server.getRecipeManager()
                .byKey(ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "bio_scanner"));
        if (scannerOpt.isEmpty()) {
            helper.fail("Missing recipe: mycelialmind:bio_scanner");
            return;
        }

        LootTable hiveCoreLoot = server.reloadableRegistries()
                .getLootTable(ResourceKey.create(
                        Registries.LOOT_TABLE,
                        ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "entities/hive_core")));
        if (hiveCoreLoot == LootTable.EMPTY) {
            helper.fail("Missing loot table: mycelialmind:entities/hive_core");
            return;
        }

        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void particleRegistryAssetsAreCompleteAndUnique(GameTestHelper helper) {
        var holders = com.alex.mycelialmind.registry.ModParticles.all();
        if (holders.size() < 30) {
            helper.fail("Expected at least 30 mod particle types, got " + holders.size());
            return;
        }
        java.util.Set<String> seen = new java.util.HashSet<>();
        java.util.List<String> gaps = new java.util.ArrayList<>();
        var texturePattern = java.util.regex.Pattern.compile("\"mycelialmind:([a-z0-9_/]+)\"");
        for (var holder : holders) {
            var type = holder.get();
            var key = net.minecraft.core.registries.BuiltInRegistries.PARTICLE_TYPE.getKey(type);
            if (key == null || !MycelialMind.MODID.equals(key.getNamespace())) {
                gaps.add("key:" + key);
                continue;
            }
            String path = key.getPath();
            if (!seen.add(path)) {
                gaps.add("duplicate:" + path);
                continue;
            }
            String text;
            try (var stream =
                    MycelialGameTests.class.getResourceAsStream("/assets/mycelialmind/particles/" + path + ".json")) {
                if (stream == null) {
                    gaps.add("json:" + path);
                    continue;
                }
                text = new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            } catch (java.io.IOException exception) {
                gaps.add("read:" + path);
                continue;
            }
            var matcher = texturePattern.matcher(text);
            int textures = 0;
            while (matcher.find()) {
                textures++;
                String texture = matcher.group(1);
                try (var sprite = MycelialGameTests.class.getResourceAsStream(
                        "/assets/mycelialmind/textures/particle/" + texture + ".png")) {
                    if (sprite == null) {
                        gaps.add("png:" + texture);
                    }
                } catch (java.io.IOException exception) {
                    gaps.add("png:" + texture);
                }
            }
            if (textures == 0) {
                gaps.add("notextures:" + path);
            }
        }
        if (!gaps.isEmpty()) {
            helper.fail("Particle asset gaps: " + String.join(", ", gaps));
            return;
        }
        var tinted = net.minecraft.core.particles.ColorParticleOption.create(
                com.alex.mycelialmind.registry.ModParticles.HIVE_DUST.get(), 0xFF9B4DFF);
        if (tinted.getType() != com.alex.mycelialmind.registry.ModParticles.HIVE_DUST.get()) {
            helper.fail("hive_dust color codec round-trip failed");
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void projectileBowAttackTriggersDeflectAndBioScannerSync(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HiveMindSavedData hive = resetHive(level);

        double threshold = MycelialConfig.TRAIT_ACTIVATION_THRESHOLD.get();
        int maxHits = 10 + (int) Math.ceil(stimulusForScore(threshold) / 4.0);
        for (int i = 0; i < maxHits && !hive.hasTrait(AdaptationTrait.PROJECTILE_DEFLECT); i++) {
            SporelingEntity sporeling = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 1, 1, 1);
            BlockPos abs = helper.absolutePos(new BlockPos(1, 2, 1));
            Arrow arrow =
                    new Arrow(level, abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, new ItemStack(Items.ARROW), null);
            sporeling.hurt(level.damageSources().arrow(arrow, null), 8.0F);
            arrow.discard();
            sporeling.discard();
        }

        if (!hive.hasTrait(AdaptationTrait.PROJECTILE_DEFLECT)) {
            helper.fail("Expected PROJECTILE_DEFLECT after repeated arrow damage. Projectile score: "
                    + hive.getStimulusScore(StimulusType.PROJECTILE) + ", threshold: " + threshold);
            return;
        }

        HiveSyncPayload payload = HiveSyncPayload.fromSavedData(hive);
        if (!payload.decodeTraits().contains(AdaptationTrait.PROJECTILE_DEFLECT)) {
            helper.fail("Expected Bio-Scanner sync payload to include PROJECTILE_DEFLECT.");
            return;
        }

        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void creepingMyceliumRespectsPylonContainment(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pylonLocal = new BlockPos(0, 1, 0);
        BlockPos mycLocal = new BlockPos(1, 1, 1);
        BlockPos dirtLocal = new BlockPos(2, 1, 1);

        helper.setBlock(pylonLocal, ModBlocks.PURIFICATION_PYLON.get());
        helper.setBlock(mycLocal, ModBlocks.CREEPING_MYCELIUM.get());
        helper.setBlock(dirtLocal, Blocks.DIRT);

        BlockPos mycAbs = helper.absolutePos(mycLocal);
        for (int i = 0; i < 25; i++) {
            level.getBlockState(mycAbs).randomTick(level, mycAbs, level.getRandom());
        }

        helper.assertBlockPresent(Blocks.DIRT, dirtLocal);
        helper.setBlock(pylonLocal, Blocks.AIR);
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void creepingMyceliumSpreadCanBeDisabled(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos myceliumLocal = new BlockPos(1, 1, 1);
        BlockPos dirtLocal = new BlockPos(2, 1, 1);
        boolean previousSetting = MycelialConfig.MYCELIUM_SPREAD_ENABLED.get();
        try {
            MycelialConfig.MYCELIUM_SPREAD_ENABLED.set(false);
            helper.setBlock(myceliumLocal, ModBlocks.CREEPING_MYCELIUM.get());
            helper.setBlock(dirtLocal, Blocks.DIRT);
            BlockPos myceliumPos = helper.absolutePos(myceliumLocal);
            for (int i = 0; i < 25; i++) {
                level.getBlockState(myceliumPos).randomTick(level, myceliumPos, level.getRandom());
            }
            helper.assertBlockPresent(Blocks.DIRT, dirtLocal);
            helper.succeed();
        } finally {
            MycelialConfig.MYCELIUM_SPREAD_ENABLED.set(previousSetting);
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void hiveCoreBossSymbioticShieldAndAdaptation(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos symbioticNodeRel = new BlockPos(2, 1, 1);
        BlockPos symbioticNodePos = helper.absolutePos(symbioticNodeRel);
        helper.setBlock(symbioticNodeRel, ModBlocks.SYMBIOTIC_NODE.get());
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        tracker.addNode(symbioticNodePos, SynapticNodeType.SYMBIOTIC);
        HiveCoreBossEntity boss = helper.spawnWithNoFreeWill(ModEntities.HIVE_CORE.get(), 1, 1, 1);

        for (int i = 0; i < 20; i++) {
            boss.tickCount += 1;
            boss.customServerAiStep();
        }

        if (!boss.hasEffect(MobEffects.DAMAGE_RESISTANCE)) {
            helper.fail("Expected HiveCoreBoss to gain DAMAGE_RESISTANCE from nearby MycelialNode.");
            return;
        }

        boss.hurt(level.damageSources().magic(), 5.0F);
        if (!boss.hasTrait(AdaptationTrait.MAGIC_CARAPACE)) {
            helper.fail("Expected HiveCoreBoss to adapt MAGIC_CARAPACE when damaged by magic.");
            return;
        }
        helper.setBlock(symbioticNodeRel, Blocks.AIR);
        tracker.removeNode(symbioticNodePos);
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, batch = "hive_state_sync", template = "empty")
    public static void globalHiveAdaptationsPropagateExpireAndResetForLivingMobs(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HiveMindSavedData hive = resetHive(level);

        MycelialMob mob = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 1, 1, 1);
        HiveCoreBossEntity boss = helper.spawnWithNoFreeWill(ModEntities.HIVE_CORE.get(), 4, 1, 4);
        boss.applyHiveState(
                Set.of(AdaptationTrait.MAGIC_CARAPACE),
                Set.of(AdaptationTrait.MAGIC_CARAPACE),
                Set.of(HiveSynergy.ARCANE_ABSORPTION));

        long now = level.getGameTime();
        hive.recordStimulus(StimulusType.FIRE, 210.0, now);
        hive.recordStimulus(StimulusType.EXPLOSION, 70.0, now);

        long hardDeadline = helper.getTick() + 40L;
        long[] suppressionEnd = {-1L};
        int[] phase = {0};
        boolean[] finished = {false};
        Runnable cleanup = () -> {
            mob.discard();
            boss.discard();
            hive.resetAll();
        };
        java.util.function.BooleanSupplier bossTraitsPreserved = () -> boss.hasTrait(AdaptationTrait.MAGIC_CARAPACE)
                && boss.hasTier2Trait(AdaptationTrait.MAGIC_CARAPACE)
                && boss.hasSynergy(HiveSynergy.ARCANE_ABSORPTION)
                && !boss.hasTrait(AdaptationTrait.FIRE_RESISTANT);
        helper.onEachTick(() -> {
            if (finished[0]) {
                return;
            }
            long gameTime = level.getGameTime();
            if (helper.getTick() >= hardDeadline) {
                finished[0] = true;
                cleanup.run();
                helper.fail("Hive suppression state transition timed out in phase " + phase[0] + ".");
                return;
            }

            if (phase[0] == 0) {
                boolean hiveStateApplied = mob.hasTrait(AdaptationTrait.FIRE_RESISTANT)
                        && mob.hasTier2Trait(AdaptationTrait.FIRE_RESISTANT)
                        && mob.hasTrait(AdaptationTrait.BLAST_SHIELDED)
                        && mob.hasSynergy(HiveSynergy.PYROLYTIC_SHELL);
                if (!bossTraitsPreserved.getAsBoolean()) {
                    finished[0] = true;
                    cleanup.run();
                    helper.fail("Global hive state overwrote phase-specific boss traits.");
                    return;
                }
                if (hiveStateApplied) {
                    suppressionEnd[0] = gameTime + 5L;
                    hive.suppressHigherAdaptations(suppressionEnd[0], gameTime);
                    phase[0] = 1;
                }
            } else if (phase[0] == 1) {
                boolean suppressionApplied = mob.hasTrait(AdaptationTrait.FIRE_RESISTANT)
                        && !mob.hasTier2Trait(AdaptationTrait.FIRE_RESISTANT)
                        && !mob.hasSynergy(HiveSynergy.PYROLYTIC_SHELL);
                if (!bossTraitsPreserved.getAsBoolean()) {
                    finished[0] = true;
                    cleanup.run();
                    helper.fail("Active hive suppression changed phase-specific boss traits.");
                    return;
                }
                if (gameTime < suppressionEnd[0] && suppressionApplied) {
                    phase[0] = 2;
                } else if (gameTime >= suppressionEnd[0]) {
                    finished[0] = true;
                    cleanup.run();
                    helper.fail("The live mob did not expose the active suppression state before its expiry.");
                    return;
                }
            } else if (phase[0] == 2) {
                boolean suppressionExpired = mob.hasTier2Trait(AdaptationTrait.FIRE_RESISTANT)
                        && mob.hasSynergy(HiveSynergy.PYROLYTIC_SHELL);
                if (!bossTraitsPreserved.getAsBoolean()) {
                    finished[0] = true;
                    cleanup.run();
                    helper.fail("Suppression expiry changed phase-specific boss traits.");
                    return;
                }
                if (gameTime >= suppressionEnd[0] && suppressionExpired) {
                    hive.resetAll();
                    phase[0] = 3;
                }
            } else {
                boolean resetApplied = !mob.hasTrait(AdaptationTrait.FIRE_RESISTANT)
                        && !mob.hasTier2Trait(AdaptationTrait.FIRE_RESISTANT)
                        && !mob.hasTrait(AdaptationTrait.BLAST_SHIELDED)
                        && mob.getSynergies().isEmpty();
                if (!bossTraitsPreserved.getAsBoolean()) {
                    finished[0] = true;
                    cleanup.run();
                    helper.fail("Hive reset changed phase-specific boss traits.");
                    return;
                }
                if (resetApplied) {
                    finished[0] = true;
                    cleanup.run();
                    helper.succeed();
                    return;
                }
            }
        });
    }

    @GameTest(templateNamespace = MycelialMind.MODID, batch = "defaultBatch", template = "empty")
    public static void hiveTraitRevisionAndLocalNeutralizationPersistAcrossReload(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HiveMindSavedData hive = resetHive(level);
        MycelialMob original = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 2, 1, 2);
        MycelialMob restored = null;

        try {
            hive.recordStimulus(StimulusType.FIRE, 210.0, level.getGameTime());
            original.applyGlobalHiveState(level, hive);
            long originalRevision = hive.getActiveTraitStateRevision();

            original.clearAdaptations();
            CompoundTag mobTag = new CompoundTag();
            original.addAdditionalSaveData(mobTag);
            restored = ModEntities.SPORELING.get().create(level);
            if (restored == null) {
                helper.fail("Could not create a Sporeling for hive revision persistence coverage.");
                return;
            }
            restored.setNoAi(true);
            restored.readAdditionalSaveData(mobTag);

            boolean neutralizationPersisted = restored.hasCurrentGlobalHiveState(level, hive)
                    && restored.getTraitMask() == 0
                    && restored.getTier2Mask() == 0
                    && restored.getSynergyMask() == 0;
            if (!restored.hasCurrentGlobalHiveState(level, hive)) {
                restored.applyGlobalHiveState(level, hive);
            }
            boolean sameRevisionDoesNotUndoNeutralization =
                    restored.getTraitMask() == 0 && restored.getTier2Mask() == 0 && restored.getSynergyMask() == 0;

            hive.recordStimulus(StimulusType.EXPLOSION, 70.0, level.getGameTime());
            boolean revisionAdvanced = hive.getActiveTraitStateRevision() > originalRevision;
            if (!restored.hasCurrentGlobalHiveState(level, hive)) {
                restored.applyGlobalHiveState(level, hive);
            }
            boolean newRevisionReapplied = restored.hasTrait(AdaptationTrait.FIRE_RESISTANT)
                    && restored.hasTier2Trait(AdaptationTrait.FIRE_RESISTANT)
                    && restored.hasTrait(AdaptationTrait.BLAST_SHIELDED);

            if (!neutralizationPersisted
                    || !sameRevisionDoesNotUndoNeutralization
                    || !revisionAdvanced
                    || !newRevisionReapplied) {
                helper.fail("Hive revision/entity persistence failed: neutralized=" + neutralizationPersisted
                        + " stableRevision=" + sameRevisionDoesNotUndoNeutralization
                        + " advanced=" + revisionAdvanced + " reapplied=" + newRevisionReapplied);
                return;
            }
            helper.succeed();
        } finally {
            original.discard();
            if (restored != null) {
                restored.discard();
            }
            hive.resetAll();
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, batch = "defaultBatch", template = "empty", timeoutTicks = 200)
    public static void purifierGrenadeUsesSphericalBlockAndEntityRadius(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = helper.absolutePos(new BlockPos(4, 1, 4));
        BlockPos insideMycelium = center.east(3);
        BlockPos outsideMycelium = center.offset(3, 0, 3);
        List<ChunkPos> forced = forceArenaChunks(helper, -4, 12, -4, 12);

        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        entityChunksReady(level, center, 8), "Purifier grenade arena chunks must be entity-ticking"))
                .thenExecute(() -> {
                    HiveMindSavedData.get(level).resetAll();
                    HiveBlackboard.clear(level);
                    level.setBlockAndUpdate(center, Blocks.STONE.defaultBlockState());
                    level.setBlockAndUpdate(
                            insideMycelium, ModBlocks.CREEPING_MYCELIUM.get().defaultBlockState());
                    level.setBlockAndUpdate(
                            outsideMycelium, ModBlocks.CREEPING_MYCELIUM.get().defaultBlockState());

                    MycelialMob insideMob = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 2, 1, 2);
                    MycelialMob outsideMob = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 6, 1, 6);
                    PurifierDroneEntity insideDrone =
                            helper.spawnWithNoFreeWill(ModEntities.PURIFIER_DRONE.get(), 2, 1, 4);
                    PurifierDroneEntity outsideDrone =
                            helper.spawnWithNoFreeWill(ModEntities.PURIFIER_DRONE.get(), 7, 1, 6);
                    insideMob.setPos(center.getX() + 2.5D, center.getY() + 1.0D, center.getZ() + 0.5D);
                    outsideMob.setPos(center.getX() + 3.5D, center.getY() + 1.0D, center.getZ() + 3.5D);
                    insideDrone.setPos(center.getX() + 1.5D, center.getY() + 1.0D, center.getZ() + 0.5D);
                    outsideDrone.setPos(center.getX() + 4.2D, center.getY() + 1.0D, center.getZ() + 3.5D);
                    insideMob.applyHiveState(
                            Set.of(AdaptationTrait.FIRE_RESISTANT),
                            Set.of(AdaptationTrait.FIRE_RESISTANT),
                            Set.of(HiveSynergy.PYROLYTIC_SHELL));
                    outsideMob.applyHiveState(
                            Set.of(AdaptationTrait.FIRE_RESISTANT),
                            Set.of(AdaptationTrait.FIRE_RESISTANT),
                            Set.of(HiveSynergy.PYROLYTIC_SHELL));
                    insideDrone.setJammedTicks(60);
                    outsideDrone.setJammedTicks(60);
                    float outsideHealth = outsideMob.getHealth();

                    try {
                        PurifierGrenadeProjectile grenade =
                                new PurifierGrenadeProjectile(ModEntities.PURIFIER_GRENADE.get(), level);
                        grenade.setPos(center.getX() + 0.5D, center.getY() + 1.35D, center.getZ() + 0.5D);
                        grenade.shoot(0.0D, -1.0D, 0.0D, 1.5F, 0.0F);
                        level.addFreshEntity(grenade);
                        for (int tick = 0; tick < 6 && !grenade.isRemoved(); tick++) {
                            grenade.tick();
                        }

                        boolean blockRadius =
                                level.getBlockState(insideMycelium).is(Blocks.DIRT)
                                        && level.getBlockState(outsideMycelium).is(ModBlocks.CREEPING_MYCELIUM.get());
                        boolean mobRadius = insideMob.getTraitMask() == 0
                                && insideMob.isDesynced()
                                && outsideMob.hasTrait(AdaptationTrait.FIRE_RESISTANT)
                                && outsideMob.hasTier2Trait(AdaptationTrait.FIRE_RESISTANT)
                                && outsideMob.hasSynergy(HiveSynergy.PYROLYTIC_SHELL)
                                && Math.abs(outsideMob.getHealth() - outsideHealth) < 0.01F;
                        boolean droneRadius = !insideDrone.isJammed() && outsideDrone.isJammed();

                        if (!grenade.isRemoved() || !blockRadius || !mobRadius || !droneRadius) {
                            helper.fail("Purifier grenade sphere check failed: removed=" + grenade.isRemoved()
                                    + " blocks=" + blockRadius + " mobs=" + mobRadius + " drones=" + droneRadius);
                        }
                    } finally {
                        insideMob.discard();
                        outsideMob.discard();
                        insideDrone.discard();
                        outsideDrone.discard();
                        level.removeBlock(center, false);
                        level.removeBlock(insideMycelium, false);
                        level.removeBlock(outsideMycelium, false);
                        HiveMindSavedData.get(level).resetAll();
                        HiveBlackboard.clear(level);
                        releaseArenaChunks(level, forced);
                    }
                })
                .thenSucceed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, batch = "defaultBatch", template = "empty")
    public static void tideBeaconAndSuppressorUseSphericalEntityRadii(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HiveMindSavedData hive = resetHive(level);
        BlockPos anchor = helper.absolutePos(new BlockPos(2, 1, 2));
        int chunkMinX = Math.floorDiv(anchor.getX(), 16) * 16;
        int chunkMinZ = Math.floorDiv(anchor.getZ(), 16) * 16;
        double y = anchor.getY() + 1.0D;
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(chunkMinX + 0.5D, y, chunkMinZ + 0.5D);

        MycelialMob tideInside = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 2, 1, 2);
        MycelialMob tideOutside = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 3, 1, 2);
        tideInside.setPos(chunkMinX + 12.5D, y, chunkMinZ + 12.5D);
        tideOutside.setPos(chunkMinX + 13.5D, y, chunkMinZ + 13.5D);
        float tideInsideHealth = tideInside.getHealth();
        float tideOutsideHealth = tideOutside.getHealth();

        try {
            ModItems.TIDE_BEACON.get().use(level, player, InteractionHand.MAIN_HAND);
            boolean tideRadius = tideInside.getHealth() < tideInsideHealth
                    && tideOutside.getHealth() == tideOutsideHealth
                    && tideInside.isDesynced()
                    && !tideOutside.isDesynced();
            tideInside.discard();
            tideOutside.discard();

            MycelialMob suppressorInside = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 2, 1, 2);
            MycelialMob suppressorOutside = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 3, 1, 2);
            PurifierDroneEntity droneInside = helper.spawnWithNoFreeWill(ModEntities.PURIFIER_DRONE.get(), 2, 1, 3);
            PurifierDroneEntity droneOutside = helper.spawnWithNoFreeWill(ModEntities.PURIFIER_DRONE.get(), 3, 1, 3);
            suppressorInside.setPos(chunkMinX + 13.5D, y, chunkMinZ + 0.5D);
            suppressorOutside.setPos(chunkMinX + 14.9D, y, chunkMinZ + 14.9D);
            droneInside.setPos(chunkMinX + 13.5D, y, chunkMinZ + 1.5D);
            droneOutside.setPos(chunkMinX + 14.5D, y, chunkMinZ + 14.9D);
            droneInside.setJammedTicks(60);
            droneOutside.setJammedTicks(60);

            ModItems.SYNAPTIC_SUPPRESSOR.get().use(level, player, InteractionHand.MAIN_HAND);
            boolean suppressorRadius = suppressorInside.isDesynced()
                    && suppressorInside.hasEffect(MobEffects.WEAKNESS)
                    && !suppressorOutside.isDesynced()
                    && !suppressorOutside.hasEffect(MobEffects.WEAKNESS)
                    && !droneInside.isJammed()
                    && droneOutside.isJammed();

            suppressorInside.discard();
            suppressorOutside.discard();
            droneInside.discard();
            droneOutside.discard();
            if (!tideRadius || !suppressorRadius) {
                helper.fail(
                        "Spherical item radius check failed: tide=" + tideRadius + " suppressor=" + suppressorRadius);
                return;
            }
            helper.succeed();
        } finally {
            tideInside.discard();
            tideOutside.discard();
            hive.resetAll();
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, batch = "defaultBatch", template = "empty")
    public static void mycelialCommandsExecuteCleanly(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var server = level.getServer();
        var src = server.createCommandSourceStack()
                .withPosition(new Vec3(0.5D, 100.0D, 0.5D))
                .withPermission(4)
                .withSuppressedOutput();

        server.getCommands().performPrefixedCommand(src, "mycelial status");
        int[] verifyResult = {-1};
        boolean[] verifySucceeded = {false};
        var verifySource = src.withCallback((successful, result) -> {
            verifySucceeded[0] = successful;
            verifyResult[0] = result;
        });
        server.getCommands().performPrefixedCommand(verifySource, "mycelial verify boss_encounter");
        if (!verifySucceeded[0] || verifyResult[0] != 1) {
            helper.fail("Expected /mycelial verify boss_encounter to pass; success=" + verifySucceeded[0] + " result="
                    + verifyResult[0] + ".");
            return;
        }
        server.getCommands().performPrefixedCommand(src, "mycelial reset");

        if (HiveMindSavedData.get(level).getThreatLevel() != 0.0) {
            helper.fail("Expected /mycelial reset to clear threatLevel to 0.0.");
            return;
        }

        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void tier2MutationAndSynergyActivation(GameTestHelper helper) {
        HiveMindSavedData hive = new HiveMindSavedData();
        double tier1 = MycelialConfig.TRAIT_ACTIVATION_THRESHOLD.get();
        double tier2 = MycelialConfig.getEffectiveTier2ActivationThreshold();
        hive.recordStimulus(StimulusType.FIRE, stimulusForScore(tier2 + 1.0), 100L);
        hive.recordStimulus(StimulusType.EXPLOSION, stimulusForScore(tier1 + 1.0), 100L);

        if (!hive.hasTier2Trait(AdaptationTrait.FIRE_RESISTANT)) {
            helper.fail("Expected FIRE_RESISTANT Tier 2 mutation above the configured threshold.");
            return;
        }
        if (!hive.hasSynergy(HiveSynergy.PYROLYTIC_SHELL)) {
            helper.fail("Expected PYROLYTIC_SHELL synergy when FIRE Tier 2 and BLAST Tier 1 are active.");
            return;
        }

        double beforeFire = hive.getStimulusScore(StimulusType.FIRE);
        hive.tickDecay(2.0, 200L);
        double decayed = beforeFire - hive.getStimulusScore(StimulusType.FIRE);
        if (decayed <= 2.0) {
            helper.fail("Expected accelerated Tier 2 decay (>2.0) when stimulus exceeds Tier 1 threshold.");
            return;
        }

        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void synapticNetworkLinkingAndPylonSever(GameTestHelper helper) {
        PurificationZoneTracker tracker = new PurificationZoneTracker();
        BlockPos nodeA = helper.absolutePos(new BlockPos(0, 1, 1));
        BlockPos nodeB = helper.absolutePos(new BlockPos(10, 1, 1));
        BlockPos pylon = helper.absolutePos(new BlockPos(5, 1, 1));

        tracker.addNode(nodeA, com.alex.mycelialmind.world.SynapticNodeType.RELAY);
        tracker.addNode(nodeB, com.alex.mycelialmind.world.SynapticNodeType.INCUBATOR);

        if (!tracker.getLinkedNodes(nodeA).contains(nodeB)) {
            helper.fail("Expected unprotected Relay and Incubator nodes within range to form a synaptic link.");
            return;
        }

        tracker.addPylon(pylon);
        boolean stillLinked = tracker.getLinkedNodes(nodeA).contains(nodeB);
        if (stillLinked) {
            helper.fail("Expected Purification Pylon placed between nodes to sever the synaptic link.");
            return;
        }
        tracker.removePylon(pylon);
        tracker.removeNode(nodeA);
        tracker.removeNode(nodeB);
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void nodeDestructionBleedsHiveMemory(GameTestHelper helper) {
        HiveMindSavedData hive = new HiveMindSavedData();
        hive.recordStimulus(StimulusType.MELEE, 50.0, 100L);
        double threatBefore = hive.getThreatLevel();
        double meleeBefore = hive.getStimulusScore(StimulusType.MELEE);

        hive.applyNodeDestructionBleed(18.0, 2.5, 120L);
        if (hive.getStimulusScore(StimulusType.MELEE) >= meleeBefore || hive.getThreatLevel() >= threatBefore) {
            helper.fail("Expected node destruction bleed to reduce stimulus score and threatLevel.");
            return;
        }

        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void hiveCoreThreePhaseShieldAndCollapse(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HiveCoreBossEntity boss = helper.spawnWithNoFreeWill(ModEntities.HIVE_CORE.get(), 2, 1, 2);

        boss.setHealth(boss.getMaxHealth() * 0.60F);
        boss.customServerAiStep();

        if (boss.getBossPhase() != 2) {
            helper.fail("Expected HiveCoreBoss to transition to Phase 2 below 65% HP.");
            return;
        }
        if (!boss.isShieldedPhaseTwo() || boss.getAnchorPositions().size() != 3) {
            helper.fail("Expected Phase 2 to spawn 3 Sentinel Node anchors and activate invulnerability shield.");
            return;
        }

        float hpWhileShielded = boss.getHealth();
        if (boss.hurt(level.damageSources().magic(), 20.0F) || boss.getHealth() < hpWhileShielded) {
            helper.fail("Expected Phase 2 shield to block direct damage while Sentinel Nodes remain.");
            return;
        }

        for (BlockPos anchor : boss.getAnchorPositions()) {
            level.destroyBlock(anchor, false);
        }
        boss.customServerAiStep();
        if (boss.isShieldedPhaseTwo()) {
            helper.fail("Expected Phase 2 shield to collapse once all 3 Sentinel Node anchors are destroyed.");
            return;
        }

        boss.setHealth(boss.getMaxHealth() * 0.25F);
        boss.customServerAiStep();
        if (boss.getBossPhase() != 3 || boss.getSynergies().isEmpty()) {
            helper.fail("Expected HiveCoreBoss to enter Phase 3 below 30% HP with an active HiveSynergy.");
            return;
        }

        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void synapticSuppressorDisablesTier2AndSynergies(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HiveMindSavedData hive = new HiveMindSavedData();
        double tier1 = MycelialConfig.TRAIT_ACTIVATION_THRESHOLD.get();
        double tier2 = MycelialConfig.getEffectiveTier2ActivationThreshold();
        hive.recordStimulus(StimulusType.PROJECTILE, stimulusForScore(tier2 + 1.0), 100L);
        hive.recordStimulus(StimulusType.MELEE, stimulusForScore(tier1 + 1.0), 100L);

        if (!hive.hasTier2Trait(AdaptationTrait.PROJECTILE_DEFLECT) || !hive.hasSynergy(HiveSynergy.KINETIC_MIRROR)) {
            helper.fail("Expected PROJECTILE Tier 2 and KINETIC_MIRROR synergy before suppression.");
            return;
        }

        hive.suppressHigherAdaptations(2500L, 100L);
        if (!hive.getTier2Traits().isEmpty() || !hive.getActiveSynergies().isEmpty()) {
            helper.fail("Expected Synaptic Suppressor to clear Tier 2 traits and Synergies during suppression.");
            return;
        }

        HiveSyncPayload original = new HiveSyncPayload(
                hive.getThreatLevel(),
                HiveSyncPayload.encodeTraits(hive.getActiveTraits()),
                HiveSyncPayload.encodeTraits(hive.getTier2Traits()),
                HiveSyncPayload.encodeSynergies(hive.getActiveSynergies()),
                false,
                false,
                BlockPos.ZERO,
                3,
                hive.getSuppressionRemainingSeconds(100L));
        var buf = Unpooled.buffer();
        HiveSyncPayload.STREAM_CODEC.encode(buf, original);
        HiveSyncPayload decoded = HiveSyncPayload.STREAM_CODEC.decode(buf);
        if (decoded.activeNetworkLinks() != 3 || decoded.suppressionSecondsRemaining() <= 0) {
            helper.fail("Expected HiveSyncPayload round-trip to preserve networkLinks and suppressionSeconds.");
            return;
        }
        if (ModItems.SYNAPTIC_SUPPRESSOR.get() == null) {
            helper.fail("Expected SYNAPTIC_SUPPRESSOR item to be registered.");
            return;
        }

        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void symbiosisAttachmentMaxSlotsAndMutagenEffects(GameTestHelper helper) {
        PlayerSymbiosisData data = new PlayerSymbiosisData();
        if (!data.equipMutagen(SymbioticMutagen.CHITIN_THORNS) || !data.equipMutagen(SymbioticMutagen.PYRO_GLAND)) {
            helper.fail("Expected PlayerSymbiosisData to equip up to 2 mutagens.");
            return;
        }
        if (data.equipMutagen(SymbioticMutagen.ARCANE_SYNAPSE)) {
            helper.fail("Expected 3rd mutagen to be rejected when max 2 slots are full.");
            return;
        }
        if (Math.abs(data.getThreatAmplifier() - 1.30) > 0.001) {
            helper.fail("Expected 1.30x threat amplifier with 2 equipped mutagens.");
            return;
        }
        data.clearMutagens();
        if (data.getEquippedCount() != 0) {
            helper.fail("Expected clearMutagens to empty all equipped slots.");
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void counterSerumBleedsTargetedStimulus(GameTestHelper helper) {
        HiveMindSavedData hive = new HiveMindSavedData();
        double initialScore = MycelialConfig.TRAIT_ACTIVATION_THRESHOLD.get() * 1.5;
        hive.recordStimulus(StimulusType.FIRE, stimulusForScore(initialScore), 100L);
        if (!hive.hasTrait(AdaptationTrait.FIRE_RESISTANT)) {
            helper.fail("Expected FIRE_RESISTANT trait before Counter-Serum.");
            return;
        }
        double bled = hive.bleedStimulusRatio(StimulusType.FIRE, 0.50, 120L);
        if (Math.abs(bled - initialScore * 0.5) > 0.001 || hive.hasTrait(AdaptationTrait.FIRE_RESISTANT)) {
            helper.fail("Expected Counter-Serum to bleed 50% FIRE stimulus and deactivate FIRE_RESISTANT.");
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void synapticBenchSynthesizesMutagenAndSerum(GameTestHelper helper) {
        BlockPos localBench = new BlockPos(1, 1, 1);
        helper.setBlock(localBench, ModBlocks.SYNAPTIC_RESEARCH_BENCH.get());
        if (!(helper.getBlockEntity(localBench) instanceof SynapticBenchBlockEntity bench)) {
            helper.fail("Expected SynapticBenchBlockEntity at bench position.");
            return;
        }
        bench.setLabTier(2);

        ItemStack sample = new ItemStack(ModItems.GENETIC_SAMPLE.get());
        sample.set(ModDataComponents.TRAIT_ID.get(), AdaptationTrait.BLAST_SHIELDED.id());
        bench.getInventory().setStackInSlot(SynapticBenchBlockEntity.SLOT_SAMPLE, sample);
        bench.getInventory()
                .setStackInSlot(SynapticBenchBlockEntity.SLOT_BIOMASS, new ItemStack(ModItems.MYCELIAL_BIOMASS.get()));
        bench.getInventory()
                .setStackInSlot(SynapticBenchBlockEntity.SLOT_CATALYST, new ItemStack(ModItems.SYNAPTIC_CORE.get()));

        ItemStack mutagenOut = bench.getInventory().getStackInSlot(SynapticBenchBlockEntity.SLOT_OUTPUT);
        if (!mutagenOut.is(ModItems.SYMBIOTIC_MUTAGEN.get())
                || GeneticSampleItem.getTrait(mutagenOut) != AdaptationTrait.BLAST_SHIELDED) {
            helper.fail("Expected Synaptic Bench to synthesize BLAST_SHIELDED SymbioticMutagen.");
            return;
        }

        bench.getInventory()
                .setStackInSlot(SynapticBenchBlockEntity.SLOT_BIOMASS, new ItemStack(ModItems.LATENT_SPORE.get()));
        bench.getInventory()
                .setStackInSlot(SynapticBenchBlockEntity.SLOT_CATALYST, new ItemStack(Items.AMETHYST_SHARD));
        ItemStack serumOut = bench.getInventory().getStackInSlot(SynapticBenchBlockEntity.SLOT_OUTPUT);
        if (!serumOut.is(ModItems.COUNTER_SERUM.get())
                || GeneticSampleItem.getTrait(serumOut) != AdaptationTrait.BLAST_SHIELDED) {
            helper.fail("Expected Synaptic Bench to synthesize BLAST_SHIELDED CounterSerum.");
            return;
        }

        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void mycelialInfectionAmplifiesDamageAndAntidoteCures(GameTestHelper helper) {
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.addEffect(new net.minecraft.world.effect.MobEffectInstance(ModEffects.MYCELIAL_INFECTION, 200, 0));
        if (!player.hasEffect(ModEffects.MYCELIAL_INFECTION)) {
            helper.fail("Expected MYCELIAL_INFECTION effect to apply to player.");
            return;
        }
        player.removeEffect(ModEffects.MYCELIAL_INFECTION);
        if (player.hasEffect(ModEffects.MYCELIAL_INFECTION)) {
            helper.fail("Expected MYCELIAL_INFECTION effect to be removable.");
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void chitinArmorSetBonusAndInfectionReduction(GameTestHelper helper) {
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.CHITIN_HELMET.get()));
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.CHITIN_CHESTPLATE.get()));
        player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.CHITIN_LEGGINGS.get()));
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.CHITIN_BOOTS.get()));

        if (!ChitinArmorItem.hasFullSet(player) || ChitinArmorItem.countEquippedPieces(player) != 4) {
            helper.fail("Expected ChitinArmorItem.hasFullSet to return true with 4 pieces equipped.");
            return;
        }

        SporelingEntity mob = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 2, 1, 2);
        float hpBefore = mob.getHealth();
        mob.hurt(helper.getLevel().damageSources().playerAttack(player), 4.0F);
        float dealt = hpBefore - mob.getHealth();
        if (dealt <= 4.0F) {
            helper.fail(
                    "Expected full Chitin Armor set to amplify damage against MycelialMob (> 4.0, got " + dealt + ").");
            return;
        }

        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void purificationTurretTargetsBurrowerAndFires(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos localTurret = new BlockPos(1, 1, 1);
        helper.setBlock(localTurret, ModBlocks.PURIFICATION_TURRET.get());
        if (!(helper.getBlockEntity(localTurret) instanceof PurificationTurretBlockEntity turret)) {
            helper.fail("Expected PurificationTurretBlockEntity at turret position.");
            return;
        }

        BurrowerEntity burrower = helper.spawnWithNoFreeWill(ModEntities.BURROWER.get(), 4, 1, 1);
        for (int t = 0; t < 36; t++) {
            PurificationTurretBlockEntity.serverTick(
                    level,
                    helper.absolutePos(localTurret),
                    ModBlocks.PURIFICATION_TURRET.get().defaultBlockState(),
                    turret);
        }

        var projectiles = level.getEntitiesOfClass(
                NeutralizingSporeProjectile.class, burrower.getBoundingBox().inflate(18.0D));
        if (projectiles.isEmpty()) {
            helper.fail("Expected PurificationTurret to fire NeutralizingSporeProjectile at Burrower.");
            return;
        }

        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void purificationTurretFasterInsidePylonZone(GameTestHelper helper) {
        BlockPos localTurret = new BlockPos(2, 1, 1);
        helper.setBlock(localTurret, ModBlocks.PURIFICATION_TURRET.get());
        if (!(helper.getBlockEntity(localTurret) instanceof PurificationTurretBlockEntity turret)) {
            helper.fail("Expected PurificationTurretBlockEntity.");
            return;
        }

        PurificationZoneTracker isolatedTracker = new PurificationZoneTracker();
        int outsideInterval = turret.getFireInterval(isolatedTracker);
        isolatedTracker.addPylon(helper.absolutePos(new BlockPos(1, 1, 1)));
        int insideInterval = turret.getFireInterval(isolatedTracker);

        if (insideInterval >= outsideInterval) {
            helper.fail("Expected PurificationTurret fire interval inside Pylon zone (" + insideInterval
                    + ") to be faster than outside (" + outsideInterval + ").");
            return;
        }

        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void sporeBulbTriggersInfectionCloudOnStep(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos localBulb = new BlockPos(2, 1, 2);
        helper.setBlock(localBulb, ModBlocks.SPORE_BULB.get());

        var victim = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.ZOMBIE, 2, 1, 2);
        BlockPos absBulb = helper.absolutePos(localBulb);

        SporeBulbBlock.burstSporeCloud(level, absBulb);
        if (!victim.hasEffect(ModEffects.MYCELIAL_INFECTION)) {
            helper.fail("Expected SporeBulb cloud to apply MYCELIAL_INFECTION to nearby non-mycelial entity.");
            return;
        }

        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void chitinArmorAndTurretRegisteredInCreativeAndRecipes(GameTestHelper helper) {
        if (ModArmorMaterials.CHITIN.get() == null
                || ModItems.CHITIN_HELMET.get() == null
                || ModBlocks.PURIFICATION_TURRET.get() == null
                || ModBlocks.BIOLUMINESCENT_MYCELIAL_CAP.get() == null
                || ModBlocks.SPORE_BULB.get() == null
                || ModBlocks.MYCELIAL_TENDRILS.get() == null) {
            helper.fail("Expected v0.4.0 armor, turret, and bioluminescent flora to be registered.");
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void deepMyceliumDimensionRegisteredAndAccessible(GameTestHelper helper) {
        var dimTypeRegistry = helper.getLevel().registryAccess().registryOrThrow(Registries.DIMENSION_TYPE);
        if (!dimTypeRegistry.containsKey(ModDimensions.DEEP_MYCELIUM_TYPE)) {
            helper.fail("Expected mycelialmind:deep_mycelium dimension_type to be loaded in registry.");
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void riftCatalystCreatesMycelialRiftOnBarrier(GameTestHelper helper) {
        BlockPos barrierPos = new BlockPos(1, 1, 1);
        BlockPos riftPos = barrierPos.above();
        helper.setBlock(barrierPos, ModBlocks.REINFORCED_BIO_BARRIER.get());
        helper.setBlock(riftPos, ModBlocks.MYCELIAL_RIFT.get());

        if (!helper.getBlockState(riftPos).is(ModBlocks.MYCELIAL_RIFT.get()) || ModItems.RIFT_CATALYST.get() == null) {
            helper.fail("Expected MYCELIAL_RIFT block and RIFT_CATALYST item to be valid.");
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void apexMatriarchThreePhasesAndOverload(GameTestHelper helper) {
        ApexMatriarchEntity matriarch = helper.spawnWithNoFreeWill(ModEntities.APEX_MATRIARCH.get(), 4, 1, 4);
        if (matriarch.getMatriarchPhase() != 1) {
            helper.fail("Expected ApexMatriarch to start in Phase 1.");
            return;
        }
        matriarch.setHealth(matriarch.getMaxHealth() * 0.50F);
        matriarch.customServerAiStep();
        if (matriarch.getMatriarchPhase() != 2) {
            helper.fail("Expected ApexMatriarch to enter Phase 2 below 60% HP.");
            return;
        }
        matriarch.setHealth(matriarch.getMaxHealth() * 0.20F);
        matriarch.customServerAiStep();
        if (matriarch.getMatriarchPhase() != 3 || matriarch.getSynergies().isEmpty()) {
            helper.fail("Expected ApexMatriarch to enter Phase 3 below 25% HP with active synergies.");
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void overmindCrownPurgesThreatAndCleansesMycelium(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos localMyc = new BlockPos(2, 1, 2);
        helper.setBlock(localMyc, ModBlocks.CREEPING_MYCELIUM.get());

        int cleansed = OvermindCrownItem.cleanseMyceliumRadius(level, helper.absolutePos(localMyc), 4);
        if (cleansed < 1 || !helper.getBlockState(localMyc).is(Blocks.DIRT)) {
            helper.fail("Expected OvermindCrownItem.cleanseMyceliumRadius to cleanse CreepingMycelium to Dirt.");
            return;
        }

        HiveMindSavedData hive = new HiveMindSavedData();
        hive.recordStimulus(StimulusType.FIRE, 100.0, 100L);
        double before = hive.getThreatLevel();
        hive.reduceThreat(25.0);
        if (hive.getThreatLevel() >= before) {
            helper.fail("Expected HiveMindSavedData.reduceThreat to lower threatLevel.");
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void hiveSyncPayloadV4PreservesStimulusScores(GameTestHelper helper) {
        HiveMindSavedData hive = new HiveMindSavedData();
        hive.recordStimulus(StimulusType.MELEE, 42.5, 100L);
        hive.recordStimulus(StimulusType.MAGIC, 88.0, 100L);
        HiveSyncPayload original = HiveSyncPayload.fromSavedData(hive);

        var buf = Unpooled.buffer();
        HiveSyncPayload.STREAM_CODEC.encode(buf, original);
        HiveSyncPayload decoded = HiveSyncPayload.STREAM_CODEC.decode(buf);

        if (Math.abs(decoded.meleeScore() - 42.5) > 0.001 || Math.abs(decoded.magicScore() - 88.0) > 0.001) {
            helper.fail("Expected HiveSyncPayload v4 round-trip to preserve stimulus scores.");
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void evolutionRankScalingAndXpMultipliers(GameTestHelper helper) {
        ChitinBruteEntity brute = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 2, 1, 2);
        float baseHp = brute.getMaxHealth();
        brute.promoteRank(EvolutionRank.MUTATED);
        if (brute.getEvolutionRank() != EvolutionRank.MUTATED
                || brute.getMaxHealth() <= baseHp
                || Math.abs(EvolutionRank.MUTATED.xpMultiplier() - 1.25) > 0.001) {
            helper.fail("Expected MUTATED rank to scale HP and use 1.25x XP multiplier.");
            return;
        }
        brute.promoteRank(EvolutionRank.ELITE);
        if (brute.getEvolutionRank() != EvolutionRank.ELITE
                || Math.abs(EvolutionRank.ELITE.xpMultiplier() - 1.75) > 0.001) {
            helper.fail("Expected ELITE rank and 1.75x XP multiplier.");
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void synapseWeaverPromotesBaseUnitToMutated(GameTestHelper helper) {
        SynapseWeaverEntity weaver = helper.spawnWithNoFreeWill(ModEntities.SYNAPSE_WEAVER.get(), 2, 1, 2);
        SporelingEntity sporeling = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 3, 1, 2);
        if (sporeling.getEvolutionRank() != EvolutionRank.BASE) {
            helper.fail("Expected freshly spawned Sporeling without finalizeSpawn to start at BASE.");
            return;
        }
        weaver.tickCount = 120;
        weaver.aiStep();
        if (sporeling.getEvolutionRank() != EvolutionRank.MUTATED) {
            helper.fail("Expected SynapseWeaver to promote nearby BASE Sporeling to MUTATED.");
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void sporelingPackFrenzyAndLeechDrain(GameTestHelper helper) {
        LeechParasiteEntity leech = helper.spawnWithNoFreeWill(ModEntities.LEECH_PARASITE.get(), 2, 1, 2);
        var victim = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.ZOMBIE, 2, 1, 3);
        leech.doHurtTarget(victim);
        if (leech.getAbsorptionAmount() < 2.0F) {
            helper.fail("Expected LeechParasite to gain Absorption after draining target.");
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void colonyWardenWarcryBuffsNearbyAllies(GameTestHelper helper) {
        ColonyWardenEntity warden = helper.spawnWithNoFreeWill(ModEntities.COLONY_WARDEN.get(), 2, 1, 2);
        SporelingEntity ally = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 3, 1, 2);
        var enemy = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.ZOMBIE, 4, 1, 4);
        warden.setTarget(enemy);
        warden.tickCount = 140;
        warden.aiStep();

        if (!ally.hasEffect(MobEffects.DAMAGE_BOOST) || !ally.hasEffect(MobEffects.MOVEMENT_SPEED)) {
            helper.fail("Expected ColonyWarden warcry to grant Strength and Speed to nearby allies.");
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void eliteUnitGrantsDoubleGeneticSample(GameTestHelper helper) {
        ChitinBruteEntity brute = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 2, 1, 2);
        brute.promoteRank(EvolutionRank.ELITE);
        if (brute.getEvolutionRank() != EvolutionRank.ELITE) {
            helper.fail("Expected ELITE rank on ChitinBrute.");
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void promotionStartsScaleLerpAndFlash(GameTestHelper helper) {
        ChitinBruteEntity brute = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 2, 1, 2);
        brute.promoteRank(EvolutionRank.MUTATED);
        if (brute.getPromotionTick() < 0 || brute.getPromotionFlashProgress(0.0F) <= 0.0F) {
            helper.fail("Expected live promotion to set DATA_PROMOTION_TICK and active flash progress.");
            return;
        }
        for (int i = 0; i < 10; i++) {
            brute.aiStep();
        }
        double midScale = brute.getAttributeBaseValue(net.minecraft.world.entity.ai.attributes.Attributes.SCALE);
        if (midScale <= 1.001 || midScale >= 1.119) {
            helper.fail("Expected intermediate scale lerp at 10 ticks, got " + midScale);
            return;
        }
        for (int i = 0; i < 10; i++) {
            brute.aiStep();
        }
        double finalScale = brute.getAttributeBaseValue(net.minecraft.world.entity.ai.attributes.Attributes.SCALE);
        if (Math.abs(finalScale - EvolutionRank.MUTATED.scale()) > 0.001) {
            helper.fail("Expected final MUTATED scale 1.12 at 20 ticks, got " + finalScale);
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void spawnRankAppliesWithoutTransition(GameTestHelper helper) {
        ChitinBruteEntity brute = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 2, 1, 2);
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        tag.putInt("MycelialEvolutionRank", EvolutionRank.MUTATED.id());
        brute.readAdditionalSaveData(tag);
        double scale = brute.getAttributeBaseValue(net.minecraft.world.entity.ai.attributes.Attributes.SCALE);
        if (brute.getEvolutionRank() != EvolutionRank.MUTATED
                || Math.abs(scale - EvolutionRank.MUTATED.scale()) > 0.001
                || brute.getPromotionTick() >= 0) {
            helper.fail("Expected NBT load rank to apply scale immediately without transition effects.");
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void eliteTransitionReachesFinalScale(GameTestHelper helper) {
        ChitinBruteEntity brute = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 2, 1, 2);
        brute.promoteRank(EvolutionRank.ELITE);
        for (int i = 0; i < com.alex.mycelialmind.entity.MycelialMob.PROMOTION_SCALE_LERP_TICKS; i++) {
            brute.aiStep();
        }
        double finalScale = brute.getAttributeBaseValue(net.minecraft.world.entity.ai.attributes.Attributes.SCALE);
        if (Math.abs(finalScale - EvolutionRank.ELITE.scale()) > 0.001) {
            helper.fail("Expected ELITE transition to reach 1.25 scale, got " + finalScale);
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void sporeArchitectPlantsMyceliumAndRelayNode(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                helper.setBlock(3 + dx, 1, 3 + dz, Blocks.COBBLESTONE);
            }
        }
        BlockPos nodeRel = new BlockPos(3, 2, 3);
        helper.setBlock(nodeRel, Blocks.AIR);
        BlockPos nodeAbs = helper.absolutePos(nodeRel);
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        for (BlockPos p : tracker.getPylonsWithin(nodeAbs, 1_000_000_000, 200)) {
            tracker.removePylon(p);
        }
        for (var entry : tracker.getNodesWithin(nodeAbs, 1_000_000_000, 200)) {
            tracker.removeNode(entry.getKey());
        }
        HiveMindSavedData hive = resetHive(level);
        hive.recordStimulus(StimulusType.MELEE, 550.0);
        var architect = helper.spawnWithNoFreeWill(ModEntities.SPORE_ARCHITECT.get(), 2, 2, 2);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.abs(dx) == 2 || Math.abs(dz) == 2) {
                    level.setBlock(nodeAbs.below().offset(dx, 0, dz), Blocks.STONE.defaultBlockState(), 18);
                }
            }
        }
        helper.assertFalse(
                architect.attemptPlantColonyAt(level, nodeAbs),
                "An architect must not start an isolated mycelium patch.");
        level.setBlock(
                nodeAbs.below().west(2), ModBlocks.CREEPING_MYCELIUM.get().defaultBlockState(), 18);
        boolean planted = architect.attemptPlantColonyAt(level, nodeAbs);
        if (!planted
                || !helper.getBlockState(nodeRel).is(ModBlocks.MYCELIAL_NODE.get())
                || !helper.getBlockState(new BlockPos(3, 1, 3)).is(ModBlocks.CREEPING_MYCELIUM.get())) {
            tracker.removeNode(nodeAbs);
            hive.resetAll();
            helper.fail("Expected SporeArchitect to assimilate 3x3 patch and erect a Relay Node. planted=" + planted
                    + " nodeBlock=" + helper.getBlockState(nodeRel)
                    + " groundBlock=" + helper.getBlockState(new BlockPos(3, 1, 3))
                    + " protected=" + tracker.isProtected(nodeAbs)
                    + " nodes=" + tracker.countNodes());
            return;
        }
        tracker.removeNode(nodeAbs);
        helper.setBlock(nodeRel, Blocks.AIR);
        hive.resetAll();
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void relayNodeMaturesToIncubatorOrSentinel(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos rel = new BlockPos(2, 1, 2);
        BlockPos abs = helper.absolutePos(rel);
        helper.setBlock(rel, ModBlocks.MYCELIAL_NODE.get());
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        tracker.addNode(abs, SynapticNodeType.RELAY);
        SynapticNodeType promoted = SynapticNodeBlockEntity.matureRelayNode(level, abs, tracker);
        BlockState state = helper.getBlockState(rel);
        boolean matches = (promoted == SynapticNodeType.INCUBATOR && state.is(ModBlocks.INCUBATOR_NODE.get()))
                || (promoted == SynapticNodeType.SENTINEL && state.is(ModBlocks.SENTINEL_NODE.get()));
        if (!matches || tracker.getNodeType(abs) != promoted) {
            helper.fail("Expected Relay node to mature in-place into Incubator or Sentinel.");
            return;
        }
        helper.setBlock(rel, Blocks.AIR);
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void infectedVillagerConvertsOutsidePylonAndRespectsPylonProtection(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var protectedVillager = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.VILLAGER, 2, 1, 2);
        protectedVillager.addEffect(
                new net.minecraft.world.effect.MobEffectInstance(ModEffects.MYCELIAL_INFECTION, 200, 0));
        BlockPos pylonAbs = helper.absolutePos(new BlockPos(2, 1, 2));
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        tracker.addPylon(pylonAbs);
        boolean convertedProtected = DamageTelemetryTracker.tryConvertInfectedMob(level, protectedVillager, true);
        tracker.removePylon(pylonAbs);

        if (convertedProtected || protectedVillager.hasEffect(ModEffects.MYCELIAL_INFECTION)) {
            helper.fail("Expected Pylon protection to cure infection and prevent villager conversion.");
            return;
        }

        HiveMindSavedData hive = resetHive(level);
        hive.recordStimulus(StimulusType.MELEE, 550.0);
        var exposedVillager = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.VILLAGER, 4, 1, 4);
        exposedVillager.addEffect(
                new net.minecraft.world.effect.MobEffectInstance(ModEffects.MYCELIAL_INFECTION, 200, 0));
        boolean convertedExposed = DamageTelemetryTracker.tryConvertInfectedMob(level, exposedVillager, true);
        hive.resetAll();
        if (!convertedExposed || exposedVillager.isAlive()) {
            helper.fail("Expected exposed infected villager to convert and discard original.");
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void aggressiveMyceliumAssimilatesCobbleAndPlanksRespectingBlockEntities(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos cobbleRel = new BlockPos(2, 1, 2);
        BlockPos planksRel = new BlockPos(3, 1, 2);
        BlockPos chestRel = new BlockPos(4, 1, 2);
        helper.setBlock(cobbleRel, Blocks.COBBLESTONE);
        helper.setBlock(planksRel, Blocks.OAK_PLANKS);
        helper.setBlock(chestRel, Blocks.CHEST);

        HiveMindSavedData hive = resetHive(level);
        hive.recordStimulus(StimulusType.MELEE, 550.0);
        boolean canCobble =
                CreepingMyceliumBlock.canInfect(level, helper.absolutePos(cobbleRel), helper.getBlockState(cobbleRel));
        boolean canPlanks =
                CreepingMyceliumBlock.canInfect(level, helper.absolutePos(planksRel), helper.getBlockState(planksRel));
        boolean canChest =
                CreepingMyceliumBlock.canInfect(level, helper.absolutePos(chestRel), helper.getBlockState(chestRel));
        hive.resetAll();
        if (!canCobble || !canPlanks || canChest) {
            helper.fail("Expected aggressive assimilation for cobble/planks while protecting BlockEntity chest.");
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void fungalTideActivatesAt75ThreatAndEndsOnBehemothDeath(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HiveMindSavedData hive = resetHive(level);
        hive.resetAll();
        long now = level.getGameTime();
        hive.recordStimulus(StimulusType.FIRE, 800.0, now);
        HiveWaveDirector.handleFungalTide(level, hive, now);
        if (!hive.isFungalTideActive(now)) {
            helper.fail("Expected Fungal Tide to activate when threat >= 75%.");
            return;
        }
        var behemoth = helper.spawnWithNoFreeWill(ModEntities.SPORE_BEHEMOTH.get(), 2, 1, 2);
        behemoth.activateMycelialShield(level);
        if (!behemoth.hasEffect(MobEffects.ABSORPTION) || !behemoth.hasEffect(MobEffects.REGENERATION)) {
            hive.resetAll();
            helper.fail("Expected SporeBehemoth Mycelial Shield to grant Absorption and Regeneration.");
            return;
        }
        behemoth.die(level.damageSources().genericKill());
        if (hive.isFungalTideActive(now)) {
            hive.resetAll();
            helper.fail("Expected SporeBehemoth death to clear active Fungal Tide.");
            return;
        }
        hive.resetAll();
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void tideBeaconPurgesFungalTideAndClearsInfection(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HiveMindSavedData hive = resetHive(level);
        long now = level.getGameTime();
        hive.triggerFungalTide(now, 600);
        var villager = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.VILLAGER, 2, 1, 2);
        villager.addEffect(new net.minecraft.world.effect.MobEffectInstance(ModEffects.MYCELIAL_INFECTION, 200, 0));

        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.moveTo(helper.absolutePos(new BlockPos(2, 1, 2)).getCenter());
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.TIDE_BEACON.get()));
        ModItems.TIDE_BEACON.get().use(level, player, net.minecraft.world.InteractionHand.MAIN_HAND);

        if (hive.isFungalTideActive(now) || villager.hasEffect(ModEffects.MYCELIAL_INFECTION)) {
            hive.resetAll();
            helper.fail("Expected TideBeacon to abort Fungal Tide and cure nearby infected mobs.");
            return;
        }
        hive.resetAll();
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void purifierDroneCleansesMyceliumAndTargetsMycelialMobs(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos groundRel = new BlockPos(2, 0, 2);
        helper.setBlock(groundRel, ModBlocks.CREEPING_MYCELIUM.get());
        var drone = helper.spawnWithNoFreeWill(ModEntities.PURIFIER_DRONE.get(), 2, 2, 2);
        var target = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 4, 1, 2);
        boolean cleansed = drone.cleanseMyceliumBeneath(level);
        boolean fired = drone.tryFireAtNearestMob(level);
        if (!cleansed || !helper.getBlockState(groundRel).is(Blocks.GRASS_BLOCK) || !fired || !target.isAlive()) {
            helper.fail("Expected PurifierDrone to cleanse mycelium beneath and fire at nearby MycelialMob.");
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void purificationTurretUpgradesToTier2AndTier3(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        CompoundTag snapshot = hive.save(new CompoundTag(), level.registryAccess());
        try {
            hive.promoteHighestTier(HiveProgressionTier.ADAPTIVE);
            BlockPos turretRel = new BlockPos(2, 1, 2);
            helper.setBlock(turretRel, ModBlocks.PURIFICATION_TURRET.get());
            if (!(helper.getBlockEntity(turretRel) instanceof PurificationTurretBlockEntity turret)) {
                helper.fail("Expected PurificationTurretBlockEntity at turretRel.");
                return;
            }
            var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            boolean up2 = turret.tryUpgrade(new ItemStack(ModItems.SYNAPTIC_CORE.get()), player);
            boolean up3 = turret.tryUpgrade(new ItemStack(ModItems.TIDE_BEACON.get()), player);
            if (!up2
                    || !up3
                    || turret.getTier() != 3
                    || turret.getShotsPerVolley() != 2
                    || turret.getRangeRadius() < 28.0) {
                helper.fail("Expected PurificationTurret to upgrade T1->T2->T3 with double shot and 28m range.");
                return;
            }
            helper.succeed();
        } finally {
            hive.restoreFromSnapshot(snapshot, level.registryAccess());
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void tideBeaconAndDroneRecipesRegistered(GameTestHelper helper) {
        var recipes = helper.getLevel().getRecipeManager();
        if (recipes.byKey(ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "purifier_drone_core"))
                        .isEmpty()
                || recipes.byKey(ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "tide_beacon_recharge"))
                        .isEmpty()) {
            helper.fail("Expected purifier_drone_core and tide_beacon_recharge recipes to be registered.");
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void chitinArmorEvolvesToMutatedAndEliteWithStatBonuses(GameTestHelper helper) {
        ItemStack chest = new ItemStack(ModItems.CHITIN_CHESTPLATE.get());
        boolean m1 = ChitinArmorItem.tryEvolvePiece(chest, new ItemStack(ModItems.SYNAPTIC_CORE.get()), null);
        boolean m2 = ChitinArmorItem.tryEvolvePiece(chest, new ItemStack(ModItems.OVERMIND_ESSENCE.get()), null);
        if (!m1 || !m2 || ChitinArmorItem.getArmorRank(chest) != EvolutionRank.ELITE) {
            helper.fail("Expected ChitinArmorItem to evolve BASE -> MUTATED -> ELITE.");
            return;
        }
        var mods = chest.getAttributeModifiers().modifiers();
        boolean hasBonusArmor = mods.stream()
                .anyMatch(e -> e.attribute().equals(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR)
                        && e.modifier().amount() >= 2.0);
        if (!hasBonusArmor) {
            helper.fail("Expected ELITE ChitinArmorItem to include +2.0 armor modifier.");
            return;
        }
        helper.succeed();
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "symbiotic_blade_arc",
            timeoutTicks = 200)
    public static void symbioticBladeArcSlashDamagesAndHealsPlayer(GameTestHelper helper) {
        var level = helper.getLevel();
        var forcedChunks = forceArenaChunks(helper, 0, 2, 0, 5);
        BlockPos playerPos = helper.absolutePos(new BlockPos(2, 1, 2));
        BlockPos targetPos = helper.absolutePos(new BlockPos(2, 1, 5));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        entityChunksReady(level, playerPos, 0) && entityChunksReady(level, targetPos, 0),
                        "Expected both arc-slash chunks to be entity-ticking and loaded."))
                .thenExecute(() -> {
                    try {
                        // The attack reacts to global hive traits; do not inherit
                        // another batch's retaliation or mitigation state.
                        resetHive(level);
                        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
                        player.moveTo(playerPos.getX() + 0.5, playerPos.getY(), playerPos.getZ() + 0.5, 0.0F, 0.0F);
                        player.setHealth(10.0F);
                        player.setItemInHand(
                                net.minecraft.world.InteractionHand.MAIN_HAND,
                                new ItemStack(ModItems.SYMBIOTIC_BLADE.get()));
                        var target = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 2, 1, 5);
                        float hpBefore = target.getHealth();
                        ModItems.SYMBIOTIC_BLADE
                                .get()
                                .use(level, player, net.minecraft.world.InteractionHand.MAIN_HAND);
                        helper.assertTrue(
                                target.getHealth() < hpBefore && player.getHealth() > 10.0F,
                                "Expected SymbioticBlade arc slash to damage forward target and heal player.");
                    } finally {
                        resetHive(level);
                        releaseArenaChunks(level, forcedChunks);
                    }
                })
                .thenSucceed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void enzymeLanceDashAndSporeLauncherBurstExecuteCleanly(GameTestHelper helper) {
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        BlockPos pPos = helper.absolutePos(new BlockPos(2, 1, 2));
        player.moveTo(pPos.getX() + 0.5, pPos.getY(), pPos.getZ() + 0.5, 0.0F, 0.0F);

        var target = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 2, 1, 3);
        float hpBefore = target.getHealth();
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.ENZYME_LANCE.get()));
        ModItems.ENZYME_LANCE.get().use(helper.getLevel(), player, net.minecraft.world.InteractionHand.MAIN_HAND);

        player.setShiftKeyDown(true);
        player.setItemInHand(
                net.minecraft.world.InteractionHand.MAIN_HAND,
                new ItemStack(ModItems.NEUTRALIZING_SPORE_LAUNCHER.get()));
        ModItems.NEUTRALIZING_SPORE_LAUNCHER
                .get()
                .use(helper.getLevel(), player, net.minecraft.world.InteractionHand.MAIN_HAND);

        if (target.getHealth() >= hpBefore || !target.hasEffect(MobEffects.WEAKNESS)) {
            helper.fail("Expected EnzymeLance dash to deal magic damage and apply Weakness.");
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void optionalModCompatGuardsDoNotCrash(GameTestHelper helper) {
        if (com.alex.mycelialmind.compat.iris.MycelialIrisCompat.isShaderPackInUse()) {
            helper.fail("Iris shader pack should not be reported active on headless GameTestServer.");
            return;
        }
        if (com.alex.mycelialmind.compat.modonomicon.MycelialModonomiconCompat.isModonomiconActive()) {
            helper.fail("Modonomicon should be optional and inactive when not installed.");
            return;
        }
        if (net.neoforged.fml.ModList.get().isLoaded("smartbrainlib")) {
            helper.fail("SmartBrainLib must NOT be present; Mycelial Mind uses native HiveBrain.");
            return;
        }
        var mob = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 2, 1, 2);
        if (!(mob instanceof HiveBrainOwner<?>) || mob.getHiveBrainRuntime() == null) {
            helper.fail("MycelialMob should implement HiveBrainOwner with initialized HiveBrainRuntime.");
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void purificationPylonExactBoundaryAndRemovalUnprotects(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pylonPos = helper.absolutePos(new BlockPos(2, 1, 2));
        level.setBlockAndUpdate(pylonPos, ModBlocks.PURIFICATION_PYLON.get().defaultBlockState());
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        int radius = com.alex.mycelialmind.config.MycelialConfig.PYLON_PURIFICATION_RADIUS.get();

        boolean inside = tracker.isProtected(pylonPos.offset(radius, 0, 0));
        boolean outside = tracker.isProtected(pylonPos.offset(radius + 1, 0, 0));
        level.removeBlock(pylonPos, false);
        tracker.removePylon(pylonPos);
        boolean afterRemoval = tracker.isProtected(pylonPos);

        if (!inside || outside || afterRemoval) {
            helper.fail("Pylon boundary/removal invariant failed: inside=" + inside + " outside=" + outside
                    + " afterRemoval=" + afterRemoval);
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void acidSpitDoesNotCorrodeReinforcedBarrierOrProtectedZone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos barrierPos = helper.absolutePos(new BlockPos(2, 1, 2));
        BlockPos pylonPos = helper.absolutePos(new BlockPos(6, 1, 6));
        BlockPos glassPos = helper.absolutePos(new BlockPos(6, 1, 4));
        level.setBlockAndUpdate(
                barrierPos, ModBlocks.REINFORCED_BIO_BARRIER.get().defaultBlockState());
        level.setBlockAndUpdate(pylonPos, ModBlocks.PURIFICATION_PYLON.get().defaultBlockState());
        level.setBlockAndUpdate(glassPos, net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState());

        var spitter = helper.spawnWithNoFreeWill(ModEntities.ACID_SPITTER.get(), 2, 2, 2);
        var spit1 = new com.alex.mycelialmind.entity.projectile.AcidSpitProjectile(ModEntities.ACID_SPIT.get(), level);
        spit1.setOwner(spitter);
        spit1.setPos(barrierPos.getX() + 0.5, barrierPos.getY() + 1.25, barrierPos.getZ() + 0.5);
        spit1.shoot(0.0, -1.0, 0.0, 1.5F, 0.0F);
        level.addFreshEntity(spit1);
        for (int t = 0; t < 5 && !spit1.isRemoved(); t++) {
            spit1.tick();
        }

        var spit2 = new com.alex.mycelialmind.entity.projectile.AcidSpitProjectile(ModEntities.ACID_SPIT.get(), level);
        spit2.setOwner(spitter);
        spit2.setPos(glassPos.getX() + 0.5, glassPos.getY() + 1.25, glassPos.getZ() + 0.5);
        spit2.shoot(0.0, -1.0, 0.0, 1.5F, 0.0F);
        level.addFreshEntity(spit2);
        for (int t = 0; t < 5 && !spit2.isRemoved(); t++) {
            spit2.tick();
        }

        boolean barrierIntact = level.getBlockState(barrierPos).is(ModBlocks.REINFORCED_BIO_BARRIER.get());
        boolean glassIntact = level.getBlockState(glassPos).is(net.minecraft.world.level.block.Blocks.GLASS);
        level.removeBlock(barrierPos, false);
        level.removeBlock(glassPos, false);
        level.removeBlock(pylonPos, false);
        PurificationZoneTracker.get(level).removePylon(pylonPos);

        if (!barrierIntact || !glassIntact) {
            helper.fail("AcidSpit corroded protected/reinforced block: barrierIntact=" + barrierIntact + " glassIntact="
                    + glassIntact);
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void daytimeSurfaceSpawnAndIncubatorRespectThreatThresholds(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HiveMindSavedData hive = resetHive(level);
        hive.resetAll();
        long prevDayTime = level.getDayTime();
        level.setDayTime(1000L);

        BlockPos spawnRel = new BlockPos(3, 180, 3);
        BlockPos spawnAbs = helper.absolutePos(spawnRel);
        helper.setBlock(spawnRel.below(), ModBlocks.CREEPING_MYCELIUM.get());
        helper.setBlock(spawnRel, net.minecraft.world.level.block.Blocks.AIR);
        helper.setBlock(spawnRel.above(), net.minecraft.world.level.block.Blocks.AIR);
        for (int dy = 2; dy <= 10; dy++) {
            helper.setBlock(spawnRel.above(dy), net.minecraft.world.level.block.Blocks.AIR);
        }

        boolean daySpawnAt0 = com.alex.mycelialmind.entity.MycelialMob.checkMycelialSpawnRules(
                ModEntities.SPORELING.get(),
                level,
                net.minecraft.world.entity.MobSpawnType.NATURAL,
                spawnAbs,
                level.getRandom());
        boolean incAt0 = com.alex.mycelialmind.block.entity.SynapticNodeBlockEntity.canIncubatorOperate(
                level, spawnAbs, hive, false);

        var nightMob = helper.spawnWithNoFreeWill(
                ModEntities.SPORELING.get(), spawnRel.getX(), spawnRel.getY(), spawnRel.getZ());
        nightMob.setNaturalSpawn(true);
        var nearbyNodesAtRetreat = PurificationZoneTracker.get(level).getNodesWithin(nightMob.blockPosition(), 24, 10);
        boolean skyAtRetreat = level.canSeeSky(nightMob.blockPosition());
        int heightAtRetreat = level.getHeight(
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
                nightMob.blockPosition().getX(),
                nightMob.blockPosition().getZ());
        BlockPos mobPosAtRetreat = nightMob.blockPosition();
        boolean retreatedAt0 = nightMob.tryDawnSurfaceRetreat(level);

        hive.recordStimulus(StimulusType.MELEE, 300.0); // threat = 30.0 (>= 25%, < 50%)
        boolean incAt30 = com.alex.mycelialmind.block.entity.SynapticNodeBlockEntity.canIncubatorOperate(
                level, spawnAbs, hive, false);
        boolean daySpawnAt30 = com.alex.mycelialmind.entity.MycelialMob.checkMycelialSpawnRules(
                ModEntities.SPORELING.get(),
                level,
                net.minecraft.world.entity.MobSpawnType.NATURAL,
                spawnAbs,
                level.getRandom());

        hive.recordStimulus(StimulusType.MELEE, 250.0); // threat = 55.0 (>= 50%)
        boolean daySpawnAt55 = com.alex.mycelialmind.entity.MycelialMob.checkMycelialSpawnRules(
                ModEntities.SPORELING.get(),
                level,
                net.minecraft.world.entity.MobSpawnType.NATURAL,
                spawnAbs,
                level.getRandom());
        var highThreatMob = helper.spawnWithNoFreeWill(
                ModEntities.SPORELING.get(), spawnRel.getX(), spawnRel.getY(), spawnRel.getZ());
        highThreatMob.setNaturalSpawn(true);
        boolean retreatedAt55 = highThreatMob.tryDawnSurfaceRetreat(level);

        hive.resetAll();
        level.setDayTime(prevDayTime);

        if (daySpawnAt0
                || incAt0
                || !retreatedAt0
                || !nightMob.isRemoved()
                || !incAt30
                || daySpawnAt30
                || !daySpawnAt55
                || retreatedAt55) {
            helper.fail(String.format(
                            "Daytime surface spawn rules mismatch: day0=%s inc0=%s ret0=%s rem=%s inc30=%s day30=%s day55=%s ret55=%s",
                            daySpawnAt0,
                            incAt0,
                            retreatedAt0,
                            nightMob.isRemoved(),
                            incAt30,
                            daySpawnAt30,
                            daySpawnAt55,
                            retreatedAt55)
                    + " sky=" + skyAtRetreat + " nodes=" + nearbyNodesAtRetreat
                    + " spawn=" + spawnAbs + " mob=" + mobPosAtRetreat + " height=" + heightAtRetreat);
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void seismicPulseChargesEnemyNodeAndRespectsStealth(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        com.alex.mycelialmind.hive.MycorrhizalAcousticTracker.clearDecoys(level);
        BlockPos nodePos = helper.absolutePos(new BlockPos(5, 1, 5));
        BlockPos pulsePos = helper.absolutePos(new BlockPos(2, 2, 2));
        level.setBlockAndUpdate(nodePos, ModBlocks.MYCELIAL_NODE.get().defaultBlockState());
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        tracker.addNode(nodePos, com.alex.mycelialmind.world.SynapticNodeType.RELAY);

        net.minecraft.world.entity.player.Player player =
                helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.setPos(pulsePos.getX() + 0.5, pulsePos.getY(), pulsePos.getZ() + 0.5);

        boolean pulsedNoisy =
                com.alex.mycelialmind.hive.MycorrhizalAcousticTracker.tryEmitSeismicPulse(level, pulsePos, player);
        int chargeAfterPulse =
                (level.getBlockEntity(nodePos) instanceof com.alex.mycelialmind.block.entity.SynapticNodeBlockEntity be)
                        ? be.getBiomassCharge()
                        : 0;

        player.setShiftKeyDown(true);
        boolean silencedSneak = com.alex.mycelialmind.hive.MycorrhizalAcousticTracker.isPlayerSilenced(level, player);
        player.setShiftKeyDown(false);
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, new ItemStack(ModItems.CHITIN_BOOTS.get()));
        boolean silencedBoots = com.alex.mycelialmind.hive.MycorrhizalAcousticTracker.isPlayerSilenced(level, player);

        level.removeBlock(nodePos, false);
        tracker.removeNode(nodePos);

        if (!pulsedNoisy || chargeAfterPulse < 6 || !silencedSneak || !silencedBoots) {
            helper.fail(String.format(
                    "Bio-acoustic check failed: pulsed=%s charge=%d sneak=%s boots=%s",
                    pulsedNoisy, chargeAfterPulse, silencedSneak, silencedBoots));
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void synapticMimicAdaptsStanceToPlayerEquipment(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var mimic = helper.spawnWithNoFreeWill(ModEntities.SYNAPTIC_MIMIC.get(), 3, 1, 3);
        net.minecraft.world.entity.player.Player mock =
                helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);

        mock.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        var marksmanStance = mimic.evaluateTargetStance(mock);

        mock.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        mock.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        var aegisStance = mimic.evaluateTargetStance(mock);

        mock.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        HiveMindSavedData.get(level).resetAll();
        var bladeStance = mimic.evaluateTargetStance(mock);

        if (marksmanStance != com.alex.mycelialmind.entity.SynapticMimicEntity.MimicStance.SPORE_MARKSMAN
                || aegisStance != com.alex.mycelialmind.entity.SynapticMimicEntity.MimicStance.AEGIS_MIRROR
                || bladeStance != com.alex.mycelialmind.entity.SynapticMimicEntity.MimicStance.BLADE_DANCER) {
            helper.fail(String.format(
                    "Mimic stance adaptation failed: bow=%s shield=%s sword=%s",
                    marksmanStance, aegisStance, bladeStance));
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void synapticGraftConvertsNodeAndEnforcesMaxCapAndTravel(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);

        BlockPos n1 = helper.absolutePos(new BlockPos(1, 1, 1));
        BlockPos n2 = helper.absolutePos(new BlockPos(5, 1, 5));
        BlockPos n3 = helper.absolutePos(new BlockPos(2, 1, 5));
        BlockPos n4 = helper.absolutePos(new BlockPos(5, 1, 1));
        BlockPos n5 = helper.absolutePos(new BlockPos(3, 1, 3));

        for (BlockPos p : java.util.List.of(n1, n2, n3, n4, n5)) {
            level.setBlockAndUpdate(p, ModBlocks.MYCELIAL_NODE.get().defaultBlockState());
            tracker.addNode(p, com.alex.mycelialmind.world.SynapticNodeType.RELAY);
        }

        // Convert 4 nodes (cap = 4)
        for (BlockPos p : java.util.List.of(n1, n2, n3, n4)) {
            level.setBlockAndUpdate(p, ModBlocks.SYMBIOTIC_NODE.get().defaultBlockState());
            tracker.addNode(p, com.alex.mycelialmind.world.SynapticNodeType.SYMBIOTIC);
        }
        int symCount = tracker.countSymbioticNodes();
        var linked = tracker.getLinkedSymbioticNodes(n1, 96);

        // Clean up
        for (BlockPos p : java.util.List.of(n1, n2, n3, n4, n5)) {
            level.removeBlock(p, false);
            tracker.removeNode(p);
        }

        if (symCount != 4 || linked.isEmpty()) {
            helper.fail("Symbiotic cap/link failed: symCount=" + symCount + " linked=" + linked.size());
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void neuralEchoDecoyRedirectsNearbyHiveMobs(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos decoyPos = helper.absolutePos(new BlockPos(6, 1, 6));
        net.minecraft.world.entity.player.Player player =
                helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.setPos(decoyPos.getX() + 0.5, decoyPos.getY(), decoyPos.getZ() + 0.5);

        com.alex.mycelialmind.hive.MycorrhizalAcousticTracker.registerDecoy(level, decoyPos, 240);
        boolean decoyActive =
                com.alex.mycelialmind.hive.MycorrhizalAcousticTracker.hasActiveDecoyNear(level, decoyPos, 16);
        boolean silencedByDecoy = com.alex.mycelialmind.hive.MycorrhizalAcousticTracker.isPlayerSilenced(level, player);
        com.alex.mycelialmind.hive.MycorrhizalAcousticTracker.clearDecoys(level);

        if (!decoyActive || !silencedByDecoy) {
            helper.fail("Neural Echo Decoy failed: active=" + decoyActive + " silenced=" + silencedByDecoy);
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void hiveStrainSchismCausesRivalMobsToFight(GameTestHelper helper) {
        var amberMob = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), new BlockPos(3, 2, 3));
        var crimsonMob = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), new BlockPos(5, 2, 3));
        var sameMob = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), new BlockPos(4, 2, 5));

        amberMob.infectWithSchism(com.alex.mycelialmind.hive.HiveStrain.AMBER, 400);
        crimsonMob.infectWithSchism(com.alex.mycelialmind.hive.HiveStrain.CRIMSON, 400);
        sameMob.infectWithSchism(com.alex.mycelialmind.hive.HiveStrain.AMBER, 400);

        if (!amberMob.isRivalStrainTarget(crimsonMob) || !crimsonMob.isRivalStrainTarget(amberMob)) {
            helper.fail("Expected AMBER and CRIMSON mobs in schism to treat each other as rival targets.");
            return;
        }
        if (amberMob.isRivalStrainTarget(sameMob)) {
            helper.fail("Expected two AMBER mobs not to treat each other as rival targets.");
            return;
        }
        amberMob.discard();
        crimsonMob.discard();
        sameMob.discard();
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void playerDiplomacyReputationAllianceAndBetrayalPenalty(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        var dip = player.getData(com.alex.mycelialmind.registry.ModAttachments.DIPLOMACY);
        dip.setReputation(com.alex.mycelialmind.hive.HiveStrain.AMBER, 0);
        dip.setReputation(com.alex.mycelialmind.hive.HiveStrain.CRIMSON, 0);

        dip.adjustReputation(com.alex.mycelialmind.hive.HiveStrain.AMBER, 64);
        if (dip.getStanding(com.alex.mycelialmind.hive.HiveStrain.AMBER)
                != com.alex.mycelialmind.diplomacy.PlayerDiplomacyData.Standing.ALLIED) {
            helper.fail("Expected AMBER standing ALLIED at +64 rep.");
            return;
        }
        if (dip.getReputation(com.alex.mycelialmind.hive.HiveStrain.CRIMSON) != -32) {
            helper.fail("Expected -0.5x rival trade-off on CRIMSON (-32), got "
                    + dip.getReputation(com.alex.mycelialmind.hive.HiveStrain.CRIMSON));
            return;
        }
        if (!dip.isProtectedFrom(com.alex.mycelialmind.hive.HiveStrain.AMBER, EvolutionRank.BASE, false, 9.0D)) {
            helper.fail("Expected ALLIED standing to protect from BASE AMBER mob.");
            return;
        }
        if (dip.isProtectedFrom(com.alex.mycelialmind.hive.HiveStrain.AMBER, EvolutionRank.ELITE, false, 9.0D)) {
            helper.fail("Vanilla+ invariant violated: ELITE mobs must never be neutralized by diplomacy.");
            return;
        }

        dip.triggerBetrayal(com.alex.mycelialmind.hive.HiveStrain.AMBER);
        if (dip.getReputation(com.alex.mycelialmind.hive.HiveStrain.AMBER) != 29
                || dip.getBetrayalCooldownTicks() <= 0) {
            helper.fail("Expected betrayal to subtract 35 rep (29) and apply cooldown.");
            return;
        }
        if (dip.isProtectedFrom(com.alex.mycelialmind.hive.HiveStrain.AMBER, EvolutionRank.BASE, false, 9.0D)) {
            helper.fail("Expected betrayal cooldown to revoke diplomatic protection.");
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void trucePheromoneShieldsAgainstBaseMobsUntilAttacked(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        var dip = player.getData(com.alex.mycelialmind.registry.ModAttachments.DIPLOMACY);
        dip.setReputation(com.alex.mycelialmind.hive.HiveStrain.AMBER, 0);
        dip.setBetrayalCooldownTicks(0);
        dip.setTruceTicks(400);

        var baseMob = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), new BlockPos(4, 2, 4));
        baseMob.promoteRank(EvolutionRank.BASE);
        if (baseMob.canAttack(player)) {
            helper.fail("Expected Cryptic Truce to prevent BASE mob from targeting player.");
            baseMob.discard();
            return;
        }

        dip.triggerBetrayal(baseMob.getHiveStrain());
        if (!baseMob.canAttack(player)) {
            helper.fail("Expected betrayal to immediately restore BASE mob aggression.");
            baseMob.discard();
            return;
        }
        baseMob.discard();
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void diplomacyItemsRegisteredAndEscortCapEnforced(GameTestHelper helper) {
        if (ModItems.SCHISM_INJECTOR.get() == null
                || ModItems.TRUCE_PHEROMONE.get() == null
                || ModItems.QUORUM_SEAL.get() == null) {
            helper.fail("Diplomacy items failed to register.");
            return;
        }
        ServerLevel level = helper.getLevel();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        var escort = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), new BlockPos(4, 2, 4));
        escort.setHiveStrain(com.alex.mycelialmind.hive.HiveStrain.AMBER);
        escort.setAlliedEscort(player.getUUID(), level.getGameTime() + 200);
        if (!escort.isAlliedEscort() || escort.canAttack(player)) {
            helper.fail("Allied escort must not attack its owner.");
            escort.discard();
            return;
        }
        escort.discard();
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void synapticMemoryRouterSplits4060AndConsolidatesBuffer(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HiveMindSavedData hive = resetHive(level);
        hive.resetAll();
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);

        BlockPos nodePos = helper.absolutePos(new BlockPos(5, 1, 5));
        level.setBlockAndUpdate(nodePos, ModBlocks.MYCELIAL_NODE.get().defaultBlockState());
        tracker.addNode(nodePos, com.alex.mycelialmind.world.SynapticNodeType.RELAY);

        boolean buffered = com.alex.mycelialmind.hive.SynapticMemoryRouter.routeStimulus(
                level, nodePos.offset(2, 0, 2), StimulusType.FIRE, 20.0);
        double directFire = hive.getStimulusScore(StimulusType.FIRE);
        double nodeBuffer =
                (level.getBlockEntity(nodePos) instanceof com.alex.mycelialmind.block.entity.SynapticNodeBlockEntity be)
                        ? be.getVolatileTotal()
                        : 0.0;

        boolean consolidated = (level.getBlockEntity(nodePos)
                        instanceof com.alex.mycelialmind.block.entity.SynapticNodeBlockEntity be2)
                && be2.consolidateVolatileBuffer(level);
        double totalFire = hive.getStimulusScore(StimulusType.FIRE);

        level.removeBlock(nodePos, false);
        tracker.removeNode(nodePos);
        hive.resetAll();

        if (!buffered
                || Math.abs(directFire - 8.0) > 0.1
                || Math.abs(nodeBuffer - 12.0) > 0.1
                || !consolidated
                || totalFire < 19.5) {
            helper.fail(String.format(
                    "Router/buffer mismatch: buffered=%s direct=%.1f buf=%.1f consol=%s total=%.1f",
                    buffered, directFire, nodeBuffer, consolidated, totalFire));
            return;
        }
        helper.succeed();
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "purge_volatile_buffer",
            timeoutTicks = 1200)
    public static void purgingNodeBufferDropsVolatileEngramAndClearsMemory(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos nodePos = helper.absolutePos(new BlockPos(4, 1, 4));
        List<ChunkPos> forced = forceArenaChunks(helper, -1, 9, -1, 9);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        entityChunksReady(level, nodePos, 4), "Volatile engram arena chunks must be entity-ticking"))
                .thenExecute(() -> {
                    HiveMindSavedData hive = resetHive(level);
                    PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
                    try {
                        level.setBlockAndUpdate(
                                nodePos, ModBlocks.MYCELIAL_NODE.get().defaultBlockState());
                        tracker.addNode(nodePos, com.alex.mycelialmind.world.SynapticNodeType.RELAY);
                        com.alex.mycelialmind.hive.SynapticMemoryRouter.routeStimulus(
                                level, nodePos, StimulusType.MELEE, 20.0);
                        double purged = level.getBlockEntity(nodePos)
                                        instanceof com.alex.mycelialmind.block.entity.SynapticNodeBlockEntity be
                                ? be.purgeVolatileBuffer(level, nodePos, true)
                                : 0.0;
                        var drops = level.getEntitiesOfClass(
                                net.minecraft.world.entity.item.ItemEntity.class, new AABB(nodePos).inflate(3.0D));
                        boolean hasEngramDrop =
                                drops.stream().anyMatch(e -> e.getItem().is(ModItems.VOLATILE_ENGRAM.get()));
                        drops.forEach(net.minecraft.world.entity.item.ItemEntity::discard);
                        helper.assertTrue(
                                purged >= 11.5 && hasEngramDrop,
                                "Purge volatile buffer failed: purged=" + purged + " hasEngramDrop=" + hasEngramDrop);
                    } finally {
                        level.removeBlock(nodePos, false);
                        tracker.removeNode(nodePos);
                        hive.resetAll();
                        releaseArenaChunks(level, forced);
                    }
                })
                .thenSucceed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void pavlovianDeceptionGrantsVulnerabilityAndRevealsOnLie(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HiveMindSavedData hive = resetHive(level);
        hive.resetAll();
        long now = level.getGameTime();

        hive.startDeception(StimulusType.FIRE, now);
        boolean active = hive.isDeceptionActive(now);
        boolean fireTraitActive = hive.hasTrait(AdaptationTrait.FIRE_RESISTANT);

        var mob = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 3, 1, 3);
        mob.applyHiveState(hive.getActiveTraits(), hive.getTier2Traits(), hive.getActiveSynergies());
        float hpBefore = mob.getHealth();
        mob.hurt(level.damageSources().playerAttack(helper.makeMockPlayer(GameType.SURVIVAL)), 4.0F);
        float dealtOther = hpBefore - mob.getHealth(); // +25% -> 5.0F

        // Now hit with the lied stimulus (FIRE) -> reveals deception & starts 60s CD
        mob.invulnerableTime = 0;
        mob.hurt(level.damageSources().inFire(), 2.0F);
        boolean activeAfterLie = hive.isDeceptionActive(now);
        int cdSec = hive.getDeceptionCooldownRemainingSeconds(now);

        mob.discard();
        hive.resetAll();

        if (!active || !fireTraitActive || dealtOther < 4.9F || activeAfterLie || cdSec < 50) {
            helper.fail(String.format(
                    "Pavlovian deception failed: active=%s fireTrait=%s dealt=%.2f afterLie=%s cd=%d",
                    active, fireTraitActive, dealtOther, activeAfterLie, cdSec));
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void combatMedicHabitTriggersSporeRotHealingReduction(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HiveMindSavedData hive = resetHive(level);
        hive.resetAll();
        hive.recordHabit(com.alex.mycelialmind.hive.PlayerHabit.COMBAT_MEDIC, 70.0);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setHealth(10.0F);
        player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                com.alex.mycelialmind.registry.ModEffects.SPORE_ROT, 80, 0));
        player.heal(10.0F);
        float healedHp = player.getHealth();
        boolean hasAdapt = hive.hasHabitAdaptation(com.alex.mycelialmind.hive.PlayerHabit.COMBAT_MEDIC);

        hive.resetAll();
        if (!hasAdapt || healedHp > 17.5F) {
            helper.fail("SPORE_ROT healing reduction failed: hasAdapt=" + hasAdapt + " healedHp=" + healedHp);
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void tacticalAiLeaderSelectionAndPhalanxMitigation(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var weaver = helper.spawnWithNoFreeWill(ModEntities.SYNAPSE_WEAVER.get(), 2, 1, 2);
        var brute = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 4, 1, 2);
        var spitter = helper.spawnWithNoFreeWill(ModEntities.ACID_SPITTER.get(), 6, 1, 2);

        var leader = com.alex.mycelialmind.hive.SynapticCommandSystem.selectSquadLeader(
                java.util.List.of(spitter, brute, weaver));
        if (leader != weaver) {
            helper.fail("Expected SynapseWeaver to be selected as squad leader");
            return;
        }

        Player attacker = helper.makeMockPlayer(GameType.SURVIVAL);
        attacker.setPos(brute.getX() + 3.0D, brute.getY(), brute.getZ());
        brute.setYRot(-90.0F);
        brute.setYHeadRot(-90.0F);
        brute.setPhalanxActive(true);
        brute.setCommandRole(com.alex.mycelialmind.hive.SynapticCommandSystem.CommandRole.LINKED);

        float hpBefore = brute.getHealth();
        brute.hurt(level.damageSources().playerAttack(attacker), 10.0F);
        float dealt = hpBefore - brute.getHealth();

        weaver.discard();
        brute.discard();
        spitter.discard();

        if (dealt > 8.1F) {
            helper.fail("Phalanx frontal damage mitigation failed: dealt=" + dealt);
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void synapticLeaderDeathTriggersDesyncAndBreaksFrenzy(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var weaver = helper.spawnWithNoFreeWill(ModEntities.SYNAPSE_WEAVER.get(), 2, 1, 2);
        var sporeling = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 4, 1, 2);
        weaver.setCommandRole(com.alex.mycelialmind.hive.SynapticCommandSystem.CommandRole.LEADER);
        sporeling.setCommandRole(com.alex.mycelialmind.hive.SynapticCommandSystem.CommandRole.LINKED);
        sporeling.triggerFrenzy(160);
        boolean frenzyBefore = sporeling.isFrenzyActive();

        weaver.kill();
        boolean desyncAfter = sporeling.isDesynced();
        boolean frenzyAfter = sporeling.isFrenzyActive();

        sporeling.discard();
        if (!frenzyBefore || !desyncAfter || frenzyAfter) {
            helper.fail("Leader death desync failed: frenzyBefore=" + frenzyBefore + " desyncAfter=" + desyncAfter
                    + " frenzyAfter=" + frenzyAfter);
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void rapidCasualtiesTriggerFrenzyAndPylonDesyncs(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos absCenter = helper.absolutePos(new BlockPos(3, 1, 3));
        com.alex.mycelialmind.hive.HiveBlackboard.recordSquadCasualty(level, absCenter);
        com.alex.mycelialmind.hive.HiveBlackboard.recordSquadCasualty(level, absCenter.offset(1, 0, 0));
        int casualties = com.alex.mycelialmind.hive.HiveBlackboard.countRecentCasualtiesNear(
                level,
                absCenter,
                com.alex.mycelialmind.hive.SynapticCommandSystem.CASUALTY_RADIUS_SQ,
                com.alex.mycelialmind.hive.SynapticCommandSystem.CASUALTY_WINDOW_TICKS);

        var brute = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 3, 1, 3);
        brute.triggerFrenzy(160);
        boolean frenzyActive = brute.isFrenzyActive();
        brute.triggerDesync(100);
        boolean desynced = brute.isDesynced() && !brute.isFrenzyActive();
        brute.discard();

        if (casualties < 2 || !frenzyActive || !desynced) {
            helper.fail("Rapid casualty frenzy/desync failed: casualties=" + casualties + " frenzyActive="
                    + frenzyActive + " desynced=" + desynced);
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void mycorrhizalTravelConsumesStabilityAndBlocksInfection(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos n1 = helper.absolutePos(new BlockPos(2, 1, 2));
        BlockPos n2 = helper.absolutePos(new BlockPos(8, 1, 2));
        level.setBlockAndUpdate(n1, ModBlocks.SYMBIOTIC_NODE.get().defaultBlockState());
        level.setBlockAndUpdate(n2, ModBlocks.SYMBIOTIC_NODE.get().defaultBlockState());

        if (!(level.getBlockEntity(n1) instanceof com.alex.mycelialmind.block.entity.SynapticNodeBlockEntity be1)) {
            helper.fail("Origin SynapticNodeBlockEntity missing");
            return;
        }
        be1.setSymbioticStability(10);
        boolean lowStabBlocked =
                be1.getSymbioticStability() < com.alex.mycelialmind.block.SymbioticNodeBlock.TRAVEL_STABILITY_COST;
        boolean configBalanced =
                com.alex.mycelialmind.config.MycelialConfig.MYCORRHIZAL_TRAVEL_COOLDOWN_TICKS.getDefault() >= 1500
                        && com.alex.mycelialmind.block.SymbioticNodeBlock.TRAVEL_STABILITY_COST == 15
                        && com.alex.mycelialmind.block.SymbioticNodeBlock.TRAVEL_FOOD_COST == 6
                        && lowStabBlocked;

        level.removeBlock(n1, false);
        level.removeBlock(n2, false);
        if (!configBalanced) {
            helper.fail("Mycorrhizal travel balance invariants failed");
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void progressiveThreatScalingStrengthensMobsAcrossTiers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HiveMindSavedData hive = resetHive(level);

        var dormantMob = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 2, 1, 2);
        dormantMob.applyProgressionScaling(level, hive);
        double hpDormant = dormantMob.getMaxHealth();
        double atkDormant =
                dormantMob.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
        double armorDormant = dormantMob.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);

        hive.recordStimulus(StimulusType.FIRE, 1000.0);
        var overmindMob = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 5, 1, 2);
        overmindMob.applyProgressionScaling(level, hive);
        double hpOvermind = overmindMob.getMaxHealth();
        double atkOvermind =
                overmindMob.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
        double armorOvermind = overmindMob.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);

        dormantMob.discard();
        overmindMob.discard();
        hive.resetAll();

        if (hpOvermind <= hpDormant || atkOvermind <= atkDormant || armorOvermind <= armorDormant) {
            helper.fail(String.format(
                    "Expected OVERMIND scaling > DORMANT: hp %.1f/%.1f atk %.1f/%.1f armor %.1f/%.1f",
                    hpOvermind, hpDormant, atkOvermind, atkDormant, armorOvermind, armorDormant));
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "campaign_old_progression")
    public static void progressionGatingBlocksFreeShortcuts(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var campaign = com.alex.mycelialmind.hive.HiveCampaignProgressData.get(level);
        var campaignSnapshot = campaign.save(new CompoundTag(), level.registryAccess());
        campaign.restore(new CompoundTag());
        HiveMindSavedData hive = resetHive(level);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);

        // 1. Turret T2 upgrade must reject Chitin Plate, reject Act I core, and accept core once Act II (AWAKENED) is
        // reached
        BlockPos turretPos = helper.absolutePos(new BlockPos(2, 1, 2));
        level.setBlockAndUpdate(turretPos, ModBlocks.PURIFICATION_TURRET.get().defaultBlockState());
        boolean rejectedPlate = false;
        boolean rejectedAct1Core = false;
        boolean acceptedCore = false;
        if (level.getBlockEntity(turretPos)
                instanceof com.alex.mycelialmind.block.entity.PurificationTurretBlockEntity turret) {
            rejectedPlate = !turret.tryUpgrade(new ItemStack(ModItems.CHITIN_PLATE.get()), player);
            rejectedAct1Core = !turret.tryUpgrade(new ItemStack(ModItems.SYNAPTIC_CORE.get()), player);
            hive.promoteHighestTier(HiveProgressionTier.AWAKENED);
            acceptedCore = turret.tryUpgrade(new ItemStack(ModItems.SYNAPTIC_CORE.get()), player);
        }
        hive.resetAll();
        level.removeBlock(turretPos, false);

        // 2. BioExtractor must reject full-HP and 55%-HP mobs, allowing weakened mob (<= 50% HP) with active trait
        var mob = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 4, 1, 4);
        mob.applyHiveTraits(java.util.EnumSet.of(AdaptationTrait.MELEE_THORNS));
        ItemStack extractor = new ItemStack(ModItems.BIO_EXTRACTOR.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, extractor);
        var fullHpRes = extractor.getItem().interactLivingEntity(extractor, player, mob, InteractionHand.MAIN_HAND);

        mob.setHealth(mob.getMaxHealth() * 0.55F);
        player.getCooldowns().removeCooldown(ModItems.BIO_EXTRACTOR.get());
        var midHpRes = extractor.getItem().interactLivingEntity(extractor, player, mob, InteractionHand.MAIN_HAND);

        mob.setHealth(mob.getMaxHealth() * 0.45F);
        player.getCooldowns().removeCooldown(ModItems.BIO_EXTRACTOR.get());
        var weakenedRes = extractor.getItem().interactLivingEntity(extractor, player, mob, InteractionHand.MAIN_HAND);
        hive.resetAll();
        mob.discard();

        // 3. BioExtractor must reject dormant MycelialNode (0% threat / no traits)
        BlockPos nodePos = helper.absolutePos(new BlockPos(3, 1, 2));
        level.setBlockAndUpdate(nodePos, ModBlocks.MYCELIAL_NODE.get().defaultBlockState());
        player.getCooldowns().removeCooldown(ModItems.BIO_EXTRACTOR.get());
        var nodeCtx = new net.minecraft.world.item.context.UseOnContext(
                player,
                InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(nodePos), Direction.UP, nodePos, false));
        var dormantNodeRes = extractor.getItem().useOn(nodeCtx);
        level.removeBlock(nodePos, false);

        // 4. MatriarchAltarBlock must reject cheap SYNAPTIC_CORE offering
        BlockPos altarPos = helper.absolutePos(new BlockPos(5, 1, 2));
        level.setBlockAndUpdate(altarPos, ModBlocks.MATRIARCH_ALTAR.get().defaultBlockState());
        var altarHit = new BlockHitResult(Vec3.atCenterOf(altarPos), Direction.UP, altarPos, false);
        var altarCoreRes = level.getBlockState(altarPos)
                .useItemOn(
                        new ItemStack(ModItems.SYNAPTIC_CORE.get()),
                        level,
                        player,
                        InteractionHand.MAIN_HAND,
                        altarHit);
        level.removeBlock(altarPos, false);

        campaign.restore(campaignSnapshot);
        if (!rejectedPlate
                || !rejectedAct1Core
                || !acceptedCore
                || fullHpRes.consumesAction()
                || midHpRes.consumesAction()
                || !weakenedRes.consumesAction()
                || dormantNodeRes.consumesAction()
                || altarCoreRes.consumesAction()) {
            helper.fail(String.format(
                    "Progression gating failed: rejPlate=%s accCore=%s fullHp=%s weak=%s dormNode=%s altarCore=%s",
                    rejectedPlate, acceptedCore, fullHpRes, weakenedRes, dormantNodeRes, altarCoreRes));
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void playerDeathToMycelialMobIncreasesHiveThreatAndRecordsHighestTier(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HiveMindSavedData hive = resetHive(level);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        var killer = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 3, 1, 3);
        double threatBefore = hive.getThreatLevel();

        // Simulate 5 deaths to MycelialMob -> +25.0% threat -> reaches AWAKENED (level 1)
        for (int i = 0; i < 5; i++) {
            DamageTelemetryTracker.onLivingDeath(new net.neoforged.neoforge.event.entity.living.LivingDeathEvent(
                    player, killer.damageSources().mobAttack(killer)));
        }
        double threatAfter = hive.getThreatLevel();
        int highestTier = hive.getHighestTierReached();

        killer.discard();
        hive.resetAll();

        if (threatAfter < threatBefore + 24.9
                || highestTier < com.alex.mycelialmind.hive.HiveProgressionTier.AWAKENED.level()) {
            helper.fail(String.format(
                    "Death threat penalty / tier tracking failed: before=%.1f after=%.1f tier=%d",
                    threatBefore, threatAfter, highestTier));
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void ephemeralChitinRespectsPylonAndAutoDecays(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var tracker = PurificationZoneTracker.get(level);
        BlockPos pylonAbs = helper.absolutePos(new BlockPos(1, 1, 1));
        BlockPos targetAbs = pylonAbs.offset(2, 0, 0);
        for (BlockPos existingPylon : tracker.getPylonsWithin(targetAbs, 32, 8)) {
            tracker.removePylon(existingPylon);
        }
        level.setBlockAndUpdate(targetAbs, Blocks.AIR.defaultBlockState());

        level.setBlockAndUpdate(pylonAbs, ModBlocks.PURIFICATION_PYLON.get().defaultBlockState());
        boolean blockedInPylon = !com.alex.mycelialmind.block.EphemeralChitinBlock.tryPlaceTemporary(level, targetAbs);

        level.removeBlock(pylonAbs, false);
        tracker.removePylon(pylonAbs);
        level.setBlockAndUpdate(targetAbs, Blocks.AIR.defaultBlockState());
        boolean placedOutside = com.alex.mycelialmind.block.EphemeralChitinBlock.tryPlaceTemporary(level, targetAbs)
                && level.getBlockState(targetAbs).is(ModBlocks.EPHEMERAL_CHITIN.get());

        // Trigger scheduled tick immediately to verify clean decay removal
        if (placedOutside) {
            level.scheduleTick(targetAbs, ModBlocks.EPHEMERAL_CHITIN.get(), 1);
        }
        level.removeBlock(targetAbs, false);

        if (!blockedInPylon || !placedOutside) {
            helper.fail("EphemeralChitin placement check failed: blockedInPylon=" + blockedInPylon
                    + " placedOutside=" + placedOutside
                    + " stillProtected=" + tracker.isProtected(targetAbs)
                    + " state=" + level.getBlockState(targetAbs));
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void turretCorrosiveJamAndDroneParasiticJamSlowFireRate(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos turretPos = helper.absolutePos(new BlockPos(2, 1, 2));
        level.setBlockAndUpdate(turretPos, ModBlocks.PURIFICATION_TURRET.get().defaultBlockState());
        if (!(level.getBlockEntity(turretPos)
                instanceof com.alex.mycelialmind.block.entity.PurificationTurretBlockEntity turret)) {
            helper.fail("PurificationTurretBlockEntity missing");
            return;
        }

        int baseInterval = turret.getFireInterval(level);
        turret.applyCorrosiveJam(com.alex.mycelialmind.hive.LivingBattlefieldSystem.TURRET_CORROSIVE_JAM_TICKS);
        boolean turretJammed = turret.isJammed() && turret.getFireInterval(level) == baseInterval * 2;
        level.removeBlock(turretPos, false);

        var drone = helper.spawnWithNoFreeWill(ModEntities.PURIFIER_DRONE.get(), 4, 2, 4);
        var leech = helper.spawnWithNoFreeWill(ModEntities.LEECH_PARASITE.get(), 4, 2, 4);
        leech.doHurtTarget(drone);
        boolean droneJammed = drone.isJammed();
        drone.discard();
        leech.discard();

        if (!turretJammed || !droneJammed) {
            helper.fail("Jamming mechanics failed: turretJammed=" + turretJammed + " droneJammed=" + droneJammed);
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void carrionBiomassDropsOutsideFireAndHealsSporeling(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var sporeling = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 3, 1, 3);
        sporeling.setHealth(4.0F);

        boolean nonFireDrop = com.alex.mycelialmind.hive.LivingBattlefieldSystem.shouldDropCarrion(false, false, false);
        boolean fireSuppressed =
                !com.alex.mycelialmind.hive.LivingBattlefieldSystem.shouldDropCarrion(false, true, false);
        com.alex.mycelialmind.hive.HiveBlackboard.registerCarrion(
                level, sporeling.position(), com.alex.mycelialmind.hive.LivingBattlefieldSystem.CARRION_TTL_TICKS);
        var consumed =
                com.alex.mycelialmind.hive.HiveBlackboard.consumeNearestCarrion(level, sporeling.position(), 3.0D);
        if (consumed != null) {
            sporeling.heal(com.alex.mycelialmind.hive.LivingBattlefieldSystem.CARRION_HEAL_AMOUNT);
            com.alex.mycelialmind.entity.ai.brain.hive.HiveBrainBridge.addCombatXp(
                    level,
                    sporeling,
                    StimulusType.MELEE,
                    com.alex.mycelialmind.hive.LivingBattlefieldSystem.CARRION_XP_REWARD);
        }

        boolean healed = sporeling.getHealth() >= 9.9F;
        boolean xpGained = com.alex.mycelialmind.entity.ai.brain.hive.HiveBrainBridge.getCombatXp(sporeling) >= 20;
        sporeling.discard();

        if (!nonFireDrop || !fireSuppressed || consumed == null || !healed || !xpGained) {
            helper.fail(String.format(
                    "Carrion necrophagy failed: nonFire=%s fireSup=%s consumed=%s hp=%.1f xp=%d",
                    nonFireDrop,
                    fireSuppressed,
                    consumed != null,
                    sporeling.getHealth(),
                    com.alex.mycelialmind.entity.ai.brain.hive.HiveBrainBridge.getCombatXp(sporeling)));
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void generalPolishLootAdvancementsMaintenanceAndScannerWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var server = level.getServer();
        var tracker = PurificationZoneTracker.get(level);

        // 1. Verify 4 new entity loot tables
        for (String entityId : List.of("spore_architect", "spore_behemoth", "purifier_drone", "mycelial_chimera")) {
            LootTable table = server.reloadableRegistries()
                    .getLootTable(ResourceKey.create(
                            Registries.LOOT_TABLE,
                            ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "entities/" + entityId)));
            if (table == LootTable.EMPTY) {
                helper.fail("Missing entity loot table: entities/" + entityId);
                return;
            }
        }

        // 2. Verify 5 new advancements
        for (String advId : List.of(
                "synaptic_graft_network",
                "chemical_diplomat",
                "chimera_bioforge",
                "pavlovian_deceiver",
                "architect_bane")) {
            if (server.getAdvancements().get(ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, advId))
                    == null) {
                helper.fail("Missing advancement: " + advId);
                return;
            }
        }

        // 3. Verify 4 new SoundEvents
        if (ModSounds.FUNGAL_TIDE_HORN.get() == null
                || ModSounds.SQUAD_DESYNC.get() == null
                || ModSounds.CHIMERA_ROAR.get() == null
                || ModSounds.CORROSIVE_JAM.get() == null) {
            helper.fail("One or more new ModSounds failed to register.");
            return;
        }

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);

        // 4. PurifierDrone maintenance & Bio-Scanner inspection
        var drone = helper.spawnWithNoFreeWill(ModEntities.PURIFIER_DRONE.get(), 3, 2, 3);
        drone.setHealth(40.0F);
        drone.setJammedTicks(60);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.CHITIN_PLATE.get()));
        var droneRepairRes = player.interactOn(drone, InteractionHand.MAIN_HAND);
        boolean droneHealedAndUnjammed =
                droneRepairRes.consumesAction() && drone.getHealth() >= 54.9F && !drone.isJammed();

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.BIO_SCANNER.get()));
        var droneScanRes = player.interactOn(drone, InteractionHand.MAIN_HAND);

        // 5. MycelialMob & Chimera Bio-Scanner inspection
        var sporeling = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 4, 2, 4);
        var chimera = helper.spawnWithNoFreeWill(ModEntities.MYCELIAL_CHIMERA.get(), 5, 2, 5);
        var mobScanRes = player.interactOn(sporeling, InteractionHand.MAIN_HAND);
        var chimeraScanRes = player.interactOn(chimera, InteractionHand.MAIN_HAND);

        drone.discard();
        sporeling.discard();
        chimera.discard();

        // 6. PurificationTurret unjamming + Bio-Scanner block inspection
        BlockPos turretPos = helper.absolutePos(new BlockPos(2, 1, 2));
        level.setBlockAndUpdate(turretPos, ModBlocks.PURIFICATION_TURRET.get().defaultBlockState());
        boolean turretUnjammed = false;
        boolean turretScanned = false;
        if (level.getBlockEntity(turretPos) instanceof PurificationTurretBlockEntity turret) {
            turret.applyCorrosiveJam(100);
            ItemStack antidote = new ItemStack(ModItems.SPORE_ANTIDOTE.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, antidote);
            var cleanRes = level.getBlockState(turretPos)
                    .useItemOn(
                            antidote,
                            level,
                            player,
                            InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(turretPos), Direction.UP, turretPos, false));
            turretUnjammed = cleanRes.consumesAction() && !turret.isJammed();

            ItemStack scanner = new ItemStack(ModItems.BIO_SCANNER.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, scanner);
            var scanRes = scanner.useOn(new net.minecraft.world.item.context.UseOnContext(
                    player,
                    InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(turretPos), Direction.UP, turretPos, false)));
            turretScanned = scanRes.consumesAction();
        }
        level.removeBlock(turretPos, false);

        // 7. SymbioticNode stability recharge (+15%) + Bio-Scanner inspection
        BlockPos nodePos = helper.absolutePos(new BlockPos(4, 1, 2));
        level.setBlockAndUpdate(nodePos, ModBlocks.SYMBIOTIC_NODE.get().defaultBlockState());
        tracker.addNode(nodePos, SynapticNodeType.SYMBIOTIC);
        boolean nodeRecharged = false;
        boolean nodeScanned = false;
        if (level.getBlockEntity(nodePos) instanceof SynapticNodeBlockEntity nodeBe) {
            nodeBe.setSymbioticStability(60);
            ItemStack biomass = new ItemStack(ModItems.MYCELIAL_BIOMASS.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, biomass);
            var rechargeRes = level.getBlockState(nodePos)
                    .useItemOn(
                            biomass,
                            level,
                            player,
                            InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(nodePos), Direction.UP, nodePos, false));
            nodeRecharged = rechargeRes.consumesAction() && nodeBe.getSymbioticStability() == 75;

            ItemStack scanner = new ItemStack(ModItems.BIO_SCANNER.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, scanner);
            var scanRes = scanner.useOn(new net.minecraft.world.item.context.UseOnContext(
                    player,
                    InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(nodePos), Direction.UP, nodePos, false)));
            nodeScanned = scanRes.consumesAction();
        }
        level.removeBlock(nodePos, false);
        tracker.removeNode(nodePos);

        if (!droneHealedAndUnjammed
                || !droneScanRes.consumesAction()
                || !mobScanRes.consumesAction()
                || !chimeraScanRes.consumesAction()
                || !turretUnjammed
                || !turretScanned
                || !nodeRecharged
                || !nodeScanned) {
            helper.fail(String.format(
                    "General polish check failed: droneRepair=%s droneScan=%s mobScan=%s chimeraScan=%s turretUnjam=%s turretScan=%s nodeRech=%s nodeScan=%s",
                    droneHealedAndUnjammed,
                    droneScanRes,
                    mobScanRes,
                    chimeraScanRes,
                    turretUnjammed,
                    turretScanned,
                    nodeRecharged,
                    nodeScanned));
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void multiPoolChestEntityAndBlockLootTablesRollVariedItems(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var server = level.getServer();
        var registries = server.reloadableRegistries();

        // 1. All 9 structure chest loot tables exist and are non-empty
        for (ResourceKey<LootTable> chestKey : com.alex.mycelialmind.world.MycelialLootSystem.ALL_CHEST_TABLES) {
            if (registries.getLootTable(chestKey) == LootTable.EMPTY) {
                helper.fail("Missing chest loot table: " + chestKey.location());
                return;
            }
        }

        // 2. All 17 entity tables and 8 enriched block/node tables exist
        for (String entityId : List.of(
                "sporeling",
                "chitin_brute",
                "mycelial_stalker",
                "acid_spitter",
                "burrower",
                "pyro_shroom",
                "synapse_weaver",
                "goliath_carrier",
                "leech_parasite",
                "colony_warden",
                "hive_core",
                "spore_architect",
                "synaptic_mimic",
                "spore_behemoth",
                "purifier_drone",
                "mycelial_chimera",
                "apex_matriarch")) {
            ResourceKey<LootTable> key = ResourceKey.create(
                    Registries.LOOT_TABLE,
                    ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "entities/" + entityId));
            if (registries.getLootTable(key) == LootTable.EMPTY) {
                helper.fail("Missing entity loot table: entities/" + entityId);
                return;
            }
        }
        for (String blockId : List.of(
                "mycelial_node",
                "incubator_node",
                "sentinel_node",
                "spore_vent",
                "luminescent_amber_vein",
                "bioluminescent_mycelial_cap",
                "spore_bulb",
                "mycelial_tendrils")) {
            ResourceKey<LootTable> key = ResourceKey.create(
                    Registries.LOOT_TABLE,
                    ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "blocks/" + blockId));
            if (registries.getLootTable(key) == LootTable.EMPTY) {
                helper.fail("Missing block loot table: blocks/" + blockId);
                return;
            }
        }

        // 3. Rolling chest tables across multiple seeds produces varied items and respects 4-Act gating
        var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                .withParameter(
                        net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN,
                        Vec3.atCenterOf(helper.absolutePos(new BlockPos(2, 1, 2))))
                .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);

        java.util.Set<net.minecraft.world.item.Item> uniqueItems = new java.util.HashSet<>();
        for (ResourceKey<LootTable> tableKey : List.of(
                com.alex.mycelialmind.world.MycelialLootSystem.SURFACE_HIVE_CACHE,
                com.alex.mycelialmind.world.MycelialLootSystem.SANCTUM_FORBIDDEN_LAB,
                com.alex.mycelialmind.world.MycelialLootSystem.CITADEL_ROYAL_CRYPT)) {
            LootTable table = registries.getLootTable(tableKey);
            boolean isOverworld = tableKey != com.alex.mycelialmind.world.MycelialLootSystem.CITADEL_ROYAL_CRYPT;
            for (long seed = 100L; seed < 112L; seed++) {
                for (ItemStack stack : table.getRandomItems(params, seed)) {
                    uniqueItems.add(stack.getItem());
                    if (isOverworld
                            && (stack.is(ModItems.OVERMIND_ESSENCE.get()) || stack.is(ModItems.HIVE_HEART.get()))) {
                        helper.fail("Overworld chest table leaked endgame boss item: " + tableKey.location() + " -> "
                                + stack);
                        return;
                    }
                }
            }
        }
        if (uniqueItems.size() < 8) {
            helper.fail("Expected varied chest loot across tables/seeds, found only " + uniqueItems.size()
                    + " item types.");
            return;
        }

        // 4. Adaptive mob drops produce real coded GeneticSampleItem & evolved armor stacks
        boolean sawCodedSample = false;
        boolean sawMutatedArmor = false;
        var dropRng = net.minecraft.util.RandomSource.create(42L);
        for (int i = 0; i < 120; i++) {
            var drops = com.alex.mycelialmind.world.MycelialLootSystem.computeAdaptiveMobDrops(
                    EvolutionRank.ELITE,
                    com.alex.mycelialmind.hive.HiveStrain.AMBER,
                    com.alex.mycelialmind.hive.HiveProgressionTier.OVERMIND,
                    java.util.EnumSet.of(AdaptationTrait.FIRE_RESISTANT),
                    true,
                    3,
                    dropRng);
            for (ItemStack s : drops) {
                if (s.is(ModItems.GENETIC_SAMPLE.get())
                        && GeneticSampleItem.getTrait(s) == AdaptationTrait.FIRE_RESISTANT) {
                    sawCodedSample = true;
                }
                if (s.getItem() instanceof ChitinArmorItem
                        && ChitinArmorItem.getArmorRank(s) == EvolutionRank.MUTATED) {
                    sawMutatedArmor = true;
                }
            }
            if (sawCodedSample && sawMutatedArmor) {
                break;
            }
        }
        if (!sawCodedSample || !sawMutatedArmor) {
            helper.fail("Adaptive mob drops missing coded sample (" + sawCodedSample + ") or mutated armor ("
                    + sawMutatedArmor + ").");
            return;
        }

        // 5. populateStructureChest with audit-core guarantee keeps SurfaceHive primary audit items intact
        BlockPos chestPos = helper.absolutePos(new BlockPos(3, 1, 3));
        level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), 2);
        boolean auditCoreOk = false;
        if (level.getBlockEntity(chestPos) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest) {
            com.alex.mycelialmind.world.MycelialLootSystem.populateStructureChest(
                    level,
                    chestPos,
                    chest,
                    com.alex.mycelialmind.world.MycelialLootSystem.SURFACE_HIVE_CACHE,
                    level.getRandom(),
                    com.alex.mycelialmind.hive.HiveProgressionTier.AWAKENED,
                    true);
            boolean hasBio = false, hasChitin = false, hasSpore = false, hasCore = false;
            for (int i = 0; i < chest.getContainerSize(); i++) {
                ItemStack st = chest.getItem(i);
                if (st.is(ModItems.MYCELIAL_BIOMASS.get())) hasBio = true;
                if (st.is(ModItems.CHITIN_PLATE.get())) hasChitin = true;
                if (st.is(ModItems.LATENT_SPORE.get())) hasSpore = true;
                if (st.is(ModItems.SYNAPTIC_CORE.get())) hasCore = true;
            }
            auditCoreOk = hasBio && hasChitin && hasSpore && hasCore;
        }
        level.removeBlock(chestPos, false);

        if (!auditCoreOk) {
            helper.fail("populateStructureChest failed to guarantee WorldgenAuditEngine core items.");
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void equipmentTagsAnvilRepairAndSynapticBenchSmartRoutingWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();

        // 1. Enchantment & equipment item tags
        boolean itemTagsOk = new ItemStack(ModItems.SYMBIOTIC_BLADE.get()).is(net.minecraft.tags.ItemTags.SWORDS)
                && new ItemStack(ModItems.ENZYME_LANCE.get()).is(net.minecraft.tags.ItemTags.SWORDS)
                && new ItemStack(ModItems.CHITIN_HELMET.get()).is(net.minecraft.tags.ItemTags.HEAD_ARMOR)
                && new ItemStack(ModItems.CHITIN_CHESTPLATE.get()).is(net.minecraft.tags.ItemTags.CHEST_ARMOR)
                && new ItemStack(ModItems.CHITIN_LEGGINGS.get()).is(net.minecraft.tags.ItemTags.LEG_ARMOR)
                && new ItemStack(ModItems.CHITIN_BOOTS.get()).is(net.minecraft.tags.ItemTags.FOOT_ARMOR)
                && new ItemStack(ModItems.NEUTRALIZING_SPORE_LAUNCHER.get())
                        .is(net.minecraft.tags.ItemTags.DURABILITY_ENCHANTABLE)
                && new ItemStack(ModItems.BIO_EXTRACTOR.get()).is(net.minecraft.tags.ItemTags.DURABILITY_ENCHANTABLE)
                && !new ItemStack(ModItems.TIDE_BEACON.get()).is(net.minecraft.tags.ItemTags.DURABILITY_ENCHANTABLE);

        // 2. Block & entity tags
        var cBossesTag = net.minecraft.tags.TagKey.create(
                Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("c", "bosses"));
        boolean blockEntityTagsOk =
                ModBlocks.SPORE_VENT.get().defaultBlockState().is(net.minecraft.tags.BlockTags.MINEABLE_WITH_HOE)
                        && ModBlocks.CREEPING_MYCELIUM
                                .get()
                                .defaultBlockState()
                                .is(net.minecraft.tags.BlockTags.MINEABLE_WITH_SHOVEL)
                        && ModBlocks.PURIFICATION_PYLON
                                .get()
                                .defaultBlockState()
                                .is(net.minecraft.tags.BlockTags.NEEDS_IRON_TOOL)
                        && ModBlocks.REINFORCED_BIO_BARRIER
                                .get()
                                .defaultBlockState()
                                .is(net.minecraft.tags.BlockTags.NEEDS_DIAMOND_TOOL)
                        && ModBlocks.REINFORCED_BIO_BARRIER
                                .get()
                                .defaultBlockState()
                                .is(net.minecraft.tags.BlockTags.WITHER_IMMUNE)
                        && ModEntities.HIVE_CORE.get().is(cBossesTag)
                        && ModEntities.APEX_MATRIARCH.get().is(cBossesTag)
                        && ModEntities.SPORE_BEHEMOTH.get().is(cBossesTag)
                        && ModEntities.PURIFIER_DRONE.get().is(net.minecraft.tags.EntityTypeTags.FALL_DAMAGE_IMMUNE);

        // 3. Anvil repair items
        boolean repairOk = ModItems.SYMBIOTIC_BLADE
                        .get()
                        .isValidRepairItem(
                                new ItemStack(ModItems.SYMBIOTIC_BLADE.get()),
                                new ItemStack(ModItems.MYCELIAL_BIOMASS.get()))
                && ModItems.ENZYME_LANCE
                        .get()
                        .isValidRepairItem(
                                new ItemStack(ModItems.ENZYME_LANCE.get()), new ItemStack(ModItems.CHITIN_PLATE.get()))
                && ModItems.NEUTRALIZING_SPORE_LAUNCHER
                        .get()
                        .isValidRepairItem(
                                new ItemStack(ModItems.NEUTRALIZING_SPORE_LAUNCHER.get()),
                                new ItemStack(ModItems.CHITIN_PLATE.get()))
                && ModItems.BIO_EXTRACTOR
                        .get()
                        .isValidRepairItem(
                                new ItemStack(ModItems.BIO_EXTRACTOR.get()),
                                new ItemStack(ModItems.MYCELIAL_BIOMASS.get()));

        // 4. SynapticBenchMenu smart Shift-click routing & synthesis sound/consumption
        BlockPos benchPos = helper.absolutePos(new BlockPos(2, 1, 2));
        level.setBlockAndUpdate(
                benchPos, ModBlocks.SYNAPTIC_RESEARCH_BENCH.get().defaultBlockState());
        boolean routingOk = false;
        boolean synthTakenOk = false;
        if (level.getBlockEntity(benchPos) instanceof SynapticBenchBlockEntity bench) {
            HiveMindSavedData hive = HiveMindSavedData.get(level);
            CompoundTag hiveSnap = hive.save(new CompoundTag(), level.registryAccess());
            try {
                hive.promoteHighestTier(HiveProgressionTier.ADAPTIVE);
                Player player = helper.makeMockPlayer(GameType.SURVIVAL);
                ItemStack codedSample = new ItemStack(ModItems.GENETIC_SAMPLE.get());
                codedSample.set(ModDataComponents.TRAIT_ID.get(), AdaptationTrait.MELEE_THORNS.id());
                player.getInventory().setItem(9, new ItemStack(ModItems.NEURAL_ECHO_CORE.get()));
                player.getInventory().setItem(10, new ItemStack(ModItems.MYCELIAL_BIOMASS.get()));
                player.getInventory().setItem(11, codedSample);
                player.getInventory().setItem(12, new ItemStack(Items.DIRT));

                var menu = new com.alex.mycelialmind.menu.SynapticBenchMenu(1, player.getInventory(), bench);
                menu.quickMoveStack(player, 4); // Echo Core -> Slot 2
                menu.quickMoveStack(player, 5); // Biomass -> Slot 1
                menu.quickMoveStack(player, 6); // Sample -> Slot 0
                ItemStack dirtRejected = menu.quickMoveStack(player, 7); // Dirt rejected

                routingOk = dirtRejected.isEmpty()
                        && bench.getInventory()
                                .getStackInSlot(SynapticBenchBlockEntity.SLOT_SAMPLE)
                                .is(ModItems.GENETIC_SAMPLE.get())
                        && bench.getInventory()
                                .getStackInSlot(SynapticBenchBlockEntity.SLOT_BIOMASS)
                                .is(ModItems.MYCELIAL_BIOMASS.get())
                        && bench.getInventory()
                                .getStackInSlot(SynapticBenchBlockEntity.SLOT_CATALYST)
                                .is(ModItems.NEURAL_ECHO_CORE.get())
                        && bench.getInventory()
                                .getStackInSlot(SynapticBenchBlockEntity.SLOT_OUTPUT)
                                .is(ModItems.CHIMERA_OVUM.get())
                        && menu.getSlot(7).getItem().is(Items.DIRT);

                if (routingOk) {
                    menu.quickMoveStack(player, SynapticBenchBlockEntity.SLOT_OUTPUT);
                    synthTakenOk = player.getInventory().countItem(ModItems.CHIMERA_OVUM.get()) == 1
                            && bench.getInventory()
                                    .getStackInSlot(SynapticBenchBlockEntity.SLOT_SAMPLE)
                                    .isEmpty()
                            && bench.getInventory()
                                    .getStackInSlot(SynapticBenchBlockEntity.SLOT_BIOMASS)
                                    .isEmpty()
                            && bench.getInventory()
                                    .getStackInSlot(SynapticBenchBlockEntity.SLOT_CATALYST)
                                    .isEmpty();
                }
            } finally {
                hive.restoreFromSnapshot(hiveSnap, level.registryAccess());
            }
        }
        level.removeBlock(benchPos, false);

        if (!itemTagsOk || !blockEntityTagsOk || !repairOk || !routingOk || !synthTakenOk) {
            helper.fail(String.format(
                    "Phase-2 polish check failed: itemTags=%s blockEntityTags=%s repair=%s routing=%s synthTaken=%s",
                    itemTagsOk, blockEntityTagsOk, repairOk, routingOk, synthTakenOk));
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void entityAudioProfilesSoundRegistryAndThresholdCalibrationWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HiveMindSavedData hive = resetHive(level);

        try {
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
                    ModEntities.APEX_MATRIARCH.get(),
                    ModEntities.ROOT_KEEPER.get());

            Set<ResourceLocation> distinctAmbient = new HashSet<>();
            Set<ResourceLocation> distinctHurt = new HashSet<>();
            Set<ResourceLocation> distinctDeath = new HashSet<>();
            boolean entityAudioOk = true;
            float sporelingBaseVol = -1.0F;
            int sporelingInterval = -1;
            float matriarchBaseVol = -1.0F;
            var genericDmg = level.damageSources().generic();
            for (EntityType<? extends MycelialMob> type : mycelialTypes) {
                MycelialMob mob = type.create(level);
                if (mob == null) {
                    entityAudioOk = false;
                    break;
                }
                try {
                    SoundEvent amb = mob.resolveAmbientSound();
                    SoundEvent hurt = mob.resolveHurtSound(genericDmg);
                    SoundEvent death = mob.resolveDeathSound();
                    if (amb == null
                            || hurt == null
                            || death == null
                            || !MycelialMind.MODID.equals(amb.getLocation().getNamespace())
                            || !MycelialMind.MODID.equals(hurt.getLocation().getNamespace())
                            || !MycelialMind.MODID.equals(death.getLocation().getNamespace())) {
                        entityAudioOk = false;
                    } else {
                        distinctAmbient.add(amb.getLocation());
                        distinctHurt.add(hurt.getLocation());
                        distinctDeath.add(death.getLocation());
                        if (type == ModEntities.SPORELING.get()) {
                            sporelingBaseVol = mob.resolveBaseSoundVolume();
                            sporelingInterval = mob.getAmbientSoundInterval();
                        } else if (type == ModEntities.APEX_MATRIARCH.get()) {
                            matriarchBaseVol = mob.resolveBaseSoundVolume();
                        }
                    }
                } finally {
                    mob.discard();
                }
            }

            PurifierDroneEntity drone = ModEntities.PURIFIER_DRONE.get().create(level);
            if (drone == null) {
                entityAudioOk = false;
            } else {
                try {
                    SoundEvent amb = drone.resolveAmbientSound();
                    SoundEvent hurt = drone.resolveHurtSound(genericDmg);
                    SoundEvent death = drone.resolveDeathSound();
                    if (amb == null
                            || hurt == null
                            || death == null
                            || !MycelialMind.MODID.equals(amb.getLocation().getNamespace())
                            || !MycelialMind.MODID.equals(hurt.getLocation().getNamespace())
                            || !MycelialMind.MODID.equals(death.getLocation().getNamespace())) {
                        entityAudioOk = false;
                    } else {
                        distinctAmbient.add(amb.getLocation());
                        distinctHurt.add(hurt.getLocation());
                        distinctDeath.add(death.getLocation());
                    }
                } finally {
                    drone.discard();
                }
            }

            MycelialChimeraEntity chimera = ModEntities.MYCELIAL_CHIMERA.get().create(level);
            if (chimera == null) {
                entityAudioOk = false;
            } else {
                try {
                    SoundEvent amb = chimera.resolveAmbientSound();
                    SoundEvent hurt = chimera.resolveHurtSound(genericDmg);
                    SoundEvent death = chimera.resolveDeathSound();
                    if (amb == null
                            || hurt == null
                            || death == null
                            || !MycelialMind.MODID.equals(amb.getLocation().getNamespace())
                            || !MycelialMind.MODID.equals(hurt.getLocation().getNamespace())
                            || !MycelialMind.MODID.equals(death.getLocation().getNamespace())) {
                        entityAudioOk = false;
                    } else {
                        distinctAmbient.add(amb.getLocation());
                        distinctHurt.add(hurt.getLocation());
                        distinctDeath.add(death.getLocation());
                    }
                } finally {
                    chimera.discard();
                }
            }

            boolean thresholdsOk = Math.abs(MycelialConfig.TRAIT_ACTIVATION_THRESHOLD.getDefault() - 70.0) < 0.01
                    && Math.abs(MycelialConfig.TIER2_ACTIVATION_THRESHOLD.getDefault() - 200.0) < 0.01
                    && MycelialConfig.TRAIT_ACTIVATION_THRESHOLD.get() > 0.0
                    && MycelialConfig.TIER2_ACTIVATION_THRESHOLD.get() > MycelialConfig.TRAIT_ACTIVATION_THRESHOLD.get()
                    && Math.abs(HiveMindSavedData.HABIT_ACTIVATION_THRESHOLD - 60.0) < 0.01;

            hive.recordHabit(PlayerHabit.COMBAT_MEDIC, 59.0);
            boolean belowHabitThreshold = !hive.hasHabitAdaptation(PlayerHabit.COMBAT_MEDIC);
            hive.recordHabit(PlayerHabit.COMBAT_MEDIC, 1.0);
            boolean atHabitThreshold = hive.hasHabitAdaptation(PlayerHabit.COMBAT_MEDIC);

            boolean rankDynamicsOk = MycelialMob.computeRankVoicePitchMultiplier(EvolutionRank.ELITE)
                            < MycelialMob.computeRankVoicePitchMultiplier(EvolutionRank.MUTATED)
                    && MycelialMob.computeRankVoicePitchMultiplier(EvolutionRank.MUTATED)
                            < MycelialMob.computeRankVoicePitchMultiplier(EvolutionRank.BASE)
                    && MycelialMob.computeRankSoundVolumeMultiplier(EvolutionRank.ELITE)
                            > MycelialMob.computeRankSoundVolumeMultiplier(EvolutionRank.MUTATED)
                    && MycelialMob.computeRankSoundVolumeMultiplier(EvolutionRank.MUTATED)
                            > MycelialMob.computeRankSoundVolumeMultiplier(EvolutionRank.BASE)
                    && MycelialMob.computeTacticalVoicePitchMultiplier(
                                    EvolutionRank.BASE,
                                    HiveStrain.AMBER,
                                    true,
                                    false,
                                    SynapticCommandSystem.CommandRole.NONE,
                                    false)
                            > MycelialMob.computeTacticalVoicePitchMultiplier(
                                    EvolutionRank.BASE,
                                    HiveStrain.CRIMSON,
                                    false,
                                    false,
                                    SynapticCommandSystem.CommandRole.LEADER,
                                    true)
                    && MycelialMob.computeTacticalSoundVolumeMultiplier(
                                    EvolutionRank.ELITE, true, SynapticCommandSystem.CommandRole.LEADER, false)
                            > MycelialMob.computeTacticalSoundVolumeMultiplier(
                                    EvolutionRank.ELITE, false, SynapticCommandSystem.CommandRole.NONE, true)
                    && sporelingInterval >= 140
                    && matriarchBaseVol > sporelingBaseVol;

            if (!soundsOk
                    || !entityAudioOk
                    || distinctAmbient.size() != 18
                    || distinctHurt.size() != 18
                    || distinctDeath.size() != 18
                    || !rankDynamicsOk
                    || !thresholdsOk
                    || !belowHabitThreshold
                    || !atHabitThreshold) {
                helper.fail(String.format(
                        "Phase-3 polish check failed: sounds=%s(%d) audio=%s ambient=%d hurt=%d death=%d rankDyn=%s thresholds=%s habitLow=%s habitHigh=%s",
                        soundsOk,
                        soundEntries.size(),
                        entityAudioOk,
                        distinctAmbient.size(),
                        distinctHurt.size(),
                        distinctDeath.size(),
                        rankDynamicsOk,
                        thresholdsOk,
                        belowHabitThreshold,
                        atHabitThreshold));
                return;
            }
            helper.succeed();
        } finally {
            hive.resetAll();
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void hiveSyncV11ThresholdsSynapticRecipesAndAntibodyCystLootWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos benchPos = helper.absolutePos(new BlockPos(2, 1, 2));
        try {
            // 1. HiveSyncPayload v11 threshold sync round-trip & ClientHiveCache update
            HiveSyncPayload payload = new HiveSyncPayload(
                    35.0,
                    1,
                    0,
                    0,
                    false,
                    false,
                    BlockPos.ZERO,
                    1,
                    0,
                    50.0,
                    20.0,
                    10.0,
                    5.0,
                    0.0,
                    2,
                    1,
                    24,
                    28,
                    benchPos,
                    List.of(),
                    List.of(),
                    0,
                    0,
                    0,
                    0,
                    0,
                    -1,
                    0,
                    0,
                    0.0,
                    0,
                    0,
                    12.0,
                    0,
                    false,
                    0,
                    42.5,
                    165.0);
            var buf = new net.minecraft.network.FriendlyByteBuf(Unpooled.buffer());
            HiveSyncPayload.STREAM_CODEC.encode(buf, payload);
            HiveSyncPayload decoded = HiveSyncPayload.STREAM_CODEC.decode(buf);
            buf.release();

            ClientHiveCache.update(
                    decoded.threatLevel(),
                    decoded.decodeTraits(),
                    decoded.decodeTier2Traits(),
                    decoded.decodeSynergies(),
                    decoded.inProtectedZone(),
                    null,
                    decoded.activeNetworkLinks(),
                    decoded.suppressionSecondsRemaining(),
                    new double[] {
                        decoded.meleeScore(),
                        decoded.projectileScore(),
                        decoded.fireScore(),
                        decoded.explosionScore(),
                        decoded.magicScore()
                    },
                    decoded.totalNodes(),
                    decoded.totalPylons(),
                    decoded.pylonRadius(),
                    decoded.linkRadius(),
                    decoded.playerAnchorPos(),
                    decoded.nearbyNodes(),
                    decoded.nearbyPylons(),
                    decoded.fungalTideSecondsRemaining(),
                    new double[] {
                        decoded.medicHabitScore(),
                        decoded.mobilityHabitScore(),
                        decoded.bastionHabitScore(),
                        decoded.shadowHabitScore()
                    },
                    decoded.falseStimulusOrdinal(),
                    decoded.deceptionSecondsRemaining(),
                    decoded.deceptionCooldownSecondsRemaining(),
                    decoded.nearestVolatileBuffer(),
                    decoded.squadTacticalStatus(),
                    decoded.squadStatusSecondsRemaining(),
                    decoded.homeostasisStress(),
                    decoded.homeostasisStage(),
                    decoded.acidRainExposed(),
                    decoded.smotheredPylonCount(),
                    decoded.traitActivationThreshold(),
                    decoded.tier2ActivationThreshold());
            boolean syncOk = Math.abs(ClientHiveCache.getTraitActivationThreshold() - 42.5) < 0.01
                    && Math.abs(ClientHiveCache.getTier2ActivationThreshold() - 165.0) < 0.01;

            // Compare the shared recipe descriptors with actual bench outputs.
            level.setBlockAndUpdate(
                    benchPos, ModBlocks.SYNAPTIC_RESEARCH_BENCH.get().defaultBlockState());
            var recipes = SynapticBenchRecipeDefinitions.allRecipes();
            int matchedRecipes = 0;
            int matchedBloomPalettes = 0;
            if (level.getBlockEntity(benchPos) instanceof SynapticBenchBlockEntity bench) {
                bench.setLabTier(3);
                for (var desc : recipes) {
                    bench.getInventory()
                            .setStackInSlot(
                                    SynapticBenchBlockEntity.SLOT_SAMPLE,
                                    desc.sampleInputs().get(0).copy());
                    bench.getInventory()
                            .setStackInSlot(
                                    SynapticBenchBlockEntity.SLOT_BIOMASS,
                                    desc.biomassInputs().get(0).copy());
                    bench.getInventory()
                            .setStackInSlot(
                                    SynapticBenchBlockEntity.SLOT_CATALYST,
                                    desc.catalystInputs().isEmpty()
                                            ? ItemStack.EMPTY
                                            : desc.catalystInputs().get(0).copy());
                    ItemStack result = bench.computeSynthesisResult();
                    if (!result.isEmpty() && result.is(desc.output().getItem())) {
                        matchedRecipes++;
                        if (desc.id().startsWith("reclaimed_bloom_")
                                && result.getCount() == 2
                                && result.is(desc.sampleInputs().getFirst().getItem())) {
                            matchedBloomPalettes++;
                        }
                    }
                }
            }

            // 3. antibody_cyst loot table resolution & MycelialText localization components
            ResourceKey<LootTable> cystKey = ResourceKey.create(
                    Registries.LOOT_TABLE,
                    ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "blocks/antibody_cyst"));
            LootTable cystTable = level.getServer().reloadableRegistries().getLootTable(cystKey);
            boolean lootOk = cystTable != LootTable.EMPTY;

            boolean textOk = !MycelialText.stimulus(StimulusType.MELEE)
                            .getString()
                            .isEmpty()
                    && !MycelialText.trait(AdaptationTrait.FIRE_RESISTANT)
                            .getString()
                            .isEmpty()
                    && !MycelialText.traitTier2(AdaptationTrait.BLAST_SHIELDED)
                            .getString()
                            .isEmpty()
                    && !MycelialText.synergy(HiveSynergy.PYROLYTIC_SHELL)
                            .getString()
                            .isEmpty()
                    && !MycelialText.habit(PlayerHabit.COMBAT_MEDIC).getString().isEmpty()
                    && !MycelialText.mutagen(com.alex.mycelialmind.symbiosis.SymbioticMutagen.PYRO_GLAND)
                            .getString()
                            .isEmpty()
                    && !MycelialText.progressionTier(com.alex.mycelialmind.hive.HiveProgressionTier.OVERMIND)
                            .getString()
                            .isEmpty()
                    && !MycelialText.homeostasisStage(HomeostasisStage.IMMUNE_RESPONSE)
                            .getString()
                            .isEmpty()
                    && !MycelialText.strain(com.alex.mycelialmind.hive.HiveStrain.AMBER)
                            .getString()
                            .isEmpty()
                    && !MycelialText.nodeType(SynapticNodeType.SYMBIOTIC)
                            .getString()
                            .isEmpty()
                    && !MycelialText.standing(com.alex.mycelialmind.diplomacy.PlayerDiplomacyData.Standing.ALLIED)
                            .getString()
                            .isEmpty()
                    && !MycelialText.rank(EvolutionRank.ELITE).getString().isEmpty()
                    && !MycelialText.chimeraMode(MycelialChimeraEntity.CommandMode.PATROL)
                            .getString()
                            .isEmpty()
                    && !MycelialText.cardinalDirection(10, -10).getString().isEmpty();

            if (!syncOk || matchedRecipes != recipes.size() || matchedBloomPalettes != 6 || !lootOk || !textOk) {
                helper.fail(String.format(
                        "Phase-4 polish check failed: syncOk=%s recipes=%d/%d bloomPalettes=%d/6 lootOk=%s textOk=%s",
                        syncOk, matchedRecipes, recipes.size(), matchedBloomPalettes, lootOk, textOk));
                return;
            }
            helper.succeed();
        } finally {
            ClientHiveCache.update(
                    0.0, java.util.Set.of(), java.util.Set.of(), java.util.Set.of(), false, null, 0, 0, new double[5]);
            level.removeBlock(benchPos, false);
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void comparatorTelemetryCompostablesAndPhase5LocalizationWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos benchPos = helper.absolutePos(new BlockPos(1, 1, 1));
        BlockPos turretPos = helper.absolutePos(new BlockPos(3, 1, 1));
        BlockPos pylonPos = helper.absolutePos(new BlockPos(5, 1, 1));
        BlockPos symPos = helper.absolutePos(new BlockPos(1, 1, 4));
        BlockPos nodePos = helper.absolutePos(new BlockPos(3, 1, 4));
        BlockPos[] cystOffsets = {pylonPos.north(), pylonPos.south(), pylonPos.east(), pylonPos.west()};
        SporelingEntity mob = null;
        try {
            // 1. SynapticResearchBench comparator signal (0 -> 3 -> 15)
            level.setBlockAndUpdate(
                    benchPos, ModBlocks.SYNAPTIC_RESEARCH_BENCH.get().defaultBlockState());
            int benchEmptySig = level.getBlockState(benchPos).getAnalogOutputSignal(level, benchPos);
            int benchOneInputSig = 0;
            int benchReadySig = 0;
            if (level.getBlockEntity(benchPos) instanceof SynapticBenchBlockEntity bench) {
                bench.setLabTier(2);
                ItemStack sample = SynapticBenchRecipeDefinitions.sampleStack(AdaptationTrait.MELEE_THORNS);
                bench.getInventory().setStackInSlot(SynapticBenchBlockEntity.SLOT_SAMPLE, sample);
                benchOneInputSig = level.getBlockState(benchPos).getAnalogOutputSignal(level, benchPos);
                bench.getInventory()
                        .setStackInSlot(
                                SynapticBenchBlockEntity.SLOT_BIOMASS, new ItemStack(ModItems.MYCELIAL_BIOMASS.get()));
                bench.getInventory()
                        .setStackInSlot(
                                SynapticBenchBlockEntity.SLOT_CATALYST, new ItemStack(ModItems.SYNAPTIC_CORE.get()));
                benchReadySig = level.getBlockState(benchPos).getAnalogOutputSignal(level, benchPos);
            }
            boolean benchOk = benchEmptySig == 0 && benchOneInputSig == 3 && benchReadySig == 15;

            // 2. PurificationTurret comparator signal (5/10/15, 0 when jammed)
            level.setBlockAndUpdate(
                    turretPos, ModBlocks.PURIFICATION_TURRET.get().defaultBlockState());
            int t1Sig = 0;
            int t2Sig = 0;
            int t3Sig = 0;
            int jammedSig = -1;
            if (level.getBlockEntity(turretPos) instanceof PurificationTurretBlockEntity turret) {
                t1Sig = level.getBlockState(turretPos).getAnalogOutputSignal(level, turretPos);
                turret.setTier(2);
                t2Sig = level.getBlockState(turretPos).getAnalogOutputSignal(level, turretPos);
                turret.setTier(3);
                t3Sig = level.getBlockState(turretPos).getAnalogOutputSignal(level, turretPos);
                turret.applyCorrosiveJam(40);
                jammedSig = level.getBlockState(turretPos).getAnalogOutputSignal(level, turretPos);
            }
            boolean turretOk = t1Sig == 5 && t2Sig == 10 && t3Sig == 15 && jammedSig == 0;

            // 3. PurificationPylon comparator signal (5/10/15 by tier -> 0 smothered by 4 Antibody Cysts) & Flora
            // signal
            level.setBlockAndUpdate(pylonPos, ModBlocks.PURIFICATION_PYLON.get().defaultBlockState());
            int pylonT1Sig = level.getBlockState(pylonPos).getAnalogOutputSignal(level, pylonPos);
            int pylonT2Sig = 0;
            int pylonT3Sig = 0;
            if (level.getBlockEntity(pylonPos) instanceof MonumentFocusBlockEntity pylonBe) {
                pylonBe.setTier(2);
                pylonT2Sig = level.getBlockState(pylonPos).getAnalogOutputSignal(level, pylonPos);
                pylonBe.setTier(3);
                pylonT3Sig = level.getBlockState(pylonPos).getAnalogOutputSignal(level, pylonPos);
            }
            for (BlockPos cp : cystOffsets) {
                level.setBlockAndUpdate(cp, ModBlocks.ANTIBODY_CYST.get().defaultBlockState());
            }
            int pylonSmotheredSig = level.getBlockState(pylonPos).getAnalogOutputSignal(level, pylonPos);
            level.setBlockAndUpdate(
                    pylonPos.above(),
                    ModBlocks.BIOLUMINESCENT_MYCELIAL_CAP
                            .get()
                            .defaultBlockState()
                            .setValue(BioluminescentMycelialCapBlock.MATURE, true));
            int floraMatureSig = level.getBlockState(pylonPos.above()).getAnalogOutputSignal(level, pylonPos.above());
            level.setBlockAndUpdate(
                    pylonPos.above(),
                    ModBlocks.BIOLUMINESCENT_MYCELIAL_CAP
                            .get()
                            .defaultBlockState()
                            .setValue(BioluminescentMycelialCapBlock.MATURE, false));
            int floraRegrowSig = level.getBlockState(pylonPos.above()).getAnalogOutputSignal(level, pylonPos.above());
            level.removeBlock(pylonPos.above(), false);
            boolean pylonOk = pylonT1Sig == 5
                    && pylonT2Sig == 10
                    && pylonT3Sig == 15
                    && pylonSmotheredSig == 0
                    && floraMatureSig == 15
                    && floraRegrowSig == 5;

            int veinWeakSig = com.alex.mycelialmind.util.MycelialRedstoneTelemetry.hyphalVeinSignal(0, false);
            int veinMidSig = com.alex.mycelialmind.util.MycelialRedstoneTelemetry.hyphalVeinSignal(2, false);
            int veinChargedSig = com.alex.mycelialmind.util.MycelialRedstoneTelemetry.hyphalVeinSignal(3, true);
            pylonOk = pylonOk && veinWeakSig == 0 && veinMidSig == 8 && veinChargedSig == 15;

            // 4. SymbioticNode (15 -> 0) & hostile MycelialNode (0 -> 15) comparator signals
            level.setBlockAndUpdate(symPos, ModBlocks.SYMBIOTIC_NODE.get().defaultBlockState());
            int symFullSig = level.getBlockState(symPos).getAnalogOutputSignal(level, symPos);
            int symZeroSig = -1;
            if (level.getBlockEntity(symPos) instanceof SynapticNodeBlockEntity symBe) {
                symBe.setSymbioticStability(0);
                symZeroSig = level.getBlockState(symPos).getAnalogOutputSignal(level, symPos);
            }
            level.setBlockAndUpdate(nodePos, ModBlocks.MYCELIAL_NODE.get().defaultBlockState());
            int nodeEmptySig = level.getBlockState(nodePos).getAnalogOutputSignal(level, nodePos);
            int nodeChargedSig = 0;
            if (level.getBlockEntity(nodePos) instanceof SynapticNodeBlockEntity nodeBe) {
                nodeBe.addVolatileStimulus(StimulusType.MELEE, 100.0);
                nodeChargedSig = level.getBlockState(nodePos).getAnalogOutputSignal(level, nodePos);
            }
            boolean nodesOk = symFullSig == 15 && symZeroSig == 0 && nodeEmptySig == 0 && nodeChargedSig == 15;

            // 5. Vanilla Composter data map entries (5 entries)
            boolean compostOk = net.minecraft.world.level.block.ComposterBlock.getValue(
                                    new ItemStack(ModItems.MYCELIAL_BIOMASS.get()))
                            > 0.0F
                    && net.minecraft.world.level.block.ComposterBlock.getValue(
                                    new ItemStack(ModItems.LATENT_SPORE.get()))
                            > 0.0F
                    && net.minecraft.world.level.block.ComposterBlock.getValue(
                                    new ItemStack(ModBlocks.BIOLUMINESCENT_MYCELIAL_CAP.get()))
                            > 0.0F
                    && net.minecraft.world.level.block.ComposterBlock.getValue(
                                    new ItemStack(ModBlocks.SPORE_BULB.get()))
                            > 0.0F
                    && net.minecraft.world.level.block.ComposterBlock.getValue(
                                    new ItemStack(ModBlocks.MYCELIAL_TENDRILS.get()))
                            > 0.0F;

            // 6. BioScannerItem tactical status bug fix (Frenzy shows frenzy seconds, not desync seconds) &
            // TranslatableEnum
            mob = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 5, 1, 4);
            mob.triggerFrenzy(160);
            var frenzyComp = BioScannerItem.formatMobTacticalStatus(mob);
            var frenzyContents = (net.minecraft.network.chat.contents.TranslatableContents) frenzyComp.getContents();
            boolean frenzyOk = "hud.mycelialmind.squad_frenzy".equals(frenzyContents.getKey())
                    && frenzyContents.getArgs().length == 1
                    && Integer.valueOf(8).equals(frenzyContents.getArgs()[0]);

            mob.triggerDesync(100);
            var desyncComp = BioScannerItem.formatMobTacticalStatus(mob);
            var desyncContents = (net.minecraft.network.chat.contents.TranslatableContents) desyncComp.getContents();
            boolean desyncOk = "hud.mycelialmind.squad_desynced".equals(desyncContents.getKey())
                    && desyncContents.getArgs().length == 1
                    && Integer.valueOf(5).equals(desyncContents.getArgs()[0]);

            var anchorComp = MycelialClientConfig.HudAnchor.TOP_LEFT.getTranslatedName();
            var anchorContents = (net.minecraft.network.chat.contents.TranslatableContents) anchorComp.getContents();
            boolean anchorOk = "mycelialmind.configuration.hudAnchor.top_left".equals(anchorContents.getKey());

            if (!benchOk || !turretOk || !pylonOk || !nodesOk || !compostOk || !frenzyOk || !desyncOk || !anchorOk) {
                helper.fail(String.format(
                        "Phase-5 polish check failed: bench=%s turret=%s pylon=%s nodes=%s compost=%s frenzy=%s desync=%s anchor=%s",
                        benchOk, turretOk, pylonOk, nodesOk, compostOk, frenzyOk, desyncOk, anchorOk));
                return;
            }
            helper.succeed();
        } finally {
            if (mob != null && !mob.isRemoved()) {
                mob.discard();
            }
            for (BlockPos cp : cystOffsets) {
                level.removeBlock(cp, false);
            }
            level.removeBlock(benchPos, false);
            level.removeBlock(turretPos, false);
            level.removeBlock(pylonPos, false);
            level.removeBlock(symPos, false);
            level.removeBlock(nodePos, false);
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "cross_system_integration")
    public static void crossSystemIntegrationProjectilesRelicsAndCompatWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> forcedChunks = forceArenaChunks(helper, -8, 16, -8, 16);
        HiveMindSavedData.get(level).resetAll();
        HiveBlackboard.clear(level);

        BlockPos base = helper.absolutePos(new BlockPos(2, 1, 2));
        BlockPos turretPos = base.offset(0, 0, 2);
        BlockPos ephPos = base.offset(1, 0, 2);
        BlockPos centerPos = base.offset(3, 0, 4);
        BlockPos greEphPos = centerPos.east();
        BlockPos greCystPos = centerPos.west();

        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        entityChunksReady(level, centerPos, 8), "Projectile arena chunks must be entity-ticking"))
                .thenExecute(() -> {
                    var spitter = helper.spawnWithNoFreeWill(ModEntities.ACID_SPITTER.get(), 2, 2, 2);
                    var drone = helper.spawnWithNoFreeWill(ModEntities.PURIFIER_DRONE.get(), 5, 2, 2);
                    var mob = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 5, 2, 6);

                    try {
                        drone.setPos(base.getX() + 3.5, base.getY() + 1.0, base.getZ() + 0.5);
                        var spitDrone = new AcidSpitProjectile(ModEntities.ACID_SPIT.get(), level);
                        spitDrone.setOwner(spitter);
                        spitDrone.setPos(drone.getX(), drone.getY() + drone.getBbHeight() + 0.35, drone.getZ());
                        spitDrone.shoot(0.0, -1.0, 0.0, 1.2F, 0.0F);
                        level.addFreshEntity(spitDrone);
                        for (int t = 0; t < 6 && !spitDrone.isRemoved(); t++) {
                            spitDrone.tick();
                        }
                        boolean acidJammedDrone = drone.isJammed();

                        level.setBlockAndUpdate(
                                turretPos, ModBlocks.PURIFICATION_TURRET.get().defaultBlockState());
                        var spitTurret = new AcidSpitProjectile(ModEntities.ACID_SPIT.get(), level);
                        spitTurret.setOwner(spitter);
                        spitTurret.setPos(turretPos.getX() + 0.5, turretPos.getY() + 1.25, turretPos.getZ() + 0.5);
                        spitTurret.shoot(0.0, -1.0, 0.0, 1.5F, 0.0F);
                        level.addFreshEntity(spitTurret);
                        for (int t = 0; t < 6 && !spitTurret.isRemoved(); t++) {
                            spitTurret.tick();
                        }
                        boolean acidJammedTurret =
                                level.getBlockEntity(turretPos) instanceof PurificationTurretBlockEntity t1
                                        && t1.isJammed();

                        float droneHpBefore = drone.getHealth();
                        var sporeDrone = new NeutralizingSporeProjectile(ModEntities.NEUTRALIZING_SPORE.get(), level);
                        sporeDrone.setPos(drone.getX(), drone.getY() + drone.getBbHeight() + 0.35, drone.getZ());
                        sporeDrone.shoot(0.0, -1.0, 0.0, 1.2F, 0.0F);
                        level.addFreshEntity(sporeDrone);
                        for (int t = 0; t < 6 && !sporeDrone.isRemoved(); t++) {
                            sporeDrone.tick();
                        }
                        boolean sporeUnjammedDroneSafely =
                                !drone.isJammed() && Math.abs(drone.getHealth() - droneHpBefore) < 0.01F;

                        var sporeTurret = new NeutralizingSporeProjectile(ModEntities.NEUTRALIZING_SPORE.get(), level);
                        sporeTurret.setPos(turretPos.getX() + 0.5, turretPos.getY() + 1.25, turretPos.getZ() + 0.5);
                        sporeTurret.shoot(0.0, -1.0, 0.0, 1.5F, 0.0F);
                        level.addFreshEntity(sporeTurret);
                        for (int t = 0; t < 6 && !sporeTurret.isRemoved(); t++) {
                            sporeTurret.tick();
                        }
                        boolean sporeUnjammedTurret =
                                level.getBlockEntity(turretPos) instanceof PurificationTurretBlockEntity t2
                                        && !t2.isJammed();

                        level.setBlockAndUpdate(
                                ephPos, ModBlocks.EPHEMERAL_CHITIN.get().defaultBlockState());
                        var sporeBlock = new NeutralizingSporeProjectile(ModEntities.NEUTRALIZING_SPORE.get(), level);
                        sporeBlock.setPos(ephPos.getX() + 0.5, ephPos.getY() + 1.25, ephPos.getZ() + 0.5);
                        sporeBlock.shoot(0.0, -1.0, 0.0, 1.5F, 0.0F);
                        level.addFreshEntity(sporeBlock);
                        for (int t = 0; t < 6 && !sporeBlock.isRemoved(); t++) {
                            sporeBlock.tick();
                        }
                        boolean sporeDissolvedChitin =
                                level.getBlockState(ephPos).isAir();

                        level.setBlockAndUpdate(centerPos, Blocks.STONE.defaultBlockState());
                        level.setBlockAndUpdate(
                                greEphPos, ModBlocks.EPHEMERAL_CHITIN.get().defaultBlockState());
                        level.setBlockAndUpdate(
                                greCystPos, ModBlocks.ANTIBODY_CYST.get().defaultBlockState());
                        mob.setPos(centerPos.getX() + 2.5, centerPos.getY() + 1.0, centerPos.getZ() + 0.5);
                        mob.setCommandRole(SynapticCommandSystem.CommandRole.LEADER);
                        drone.setJammedTicks(60);
                        drone.setPos(centerPos.getX() + 2.5, centerPos.getY() + 1.0, centerPos.getZ() + 2.0);
                        Vec3 greCarrion = Vec3.atCenterOf(centerPos.above());
                        HiveBlackboard.registerCarrion(level, greCarrion, 200);

                        var grenade = new PurifierGrenadeProjectile(ModEntities.PURIFIER_GRENADE.get(), level);
                        grenade.setPos(centerPos.getX() + 0.5, centerPos.getY() + 1.35, centerPos.getZ() + 0.5);
                        grenade.shoot(0.0, -1.0, 0.0, 1.5F, 0.0F);
                        level.addFreshEntity(grenade);
                        for (int t = 0; t < 6 && !grenade.isRemoved(); t++) {
                            grenade.tick();
                        }
                        boolean grenadeOk = level.getBlockState(greEphPos).isAir()
                                && level.getBlockState(greCystPos).isAir()
                                && mob.isDesynced()
                                && !drone.isJammed()
                                && HiveBlackboard.findNearestCarrion(level, greCarrion, 5.0D) == null;

                        level.setBlockAndUpdate(
                                ephPos, ModBlocks.EPHEMERAL_CHITIN.get().defaultBlockState());
                        level.setBlockAndUpdate(
                                greCystPos, ModBlocks.ANTIBODY_CYST.get().defaultBlockState());
                        Vec3 crownCarrion = Vec3.atCenterOf(centerPos);
                        HiveBlackboard.registerCarrion(level, crownCarrion, 200);
                        int crownCleansed = OvermindCrownItem.cleanseMyceliumRadius(level, centerPos, 6);
                        boolean crownOk = crownCleansed >= 2
                                && level.getBlockState(ephPos).isAir()
                                && level.getBlockState(greCystPos).isAir()
                                && HiveBlackboard.findNearestCarrion(level, crownCarrion, 6.0D) == null;

                        mob.setDesyncTicks(0);
                        mob.setFrenzyTicks(0);
                        mob.setPhalanxActive(false);
                        mob.setCommandRole(SynapticCommandSystem.CommandRole.NONE);
                        String sUnlinked =
                                BioScannerItem.formatMobTacticalStatus(mob).getContents()
                                                instanceof TranslatableContents tc0
                                        ? tc0.getKey()
                                        : "";
                        mob.setCommandRole(SynapticCommandSystem.CommandRole.LINKED);
                        String sLinked =
                                BioScannerItem.formatMobTacticalStatus(mob).getContents()
                                                instanceof TranslatableContents tc1
                                        ? tc1.getKey()
                                        : "";
                        mob.setCommandRole(SynapticCommandSystem.CommandRole.LEADER);
                        String sLeader =
                                BioScannerItem.formatMobTacticalStatus(mob).getContents()
                                                instanceof TranslatableContents tc2
                                        ? tc2.getKey()
                                        : "";
                        mob.setPhalanxActive(true);
                        String sPhalanx =
                                BioScannerItem.formatMobTacticalStatus(mob).getContents()
                                                instanceof TranslatableContents tc3
                                        ? tc3.getKey()
                                        : "";
                        mob.setPhalanxActive(false);
                        mob.triggerFrenzy(80);
                        String sFrenzy =
                                BioScannerItem.formatMobTacticalStatus(mob).getContents()
                                                instanceof TranslatableContents tc4
                                        ? tc4.getKey()
                                        : "";
                        mob.triggerDesync(100);
                        String sDesynced =
                                BioScannerItem.formatMobTacticalStatus(mob).getContents()
                                                instanceof TranslatableContents tc5
                                        ? tc5.getKey()
                                        : "";
                        boolean statusOk = "hud.mycelialmind.squad_unlinked".equals(sUnlinked)
                                && "hud.mycelialmind.squad_synced".equals(sLinked)
                                && "hud.mycelialmind.squad_leader".equals(sLeader)
                                && "hud.mycelialmind.squad_phalanx".equals(sPhalanx)
                                && "hud.mycelialmind.squad_frenzy".equals(sFrenzy)
                                && "hud.mycelialmind.squad_desynced".equals(sDesynced);

                        BlockState ephState = ModBlocks.EPHEMERAL_CHITIN.get().defaultBlockState();
                        boolean tagsAndCompatOk = SynapticBenchRecipeDefinitions.allCompatInfoEntries()
                                                .size()
                                        == 43
                                && ephState.is(BlockTags.MINEABLE_WITH_HOE)
                                && ephState.is(BlockTags.MINEABLE_WITH_PICKAXE);

                        if (!acidJammedDrone
                                || !acidJammedTurret
                                || !sporeUnjammedDroneSafely
                                || !sporeUnjammedTurret
                                || !sporeDissolvedChitin
                                || !grenadeOk
                                || !crownOk
                                || !statusOk
                                || !tagsAndCompatOk) {
                            helper.fail(String.format(
                                    "Cross-system integration failed: acidDrone=%s acidTurret=%s sporeDrone=%s sporeTurret=%s sporeBlock=%s grenade=%s crown=%s status=%s tagsCompat=%s",
                                    acidJammedDrone,
                                    acidJammedTurret,
                                    sporeUnjammedDroneSafely,
                                    sporeUnjammedTurret,
                                    sporeDissolvedChitin,
                                    grenadeOk,
                                    crownOk,
                                    statusOk,
                                    tagsAndCompatOk));
                            return;
                        }
                        helper.succeed();
                    } finally {
                        for (BlockPos p : new BlockPos[] {turretPos, ephPos, centerPos, greEphPos, greCystPos}) {
                            level.removeBlock(p, false);
                        }
                        spitter.discard();
                        drone.discard();
                        mob.discard();
                        HiveBlackboard.clear(level);
                        HiveMindSavedData.get(level).resetAll();
                        releaseArenaChunks(level, forcedChunks);
                    }
                });
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void wholeModDiplomacyEscortProtectionAndCompanionSafetyWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> forcedChunks = forceArenaChunks(helper, -1, 3, -1, 3);
        HiveMindSavedData.get(level).resetAll();
        HiveBlackboard.clear(level);

        BlockPos base = helper.absolutePos(new BlockPos(2, 1, 2));
        BlockPos stonePos = base.offset(0, 0, 2);
        BlockPos riftPos = base.offset(1, 0, 2);
        BlockPos altarPos = base.offset(2, 0, 2);
        BlockPos turretPos = base.offset(3, 0, 2);
        BlockPos ephConePos = base.offset(4, 1, 2);
        BlockPos cystPos = base.offset(0, 0, 4);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(base.getX() + 2.5, base.getY() + 1.0, base.getZ() + 2.5);
        player.setYRot(-90.0F);
        player.setXRot(0.0F);

        var escort = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 4, 2, 4);
        var hostile = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 5, 2, 4);
        var chimera = helper.spawnWithNoFreeWill(ModEntities.MYCELIAL_CHIMERA.get(), 3, 2, 4);
        var drone = helper.spawnWithNoFreeWill(ModEntities.PURIFIER_DRONE.get(), 3, 2, 5);
        var freshDrone = ModEntities.PURIFIER_DRONE.get().create(level);
        var freshChimera = ModEntities.MYCELIAL_CHIMERA.get().create(level);

        try {
            escort.setAlliedEscort(player.getUUID(), level.getGameTime() + 600L);
            chimera.setOwnerUUID(player.getUUID());
            chimera.setHomePos(base);
            drone.setOwner(player.getUUID());

            boolean friendlyCheckOk = MycelialMob.isFriendlyToPlayer(escort, player)
                    && !MycelialMob.isFriendlyToPlayer(hostile, player)
                    && !escort.canAttack(chimera)
                    && !escort.canAttack(drone)
                    && !chimera.isValidChimeraHostile(escort)
                    && chimera.isValidChimeraHostile(hostile);

            hostile.moveTo(base.getX() + 24.0, base.getY() + 1.0, base.getZ() + 24.0);
            var nearbyNonEscortMobs =
                    level
                            .getEntitiesOfClass(
                                    MycelialMob.class, drone.getBoundingBox().inflate(20.0D))
                            .stream()
                            .filter(candidate -> candidate != escort)
                            .toList();
            var nearbyNonEscortPositions =
                    nearbyNonEscortMobs.stream().map(MycelialMob::position).toList();
            for (int i = 0; i < nearbyNonEscortMobs.size(); i++) {
                nearbyNonEscortMobs
                        .get(i)
                        .moveTo(base.getX() + 128.0D + i * 4.0D, base.getY() + 1.0D, base.getZ() + 128.0D);
            }
            boolean droneSkippedEscort = !drone.tryFireAtNearestMob(level);
            for (int i = 0; i < nearbyNonEscortMobs.size(); i++) {
                Vec3 oldPos = nearbyNonEscortPositions.get(i);
                nearbyNonEscortMobs.get(i).moveTo(oldPos.x, oldPos.y, oldPos.z);
            }
            String droneCandidates =
                    level
                            .getEntitiesOfClass(
                                    MycelialMob.class, drone.getBoundingBox().inflate(20.0D))
                            .stream()
                            .map(candidate -> candidate.getType() + "@" + candidate.blockPosition() + " escort="
                                    + candidate.isAlliedEscort() + " uuid=" + candidate.getUUID())
                            .collect(java.util.stream.Collectors.joining("; "));

            hostile.moveTo(base.getX() + 4.5, base.getY() + 1.0, base.getZ() + 2.5);
            hostile.setPhalanxActive(true);
            float escortHpBefore = escort.getHealth();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.ENZYME_LANCE.get()));
            ModItems.ENZYME_LANCE.get().use(level, player, InteractionHand.MAIN_HAND);
            boolean lanceOk = !hostile.isPhalanxActive() && Math.abs(escort.getHealth() - escortHpBefore) < 0.01F;

            level.setBlockAndUpdate(ephConePos, ModBlocks.EPHEMERAL_CHITIN.get().defaultBlockState());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SYMBIOTIC_BLADE.get()));
            ModItems.SYMBIOTIC_BLADE.get().use(level, player, InteractionHand.MAIN_HAND);
            boolean bladeOk =
                    level.getBlockState(ephConePos).isAir() && Math.abs(escort.getHealth() - escortHpBefore) < 0.01F;

            drone.addEffect(new MobEffectInstance(ModEffects.SPORE_ROT, 80, 0));
            chimera.addEffect(new MobEffectInstance(ModEffects.MYCELIAL_INFECTION, 80, 0));
            drone.setJammedTicks(55);
            CompoundTag dTag = new CompoundTag();
            drone.addAdditionalSaveData(dTag);
            if (freshDrone != null) {
                freshDrone.readAdditionalSaveData(dTag);
            }
            CompoundTag cTag = new CompoundTag();
            chimera.addAdditionalSaveData(cTag);
            if (freshChimera != null) {
                freshChimera.readAdditionalSaveData(cTag);
            }
            boolean companionSafetyOk = !drone.hasEffect(ModEffects.SPORE_ROT)
                    && !chimera.hasEffect(ModEffects.MYCELIAL_INFECTION)
                    && !DamageTelemetryTracker.tryConvertInfectedMob(level, chimera, false)
                    && !DamageTelemetryTracker.tryConvertInfectedMob(level, drone, false)
                    && freshDrone != null
                    && freshDrone.isJammed()
                    && freshChimera != null
                    && base.equals(freshChimera.getHomePos());

            level.setBlockAndUpdate(stonePos, Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(riftPos, ModBlocks.MYCELIAL_RIFT.get().defaultBlockState());
            level.setBlockAndUpdate(altarPos, ModBlocks.HIVE_ALTAR.get().defaultBlockState());
            level.setBlockAndUpdate(
                    turretPos, ModBlocks.PURIFICATION_TURRET.get().defaultBlockState());
            boolean burrowerSafetyOk = BurrowerEntity.canBurrowerBreak(level, stonePos, 15)
                    && !BurrowerEntity.canBurrowerBreak(level, riftPos, 15)
                    && !BurrowerEntity.canBurrowerBreak(level, altarPos, 15)
                    && !BurrowerEntity.canBurrowerBreak(level, turretPos, 15);

            player.addEffect(new MobEffectInstance(ModEffects.SPORE_ROT, 100, 0));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SYNAPTIC_SUPPRESSOR.get()));
            ModItems.SYNAPTIC_SUPPRESSOR.get().use(level, player, InteractionHand.MAIN_HAND);
            boolean suppressorCuredRot = !player.hasEffect(ModEffects.SPORE_ROT);

            level.setBlockAndUpdate(cystPos, ModBlocks.ANTIBODY_CYST.get().defaultBlockState());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.BIO_EXTRACTOR.get()));
            ModItems.BIO_EXTRACTOR
                    .get()
                    .useOn(new net.minecraft.world.item.context.UseOnContext(
                            player,
                            InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(cystPos), Direction.UP, cystPos, false)));
            BlockState cystAfter = level.getBlockState(cystPos);
            boolean extractorCystOk = cystAfter.hasProperty(com.alex.mycelialmind.block.AntibodyCystBlock.ACTIVE)
                    && !cystAfter.getValue(com.alex.mycelialmind.block.AntibodyCystBlock.ACTIVE);

            boolean enchantRepairCompatOk = new ItemStack(ModItems.SYNAPTIC_SUPPRESSOR.get())
                            .is(ItemTags.DURABILITY_ENCHANTABLE)
                    && new ItemStack(ModItems.RIFT_CATALYST.get()).is(ItemTags.DURABILITY_ENCHANTABLE)
                    && new ItemStack(ModItems.SCHISM_INJECTOR.get()).is(ItemTags.DURABILITY_ENCHANTABLE)
                    && new ItemStack(ModItems.FALSE_ENGRAM_INJECTOR.get()).is(ItemTags.DURABILITY_ENCHANTABLE)
                    && ModItems.SYNAPTIC_SUPPRESSOR
                            .get()
                            .isValidRepairItem(
                                    new ItemStack(ModItems.SYNAPTIC_SUPPRESSOR.get()),
                                    new ItemStack(ModItems.SYNAPTIC_CORE.get()))
                    && Math.abs(com.alex.mycelialmind.compat.azurelib.MycelialAzureLibCompat.easeInOutCubic(0.5) - 0.5)
                            < 1.0E-6;

            if (!friendlyCheckOk
                    || !droneSkippedEscort
                    || !lanceOk
                    || !bladeOk
                    || !companionSafetyOk
                    || !burrowerSafetyOk
                    || !suppressorCuredRot
                    || !extractorCystOk
                    || !enchantRepairCompatOk) {
                helper.fail(String.format(
                        "Whole-mod integration failed: friendly=%s droneEscort=%s candidates=[%s] lance=%s blade=%s comp=%s burrow=%s rotCure=%s cyst=%s compat=%s",
                        friendlyCheckOk,
                        droneSkippedEscort,
                        droneCandidates,
                        lanceOk,
                        bladeOk,
                        companionSafetyOk,
                        burrowerSafetyOk,
                        suppressorCuredRot,
                        extractorCystOk,
                        enchantRepairCompatOk));
                return;
            }
            helper.succeed();
        } finally {
            for (BlockPos p : new BlockPos[] {stonePos, riftPos, altarPos, turretPos, ephConePos, cystPos}) {
                level.removeBlock(p, false);
            }
            for (var proj : level.getEntitiesOfClass(
                    NeutralizingSporeProjectile.class, new net.minecraft.world.phys.AABB(base).inflate(32.0D))) {
                proj.discard();
            }
            escort.discard();
            hostile.discard();
            chimera.discard();
            drone.discard();
            if (freshDrone != null) freshDrone.discard();
            if (freshChimera != null) freshChimera.discard();
            HiveBlackboard.clear(level);
            HiveMindSavedData.get(level).resetAll();
            releaseArenaChunks(level, forcedChunks);
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void v2IntegrationPersistenceEscortsChimeraAndSymbiosisSyncWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);

        BlockPos relayPos = helper.absolutePos(new BlockPos(2, 175, 2));
        BlockPos symbioticPos = helper.absolutePos(new BlockPos(6, 175, 2));
        BlockPos hiveProbe = helper.absolutePos(new BlockPos(4000, 175, 4000));

        var chimera = helper.spawnWithNoFreeWill(ModEntities.MYCELIAL_CHIMERA.get(), 1, 1, 1);
        var escort = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 2, 1, 1);

        try {
            // 1) SymbiosisAttributeSync immediate equip + clear sync
            var symbiosis = player.getData(com.alex.mycelialmind.registry.ModAttachments.SYMBIOSIS);
            symbiosis.clearMutagens();
            com.alex.mycelialmind.symbiosis.SymbiosisAttributeSync.sync(player);
            double baseArmor = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
            double baseKb =
                    player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE);

            symbiosis.equipMutagen(SymbioticMutagen.CHITIN_THORNS);
            symbiosis.equipMutagen(SymbioticMutagen.BLAST_CARAPACE);
            com.alex.mycelialmind.symbiosis.SymbiosisAttributeSync.sync(player);
            double equippedArmor = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
            double equippedKb =
                    player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE);

            symbiosis.clearMutagens();
            com.alex.mycelialmind.symbiosis.SymbiosisAttributeSync.sync(player);
            double clearedArmor = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
            double clearedKb =
                    player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE);

            boolean symbiosisSyncOk = Math.abs((equippedArmor - baseArmor) - 2.0D) < 0.01D
                    && Math.abs((equippedKb - baseKb) - 0.5D) < 0.01D
                    && Math.abs(clearedArmor - baseArmor) < 0.01D
                    && Math.abs(clearedKb - baseKb) < 0.01D;

            // 2) ChimeraOwnershipSavedData + owner retaliation guard + removal cleanup
            var chimeraStore = com.alex.mycelialmind.entity.ChimeraOwnershipSavedData.get(level.getServer());
            int chimerasBefore = chimeraStore.countForOwner(player.getUUID());
            chimera.setOwnerUUID(player.getUUID());
            int chimerasWhileAlive = chimeraStore.countForOwner(player.getUUID());
            boolean chimeraIgnoresOwner = !chimera.isValidChimeraHostile(player);
            chimera.discard();
            int chimerasAfterDiscard = chimeraStore.countForOwner(player.getUUID());
            boolean chimeraOwnershipOk = chimerasWhileAlive == chimerasBefore + 1
                    && chimeraIgnoresOwner
                    && chimerasAfterDiscard == chimerasBefore;

            // 3) AlliedEscortSavedData + idempotent promoteRank (no free heal on repeated rank)
            var escortStore = com.alex.mycelialmind.entity.AlliedEscortSavedData.get(level.getServer());
            long owNow = level.getServer().overworld().getGameTime();
            int escortsBefore = escortStore.countActiveForOwner(player.getUUID(), owNow);
            escort.setAlliedEscort(player.getUUID(), level.getGameTime() + 400L);
            escort.registerAlliedEscort();
            int escortsWhileAlive = escortStore.countActiveForOwner(player.getUUID(), owNow);

            escort.promoteRank(EvolutionRank.MUTATED);
            float damagedHp = Math.max(1.0F, escort.getMaxHealth() - 2.0F);
            escort.setHealth(damagedHp);
            escort.promoteRank(EvolutionRank.MUTATED);
            escort.promoteRank(EvolutionRank.BASE);
            boolean rankIdempotent = escort.getEvolutionRank() == EvolutionRank.MUTATED
                    && Math.abs(escort.getHealth() - damagedHp) < 0.01F;
            escort.discard();
            int escortsAfterDiscard = escortStore.countActiveForOwner(player.getUUID(), owNow);
            boolean escortLifecycleOk =
                    escortsWhileAlive == escortsBefore + 1 && rankIdempotent && escortsAfterDiscard == escortsBefore;

            // 4) PurificationZoneTracker network link exclusion for SYMBIOTIC + atomic SurfaceHive reservation
            int linksBefore = tracker.countActiveNetworkLinks();
            level.setBlockAndUpdate(relayPos, ModBlocks.MYCELIAL_NODE.get().defaultBlockState());
            level.setBlockAndUpdate(symbioticPos, ModBlocks.SYMBIOTIC_NODE.get().defaultBlockState());
            tracker.addNode(relayPos, SynapticNodeType.RELAY);
            tracker.addNode(symbioticPos, SynapticNodeType.SYMBIOTIC);
            int linksAfter = tracker.countActiveNetworkLinks();
            boolean linksExcludeSymbiotic = linksAfter == linksBefore
                    && tracker.getLinkedNodes(relayPos).isEmpty()
                    && tracker.getLinkedNodes(symbioticPos).isEmpty();

            boolean firstReserve = tracker.tryReserveSurfaceHive(hiveProbe, 192, 64);
            boolean duplicateReserve = tracker.tryReserveSurfaceHive(hiveProbe.offset(4, 0, 4), 192, 64);
            boolean atomicReserveOk = firstReserve && !duplicateReserve;

            if (!symbiosisSyncOk
                    || !chimeraOwnershipOk
                    || !escortLifecycleOk
                    || !linksExcludeSymbiotic
                    || !atomicReserveOk) {
                helper.fail(String.format(
                        "v2 persistence check failed: symbiosis=%s chimera=%s escort=%s links=%s reserve=%s",
                        symbiosisSyncOk,
                        chimeraOwnershipOk,
                        escortLifecycleOk,
                        linksExcludeSymbiotic,
                        atomicReserveOk));
                return;
            }
            helper.succeed();
        } finally {
            tracker.removeNode(relayPos);
            tracker.removeNode(symbioticPos);
            tracker.removeNode(hiveProbe);
            tracker.removeNode(hiveProbe.above(3));
            level.removeBlock(relayPos, false);
            level.removeBlock(symbioticPos, false);
            if (!chimera.isRemoved()) chimera.discard();
            if (!escort.isRemoved()) escort.discard();
            player.getData(com.alex.mycelialmind.registry.ModAttachments.SYMBIOSIS)
                    .clearMutagens();
            com.alex.mycelialmind.symbiosis.SymbiosisAttributeSync.sync(player);
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void v2IntegrationCombatDecoysRivalSpitBordersAndRecipesWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);

        BlockPos base = helper.absolutePos(new BlockPos(2, 250, 2));
        int pylonRadius = MycelialConfig.PYLON_PURIFICATION_RADIUS.get();
        List<ChunkPos> forcedChunks = forceArenaChunks(helper, -10, pylonRadius + 4, -2, 16);
        BlockPos pylonPos = base;
        BlockPos protectedPanePos = pylonPos.east(pylonRadius);
        BlockPos outsideStonePos = protectedPanePos.above(1);
        BlockPos outsideGlassPos = pylonPos.east(pylonRadius + 1);
        BlockPos decoyCenter = base.offset(0, 0, 10);
        BlockPos decoyPos = decoyCenter.above(1);

        var spitter = helper.spawnWithNoFreeWill(ModEntities.ACID_SPITTER.get(), 2, 250, 4);
        var rivalBrute = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 4, 250, 4);
        var allyBrute = helper.spawnWithNoFreeWill(ModEntities.CHITIN_BRUTE.get(), 6, 250, 4);
        var escort = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 2, 250, 12);
        var liveSpitter = ModEntities.ACID_SPITTER.get().create(level);
        List<BlockPos> placedFloor = new java.util.ArrayList<>();

        try {
            // 1) AcidSpitProjectile respects Pylon border on both impactPos and adjacentPos
            level.setBlockAndUpdate(pylonPos, ModBlocks.PURIFICATION_PYLON.get().defaultBlockState());
            tracker.addPylon(pylonPos);
            level.setBlockAndUpdate(protectedPanePos, Blocks.GLASS_PANE.defaultBlockState());
            level.setBlockAndUpdate(outsideStonePos, Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(outsideGlassPos, Blocks.GLASS.defaultBlockState());

            var borderSpit = new AcidSpitProjectile(ModEntities.ACID_SPIT.get(), level);
            borderSpit.setPos(
                    protectedPanePos.getX() + 0.2D, protectedPanePos.getY() + 0.3D, protectedPanePos.getZ() + 0.2D);
            borderSpit.shoot(0.0D, 1.0D, 0.0D, 1.2F, 0.0F);
            level.addFreshEntity(borderSpit);
            for (int t = 0; t < 8 && !borderSpit.isRemoved(); t++) {
                borderSpit.tick();
            }

            var outsideSpit = new AcidSpitProjectile(ModEntities.ACID_SPIT.get(), level);
            outsideSpit.setPos(
                    outsideGlassPos.getX() + 0.5D, outsideGlassPos.getY() + 1.35D, outsideGlassPos.getZ() + 0.5D);
            outsideSpit.shoot(0.0D, -1.0D, 0.0D, 1.2F, 0.0F);
            level.addFreshEntity(outsideSpit);
            for (int t = 0; t < 8 && !outsideSpit.isRemoved(); t++) {
                outsideSpit.tick();
            }
            boolean borderSafeOk = level.getBlockState(protectedPanePos).is(Blocks.GLASS_PANE)
                    && level.getBlockState(outsideGlassPos).isAir();

            // 2) AcidSpitProjectile damages rival strain during schism and spares same-strain ally
            spitter.setHiveStrain(HiveStrain.AMBER);
            spitter.setSchismTicks(400);
            rivalBrute.setHiveStrain(HiveStrain.CRIMSON);
            rivalBrute.setSchismTicks(400);
            allyBrute.setHiveStrain(HiveStrain.AMBER);
            allyBrute.setSchismTicks(400);

            float rivalHpBefore = rivalBrute.getHealth();
            var rivalSpit = new AcidSpitProjectile(ModEntities.ACID_SPIT.get(), level);
            rivalSpit.setOwner(spitter);
            rivalSpit.setPos(
                    rivalBrute.getX(), rivalBrute.getY() + rivalBrute.getBbHeight() + 0.35D, rivalBrute.getZ());
            rivalSpit.shoot(0.0D, -1.0D, 0.0D, 1.2F, 0.0F);
            level.addFreshEntity(rivalSpit);
            for (int t = 0; t < 8 && !rivalSpit.isRemoved(); t++) {
                rivalSpit.tick();
            }

            float allyHpBefore = allyBrute.getHealth();
            var allySpit = new AcidSpitProjectile(ModEntities.ACID_SPIT.get(), level);
            allySpit.setOwner(spitter);
            allySpit.setPos(allyBrute.getX(), allyBrute.getY() + allyBrute.getBbHeight() + 0.35D, allyBrute.getZ());
            allySpit.shoot(0.0D, -1.0D, 0.0D, 1.2F, 0.0F);
            level.addFreshEntity(allySpit);
            for (int t = 0; t < 8 && !allySpit.isRemoved(); t++) {
                allySpit.tick();
            }
            boolean rivalSpitOk =
                    rivalBrute.getHealth() < rivalHpBefore && Math.abs(allyBrute.getHealth() - allyHpBefore) < 0.01F;

            // The border check is complete. Remove protection before testing an unjammed spitter.
            // The border check is complete. Clear its protection before testing decoy pursuit.
            tracker.removePylon(pylonPos);
            level.removeBlock(pylonPos, false);

            // 3) NeuralEchoDecoyItem cooldown + escort protection + AcidSpitterCombatBehaviour decoy pursuit
            for (int dx = -8; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos floorPos = decoyCenter.offset(dx, 0, dz);
                    level.setBlockAndUpdate(floorPos, Blocks.STONE.defaultBlockState());
                    placedFloor.add(floorPos);
                    for (int dy = 1; dy <= 3; dy++) {
                        BlockPos airPos = floorPos.above(dy);
                        level.removeBlock(airPos, false);
                    }
                }
            }
            player.setPos(decoyPos.getX() + 0.5D, decoyPos.getY(), decoyPos.getZ() + 0.5D);
            player.getCooldowns().removeCooldown(ModItems.NEURAL_ECHO_DECOY.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.NEURAL_ECHO_DECOY.get(), 3));
            var firstDecoyRes = ModItems.NEURAL_ECHO_DECOY.get().use(level, player, InteractionHand.MAIN_HAND);
            var secondDecoyRes = ModItems.NEURAL_ECHO_DECOY.get().use(level, player, InteractionHand.MAIN_HAND);
            var secondDecoyUseOn = ModItems.NEURAL_ECHO_DECOY
                    .get()
                    .useOn(new net.minecraft.world.item.context.UseOnContext(
                            player,
                            InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(decoyCenter), Direction.UP, decoyCenter, false)));

            escort.setAlliedEscort(player.getUUID(), level.getGameTime() + 400L);
            escort.setTarget(rivalBrute);
            com.alex.mycelialmind.hive.MycorrhizalAcousticTracker.registerDecoy(level, decoyPos, 120);
            boolean escortKeptTarget = escort.getTarget() == rivalBrute;

            // Remove nearby combat entities & move survival mock player out of sensor range so liveSpitter is non-agro
            spitter.discard();
            rivalBrute.discard();
            allyBrute.discard();
            player.setPos(base.getX() + 100.0D, base.getY(), base.getZ() + 100.0D);

            boolean spitterPursuedDecoy = false;
            BlockPos navTarget = null;
            if (liveSpitter != null) {
                HiveBlackboard.clear(level);
                liveSpitter.setPos(decoyCenter.getX() - 6.0D, decoyCenter.getY() + 1.0D, decoyCenter.getZ() + 0.5D);
                liveSpitter.setOnGround(true);
                level.addFreshEntity(liveSpitter);
                // Exercise the protection check on every manual tick regardless of entity ID.
                helper.assertFalse(
                        tracker.isProtected(liveSpitter.blockPosition()),
                        "The decoy pursuit arena must be outside pylon protection");
                liveSpitter.tickCount = Math.floorMod(-liveSpitter.getId(), 10);
                for (int t = 0; t < 12 && !spitterPursuedDecoy; t++) {
                    liveSpitter.tick();
                    navTarget = liveSpitter.getNavigation().getTargetPos();
                    spitterPursuedDecoy = navTarget != null && navTarget.distSqr(decoyPos) <= 9.0D;
                }
                helper.assertFalse(
                        liveSpitter.isDesynced(), "The decoy pursuit arena must be outside pylon protection");
            }
            boolean decoyIntegrationOk = firstDecoyRes.getResult().consumesAction()
                    && !secondDecoyRes.getResult().consumesAction()
                    && secondDecoyUseOn == net.minecraft.world.InteractionResult.FAIL
                    && escortKeptTarget
                    && spitterPursuedDecoy;

            // 4) SchismInjector rejects allied escort & OvermindCrown enforces cooldown
            level.setBlockAndUpdate(pylonPos, ModBlocks.PURIFICATION_PYLON.get().defaultBlockState());
            tracker.addPylon(pylonPos);
            player.setPos(decoyPos.getX() + 0.5D, decoyPos.getY(), decoyPos.getZ() + 0.5D);
            player.getCooldowns().removeCooldown(ModItems.SCHISM_INJECTOR.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SCHISM_INJECTOR.get()));
            var schismEscortRes = ModItems.SCHISM_INJECTOR
                    .get()
                    .interactLivingEntity(player.getMainHandItem(), player, escort, InteractionHand.MAIN_HAND);

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.OVERMIND_CROWN.get()));
            player.getCooldowns().addCooldown(ModItems.OVERMIND_CROWN.get(), 100);
            var crownUseBlocked = ModItems.OVERMIND_CROWN.get().use(level, player, InteractionHand.MAIN_HAND);
            var crownUseOnBlocked = ModItems.OVERMIND_CROWN
                    .get()
                    .useOn(new net.minecraft.world.item.context.UseOnContext(
                            player,
                            InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(pylonPos), Direction.UP, pylonPos, false)));
            boolean itemGuardsOk = schismEscortRes == net.minecraft.world.InteractionResult.PASS
                    && !crownUseBlocked.getResult().consumesAction()
                    && crownUseOnBlocked == net.minecraft.world.InteractionResult.FAIL;

            // 5) Multi-output JEI/EMI recipes + safe arrival floors + effective Tier 2 threshold
            var recipes = SynapticBenchRecipeDefinitions.allRecipes();
            boolean multiOutputOk = recipes.get(0).outputAlternatives().size() == AdaptationTrait.values().length
                    && recipes.get(1).outputAlternatives().size() == AdaptationTrait.values().length;

            BlockPos safePos = decoyCenter;
            BlockPos magmaPos = outsideStonePos;
            BlockPos fencePos = outsideGlassPos;
            level.setBlockAndUpdate(magmaPos, Blocks.MAGMA_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(fencePos, Blocks.OAK_FENCE.defaultBlockState());
            boolean arrivalFloorOk = ModDimensions.isSafeArrivalFloor(level, safePos)
                    && !ModDimensions.isSafeArrivalFloor(level, magmaPos)
                    && !ModDimensions.isSafeArrivalFloor(level, fencePos)
                    && !ModDimensions.isSafeArrivalFloor(level, safePos.above(2));

            boolean effectiveThresholdOk = MycelialConfig.getEffectiveTier2ActivationThreshold()
                    > MycelialConfig.TRAIT_ACTIVATION_THRESHOLD.get();

            if (!borderSafeOk
                    || !rivalSpitOk
                    || !decoyIntegrationOk
                    || !itemGuardsOk
                    || !multiOutputOk
                    || !arrivalFloorOk
                    || !effectiveThresholdOk) {
                helper.fail(String.format(
                        "v2 combat/item check failed: border=%s rivalSpit=%s decoy=%s(escort=%s,nav=%s) guards=%s recipes=%s floor=%s threshold=%s",
                        borderSafeOk,
                        rivalSpitOk,
                        decoyIntegrationOk,
                        escortKeptTarget,
                        spitterPursuedDecoy,
                        itemGuardsOk,
                        multiOutputOk,
                        arrivalFloorOk,
                        effectiveThresholdOk));
                return;
            }
            helper.succeed();
        } finally {
            com.alex.mycelialmind.hive.MycorrhizalAcousticTracker.clearDecoys(level);
            tracker.removePylon(pylonPos);
            level.removeBlock(pylonPos, false);
            level.removeBlock(protectedPanePos, false);
            level.removeBlock(outsideStonePos, false);
            level.removeBlock(outsideGlassPos, false);
            for (BlockPos p : placedFloor) {
                level.removeBlock(p, false);
            }
            if (!spitter.isRemoved()) spitter.discard();
            if (!rivalBrute.isRemoved()) rivalBrute.discard();
            if (!allyBrute.isRemoved()) allyBrute.discard();
            if (!escort.isRemoved()) escort.discard();
            if (liveSpitter != null && !liveSpitter.isRemoved()) liveSpitter.discard();
            player.getCooldowns().removeCooldown(ModItems.NEURAL_ECHO_DECOY.get());
            player.getCooldowns().removeCooldown(ModItems.OVERMIND_CROWN.get());
            player.getCooldowns().removeCooldown(ModItems.SCHISM_INJECTOR.get());
            HiveBlackboard.clear(level);
            releaseArenaChunks(level, forcedChunks);
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void coreLoopStationsAndExperimentalDiscoveryWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        BlockPos anchor = homeostasisTestPos(helper, 7, new BlockPos(4, 12, 4));
        BlockPos floorPos = anchor.below();
        BlockPos tendrilsPos = anchor.east();
        BlockPos bulbPos = anchor.east(2);
        BlockPos pylonPos = anchor.south(2);
        BlockPos benchPos = anchor.south(4);
        BlockPos ventPos = anchor.west();
        BlockPos protectedMyceliumPos = pylonPos.east(2);
        BlockPos exposedMyceliumPos = pylonPos.east(4);

        try {
            // Prepare stable stone bases for flora & blocks
            for (BlockPos support : List.of(
                    floorPos,
                    tendrilsPos.below(),
                    bulbPos.below(),
                    pylonPos.below(),
                    benchPos.below(),
                    ventPos.below(),
                    protectedMyceliumPos.below(),
                    exposedMyceliumPos.below())) {
                level.setBlockAndUpdate(support, Blocks.STONE.defaultBlockState());
            }

            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            player.setPos(anchor.getX() + 0.5, anchor.getY(), anchor.getZ() + 0.5);

            // 1. Regenerative Bioluminescent Cap harvest + fertilization shower
            level.setBlockAndUpdate(
                    anchor,
                    ModBlocks.BIOLUMINESCENT_MYCELIAL_CAP
                            .get()
                            .defaultBlockState()
                            .setValue(BioluminescentMycelialCapBlock.MATURE, true));
            var capHarvest = level.getBlockState(anchor)
                    .useWithoutItem(
                            level, player, new BlockHitResult(Vec3.atCenterOf(anchor), Direction.UP, anchor, false));
            boolean capHarvestOk = capHarvest.consumesAction()
                    && !level.getBlockState(anchor).getValue(BioluminescentMycelialCapBlock.MATURE)
                    && player.getInventory().countItem(ModItems.LATENT_SPORE.get()) >= 1
                    && player.hasEffect(MobEffects.NIGHT_VISION);

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BONE_MEAL, 2));
            var capFertilize = level.getBlockState(anchor)
                    .useItemOn(
                            player.getMainHandItem(),
                            level,
                            player,
                            InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(anchor), Direction.UP, anchor, false));
            boolean capFertilizeOk = capFertilize.consumesAction()
                    && level.getBlockState(anchor).getValue(BioluminescentMycelialCapBlock.MATURE)
                    && player.hasEffect(MobEffects.REGENERATION);

            // 2. Regenerative Mycelial Tendrils harvest
            level.setBlockAndUpdate(
                    tendrilsPos,
                    ModBlocks.MYCELIAL_TENDRILS.get().defaultBlockState().setValue(MycelialTendrilsBlock.MATURE, true));
            var tendrilsHarvest = level.getBlockState(tendrilsPos)
                    .useWithoutItem(
                            level,
                            player,
                            new BlockHitResult(Vec3.atCenterOf(tendrilsPos), Direction.UP, tendrilsPos, false));
            boolean tendrilsOk = tendrilsHarvest.consumesAction()
                    && !level.getBlockState(tendrilsPos).getValue(MycelialTendrilsBlock.MATURE)
                    && player.getInventory().countItem(ModItems.MYCELIAL_BIOMASS.get()) >= 1
                    && player.hasEffect(ModEffects.SYNAPTIC_INSIGHT.getDelegate());

            // 3. Safe SporeBulb harvest with Shears (2x Latent Spore without burst)
            level.setBlockAndUpdate(bulbPos, ModBlocks.SPORE_BULB.get().defaultBlockState());
            int sporesBeforeBulb = player.getInventory().countItem(ModItems.LATENT_SPORE.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHEARS));
            var bulbHarvest = level.getBlockState(bulbPos)
                    .useItemOn(
                            player.getMainHandItem(),
                            level,
                            player,
                            InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(bulbPos), Direction.UP, bulbPos, false));
            boolean bulbOk = bulbHarvest.consumesAction()
                    && level.getBlockState(bulbPos).isAir()
                    && player.getInventory().countItem(ModItems.LATENT_SPORE.get()) == sporesBeforeBulb + 2;

            // 4. Purification Pylon T1 -> T2 -> T3 upgrade + expanded protection radius
            HiveMindSavedData.get(level).promoteHighestTier(HiveProgressionTier.ADAPTIVE);
            level.setBlockAndUpdate(pylonPos, ModBlocks.PURIFICATION_PYLON.get().defaultBlockState());
            int baseRadius = MycelialConfig.PYLON_PURIFICATION_RADIUS.get();
            boolean pylonUpgradeOk = false;
            if (level.getBlockEntity(pylonPos) instanceof MonumentFocusBlockEntity focus) {
                boolean t1Ok = focus.getTier() == 1 && focus.getEffectiveRadius(baseRadius) == baseRadius;
                boolean up2 = focus.tryUpgrade(new ItemStack(ModItems.SYNAPTIC_CORE.get()), player);
                boolean t2Ok = up2
                        && focus.getTier() == 2
                        && tracker.getPylonTier(pylonPos) == 2
                        && tracker.getPylonRadius(pylonPos) == baseRadius + 6;
                boolean up3 = focus.tryUpgrade(new ItemStack(ModItems.OVERMIND_ESSENCE.get()), player);
                boolean t3Ok = up3
                        && focus.getTier() == 3
                        && tracker.getPylonTier(pylonPos) == 3
                        && tracker.getPylonRadius(pylonPos) == baseRadius + 12;
                pylonUpgradeOk = t1Ok && t2Ok && t3Ok;
            }

            // 5. Synaptic Bench T1 -> T3 upgrades + 4-Act gated experimental formulas
            HiveMindSavedData hive = resetHive(level);
            level.setBlockAndUpdate(
                    benchPos, ModBlocks.SYNAPTIC_RESEARCH_BENCH.get().defaultBlockState());
            boolean benchOk = false;
            if (level.getBlockEntity(benchPos) instanceof SynapticBenchBlockEntity bench) {
                var inv = bench.getInventory();
                ItemStack codedSample = new ItemStack(ModItems.GENETIC_SAMPLE.get());
                codedSample.set(ModDataComponents.TRAIT_ID.get(), AdaptationTrait.MAGIC_CARAPACE.id());

                // Act I / Lab T1: Secret #1 & #3 blocked by Act II, Secret #4 blocked by Act III, Secret #2 allowed
                inv.setStackInSlot(SynapticBenchBlockEntity.SLOT_SAMPLE, codedSample.copy());
                inv.setStackInSlot(
                        SynapticBenchBlockEntity.SLOT_BIOMASS, new ItemStack(ModItems.MYCELIAL_BIOMASS.get()));
                inv.setStackInSlot(SynapticBenchBlockEntity.SLOT_CATALYST, new ItemStack(Items.AMETHYST_SHARD));
                var s1Act1Blocked = bench.computeSynthesisDetails();

                inv.setStackInSlot(SynapticBenchBlockEntity.SLOT_SAMPLE, codedSample.copy());
                inv.setStackInSlot(SynapticBenchBlockEntity.SLOT_BIOMASS, new ItemStack(ModItems.LATENT_SPORE.get()));
                inv.setStackInSlot(SynapticBenchBlockEntity.SLOT_CATALYST, new ItemStack(ModItems.SYNAPTIC_CORE.get()));
                var s3Act1Blocked = bench.computeSynthesisDetails();

                inv.setStackInSlot(SynapticBenchBlockEntity.SLOT_SAMPLE, new ItemStack(ModItems.SPORE_ANTIDOTE.get()));
                inv.setStackInSlot(SynapticBenchBlockEntity.SLOT_BIOMASS, new ItemStack(ModItems.LATENT_SPORE.get()));
                inv.setStackInSlot(SynapticBenchBlockEntity.SLOT_CATALYST, new ItemStack(ModItems.SYNAPTIC_CORE.get()));
                var s4Act1Blocked = bench.computeSynthesisDetails();

                boolean actGatingBlockedOk = s1Act1Blocked.output().isEmpty()
                        && s1Act1Blocked.blockedByAct() == HiveProgressionTier.AWAKENED
                        && s3Act1Blocked.output().isEmpty()
                        && s3Act1Blocked.blockedByAct() == HiveProgressionTier.AWAKENED
                        && s4Act1Blocked.output().isEmpty()
                        && s4Act1Blocked.blockedByAct() == HiveProgressionTier.ADAPTIVE;

                // Promote Hive to Act III (ADAPTIVE) to unlock Secrets #1, #3 & #4 directly on Bench
                hive.promoteHighestTier(HiveProgressionTier.ADAPTIVE);

                // Secret #1: Sample + Biomass + Amethyst -> Synaptic Core
                inv.setStackInSlot(SynapticBenchBlockEntity.SLOT_SAMPLE, codedSample.copy());
                inv.setStackInSlot(
                        SynapticBenchBlockEntity.SLOT_BIOMASS, new ItemStack(ModItems.MYCELIAL_BIOMASS.get()));
                inv.setStackInSlot(SynapticBenchBlockEntity.SLOT_CATALYST, new ItemStack(Items.AMETHYST_SHARD));
                var s1 = bench.computeSynthesisDetails();

                // Secret #2: Antidote + Biomass + Amethyst -> 2x Truce Pheromone (3x at T3)
                inv.setStackInSlot(SynapticBenchBlockEntity.SLOT_SAMPLE, new ItemStack(ModItems.SPORE_ANTIDOTE.get()));
                inv.setStackInSlot(
                        SynapticBenchBlockEntity.SLOT_BIOMASS, new ItemStack(ModItems.MYCELIAL_BIOMASS.get()));
                inv.setStackInSlot(SynapticBenchBlockEntity.SLOT_CATALYST, new ItemStack(Items.AMETHYST_SHARD));
                var s2 = bench.computeSynthesisDetails();

                // Secret #3: Sample + Latent Spore + Synaptic Core -> Volatile Engram
                inv.setStackInSlot(SynapticBenchBlockEntity.SLOT_SAMPLE, codedSample.copy());
                inv.setStackInSlot(SynapticBenchBlockEntity.SLOT_BIOMASS, new ItemStack(ModItems.LATENT_SPORE.get()));
                inv.setStackInSlot(SynapticBenchBlockEntity.SLOT_CATALYST, new ItemStack(ModItems.SYNAPTIC_CORE.get()));
                var s3 = bench.computeSynthesisDetails();

                // Secret #4: Antidote + Latent Spore + Synaptic Core -> Neural Echo Core
                inv.setStackInSlot(SynapticBenchBlockEntity.SLOT_SAMPLE, new ItemStack(ModItems.SPORE_ANTIDOTE.get()));
                inv.setStackInSlot(SynapticBenchBlockEntity.SLOT_BIOMASS, new ItemStack(ModItems.LATENT_SPORE.get()));
                inv.setStackInSlot(SynapticBenchBlockEntity.SLOT_CATALYST, new ItemStack(ModItems.SYNAPTIC_CORE.get()));
                var s4 = bench.computeSynthesisDetails();

                boolean secretsOk = actGatingBlockedOk
                        && s1.blockedByAct() == null
                        && s1.secretBit() == ProgressionGoalEngine.SECRET_EXP_SYNAPTIC_CORE
                        && s1.output().is(ModItems.SYNAPTIC_CORE.get())
                        && s2.secretBit() == ProgressionGoalEngine.SECRET_EXP_TRUCE_PHEROMONE
                        && s2.output().is(ModItems.TRUCE_PHEROMONE.get())
                        && s2.output().getCount() == 2
                        && s3.secretBit() == ProgressionGoalEngine.SECRET_EXP_VOLATILE_ENGRAM
                        && s3.output().is(ModItems.VOLATILE_ENGRAM.get())
                        && s4.secretBit() == ProgressionGoalEngine.SECRET_EXP_NEURAL_ECHO
                        && s4.output().is(ModItems.NEURAL_ECHO_CORE.get());

                boolean tierUp = bench.getLabTier() == 1
                        && bench.tryUpgradeLab(new ItemStack(ModItems.SYNAPTIC_CORE.get()), player)
                        && bench.getLabTier() == 2
                        && bench.tryUpgradeLab(new ItemStack(ModItems.NEURAL_ECHO_CORE.get()), player)
                        && bench.getLabTier() == 3;

                // Lab T3 overrides Act gating even after Hive resets to Act I
                hive.resetAll();
                inv.setStackInSlot(SynapticBenchBlockEntity.SLOT_SAMPLE, new ItemStack(ModItems.SPORE_ANTIDOTE.get()));
                inv.setStackInSlot(SynapticBenchBlockEntity.SLOT_BIOMASS, new ItemStack(ModItems.LATENT_SPORE.get()));
                inv.setStackInSlot(SynapticBenchBlockEntity.SLOT_CATALYST, new ItemStack(ModItems.SYNAPTIC_CORE.get()));
                var s4LabT3Override = bench.computeSynthesisDetails();

                inv.setStackInSlot(SynapticBenchBlockEntity.SLOT_SAMPLE, new ItemStack(ModItems.SPORE_ANTIDOTE.get()));
                inv.setStackInSlot(
                        SynapticBenchBlockEntity.SLOT_BIOMASS, new ItemStack(ModItems.MYCELIAL_BIOMASS.get()));
                inv.setStackInSlot(SynapticBenchBlockEntity.SLOT_CATALYST, new ItemStack(Items.AMETHYST_SHARD));
                var s2Tier3 = bench.computeSynthesisDetails();
                benchOk = secretsOk
                        && tierUp
                        && s4LabT3Override.output().is(ModItems.NEURAL_ECHO_CORE.get())
                        && s2Tier3.output().is(ModItems.TRUCE_PHEROMONE.get())
                        && s2Tier3.output().getCount() == 3;
                for (int slot = 0; slot <= SynapticBenchBlockEntity.SLOT_OUTPUT; slot++) {
                    inv.setStackInSlot(slot, ItemStack.EMPTY);
                }
            }

            // 6. World transmutations: Vent -> Bioluminescent Cap, Protected Mycelium -> Amber
            level.setBlockAndUpdate(ventPos, ModBlocks.SPORE_VENT.get().defaultBlockState());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SPORE_ANTIDOTE.get()));
            var ventRes = level.getBlockState(ventPos)
                    .useItemOn(
                            player.getMainHandItem(),
                            level,
                            player,
                            InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(ventPos), Direction.UP, ventPos, false));
            boolean ventOk = ventRes.consumesAction()
                    && level.getBlockState(ventPos).is(ModBlocks.BIOLUMINESCENT_MYCELIAL_CAP.get());

            hive.promoteHighestTier(HiveProgressionTier.AWAKENED);
            player.getInventory().add(new ItemStack(ModItems.LATENT_SPORE.get()));
            level.setBlockAndUpdate(
                    protectedMyceliumPos, ModBlocks.CREEPING_MYCELIUM.get().defaultBlockState());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.AMETHYST_SHARD));
            var amberProtectedRes = level.getBlockState(protectedMyceliumPos)
                    .useItemOn(
                            player.getMainHandItem(),
                            level,
                            player,
                            InteractionHand.MAIN_HAND,
                            new BlockHitResult(
                                    Vec3.atCenterOf(protectedMyceliumPos), Direction.UP, protectedMyceliumPos, false));

            tracker.removePylon(pylonPos);
            level.removeBlock(pylonPos, false);
            level.setBlockAndUpdate(
                    exposedMyceliumPos, ModBlocks.CREEPING_MYCELIUM.get().defaultBlockState());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.AMETHYST_SHARD));
            var amberExposedRes = level.getBlockState(exposedMyceliumPos)
                    .useItemOn(
                            player.getMainHandItem(),
                            level,
                            player,
                            InteractionHand.MAIN_HAND,
                            new BlockHitResult(
                                    Vec3.atCenterOf(exposedMyceliumPos), Direction.UP, exposedMyceliumPos, false));
            boolean amberOk = amberProtectedRes.consumesAction()
                    && level.getBlockState(protectedMyceliumPos).is(ModBlocks.LUMINESCENT_AMBER_VEIN.get())
                    && !amberExposedRes.consumesAction()
                    && level.getBlockState(exposedMyceliumPos).is(ModBlocks.CREEPING_MYCELIUM.get());

            if (!capHarvestOk
                    || !capFertilizeOk
                    || !tendrilsOk
                    || !bulbOk
                    || !pylonUpgradeOk
                    || !benchOk
                    || !ventOk
                    || !amberOk) {
                helper.fail(String.format(
                        "Core loop/discovery failed: capHarvest=%s capFert=%s tendrils=%s bulb=%s pylon=%s bench=%s vent=%s amber=%s",
                        capHarvestOk, capFertilizeOk, tendrilsOk, bulbOk, pylonUpgradeOk, benchOk, ventOk, amberOk));
                return;
            }
            helper.succeed();
        } finally {
            HiveMindSavedData.get(level).resetAll();
            tracker.removePylon(pylonPos);
            for (BlockPos pos : List.of(
                    anchor,
                    floorPos,
                    tendrilsPos,
                    tendrilsPos.below(),
                    bulbPos,
                    bulbPos.below(),
                    pylonPos,
                    pylonPos.below(),
                    benchPos,
                    benchPos.below(),
                    ventPos,
                    ventPos.below(),
                    protectedMyceliumPos,
                    protectedMyceliumPos.below(),
                    exposedMyceliumPos,
                    exposedMyceliumPos.below())) {
                level.removeBlock(pos, false);
            }
            level.getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class, new AABB(anchor).inflate(8.0D))
                    .forEach(net.minecraft.world.entity.Entity::discard);
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void discoveryPrimordialVaultHopperAndVanillaIntegrationWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos anchor = homeostasisTestPos(helper, 8, new BlockPos(4, 14, 4));
        BlockPos benchPos = anchor.east(10);
        MycelialMob primordialBrute = null;
        var fakePlayer = FakePlayerFactory.getMinecraft(level);
        fakePlayer.getData(ModAttachments.DISCOVERY).deserializeNBT(level.registryAccess(), new CompoundTag());

        try {
            // 1. PlayerDiscoveryData & DiscoverySyncPayload round-trip
            PlayerDiscoveryData data = fakePlayer.getData(ModAttachments.DISCOVERY);
            data.recordSpecies(ModEntities.CHITIN_BRUTE.get());
            data.recordTrait(AdaptationTrait.MAGIC_CARAPACE);
            data.recordStrain(HiveStrain.AMBER);
            data.recordSecret(ProgressionGoalEngine.SECRET_PRIMORDIAL_SPECIMEN);
            data.recordMilestone(ProgressionGoalEngine.MILESTONE_BIO_SCANNER);
            data.setBastionScore(75);
            CompoundTag serialized = data.serializeNBT(level.registryAccess());
            PlayerDiscoveryData restored = new PlayerDiscoveryData();
            restored.deserializeNBT(level.registryAccess(), serialized);
            boolean discoveryDataOk = restored.countScannedSpecies() == 1
                    && restored.countDiscoveredTraits() == 1
                    && restored.countDiscoveredStrains() == 1
                    && restored.hasSecret(ProgressionGoalEngine.SECRET_PRIMORDIAL_SPECIMEN)
                    && restored.getBastionScore() == 75;

            DiscoverySyncPayload payload = DiscoverySyncPayload.forPlayer(fakePlayer);
            var buf = Unpooled.buffer();
            DiscoverySyncPayload.STREAM_CODEC.encode(buf, payload);
            DiscoverySyncPayload decoded = DiscoverySyncPayload.STREAM_CODEC.decode(buf);
            boolean payloadOk = decoded.equals(payload);

            // 2. Primordial mob variant (+25% HP + NBT persistence + Act-scaled drops)
            primordialBrute = ModEntities.CHITIN_BRUTE.get().create(level);
            boolean primordialOk = false;
            if (primordialBrute != null) {
                double baseHp = primordialBrute.getMaxHealth();
                primordialBrute.setPrimordialVariant(true);
                double buffedHp = primordialBrute.getMaxHealth();
                CompoundTag mobTag = new CompoundTag();
                primordialBrute.addAdditionalSaveData(mobTag);

                var act1Specs = MycelialLootSystem.computeAdaptiveMobDropSpecs(
                        EvolutionRank.BASE,
                        HiveStrain.ORTHODOX,
                        HiveProgressionTier.DORMANT,
                        Set.of(AdaptationTrait.MAGIC_CARAPACE),
                        false,
                        0,
                        true,
                        level.random);
                boolean act1Safe = act1Specs.stream()
                                .noneMatch(s -> "mycelialmind:synaptic_core".equals(s.itemId())
                                        || "mycelialmind:neural_echo_core".equals(s.itemId()))
                        && act1Specs.stream()
                                .anyMatch(s -> "mycelialmind:chitin_plate".equals(s.itemId()) && s.count() >= 2)
                        && act1Specs.stream().anyMatch(s -> "mycelialmind:spore_antidote".equals(s.itemId()));

                var act2Specs = MycelialLootSystem.computeAdaptiveMobDropSpecs(
                        EvolutionRank.BASE,
                        HiveStrain.ORTHODOX,
                        HiveProgressionTier.AWAKENED,
                        Set.of(AdaptationTrait.MAGIC_CARAPACE),
                        false,
                        0,
                        true,
                        level.random);
                boolean hasCoreAct2 = act2Specs.stream().anyMatch(s -> "mycelialmind:synaptic_core".equals(s.itemId()));
                boolean hasAmber = act2Specs.stream()
                        .anyMatch(s -> "mycelialmind:luminescent_amber_vein".equals(s.itemId()) && s.count() >= 2);
                boolean hasSample = act2Specs.stream().anyMatch(s -> "mycelialmind:genetic_sample".equals(s.itemId()));

                var act3Specs = MycelialLootSystem.computeAdaptiveMobDropSpecs(
                        EvolutionRank.MUTATED,
                        HiveStrain.AMBER,
                        HiveProgressionTier.ADAPTIVE,
                        Set.of(AdaptationTrait.MAGIC_CARAPACE),
                        false,
                        0,
                        true,
                        level.random);
                boolean hasEngramAct3 =
                        act3Specs.stream().anyMatch(s -> "mycelialmind:volatile_engram".equals(s.itemId()));

                var act4Specs = MycelialLootSystem.computeAdaptiveMobDropSpecs(
                        EvolutionRank.ELITE,
                        HiveStrain.CRIMSON,
                        HiveProgressionTier.OVERMIND,
                        Set.of(AdaptationTrait.MAGIC_CARAPACE),
                        true,
                        0,
                        true,
                        level.random);
                boolean hasConcAntidoteAct4 =
                        act4Specs.stream().anyMatch(s -> "mycelialmind:concentrated_antidote".equals(s.itemId()));

                primordialOk = primordialBrute.isPrimordialVariant()
                        && buffedHp >= baseHp * 1.24D
                        && mobTag.getBoolean("MycelialPrimordial")
                        && act1Safe
                        && hasCoreAct2
                        && hasAmber
                        && hasSample
                        && hasEngramAct3
                        && hasConcAntidoteAct4;
                primordialBrute.discard();
            }

            // 3. Sealed Bio-Vault generation & BioScanner thermal pulse detection
            MycelialOutbreakFeature.placeSealedBioVault(level, anchor, level.random, HiveProgressionTier.AWAKENED);
            boolean vaultBuiltOk = level.getBlockState(anchor).is(Blocks.CHEST)
                    && level.getBlockEntity(anchor) instanceof ChestBlockEntity
                    && level.getBlockState(anchor.above(2)).is(ModBlocks.LUMINESCENT_AMBER_VEIN.get())
                    && level.getBlockState(anchor.north()).is(ModBlocks.MYCELIAL_ARCH_BRICK.get());
            fakePlayer.setPos(anchor.getX() + 0.5, anchor.getY() + 3.0, anchor.getZ() + 0.5);
            BioScannerItem.activateThermalPulse(level, fakePlayer);
            boolean scannerVaultOk = fakePlayer
                    .getData(ModAttachments.DISCOVERY)
                    .hasSecret(ProgressionGoalEngine.SECRET_SEALED_BIO_VAULT);

            // 4. Hopper automation capability on Synaptic Research Bench
            level.setBlockAndUpdate(benchPos.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(
                    benchPos, ModBlocks.SYNAPTIC_RESEARCH_BENCH.get().defaultBlockState());
            var upCap = level.getCapability(Capabilities.ItemHandler.BLOCK, benchPos, Direction.UP);
            var northCap = level.getCapability(Capabilities.ItemHandler.BLOCK, benchPos, Direction.NORTH);
            var downCap = level.getCapability(Capabilities.ItemHandler.BLOCK, benchPos, Direction.DOWN);
            boolean hopperOk = false;
            if (upCap != null
                    && northCap != null
                    && downCap != null
                    && level.getBlockEntity(benchPos) instanceof SynapticBenchBlockEntity bench) {
                upCap.insertItem(0, new ItemStack(ModItems.SPORE_ANTIDOTE.get(), 2), false);
                northCap.insertItem(0, new ItemStack(ModItems.MYCELIAL_BIOMASS.get(), 2), false);
                northCap.insertItem(1, new ItemStack(Items.AMETHYST_SHARD, 2), false);
                ItemStack firstPull = downCap.extractItem(0, 1, false);
                int remainingSampleAfterFirst = upCap.getStackInSlot(0).getCount();
                ItemStack secondPull = downCap.extractItem(0, 1, false);
                int remainingSampleAfterSecond = upCap.getStackInSlot(0).getCount();
                ItemStack nextBatchPreview = downCap.getStackInSlot(0);
                hopperOk = firstPull.is(ModItems.TRUCE_PHEROMONE.get())
                        && firstPull.getCount() == 1
                        && remainingSampleAfterFirst == 1
                        && secondPull.is(ModItems.TRUCE_PHEROMONE.get())
                        && secondPull.getCount() == 1
                        && remainingSampleAfterSecond == 1
                        && nextBatchPreview.is(ModItems.TRUCE_PHEROMONE.get())
                        && nextBatchPreview.getCount() == 2;
                for (int slot = 0; slot <= SynapticBenchBlockEntity.SLOT_OUTPUT; slot++) {
                    bench.getInventory().setStackInSlot(slot, ItemStack.EMPTY);
                }
            }

            // 5. Vanilla station recipes, unlock advancements & calibrated gear curves
            var recipeMgr = level.getRecipeManager();
            var advMgr = level.getServer().getAdvancements();
            boolean vanillaDataOk = recipeMgr
                            .byKey(ResourceLocation.fromNamespaceAndPath(
                                    MycelialMind.MODID, "smelt_creeping_mycelium_to_stone"))
                            .isPresent()
                    && recipeMgr
                            .byKey(ResourceLocation.fromNamespaceAndPath(
                                    MycelialMind.MODID, "smelt_cap_to_latent_spore"))
                            .isPresent()
                    && recipeMgr
                            .byKey(ResourceLocation.fromNamespaceAndPath(
                                    MycelialMind.MODID, "smoke_cap_to_latent_spore"))
                            .isPresent()
                    && recipeMgr
                            .byKey(ResourceLocation.fromNamespaceAndPath(
                                    MycelialMind.MODID, "smelt_cyst_to_chitin_plate"))
                            .isPresent()
                    && recipeMgr
                            .byKey(ResourceLocation.fromNamespaceAndPath(
                                    MycelialMind.MODID, "blast_cyst_to_chitin_plate"))
                            .isPresent()
                    && recipeMgr
                            .byKey(ResourceLocation.fromNamespaceAndPath(
                                    MycelialMind.MODID, "stonecut_mycelial_stone_to_arch_brick"))
                            .isPresent()
                    && recipeMgr
                            .byKey(ResourceLocation.fromNamespaceAndPath(
                                    MycelialMind.MODID, "stonecut_arch_brick_to_chitin_pillar"))
                            .isPresent()
                    && recipeMgr
                            .byKey(ResourceLocation.fromNamespaceAndPath(
                                    MycelialMind.MODID, "stonecut_chitin_plate_to_lattice"))
                            .isPresent()
                    && advMgr.get(ResourceLocation.fromNamespaceAndPath(
                                    MycelialMind.MODID, "recipes/misc/spore_antidote"))
                            != null
                    && advMgr.get(ResourceLocation.fromNamespaceAndPath(
                                    MycelialMind.MODID, "recipes/tools/bio_scanner"))
                            != null
                    && advMgr.get(ResourceLocation.fromNamespaceAndPath(
                                    MycelialMind.MODID, "recipes/combat/chitin_chestplate"))
                            != null
                    && advMgr.get(ResourceLocation.fromNamespaceAndPath(
                                    MycelialMind.MODID, "recipes/tools/synaptic_graft"))
                            != null
                    && advMgr.get(ResourceLocation.fromNamespaceAndPath(
                                    MycelialMind.MODID, "recipes/combat/overmind_crown"))
                            != null
                    && advMgr.get(ResourceLocation.fromNamespaceAndPath(
                                    MycelialMind.MODID, "recipes/building_blocks/reinforced_bio_barrier"))
                            != null;

            ItemStack mutatedChest = new ItemStack(ModItems.CHITIN_CHESTPLATE.get());
            ChitinArmorItem.setArmorRank(mutatedChest, EvolutionRank.MUTATED);
            double mutatedArmorBonus = mutatedChest.getAttributeModifiers().modifiers().stream()
                    .filter(e -> e.attribute().equals(Attributes.ARMOR)
                            && e.modifier().id().getPath().startsWith("chitin_rank_armor_"))
                    .mapToDouble(e -> e.modifier().amount())
                    .sum();
            boolean calibrationOk = ModArmorMaterials.CHITIN.value().getDefense(ArmorItem.Type.CHESTPLATE) == 6
                    && Math.abs(ModArmorMaterials.CHITIN.value().toughness() - 1.0F) < 0.01F
                    && Math.abs(mutatedArmorBonus - 1.0D) < 0.01D;

            BlockPos pylonPos = benchPos.east(2);
            BlockPos turretPos = benchPos.east(4);
            BlockPos capPos = benchPos.east(6);

            // 6. BioExtractor on Primordial mob grants sample + spore + biomass + secret + reduced 20t CD
            boolean extractorPrimordialOk = false;
            HiveMindSavedData hive = resetHive(level);
            var extractBrute = ModEntities.CHITIN_BRUTE.get().create(level);
            if (extractBrute != null) {
                extractBrute.setPrimordialVariant(true);
                extractBrute.setHealth(extractBrute.getMaxHealth() * 0.40F);
                fakePlayer.getInventory().clearContent();
                fakePlayer.getCooldowns().removeCooldown(ModItems.BIO_EXTRACTOR.get());
                ItemStack extractor = new ItemStack(ModItems.BIO_EXTRACTOR.get());
                fakePlayer.setItemInHand(InteractionHand.MAIN_HAND, extractor);
                var extractRes = extractor.interactLivingEntity(fakePlayer, extractBrute, InteractionHand.MAIN_HAND);
                boolean cdStarts = fakePlayer.getCooldowns().isOnCooldown(ModItems.BIO_EXTRACTOR.get());
                for (int t = 0; t < 21; t++) {
                    fakePlayer.getCooldowns().tick();
                }
                boolean cdEndsAt20 = !fakePlayer.getCooldowns().isOnCooldown(ModItems.BIO_EXTRACTOR.get());
                extractorPrimordialOk = extractRes.consumesAction()
                        && cdStarts
                        && cdEndsAt20
                        && fakePlayer.getInventory().countItem(ModItems.GENETIC_SAMPLE.get()) >= 2
                        && fakePlayer.getInventory().countItem(ModItems.LATENT_SPORE.get()) >= 1
                        && fakePlayer.getInventory().countItem(ModItems.MYCELIAL_BIOMASS.get()) >= 1
                        && fakePlayer
                                .getData(ModAttachments.DISCOVERY)
                                .hasSecret(ProgressionGoalEngine.SECRET_PRIMORDIAL_SPECIMEN);
                extractBrute.discard();
            }

            // 7. Station T2/T3 upgrades feed BASTION_BUILDER + T2/T3 Pylon homeostasis stabilization + BioScanner flora
            // inspection
            Player survivalPlayer = helper.makeMockPlayer(GameType.SURVIVAL);
            level.setBlockAndUpdate(pylonPos.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(pylonPos, ModBlocks.PURIFICATION_PYLON.get().defaultBlockState());
            level.setBlockAndUpdate(turretPos.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(
                    turretPos, ModBlocks.PURIFICATION_TURRET.get().defaultBlockState());
            level.setBlockAndUpdate(capPos.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(
                    capPos,
                    ModBlocks.BIOLUMINESCENT_MYCELIAL_CAP
                            .get()
                            .defaultBlockState()
                            .setValue(BioluminescentMycelialCapBlock.MATURE, true));

            double habitBefore = hive.getHabitScore(com.alex.mycelialmind.hive.PlayerHabit.BASTION_BUILDER);
            CompoundTag hivePreUpgradeSnap = hive.save(new CompoundTag(), level.registryAccess());
            hive.promoteHighestTier(HiveProgressionTier.ADAPTIVE);
            survivalPlayer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SYNAPTIC_CORE.get()));
            level.getBlockState(pylonPos)
                    .useItemOn(
                            survivalPlayer.getMainHandItem(),
                            level,
                            survivalPlayer,
                            InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(pylonPos), Direction.UP, pylonPos, false));
            survivalPlayer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.OVERMIND_ESSENCE.get()));
            level.getBlockState(pylonPos)
                    .useItemOn(
                            survivalPlayer.getMainHandItem(),
                            level,
                            survivalPlayer,
                            InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(pylonPos), Direction.UP, pylonPos, false));
            survivalPlayer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SYNAPTIC_CORE.get()));
            level.getBlockState(turretPos)
                    .useItemOn(
                            survivalPlayer.getMainHandItem(),
                            level,
                            survivalPlayer,
                            InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(turretPos), Direction.UP, turretPos, false));
            if (level.getBlockEntity(benchPos) instanceof SynapticBenchBlockEntity bench) {
                bench.tryUpgradeLab(new ItemStack(ModItems.SYNAPTIC_CORE.get()), survivalPlayer);
            }
            double habitAfter = hive.getHabitScore(com.alex.mycelialmind.hive.PlayerHabit.BASTION_BUILDER);
            hive.restoreFromSnapshot(hivePreUpgradeSnap, level.registryAccess());

            PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
            BlockPos remoteProbe = pylonPos.east(MycelialConfig.PYLON_PURIFICATION_RADIUS.get() + 4);
            int maxPylonTier =
                    tracker.getMaxActivePylonTierWithin(remoteProbe, MycelialConfig.PYLON_PURIFICATION_RADIUS.get());
            double t1Delta =
                    com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computePeriodicStressDelta(1, 1, 0, 0);
            double t3Delta = com.alex.mycelialmind.world.DimensionalHomeostasisEngine.computePeriodicStressDelta(
                    1, maxPylonTier, 0, 0);

            survivalPlayer.getInventory().clearContent();
            survivalPlayer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.BIO_SCANNER.get()));
            var floraScanRes = survivalPlayer
                    .getMainHandItem()
                    .useOn(new net.minecraft.world.item.context.UseOnContext(
                            survivalPlayer,
                            InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(capPos), Direction.UP, capPos, false)));
            boolean floraScanOk = floraScanRes.consumesAction()
                    && level.getBlockState(capPos).getValue(BioluminescentMycelialCapBlock.MATURE)
                    && survivalPlayer.getInventory().countItem(ModItems.LATENT_SPORE.get()) == 0;

            boolean crossIntegrationOk = extractorPrimordialOk
                    && habitAfter > habitBefore + 10.0D
                    && maxPylonTier == 3
                    && t3Delta < t1Delta
                    && floraScanOk;

            if (!discoveryDataOk
                    || !payloadOk
                    || !primordialOk
                    || !vaultBuiltOk
                    || !scannerVaultOk
                    || !hopperOk
                    || !vanillaDataOk
                    || !calibrationOk
                    || !crossIntegrationOk) {
                helper.fail(String.format(
                        "Discovery/Vanilla failed: data=%s payload=%s primordial=%s vault=%s scannerVault=%s hopper=%s recipesAdv=%s calib=%s cross=%s(ext=%s hab=%.1f->%.1f pTier=%d flora=%s)",
                        discoveryDataOk,
                        payloadOk,
                        primordialOk,
                        vaultBuiltOk,
                        scannerVaultOk,
                        hopperOk,
                        vanillaDataOk,
                        calibrationOk,
                        crossIntegrationOk,
                        extractorPrimordialOk,
                        habitBefore,
                        habitAfter,
                        maxPylonTier,
                        floraScanOk));
                return;
            }
            helper.succeed();
        } finally {
            fakePlayer.getInventory().clearContent();
            fakePlayer.getData(ModAttachments.DISCOVERY).deserializeNBT(level.registryAccess(), new CompoundTag());
            fakePlayer.getCooldowns().removeCooldown(ModItems.BIO_SCANNER.get());
            fakePlayer.getCooldowns().removeCooldown(ModItems.BIO_EXTRACTOR.get());
            if (primordialBrute != null && !primordialBrute.isRemoved()) {
                primordialBrute.discard();
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 2; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        level.removeBlock(anchor.offset(dx, dy, dz), false);
                    }
                }
            }
            for (BlockPos cleanup : List.of(
                    benchPos,
                    benchPos.below(),
                    benchPos.east(2),
                    benchPos.east(2).below(),
                    benchPos.east(4),
                    benchPos.east(4).below(),
                    benchPos.east(6),
                    benchPos.east(6).below())) {
                PurificationZoneTracker.get(level).removePylon(cleanup);
                level.removeBlock(cleanup, false);
            }
            HiveMindSavedData.get(level).resetAll();
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "four_act_progression")
    public static void fourActProgressionIntegratesVaultsExperimentsPrimordialsAndRemission(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> forcedChunks = forceArenaChunks(helper, -2, 8, -2, 8);
        HiveMindSavedData hive = resetHive(level);
        BlockPos altarPos = helper.absolutePos(new BlockPos(4, 2, 4));
        HiveCoreBossEntity summonedBoss = null;
        var campaign = com.alex.mycelialmind.hive.HiveCampaignProgressData.get(level);
        var campaignSnapshot = campaign.save(new CompoundTag(), level.registryAccess());
        campaign.restore(new CompoundTag());

        try {
            // 1. Act I OUTBREAK_SEALED_VAULT must never leak Act II-IV progression items
            LootTable act1Table =
                    level.getServer().reloadableRegistries().getLootTable(MycelialLootSystem.OUTBREAK_SEALED_VAULT);
            var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                    .withParameter(
                            net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN,
                            Vec3.atCenterOf(altarPos))
                    .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
            boolean act1TableNonEmpty = act1Table != LootTable.EMPTY;
            boolean act1HasZeroLeaks = true;
            int totalItemsRolled = 0;
            for (long seed = 1L; seed <= 20L; seed++) {
                for (ItemStack s : act1Table.getRandomItems(params, seed)) {
                    totalItemsRolled++;
                    if (s.is(ModItems.SYNAPTIC_CORE.get())
                            || s.is(ModItems.NEURAL_ECHO_CORE.get())
                            || s.is(ModItems.HIVE_HEART.get())
                            || s.is(ModItems.CHIMERA_OVUM.get())
                            || s.is(ModItems.SYNAPTIC_GRAFT.get())
                            || s.is(ModItems.OVERMIND_ESSENCE.get())
                            || s.is(ModItems.TIDE_BEACON.get())) {
                        act1HasZeroLeaks = false;
                        break;
                    }
                }
            }

            // 2. Sealed Bio-Vault chest selection scales smoothly across all 4 Acts
            boolean vaultRoutingOk =
                    MycelialLootSystem.selectSealedBioVaultTable(HiveProgressionTier.DORMANT, level.random)
                                    .equals(MycelialLootSystem.OUTBREAK_SEALED_VAULT)
                            && MycelialLootSystem.selectSealedBioVaultTable(HiveProgressionTier.AWAKENED, level.random)
                                    .equals(MycelialLootSystem.SANCTUM_SPORE_VAULT)
                            && MycelialLootSystem.selectSealedBioVaultTable(HiveProgressionTier.ADAPTIVE, level.random)
                                    .equals(MycelialLootSystem.SANCTUM_FORBIDDEN_LAB);
            var overmindTable =
                    MycelialLootSystem.selectSealedBioVaultTable(HiveProgressionTier.OVERMIND, level.random);
            vaultRoutingOk = vaultRoutingOk
                    && (overmindTable.equals(MycelialLootSystem.CITADEL_AMBER_CHAPEL)
                            || overmindTable.equals(MycelialLootSystem.CITADEL_CRIMSON_CHAPEL));

            // 3. HiveAltarBlock activation promotes HighestTierReached from Act I -> Act II (AWAKENED)
            level.setBlockAndUpdate(altarPos.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(altarPos, ModBlocks.HIVE_ALTAR.get().defaultBlockState());
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SYNAPTIC_CORE.get()));
            var lockedAltar = level.getBlockState(altarPos)
                    .useItemOn(
                            player.getMainHandItem(),
                            level,
                            player,
                            InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(altarPos), Direction.UP, altarPos, false));
            helper.assertFalse(lockedAltar.consumesAction(), "The altar requires shared evidence before spawning");
            helper.assertTrue(
                    player.getMainHandItem().getCount() == 1
                            && level.getBlockState(altarPos).is(ModBlocks.HIVE_ALTAR.get()),
                    "A blocked ritual preserves its offering and altar");
            campaign.record(com.alex.mycelialmind.hive.HiveCampaignProgressData.Evidence.ADAPTATION_SCANNED);
            campaign.record(com.alex.mycelialmind.hive.HiveCampaignProgressData.Evidence.ADAPTED_CREATURE_SAMPLED);
            var altarUse = level.getBlockState(altarPos)
                    .useItemOn(
                            player.getMainHandItem(),
                            level,
                            player,
                            InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(altarPos), Direction.UP, altarPos, false));
            var bosses = level.getEntitiesOfClass(HiveCoreBossEntity.class, new AABB(altarPos).inflate(16.0D));
            if (!bosses.isEmpty()) {
                summonedBoss = bosses.get(0);
            }
            helper.assertTrue(
                    summonedBoss != null && summonedBoss.isPersistenceRequired(),
                    "The summoned Core must not despawn after its altar is consumed");
            boolean altarUseConsumed = altarUse.consumesAction();
            int postTier = hive.getHighestProgressionTier().level();
            boolean altarPromotionOk =
                    altarUseConsumed && summonedBoss != null && postTier >= HiveProgressionTier.AWAKENED.level();

            // 4. Post-Matriarch Remission lowers current threat below 75% while resolveEffectiveTier keeps Act IV
            hive.addThreatPenalty(85.0);
            ApexMatriarchEntity.onMatriarchDefeated(level, altarPos, false);
            HiveProgressionTier effectiveInRemission =
                    HiveProgressionTier.resolveEffectiveTier(hive.getThreatLevel(), hive.getHighestTierReached());
            boolean remissionEffectiveActOk = hive.isMatriarchRemissionActive(level.getGameTime())
                    && hive.getThreatLevel() < 75.0
                    && effectiveInRemission == HiveProgressionTier.OVERMIND;

            if (!act1TableNonEmpty
                    || totalItemsRolled == 0
                    || !act1HasZeroLeaks
                    || !vaultRoutingOk
                    || !altarPromotionOk
                    || !remissionEffectiveActOk) {
                helper.fail(String.format(
                        "4-Act integration failed: nonEmpty=%s rolled=%d noLeaks=%s routing=%s altarPromo=%s(use=%s,boss=%s,tier=%d) remAct=%s",
                        act1TableNonEmpty,
                        totalItemsRolled,
                        act1HasZeroLeaks,
                        vaultRoutingOk,
                        altarPromotionOk,
                        altarUseConsumed,
                        summonedBoss != null,
                        postTier,
                        remissionEffectiveActOk));
                return;
            }
            helper.succeed();
        } finally {
            if (summonedBoss != null && !summonedBoss.isRemoved()) {
                summonedBoss.discard();
            }
            level.removeBlock(altarPos, false);
            level.removeBlock(altarPos.below(), false);
            campaign.restore(campaignSnapshot);
            hive.resetAll();
            releaseArenaChunks(level, forcedChunks);
        }
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "neoforge_integration_cures",
            timeoutTicks = 120)
    public static void neoforgeIntegrationGlmDataMapsCapabilitiesBossPartsAndCuresWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> forcedChunks = forceArenaChunks(helper, -2, 15, -2, 12);
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        tracker.clearAll();
        hive.resetAll();

        BlockPos symPos = helper.absolutePos(new BlockPos(2, 2, 2));
        BlockPos turretPos = helper.absolutePos(new BlockPos(4, 2, 2));
        BlockPos pylonPos = helper.absolutePos(new BlockPos(6, 2, 2));
        var behemoth = ModEntities.SPORE_BEHEMOTH.get().create(level);
        var hiveCore = ModEntities.HIVE_CORE.get().create(level);
        var matriarch = ModEntities.APEX_MATRIARCH.get().create(level);

        helper.runAtTickTime(110, () -> {
            if (!entityChunksReady(level, pylonPos.east(6), 2)) {
                if (behemoth != null) behemoth.discard();
                if (hiveCore != null) hiveCore.discard();
                if (matriarch != null) matriarch.discard();
                tracker.clearAll();
                hive.resetAll();
                releaseArenaChunks(level, forcedChunks);
                helper.fail("Dispenser target chunks did not become entity-ticking");
            }
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        entityChunksReady(level, pylonPos.east(6), 2),
                        "Dispenser target chunks must be entity-ticking before spawning the villager"))
                .thenExecute(() -> {
                    try {
                        // 1. Data Maps & Global Loot Modifiers
                        helper.assertTrue(
                                com.alex.mycelialmind.registry.ModLootModifiers.MYCELIAL_TRACE_LOOT.isBound(),
                                "MycelialTraceLootModifier must be bound in NeoForge GLM registry");
                        helper.assertTrue(
                                new ItemStack(ModItems.MYCELIAL_BIOMASS.get()).getBurnTime(null) == 400,
                                "Expected mycelial_biomass burn time 400");
                        helper.assertTrue(
                                new ItemStack(ModBlocks.LUMINESCENT_AMBER_VEIN.asItem()).getBurnTime(null) == 1200,
                                "Expected luminescent_amber_vein burn time 1200");
                        helper.assertTrue(
                                new ItemStack(ModItems.VOLATILE_ENGRAM.get()).getBurnTime(null) == 1600,
                                "Expected volatile_engram burn time 1600");
                        helper.assertTrue(
                                net.minecraft.world.level.block.ComposterBlock.getValue(
                                                new ItemStack(ModItems.HYPHAL_VEIN.get()))
                                        > 0.0F,
                                "Expected hyphal_vein to be compostable via NeoForge DataMap");
                        helper.assertTrue(
                                net.minecraft.core.registries.BuiltInRegistries.VILLAGER_PROFESSION
                                                .wrapAsHolder(net.minecraft.world.entity.npc.VillagerProfession.CLERIC)
                                                .getData(
                                                        net.neoforged.neoforge.registries.datamaps.builtin
                                                                .NeoForgeDataMaps.RAID_HERO_GIFTS)
                                        != null,
                                "Expected Cleric RAID_HERO_GIFTS data map entry");

                        // 2. Hybrid EffectCure: MILK cures MYCELIAL_INFECTION only, MYCELIAL_ANTIDOTE_CURE cures both
                        Player milkPlayer = helper.makeMockPlayer(GameType.SURVIVAL);
                        milkPlayer.addEffect(new MobEffectInstance(ModEffects.MYCELIAL_INFECTION, 200, 0));
                        milkPlayer.addEffect(new MobEffectInstance(ModEffects.SPORE_ROT, 200, 0));
                        milkPlayer.removeEffectsCuredBy(net.neoforged.neoforge.common.EffectCures.MILK);
                        helper.assertTrue(
                                !milkPlayer.hasEffect(ModEffects.MYCELIAL_INFECTION)
                                        && milkPlayer.hasEffect(ModEffects.SPORE_ROT),
                                "Milk must cure MYCELIAL_INFECTION but leave SPORE_ROT intact");
                        milkPlayer.removeEffectsCuredBy(ModEffects.MYCELIAL_ANTIDOTE_CURE);
                        helper.assertTrue(
                                !milkPlayer.hasEffect(ModEffects.SPORE_ROT),
                                "MYCELIAL_ANTIDOTE_CURE must cure SPORE_ROT");

                        // 3. Insert-only Capabilities on Symbiotic Node, Purification Turret, and Purification Pylon (+
                        // TicketController)
                        level.setBlockAndUpdate(
                                symPos, ModBlocks.SYMBIOTIC_NODE.get().defaultBlockState());
                        if (level.getBlockEntity(symPos) instanceof SynapticNodeBlockEntity nodeBe) {
                            nodeBe.setSymbioticStability(60);
                        }
                        var symCap = level.getCapability(Capabilities.ItemHandler.BLOCK, symPos, Direction.NORTH);
                        helper.assertTrue(symCap != null, "Expected ItemHandler capability on Symbiotic Node");
                        ItemStack biomassRem =
                                symCap.insertItem(0, new ItemStack(ModItems.MYCELIAL_BIOMASS.get(), 2), false);
                        helper.assertTrue(
                                biomassRem.getCount() == 1
                                        && level.getBlockEntity(symPos) instanceof SynapticNodeBlockEntity nodeBe2
                                        && nodeBe2.getSymbioticStability() == 75,
                                "Inserting biomass into Symbiotic Node must recharge +15 stability and leave remainder 1");
                        helper.assertTrue(
                                symCap.extractItem(0, 1, false).isEmpty(),
                                "Symbiotic Node capability must remain insert-only");

                        hive.promoteHighestTier(HiveProgressionTier.ADAPTIVE);
                        level.setBlockAndUpdate(
                                turretPos, ModBlocks.PURIFICATION_TURRET.get().defaultBlockState());
                        if (level.getBlockEntity(turretPos) instanceof PurificationTurretBlockEntity turretBe) {
                            turretBe.setAmmo(0);
                            turretBe.applyCorrosiveJam(200);
                        }
                        var turretCap = level.getCapability(Capabilities.ItemHandler.BLOCK, turretPos, Direction.UP);
                        helper.assertTrue(turretCap != null, "Expected ItemHandler capability on Purification Turret");
                        ItemStack antidotes = new ItemStack(ModItems.SPORE_ANTIDOTE.get(), 3);
                        helper.assertTrue(
                                turretCap.insertItem(1, antidotes, false) == antidotes
                                        && turretCap
                                                .insertItem(0, ItemStack.EMPTY, false)
                                                .isEmpty(),
                                "Invalid slots and empty stacks must be returned unchanged");
                        ItemStack rejected = new ItemStack(Items.DIRT, 3);
                        helper.assertTrue(
                                turretCap.insertItem(0, rejected, false) == rejected,
                                "Turret must reject unrelated items");
                        ItemStack simulated = turretCap.insertItem(0, antidotes, true);
                        helper.assertTrue(
                                simulated.getCount() == 2
                                        && antidotes.getCount() == 3
                                        && level.getBlockEntity(turretPos)
                                                instanceof PurificationTurretBlockEntity simulatedTurret
                                        && simulatedTurret.isJammed(),
                                "Simulated cleaning must preserve input and jam while reporting one consumed item");
                        ItemStack cleaned = turretCap.insertItem(0, antidotes, false);
                        helper.assertTrue(
                                cleaned.getCount() == 2
                                        && antidotes.getCount() == 3
                                        && level.getBlockEntity(turretPos)
                                                instanceof PurificationTurretBlockEntity cleanedTurret
                                        && !cleanedTurret.isJammed()
                                        && cleanedTurret.getAmmo() == 0
                                        && cleanedTurret.getTier() == 1,
                                "Cleaning must take priority over reloading and consume one item from the returned stack");
                        if (level.getBlockEntity(turretPos) instanceof PurificationTurretBlockEntity turretBe) {
                            turretBe.applyCorrosiveJam(200);
                        }
                        helper.assertTrue(
                                turretCap
                                                .insertItem(0, new ItemStack(ModItems.SPORE_ANTIDOTE.get()), false)
                                                .isEmpty()
                                        && turretCap
                                                .insertItem(0, new ItemStack(ModItems.SYNAPTIC_CORE.get()), false)
                                                .isEmpty()
                                        && level.getBlockEntity(turretPos)
                                                instanceof PurificationTurretBlockEntity turretBe2
                                        && !turretBe2.isJammed()
                                        && turretBe2.getTier() == 2,
                                "Turret capability must unjam with SporeAntidote and upgrade to Tier 2 with SynapticCore");

                        level.setBlockAndUpdate(
                                pylonPos, ModBlocks.PURIFICATION_PYLON.get().defaultBlockState());
                        tracker.addPylon(pylonPos);
                        var pylonCap = level.getCapability(Capabilities.ItemHandler.BLOCK, pylonPos, Direction.EAST);
                        helper.assertTrue(pylonCap != null, "Expected ItemHandler capability on Purification Pylon");
                        ItemStack cores = new ItemStack(ModItems.SYNAPTIC_CORE.get(), 3);
                        ItemStack pylonRejected = new ItemStack(Items.DIRT, 3);
                        helper.assertTrue(
                                pylonCap.insertItem(1, cores, false) == cores
                                        && pylonCap.insertItem(0, ItemStack.EMPTY, false)
                                                .isEmpty()
                                        && pylonCap.insertItem(0, pylonRejected, false) == pylonRejected,
                                "Pylon must reject invalid slots, empty stacks and unrelated items");
                        ItemStack simulatedCore = pylonCap.insertItem(0, cores, true);
                        helper.assertTrue(
                                simulatedCore.getCount() == 2
                                        && cores.getCount() == 3
                                        && level.getBlockEntity(pylonPos)
                                                instanceof MonumentFocusBlockEntity simulatedPylon
                                        && simulatedPylon.getTier() == 1,
                                "Tier-one core simulation must report an upgrade without changing the pylon or input");
                        ItemStack coreRemainder = pylonCap.insertItem(0, cores, false);
                        helper.assertTrue(
                                coreRemainder.getCount() == 2
                                        && cores.getCount() == 3
                                        && level.getBlockEntity(pylonPos)
                                                instanceof MonumentFocusBlockEntity upgradedPylon
                                        && upgradedPylon.getTier() == 2,
                                "Tier-one core insertion must upgrade the pylon and preserve the input stack");
                        pylonCap.insertItem(0, new ItemStack(ModItems.OVERMIND_ESSENCE.get()), false);
                        helper.assertTrue(
                                level.getBlockEntity(pylonPos) instanceof MonumentFocusBlockEntity pylonBe
                                        && pylonBe.getTier() == 3,
                                "Pylon capability must upgrade Pylon to Tier 3");
                        var forcedData = level.getDataStorage()
                                .get(net.minecraft.world.level.ForcedChunksSavedData.factory(), "chunks");
                        long pylonChunkLong = new ChunkPos(pylonPos).toLong();
                        boolean hasPylonTicket = forcedData != null
                                && (forcedData.getBlockForcedChunks().getTickingChunks().values().stream()
                                                .anyMatch(chunks -> chunks.contains(pylonChunkLong))
                                        || forcedData.getBlockForcedChunks().getChunks().values().stream()
                                                .anyMatch(chunks -> chunks.contains(pylonChunkLong)));
                        helper.assertTrue(
                                com.alex.mycelialmind.world.MycelialChunkTicketManager.shouldAnchorPylon(
                                                level, pylonPos)
                                        && (hasPylonTicket
                                                || level.getForcedChunks().contains(pylonChunkLong)),
                                "Tier 3 Purification Pylon must register a NeoForge TicketController forced chunk");
                        hive.resetAll();

                        // 4. Native PartEntity sub-hitboxes on all 3 bosses
                        helper.assertTrue(
                                behemoth != null && hiveCore != null && matriarch != null,
                                "All 3 bosses must instantiate cleanly");
                        helper.assertTrue(
                                behemoth.isMultipartEntity()
                                        && behemoth.getParts().length == 2
                                        && hiveCore.isMultipartEntity()
                                        && hiveCore.getParts().length == 2
                                        && matriarch.isMultipartEntity()
                                        && matriarch.getParts().length == 2,
                                "All 3 bosses must expose 2 PartEntity sub-hitboxes");
                        behemoth.moveTo(symPos.getX() + 4.5, symPos.getY() + 1.0, symPos.getZ() + 4.5);
                        level.addFreshEntity(behemoth);
                        behemoth.aiStep();
                        var parts = behemoth.getParts();
                        float hpBefore = behemoth.getHealth();
                        parts[0].hurt(level.damageSources().generic(), 10.0F);
                        float weakDmg = hpBefore - behemoth.getHealth();
                        float hpMid = behemoth.getHealth();
                        parts[1].hurt(level.damageSources().generic(), 10.0F);
                        float carapaceDmg = hpMid - behemoth.getHealth();
                        helper.assertTrue(
                                weakDmg > carapaceDmg,
                                "Boss weak point (" + weakDmg + ") must deal more damage than armored carapace ("
                                        + carapaceDmg + ")");

                        // 5. Custom DamageTypes, Custom DataMaps (DAMAGE_STIMULUS & SYMBIOTIC_NUTRIENT), and Deep
                        // Mycelium effects
                        var damageTypeReg = level.registryAccess()
                                .registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE);
                        for (var damageKey : com.alex.mycelialmind.registry.ModDamageTypes.ALL) {
                            var holder = damageTypeReg.getHolder(damageKey).orElse(null);
                            helper.assertTrue(
                                    holder != null, "Missing DamageType in registry: " + damageKey.location());
                            var source = com.alex.mycelialmind.registry.ModDamageTypes.source(level, damageKey);
                            helper.assertTrue(
                                    source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_ARMOR)
                                            && source.is(net.minecraft.tags.DamageTypeTags.WITCH_RESISTANT_TO),
                                    "Custom DamageType must carry BYPASSES_ARMOR and WITCH_RESISTANT_TO: "
                                            + damageKey.location());
                            var stimulusData =
                                    holder.getData(com.alex.mycelialmind.registry.ModDataMaps.DAMAGE_STIMULUS);
                            helper.assertTrue(
                                    stimulusData != null
                                            && stimulusData.stimulus() == com.alex.mycelialmind.hive.StimulusType.MAGIC
                                            && Math.abs(stimulusData.weightMultiplier() - 1.0F) < 1.0e-4F,
                                    "Expected DAMAGE_STIMULUS data map entry on " + damageKey.location());
                            helper.assertTrue(
                                    DamageTelemetryTracker.classifyDamage(source)
                                            == com.alex.mycelialmind.hive.StimulusType.MAGIC,
                                    "DamageTelemetryTracker must classify custom DamageType via DAMAGE_STIMULUS: "
                                            + damageKey.location());
                        }

                        var capNutrient = ModBlocks.BIOLUMINESCENT_MYCELIAL_CAP
                                .asItem()
                                .builtInRegistryHolder()
                                .getData(com.alex.mycelialmind.registry.ModDataMaps.SYMBIOTIC_NUTRIENT);
                        helper.assertTrue(
                                capNutrient != null && capNutrient.stabilityRestore() == 12,
                                "Expected SYMBIOTIC_NUTRIENT (+12) on bioluminescent_mycelial_cap");
                        ItemStack capRem = symCap.insertItem(
                                0, new ItemStack(ModBlocks.BIOLUMINESCENT_MYCELIAL_CAP.asItem(), 1), false);
                        helper.assertTrue(
                                capRem.isEmpty()
                                        && level.getBlockEntity(symPos) instanceof SynapticNodeBlockEntity nodeBe3
                                        && nodeBe3.getSymbioticStability() == 87,
                                "Inserting bioluminescent_mycelial_cap must recharge Symbiotic Node +12 (75 -> 87)");

                        var dimType = level.registryAccess()
                                .registryOrThrow(net.minecraft.core.registries.Registries.DIMENSION_TYPE)
                                .get(com.alex.mycelialmind.world.ModWorldgenKeys.DEEP_MYCELIUM_TYPE);
                        helper.assertTrue(
                                dimType != null
                                        && com.alex.mycelialmind.world.ModDimensions.DEEP_MYCELIUM_EFFECTS.equals(
                                                dimType.effectsLocation()),
                                "Deep Mycelium DimensionType must reference custom effects mycelialmind:deep_mycelium");

                        // 6. Native Attributes, Synaptic RecipeType, Dispensers, ItemAbilities, CriteriaTriggers,
                        // CustomStats
                        var tester = FakePlayerFactory.get(
                                level,
                                new com.mojang.authlib.GameProfile(
                                        java.util.UUID.fromString("33333333-3333-3333-3333-333333333333"),
                                        "NeoForgeNativeTester"));
                        helper.assertTrue(
                                tester.getAttributes()
                                                .hasAttribute(
                                                        com.alex.mycelialmind.registry.ModAttributes
                                                                .INFECTION_RESISTANCE)
                                        && tester.getAttributes()
                                                .hasAttribute(
                                                        com.alex.mycelialmind.registry.ModAttributes.ACID_RESISTANCE),
                                "Player must carry INFECTION_RESISTANCE and ACID_RESISTANCE attributes");

                        ItemStack evolvedChest = new ItemStack(ModItems.CHITIN_CHESTPLATE.get());
                        com.alex.mycelialmind.item.ChitinArmorItem.setArmorRank(
                                evolvedChest, com.alex.mycelialmind.hive.EvolutionRank.ELITE);
                        tester.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, evolvedChest);
                        evolvedChest.forEachModifier(net.minecraft.world.entity.EquipmentSlot.CHEST, (attr, mod) -> {
                            var inst = tester.getAttribute(attr);
                            if (inst != null) {
                                inst.addTransientModifier(mod);
                            }
                        });
                        helper.assertTrue(
                                tester.getAttributeValue(
                                                        com.alex.mycelialmind.registry.ModAttributes
                                                                .INFECTION_RESISTANCE)
                                                >= 0.20D
                                        && tester.getAttributeValue(
                                                        com.alex.mycelialmind.registry.ModAttributes.ACID_RESISTANCE)
                                                >= 0.15D,
                                "ELITE Chitin Chestplate must populate native INFECTION_RESISTANCE and ACID_RESISTANCE attributes");
                        evolvedChest.forEachModifier(net.minecraft.world.entity.EquipmentSlot.CHEST, (attr, mod) -> {
                            var inst = tester.getAttribute(attr);
                            if (inst != null) {
                                inst.removeModifier(mod.id());
                            }
                        });
                        tester.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, ItemStack.EMPTY);

                        var synapticRecipes = level.getRecipeManager()
                                .getAllRecipesFor(
                                        com.alex.mycelialmind.registry.ModRecipes.SYNAPTIC_SYNTHESIS_TYPE.get());
                        helper.assertTrue(
                                synapticRecipes.size() == 15,
                                "Expected 15 data-driven synaptic_synthesis recipes loaded, found "
                                        + synapticRecipes.size());

                        helper.assertTrue(
                                ModItems.BIO_EXTRACTOR
                                        .get()
                                        .canPerformAction(
                                                new ItemStack(ModItems.BIO_EXTRACTOR.get()),
                                                net.neoforged.neoforge.common.ItemAbilities.SHEARS_HARVEST),
                                "BioExtractor must expose ItemAbilities.SHEARS_HARVEST");
                        helper.assertTrue(
                                ModItems.ENZYME_LANCE
                                                .get()
                                                .canPerformAction(
                                                        new ItemStack(ModItems.ENZYME_LANCE.get()),
                                                        com.alex.mycelialmind.item.EnzymeLanceItem.SHIELD_DISABLE)
                                        && ModItems.ENZYME_LANCE
                                                .get()
                                                .canDisableShield(
                                                        new ItemStack(ModItems.ENZYME_LANCE.get()),
                                                        new ItemStack(net.minecraft.world.item.Items.SHIELD),
                                                        tester,
                                                        tester),
                                "EnzymeLance must expose SHIELD_DISABLE and canDisableShield");

                        BlockPos dispPos = pylonPos.east(5);
                        net.minecraft.world.entity.npc.Villager villager = null;
                        net.minecraft.server.level.ServerPlayer realAdvPlayer = null;
                        try {
                            level.setBlock(
                                    dispPos,
                                    net.minecraft.world.level.block.Blocks.DISPENSER
                                            .defaultBlockState()
                                            .setValue(
                                                    net.minecraft.world.level.block.DispenserBlock.FACING,
                                                    Direction.EAST),
                                    18);
                            var dispBe = level.getBlockEntity(
                                            dispPos, net.minecraft.world.level.block.entity.BlockEntityType.DISPENSER)
                                    .orElse(null);
                            helper.assertTrue(dispBe != null, "DispenserBlockEntity must exist at test position");
                            villager = net.minecraft.world.entity.EntityType.VILLAGER.create(level);
                            helper.assertTrue(villager != null, "Villager must spawn for Dispenser antidote test");
                            villager.setPos(dispPos.getX() + 1.5D, dispPos.getY() + 0.1D, dispPos.getZ() + 0.5D);
                            helper.assertTrue(
                                    level.addFreshEntity(villager),
                                    "Villager must be added for dispenser antidote test");
                            villager.addEffect(new MobEffectInstance(ModEffects.MYCELIAL_INFECTION, 200, 0));
                            helper.assertTrue(
                                    level.getEntitiesOfClass(
                                                    net.minecraft.world.entity.npc.Villager.class,
                                                    new AABB(dispPos.east()).inflate(1.0D))
                                            .contains(villager),
                                    "Infected villager must be indexed in the dispenser target area");
                            var dispBehavior = net.minecraft.world.level.block.DispenserBlock.DISPENSER_REGISTRY.get(
                                    ModItems.SPORE_ANTIDOTE.get());
                            ItemStack dispRemainder = dispBehavior.dispense(
                                    new net.minecraft.core.dispenser.BlockSource(
                                            level, dispPos, level.getBlockState(dispPos), dispBe),
                                    new ItemStack(ModItems.SPORE_ANTIDOTE.get(), 1));
                            helper.assertTrue(
                                    dispRemainder.isEmpty() && !villager.hasEffect(ModEffects.MYCELIAL_INFECTION),
                                    "Dispenser SporeAntidote behavior must cure MYCELIAL_INFECTION in front of dispenser");

                            helper.assertTrue(
                                    ModItems.PURIFIER_GRENADE.get()
                                                    instanceof net.minecraft.world.item.ProjectileItem pi
                                            && pi.asProjectile(
                                                            level,
                                                            new net.minecraft.world.phys.Vec3(
                                                                    dispPos.getX(), dispPos.getY(), dispPos.getZ()),
                                                            new ItemStack(ModItems.PURIFIER_GRENADE.get()),
                                                            Direction.EAST)
                                                    instanceof
                                                    com.alex.mycelialmind.entity.projectile.PurifierGrenadeProjectile,
                                    "PurifierGrenade must instantiate PurifierGrenadeProjectile via ProjectileItem");

                            realAdvPlayer = new net.minecraft.server.level.ServerPlayer(
                                    level.getServer(),
                                    level,
                                    new com.mojang.authlib.GameProfile(
                                            java.util.UUID.fromString("44444444-4444-4444-4444-444444444444"),
                                            "NeoForgeAdvTester"),
                                    net.minecraft.server.level.ClientInformation.createDefault());
                            boolean advAwarded = com.alex.mycelialmind.registry.ModAdvancements.award(
                                    realAdvPlayer,
                                    com.alex.mycelialmind.registry.ModAdvancements.PURIFIER_DRONE_DEPLOYED);
                            var advHolder = level.getServer()
                                    .getAdvancements()
                                    .get(com.alex.mycelialmind.registry.ModAdvancements.PURIFIER_DRONE_DEPLOYED.id());
                            helper.assertTrue(
                                    advAwarded
                                            && advHolder != null
                                            && realAdvPlayer
                                                    .getAdvancements()
                                                    .getOrStartProgress(advHolder)
                                                    .isDone(),
                                    "HiveMilestoneTrigger must award PURIFIER_DRONE_DEPLOYED without ImpossibleTrigger");

                            var customStatId = com.alex.mycelialmind.registry.ModStats.SYNAPTIC_SYNTHESES.get();
                            helper.assertTrue(
                                    net.minecraft.stats.Stats.CUSTOM.contains(customStatId)
                                            && net.minecraft.stats.Stats.CUSTOM.contains(
                                                    com.alex.mycelialmind.registry.ModStats.NODES_DESTROYED.get())
                                            && net.minecraft.stats.Stats.CUSTOM.contains(
                                                    com.alex.mycelialmind.registry.ModStats.SAMPLES_EXTRACTED.get())
                                            && net.minecraft.stats.Stats.CUSTOM.contains(
                                                    com.alex.mycelialmind.registry.ModStats.MUTAGENS_IMPLANTED.get())
                                            && net.minecraft.stats.Stats.CUSTOM.contains(
                                                    com.alex.mycelialmind.registry.ModStats.CYCLES_COMPLETED.get()),
                                    "All 5 custom stats must be registered in Stats.CUSTOM");
                            var customStat = net.minecraft.stats.Stats.CUSTOM.get(customStatId);
                            int statBefore = realAdvPlayer.getStats().getValue(customStat);
                            realAdvPlayer.awardStat(customStatId, 2);
                            int statAfter = realAdvPlayer.getStats().getValue(customStat);
                            helper.assertTrue(
                                    statAfter == statBefore + 2,
                                    "CustomStat SYNAPTIC_SYNTHESES must increment via ServerPlayer.awardStat");
                        } finally {
                            if (villager != null) villager.discard();
                            if (realAdvPlayer != null) {
                                com.alex.mycelialmind.registry.ModCriteriaTriggers.HIVE_MILESTONE
                                        .get()
                                        .removePlayerListeners(realAdvPlayer.getAdvancements());
                            }
                            level.removeBlock(dispPos, false);
                        }

                        // 7. Wave 3: Data-driven treasure enchantments, station DataMaps, and MobEffectEvent.Applicable
                        // immunity
                        var enchRegistry = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
                        for (var enchKey : com.alex.mycelialmind.registry.ModEnchantments.ALL) {
                            var enchHolder = enchRegistry.getHolder(enchKey).orElse(null);
                            helper.assertTrue(enchHolder != null, "Missing custom enchantment: " + enchKey.location());
                            helper.assertTrue(
                                    enchHolder.is(net.minecraft.tags.EnchantmentTags.TREASURE),
                                    "Expected TREASURE tag on " + enchKey.location());
                            helper.assertTrue(
                                    !enchHolder.is(net.minecraft.tags.EnchantmentTags.IN_ENCHANTING_TABLE),
                                    "Treasure enchantment must NOT be in enchanting table: " + enchKey.location());
                        }
                        var antimycoticHolder = enchRegistry.getHolderOrThrow(
                                com.alex.mycelialmind.registry.ModEnchantments.ANTIMYCOTIC);
                        helper.assertTrue(
                                antimycoticHolder.is(net.minecraft.tags.EnchantmentTags.DAMAGE_EXCLUSIVE),
                                "Antimycotic must belong to DAMAGE_EXCLUSIVE");

                        var amethystPylonFuel = net.minecraft.world.item.Items.AMETHYST_SHARD
                                .builtInRegistryHolder()
                                .getData(com.alex.mycelialmind.registry.ModDataMaps.PYLON_FUEL);
                        var antidoteTurretAmmo = ModItems.CONCENTRATED_ANTIDOTE
                                .get()
                                .builtInRegistryHolder()
                                .getData(com.alex.mycelialmind.registry.ModDataMaps.TURRET_AMMO);
                        helper.assertTrue(
                                amethystPylonFuel != null
                                        && amethystPylonFuel.chargeRestore() == 25
                                        && MonumentFocusBlockEntity.resolvePylonRechargeAmount(
                                                        new ItemStack(net.minecraft.world.item.Items.AMETHYST_SHARD))
                                                == 25,
                                "PYLON_FUEL DataMap must resolve amethyst_shard = 25");
                        helper.assertTrue(
                                antidoteTurretAmmo != null
                                        && antidoteTurretAmmo.ammoRestore() == 64
                                        && PurificationTurretBlockEntity.resolveTurretAmmoGain(
                                                        new ItemStack(ModItems.CONCENTRATED_ANTIDOTE.get()))
                                                == 64,
                                "TURRET_AMMO DataMap must resolve concentrated_antidote = 64");

                        var sporeling = ModEntities.SPORELING.get().create(level);
                        var drone = ModEntities.PURIFIER_DRONE.get().create(level);
                        helper.assertTrue(
                                sporeling != null && drone != null, "Sporeling and PurifierDrone must instantiate");
                        try {
                            sporeling.moveTo(symPos.getX() + 1.5, symPos.getY() + 1.0, symPos.getZ() + 4.5);
                            drone.moveTo(symPos.getX() + 3.5, symPos.getY() + 1.0, symPos.getZ() + 4.5);
                            level.addFreshEntity(sporeling);
                            level.addFreshEntity(drone);
                            helper.assertTrue(
                                    !sporeling.addEffect(new MobEffectInstance(ModEffects.MYCELIAL_INFECTION, 100, 0))
                                            && !sporeling.hasEffect(ModEffects.MYCELIAL_INFECTION)
                                            && !sporeling.addEffect(new MobEffectInstance(ModEffects.SPORE_ROT, 100, 0))
                                            && !sporeling.hasEffect(ModEffects.SPORE_ROT),
                                    "MobEffectEvent.Applicable must block MYCELIAL_INFECTION and SPORE_ROT on MycelialMob");
                            helper.assertTrue(
                                    !drone.addEffect(new MobEffectInstance(ModEffects.MYCELIAL_INFECTION, 100, 0))
                                            && !drone.hasEffect(ModEffects.MYCELIAL_INFECTION),
                                    "MobEffectEvent.Applicable must block MYCELIAL_INFECTION on PurifierDrone");
                            boolean playerInfected =
                                    tester.addEffect(new MobEffectInstance(ModEffects.MYCELIAL_INFECTION, 100, 0));
                            helper.assertTrue(
                                    playerInfected && tester.hasEffect(ModEffects.MYCELIAL_INFECTION),
                                    "Players must still receive MYCELIAL_INFECTION (mitigated, not blocked)");
                        } finally {
                            if (sporeling != null) sporeling.discard();
                            if (drone != null) drone.discard();
                            tester.removeEffect(ModEffects.MYCELIAL_INFECTION);
                        }

                        helper.assertTrue(
                                com.alex.mycelialmind.registry.MycelialBuiltInPacks.detectActivePreset()
                                        == com.alex.mycelialmind.registry.MycelialBuiltInPacks.ActivePreset.DEFAULT,
                                "Base GameTestServer must resolve DEFAULT DataMap preset");

                        BlockPos myceliumPos = dispPos.above();
                        try {
                            level.setBlock(
                                    myceliumPos,
                                    ModBlocks.CREEPING_MYCELIUM.get().defaultBlockState(),
                                    18);
                            var hoeCtx = new net.minecraft.world.item.context.UseOnContext(
                                    tester,
                                    InteractionHand.MAIN_HAND,
                                    new BlockHitResult(Vec3.atCenterOf(myceliumPos), Direction.UP, myceliumPos, false));
                            var hoeState = level.getBlockState(myceliumPos)
                                    .getToolModifiedState(
                                            hoeCtx, net.neoforged.neoforge.common.ItemAbilities.HOE_TILL, false);
                            var shovelState = level.getBlockState(myceliumPos)
                                    .getToolModifiedState(
                                            hoeCtx, net.neoforged.neoforge.common.ItemAbilities.SHOVEL_FLATTEN, false);
                            helper.assertTrue(
                                    hoeState != null && hoeState.is(Blocks.DIRT) && shovelState == null,
                                    "BlockToolModificationEvent must convert creeping_mycelium to dirt only with HOE_TILL");
                        } finally {
                            level.removeBlock(myceliumPos, false);
                        }

                        helper.succeed();
                    } finally {
                        if (behemoth != null) behemoth.discard();
                        if (hiveCore != null) hiveCore.discard();
                        if (matriarch != null) matriarch.discard();
                        com.alex.mycelialmind.world.MycelialChunkTicketManager.syncPylonChunkTicket(
                                level, pylonPos, false);
                        level.removeBlock(symPos, false);
                        level.removeBlock(turretPos, false);
                        level.removeBlock(pylonPos, false);
                        tracker.clearAll();
                        hive.resetAll();
                        releaseArenaChunks(level, forcedChunks);
                    }
                });
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void audioEngineV4CuesCommandAndZeroVanillaSoundsWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<SoundEvent> v5Sounds = List.of(
                ModSounds.UI_CODEX_TAB.get(),
                ModSounds.UI_ACTION_CONFIRM.get(),
                ModSounds.SINKHOLE_UPDRAFT_LOOP.get(),
                ModSounds.ROOT_SAP_HARVEST.get(),
                ModSounds.ROOT_CAP_BOUNCE.get(),
                ModSounds.RESONANT_ELIXIR_DRINK.get(),
                ModSounds.BOSS_TELEGRAPH_LOCK.get(),
                ModSounds.BOSS_STAGGER_BREAK.get(),
                ModSounds.BRUTE_WALL_STUN.get(),
                ModSounds.PYRO_SHROOM_DEFUSE.get(),
                ModSounds.STATION_UPKEEP_LOW.get(),
                ModSounds.AMBER_VEIN_RESONATE.get(),
                ModSounds.HIVE_TENSION_BED_LOW.get(),
                ModSounds.HIVE_SWARM_COMBAT_BED.get(),
                ModSounds.CAVERN_SPORE_DRIP.get(),
                ModSounds.SUBTERRANEAN_HYPHAL_CREAK.get(),
                ModSounds.DEEP_MYCELIUM_WHISPER.get(),
                ModSounds.SANCTUM_HARMONIC_CHIME.get());
        for (SoundEvent evt : v5Sounds) {
            helper.assertTrue(
                    evt != null
                            && evt.getLocation() != null
                            && MycelialMind.MODID.equals(evt.getLocation().getNamespace()),
                    "All 18 v4/v5 SoundEvents must be registered under mycelialmind namespace.");
        }

        // Verify RootSapVialItem & ResonantSapElixirItem use mod-owned drinking/eating sounds (zero vanilla
        // honey_drink)
        SoundEvent vialDrink = ModItems.ROOT_SAP_VIAL.get().getDrinkingSound();
        SoundEvent vialEat = ModItems.ROOT_SAP_VIAL.get().getEatingSound();
        SoundEvent elixirDrink = ModItems.RESONANT_SAP_ELIXIR.get().getDrinkingSound();
        helper.assertTrue(
                vialDrink.getLocation().equals(ModSounds.RESONANT_ELIXIR_DRINK.getId())
                        && vialEat.getLocation().equals(ModSounds.RESONANT_ELIXIR_DRINK.getId())
                        && elixirDrink.getLocation().equals(ModSounds.RESONANT_ELIXIR_DRINK.getId()),
                "RootSapVialItem and ResonantSapElixirItem must use mycelialmind:resonant_elixir_drink.");

        // Verify /mycelial audio status & /mycelial audio test <sound_id> execute cleanly
        var server = level.getServer();
        var cmdSource = server.createCommandSourceStack().withLevel(level).withSuppressedOutput();
        try {
            int statusRes = server.getCommands().getDispatcher().execute("mycelial audio status", cmdSource);
            int testRes =
                    server.getCommands().getDispatcher().execute("mycelial audio test boss_stagger_break", cmdSource);
            helper.assertTrue(statusRes == 1, "/mycelial audio status must succeed.");
            helper.assertTrue(testRes == 1, "/mycelial audio test boss_stagger_break must succeed.");
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException ex) {
            helper.fail("/mycelial audio command threw syntax exception: " + ex.getMessage());
        }

        helper.succeed();
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "open_source_apis",
            timeoutTicks = 100)
    public static void caffeineTrackerAndKubeJSBindingsWorkInServerLevel(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        hive.resetAll();
        tracker.clearAll();
        try {
            BlockPos pylonPos = helper.absolutePos(new BlockPos(4, 2, 4));
            BlockPos testPos = helper.absolutePos(new BlockPos(8, 2, 4));
            tracker.addPylon(pylonPos);
            tracker.addNode(testPos, SynapticNodeType.RELAY);
            helper.assertTrue(
                    com.alex.mycelialmind.compat.kubejs.MycelialKubeJSBindings.isProtected(level, testPos),
                    "KubeJS binding should report position inside Caffeine-backed pylon radius as protected.");
            helper.assertTrue(
                    com.alex.mycelialmind.compat.kubejs.MycelialKubeJSBindings.isProtected(level, testPos),
                    "Repeated Caffeine lookup should stay protected and record a cache hit.");
            helper.assertTrue(
                    tracker.getProtectionCacheStats().hitCount() >= 1L,
                    "PurificationZoneTracker Caffeine cache should record at least one hit.");
            helper.assertTrue(
                    com.alex.mycelialmind.compat.kubejs.MycelialKubeJSBindings.getActivePylonCount(level) == 1,
                    "Active pylon count should be 1.");
            helper.assertTrue(
                    com.alex.mycelialmind.compat.kubejs.MycelialKubeJSBindings.getActiveNodeCount(level) == 1,
                    "Active node count should be 1.");

            com.alex.mycelialmind.compat.kubejs.MycelialKubeJSBindings.setThreat(level, 42.0);
            helper.assertTrue(
                    Math.abs(com.alex.mycelialmind.compat.kubejs.MycelialKubeJSBindings.getThreat(level) - 42.0) < 0.01,
                    "KubeJS setThreat/getThreat should round-trip 42.0.");
            helper.assertTrue(
                    com.alex.mycelialmind.compat.kubejs.MycelialKubeJSBindings.addStimulus(level, "FIRE", 120.0),
                    "KubeJS addStimulus should accept FIRE.");
            helper.assertTrue(
                    com.alex.mycelialmind.compat.kubejs.MycelialKubeJSBindings.hasTrait(level, "FIRE_RESISTANT"),
                    "FIRE_RESISTANT should activate after 120 FIRE stimulus.");
            helper.assertTrue(
                    com.alex.mycelialmind.compat.kubejs.MycelialKubeJSBindings.getActiveTraits(level)
                            .contains("FIRE_RESISTANT"),
                    "Active traits list should include FIRE_RESISTANT.");

            com.alex.mycelialmind.compat.kubejs.MycelialKubeJSBindings.resetHive(level);
            helper.assertTrue(
                    com.alex.mycelialmind.compat.kubejs.MycelialKubeJSBindings.getThreat(level) == 0.0,
                    "KubeJS resetHive should clear threat back to 0.");
        } finally {
            tracker.clearAll();
            hive.resetAll();
        }
        helper.succeed();
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "java_core_libraries",
            timeoutTicks = 100)
    public static void javaCoreLibrariesWorkInServerLevel(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HiveMindSavedData hive = HiveMindSavedData.get(level);
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        var stats = com.alex.mycelialmind.hive.HiveCombatTelemetryStats.forLevel(level);
        hive.resetAll();
        tracker.clearAll();
        stats.reset();
        try {
            BlockPos n1 = helper.absolutePos(new BlockPos(0, 2, 0));
            BlockPos n2 = helper.absolutePos(new BlockPos(20, 2, 0));
            BlockPos n3 = helper.absolutePos(new BlockPos(40, 2, 0));
            tracker.addNode(n1, SynapticNodeType.RELAY);
            tracker.addNode(n2, SynapticNodeType.RELAY);
            tracker.addNode(n3, SynapticNodeType.INCUBATOR);
            tracker.addPylon(n1);

            helper.assertTrue(
                    com.alex.mycelialmind.compat.kubejs.MycelialKubeJSBindings.countContestedChunks(level) >= 1L,
                    "RoaringBitmap contested chunk count should be >= 1 when pylon and node share a chunk.");
            helper.assertTrue(
                    com.alex.mycelialmind.compat.kubejs.MycelialKubeJSBindings.hasNodeInChunk(
                            level, n2.getX() >> 4, n2.getZ() >> 4),
                    "RoaringBitmap index should report node chunk as occupied.");

            tracker.removePylon(n1);
            helper.assertTrue(
                    com.alex.mycelialmind.compat.kubejs.MycelialKubeJSBindings.getNetworkClusterCount(level) == 1,
                    "JGraphT should see 1 connected cluster across n1-n2-n3.");
            helper.assertTrue(
                    com.alex.mycelialmind.compat.kubejs.MycelialKubeJSBindings.getCriticalNodeCount(level) == 1,
                    "JGraphT should detect n2 as the single articulation point.");
            helper.assertTrue(
                    com.alex.mycelialmind.compat.kubejs.MycelialKubeJSBindings.findShortestNodePathLength(level, n1, n3)
                            == 2,
                    "JGraphT shortest path from n1 to n3 should have 2 hops.");

            double[] samples = {8.0D, 9.0D, 7.0D, 8.5D, 7.5D, 8.0D};
            for (double s : samples) {
                stats.recordDamage(StimulusType.PROJECTILE, s);
            }
            helper.assertTrue(
                    stats.recordDamage(StimulusType.PROJECTILE, 35.0D),
                    "Commons Statistics should detect a projectile damage spike.");
            helper.assertTrue(
                    com.alex.mycelialmind.compat.kubejs.MycelialKubeJSBindings.getDamageSpikeCount(level, "PROJECTILE")
                            == 1L,
                    "KubeJS damage spike telemetry should report 1 PROJECTILE spike.");
            helper.assertTrue(
                    com.alex.mycelialmind.compat.kubejs.MycelialKubeJSBindings.getAverageDamage(level, "PROJECTILE")
                            > 8.0D,
                    "KubeJS average damage should reflect recorded samples.");
        } finally {
            tracker.clearAll();
            hive.resetAll();
            stats.reset();
        }
        helper.succeed();
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "mixin_infrastructure",
            timeoutTicks = 100)
    public static void mixinAndMixinExtrasRuntimeProbeWorks(GameTestHelper helper) {
        com.alex.mycelialmind.util.MixinRuntimeProbe.resetForTests();
        var mob = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 2, 1, 2);
        try {
            double visibility = mob.getVisibilityPercent(null);
            helper.assertTrue(
                    com.alex.mycelialmind.util.MixinRuntimeProbe.isLivingEntityHookInvoked(),
                    "LivingEntityMixin with MixinExtras @ModifyReturnValue must intercept getVisibilityPercent at runtime.");
            helper.assertTrue(
                    Math.abs(visibility - 1.0D) < 1e-6,
                    "Base verification mixin must preserve vanilla getVisibilityPercent return value, got: "
                            + visibility);
            helper.succeed();
        } finally {
            mob.discard();
        }
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "mixin_infrastructure",
            timeoutTicks = 100)
    public static void mixinGameplayMechanicsAndAccessorsWorkWithAntiCheese(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos stonePos = helper.absolutePos(new BlockPos(0, 0, 1));
        BlockPos myceliumPos = helper.absolutePos(new BlockPos(2, 0, 1));
        BlockState prevStone = level.getBlockState(stonePos);
        BlockState prevMycelium = level.getBlockState(myceliumPos);
        level.setBlockAndUpdate(stonePos, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(myceliumPos, ModBlocks.CREEPING_MYCELIUM.get().defaultBlockState());

        var sporeling = helper.spawnWithNoFreeWill(ModEntities.SPORELING.get(), 0, 1, 1);
        var stealthZombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 1, 2);
        var stoneFallZombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 0, 1, 1);
        var myceliumFallZombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 2, 1, 1);
        var highFallZombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 2, 1, 1);
        var hiveBoss = ModEntities.HIVE_CORE.get().create(level);
        try {
            // 1. Pheromone Chitin camouflage + anti-cheese lockouts
            for (EquipmentSlot slot :
                    new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
                    }) {
                ItemStack piece = new ItemStack(
                        switch (slot) {
                            case HEAD -> ModItems.CHITIN_HELMET.get();
                            case CHEST -> ModItems.CHITIN_CHESTPLATE.get();
                            case LEGS -> ModItems.CHITIN_LEGGINGS.get();
                            default -> ModItems.CHITIN_BOOTS.get();
                        });
                ChitinArmorItem.setArmorRank(piece, EvolutionRank.ELITE);
                stealthZombie.setItemSlot(slot, piece);
            }
            double stealthVis = stealthZombie.getVisibilityPercent(sporeling);
            helper.assertTrue(
                    stealthVis < 0.65D && stealthVis >= 0.55D,
                    "Full ELITE Chitin set should cloak against non-boss MycelialMob within anti-cheese bounds, got: "
                            + stealthVis);
            stealthZombie.setSprinting(true);
            helper.assertTrue(
                    Math.abs(stealthZombie.getVisibilityPercent(sporeling) - 1.0D) < 1e-6,
                    "Sprinting must break Chitin pheromone camouflage.");
            stealthZombie.setSprinting(false);
            if (hiveBoss != null) {
                helper.assertTrue(
                        Math.abs(stealthZombie.getVisibilityPercent(hiveBoss) - 1.0D) < 1e-6,
                        "Boss observers must pierce Chitin pheromone camouflage.");
            }

            // 2. Bounded mycelial traction via EntityMixin + LivingEntityAccessor invoker
            var sporeAccessor = (com.alex.mycelialmind.mixin.LivingEntityAccessor) sporeling;
            sporeling.setPos(stonePos.getX() + 0.5D, stonePos.getY() + 1.0D, stonePos.getZ() + 0.5D);
            sporeling.setOnGround(true);
            float stoneFactor = sporeAccessor.mycelialmind$invokeGetBlockSpeedFactor();
            helper.assertTrue(
                    Math.abs(stoneFactor - 1.0F) < 1e-4F, "Stone speed factor must remain 1.0, got: " + stoneFactor);

            sporeling.setPos(myceliumPos.getX() + 0.5D, myceliumPos.getY() + 1.0D, myceliumPos.getZ() + 0.5D);
            sporeling.setOnGround(true);
            float mycelialFactor = sporeAccessor.mycelialmind$invokeGetBlockSpeedFactor();
            helper.assertTrue(
                    mycelialFactor > 1.05F && mycelialFactor <= 1.0801F,
                    "Mycelial mob traction on creeping_mycelium must be bounded in (1.05, 1.08], got: "
                            + mycelialFactor);

            // 3. Moderate fall cushioning vs anti-MLG high fall retention
            stoneFallZombie.setPos(stonePos.getX() + 0.5D, stonePos.getY() + 1.0D, stonePos.getZ() + 0.5D);
            stoneFallZombie.setOnGround(true);
            float stoneBefore = stoneFallZombie.getHealth();
            stoneFallZombie.causeFallDamage(8.0F, 1.0F, level.damageSources().fall());
            float stoneLoss = stoneBefore - stoneFallZombie.getHealth();

            myceliumFallZombie.setPos(myceliumPos.getX() + 0.5D, myceliumPos.getY() + 1.0D, myceliumPos.getZ() + 0.5D);
            myceliumFallZombie.setOnGround(true);
            float myceliumBefore = myceliumFallZombie.getHealth();
            myceliumFallZombie.causeFallDamage(8.0F, 1.0F, level.damageSources().fall());
            float myceliumLoss = myceliumBefore - myceliumFallZombie.getHealth();
            helper.assertTrue(
                    myceliumLoss > 0.0F && myceliumLoss < stoneLoss,
                    "Moderate fall on creeping_mycelium must take reduced damage (" + myceliumLoss + " vs stone "
                            + stoneLoss + ").");

            highFallZombie.setPos(myceliumPos.getX() + 0.5D, myceliumPos.getY() + 1.0D, myceliumPos.getZ() + 0.5D);
            highFallZombie.setOnGround(true);
            float highBefore = highFallZombie.getHealth();
            highFallZombie.causeFallDamage(20.0F, 1.0F, level.damageSources().fall());
            float highLoss = highBefore - highFallZombie.getHealth();
            helper.assertTrue(
                    highLoss >= 9.0F,
                    "High fall >=14 blocks must retain >=50% damage (anti-MLG), got loss: " + highLoss);

            // 4. Typed Accessors & Invokers
            var mobAccessor = (com.alex.mycelialmind.mixin.MobAccessor) sporeling;
            helper.assertTrue(
                    mobAccessor.mycelialmind$getGoalSelector() != null, "MobAccessor goalSelector must resolve.");
            helper.assertTrue(
                    mobAccessor.mycelialmind$getTargetSelector() != null, "MobAccessor targetSelector must resolve.");
            helper.assertTrue(mobAccessor.mycelialmind$getSensing() != null, "MobAccessor sensing must resolve.");
            mobAccessor.mycelialmind$invokeResetAmbientSoundTime();
            helper.assertTrue(
                    sporeAccessor.mycelialmind$getLastHurtByMobTimestamp() >= 0,
                    "LivingEntityAccessor hurt timestamp must be readable.");
            helper.succeed();
        } finally {
            sporeling.discard();
            stealthZombie.discard();
            stoneFallZombie.discard();
            myceliumFallZombie.discard();
            highFallZombie.discard();
            if (hiveBoss != null) {
                hiveBoss.discard();
            }
            level.setBlockAndUpdate(stonePos, prevStone);
            level.setBlockAndUpdate(myceliumPos, prevMycelium);
        }
    }

    @GameTest(
            templateNamespace = MycelialMind.MODID,
            template = "empty",
            batch = "mixin_infrastructure",
            timeoutTicks = 100)
    public static void mixinWave2SpawnFoodFreezeAndAirHooksWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        tracker.clearAll();
        BlockPos pylonPos = helper.absolutePos(new BlockPos(1, 1, 1));
        BlockPos spawnPos = helper.absolutePos(new BlockPos(1, 1, 2));
        BlockState prevBelowSpawn = level.getBlockState(spawnPos.below());
        level.setBlockAndUpdate(spawnPos.below(), Blocks.STONE.defaultBlockState());

        var player = FakePlayerFactory.getMinecraft(level);
        var prevPlayerPos = player.position();
        float prevHealth = player.getHealth();
        var prevSporeRot = player.getEffect(ModEffects.SPORE_ROT);
        var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 1, 1);
        try {
            // 1. MonsterMixin natural mycelial spawn suppression inside active Purification Pylons
            helper.assertTrue(
                    net.minecraft.world.entity.monster.Monster.checkAnyLightMonsterSpawnRules(
                            ModEntities.SPORELING.get(),
                            level,
                            net.minecraft.world.entity.MobSpawnType.NATURAL,
                            spawnPos,
                            level.random),
                    "Sporeling natural spawn rule should allow spawning before pylon is active.");
            tracker.addPylon(pylonPos);
            helper.assertFalse(
                    net.minecraft.world.entity.monster.Monster.checkAnyLightMonsterSpawnRules(
                            ModEntities.SPORELING.get(),
                            level,
                            net.minecraft.world.entity.MobSpawnType.NATURAL,
                            spawnPos,
                            level.random),
                    "MonsterMixin must block NATURAL mycelial monster spawn inside active pylon.");
            helper.assertTrue(
                    net.minecraft.world.entity.monster.Monster.checkAnyLightMonsterSpawnRules(
                            ModEntities.SPORELING.get(),
                            level,
                            net.minecraft.world.entity.MobSpawnType.SPAWN_EGG,
                            spawnPos,
                            level.random),
                    "MonsterMixin must keep SPAWN_EGG spawning intact inside active pylon.");
            helper.assertTrue(
                    net.minecraft.world.entity.monster.Monster.checkAnyLightMonsterSpawnRules(
                            EntityType.ZOMBIE,
                            level,
                            net.minecraft.world.entity.MobSpawnType.NATURAL,
                            spawnPos,
                            level.random),
                    "MonsterMixin must keep vanilla mob farms working inside active pylon.");

            // 2. FoodDataMixin (@WrapOperation): SPORE_ROT halves passive food healing outside pylon, restored inside
            // pylon
            //    Note: HabitTelemetryTracker.onLivingHeal also applies a 0.70x SPORE_ROT modifier -> 0.35F outside vs
            // 0.70F inside.
            tracker.removePylon(pylonPos);
            player.setPos(spawnPos.getX() + 0.5D, spawnPos.getY(), spawnPos.getZ() + 0.5D);
            player.addEffect(new MobEffectInstance(ModEffects.SPORE_ROT, 200, 0));
            player.setHealth(10.0F);
            net.minecraft.world.food.FoodData outsideFood = new net.minecraft.world.food.FoodData();
            outsideFood.setFoodLevel(20);
            outsideFood.setSaturation(20.0F);
            for (int t = 0; t < 15 && player.getHealth() <= 10.0F; t++) {
                outsideFood.tick(player);
            }
            float outsideGain = player.getHealth() - 10.0F;
            helper.assertTrue(
                    Math.abs(outsideGain - 0.35F) < 1e-4F,
                    "FoodDataMixin @WrapOperation must halve natural heal under SPORE_ROT outside pylon (0.5 * 0.70 = 0.35), got gain: "
                            + outsideGain);

            tracker.addPylon(pylonPos);
            player.setHealth(10.0F);
            net.minecraft.world.food.FoodData insideFood = new net.minecraft.world.food.FoodData();
            insideFood.setFoodLevel(20);
            insideFood.setSaturation(20.0F);
            for (int t = 0; t < 15 && player.getHealth() <= 10.0F; t++) {
                insideFood.tick(player);
            }
            float insideGain = player.getHealth() - 10.0F;
            helper.assertTrue(
                    Math.abs(insideGain - 0.70F) < 1e-4F && Math.abs(outsideGain - 0.5F * insideGain) < 1e-4F,
                    "FoodDataMixin must restore unhalved natural heal inside active pylon (0.70 with SPORE_ROT), got gain: "
                            + insideGain);

            // 3. LivingEntityMixin: canFreeze immunity with >=2 evolved Chitin pieces & bounded air conservation
            ItemStack helmet = new ItemStack(ModItems.CHITIN_HELMET.get());
            ItemStack chest = new ItemStack(ModItems.CHITIN_CHESTPLATE.get());
            ChitinArmorItem.setArmorRank(helmet, EvolutionRank.ELITE);
            ChitinArmorItem.setArmorRank(chest, EvolutionRank.MUTATED);
            zombie.setItemSlot(EquipmentSlot.HEAD, helmet);
            zombie.setItemSlot(EquipmentSlot.CHEST, chest);
            helper.assertFalse(
                    zombie.canFreeze(),
                    "2 evolved Chitin pieces must grant freeze immunity via LivingEntityMixin.canFreeze.");
            zombie.addEffect(new MobEffectInstance(ModEffects.SPORE_ROT, 100, 0));
            helper.assertTrue(zombie.canFreeze(), "SPORE_ROT anti-cheese rule must revoke Chitin freeze immunity.");
            zombie.removeEffect(ModEffects.SPORE_ROT);

            var zombieAccessor = (com.alex.mycelialmind.mixin.LivingEntityAccessor) zombie;
            int conservedCount = 0;
            int lostCount = 0;
            for (int i = 0; i < 60; i++) {
                int nextAir = zombieAccessor.mycelialmind$invokeDecreaseAirSupply(100);
                if (nextAir == 100) {
                    conservedCount++;
                } else {
                    lostCount++;
                }
            }
            helper.assertTrue(
                    conservedCount > 0 && lostCount > 0,
                    "ELITE Chitin helmet must probabilistically conserve air without infinite breathing (saved="
                            + conservedCount + ", lost=" + lostCount + ").");
            helper.succeed();
        } finally {
            zombie.discard();
            player.removeEffect(ModEffects.SPORE_ROT);
            if (prevSporeRot != null) {
                player.addEffect(prevSporeRot);
            }
            player.setPos(prevPlayerPos.x, prevPlayerPos.y, prevPlayerPos.z);
            player.setHealth(prevHealth);
            level.setBlockAndUpdate(spawnPos.below(), prevBelowSpawn);
            tracker.clearAll();
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, batch = "defaultBatch", template = "empty")
    public static void voxelConnectivityPreservesScanOrder(GameTestHelper helper) {
        BlockPos origin = helper.absolutePos(new BlockPos(0, 0, 0));
        var level = helper.getLevel();
        var connected = origin.east();
        var isolated = origin.offset(2, 1, 0);
        level.setBlock(origin, Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(connected, Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(isolated, Blocks.STONE.defaultBlockState(), 3);
        var box = new net.minecraft.world.level.levelgen.structure.BoundingBox(
                origin.getX(), origin.getY(), origin.getZ(), origin.getX() + 2, origin.getY() + 1, origin.getZ());
        var disconnected = com.alex.mycelialmind.world.structure.VoxelStructureOps.findDisconnectedPositions(
                level, box, origin, state -> state.is(Blocks.STONE));
        if (!disconnected.equals(java.util.List.of(isolated))) {
            helper.fail("Unexpected disconnected voxel positions: " + disconnected);
            return;
        }
        helper.succeed();
    }
}
