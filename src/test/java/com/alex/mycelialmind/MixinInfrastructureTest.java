package com.alex.mycelialmind;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.alex.mycelialmind.client.MycelialClientMixinHooks;
import com.alex.mycelialmind.mixin.EntityMixin;
import com.alex.mycelialmind.mixin.FoodDataMixin;
import com.alex.mycelialmind.mixin.LivingEntityAccessor;
import com.alex.mycelialmind.mixin.LivingEntityMixin;
import com.alex.mycelialmind.mixin.MobAccessor;
import com.alex.mycelialmind.mixin.MonsterMixin;
import com.alex.mycelialmind.mixin.client.ChannelAccessor;
import com.alex.mycelialmind.mixin.client.EntityColorMixin;
import com.alex.mycelialmind.mixin.client.GuiFoodMixin;
import com.alex.mycelialmind.mixin.client.GuiHeartTypeMixin;
import com.alex.mycelialmind.mixin.client.LightTextureMixin;
import com.alex.mycelialmind.mixin.client.LivingEntityRendererMixin;
import com.alex.mycelialmind.mixin.client.MinecraftMixin;
import com.alex.mycelialmind.mixin.client.MusicManagerMixin;
import com.alex.mycelialmind.mixin.client.SoundEngineAccessor;
import com.alex.mycelialmind.mixin.client.SoundManagerAccessor;
import com.alex.mycelialmind.util.MixinRuntimeProbe;
import com.alex.mycelialmind.util.MycelialClientMixinPolicy;
import com.alex.mycelialmind.util.MycelialMixinHooks;
import com.alex.mycelialmind.util.MycelialMixinPolicy;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

class MixinInfrastructureTest {

    @Test
    void mixinConfigJsonDeclaresValidJava21Infrastructure() throws Exception {
        String raw = Files.readString(Path.of("src/main/resources/mycelialmind.mixins.json"));
        JsonObject root = JsonParser.parseString(raw).getAsJsonObject();

        assertTrue(root.get("required").getAsBoolean(), "mixins.json must set required=true");
        assertEquals("0.8", root.get("minVersion").getAsString());
        assertEquals("com.alex.mycelialmind.mixin", root.get("package").getAsString());
        assertEquals("JAVA_21", root.get("compatibilityLevel").getAsString());

        JsonArray mixins = root.getAsJsonArray("mixins");
        Set<String> declared = new HashSet<>();
        mixins.forEach(elem -> declared.add(elem.getAsString()));
        assertEquals(
                Set.of(
                        "LivingEntityMixin",
                        "EntityMixin",
                        "MonsterMixin",
                        "FoodDataMixin",
                        "LivingEntityAccessor",
                        "MobAccessor"),
                declared);

        JsonArray clientMixins = root.getAsJsonArray("client");
        Set<String> declaredClient = new HashSet<>();
        clientMixins.forEach(elem -> declaredClient.add(elem.getAsString()));
        assertEquals(
                Set.of(
                        "client.MinecraftMixin",
                        "client.LightTextureMixin",
                        "client.GuiHeartTypeMixin",
                        "client.GuiFoodMixin",
                        "client.EntityColorMixin",
                        "client.LivingEntityRendererMixin",
                        "client.MusicManagerMixin",
                        "client.ChannelAccessor",
                        "client.SoundManagerAccessor",
                        "client.SoundEngineAccessor"),
                declaredClient);

        assertEquals(1, root.getAsJsonObject("injectors").get("defaultRequire").getAsInt());
        assertTrue(root.getAsJsonObject("overwrites").get("requireAnnotations").getAsBoolean());
    }

    @Test
    void modsTomlEnablesMycelialMixinConfig() throws Exception {
        String toml = Files.readString(Path.of("src/main/templates/META-INF/neoforge.mods.toml"));
        assertTrue(
                toml.contains("\n[[mixins]]") || toml.startsWith("[[mixins]]"),
                "neoforge.mods.toml must uncomment [[mixins]]");
        assertTrue(
                toml.contains("config=\"${mod_id}.mixins.json\""),
                "neoforge.mods.toml must declare mycelialmind.mixins.json");
    }

    @Test
    void mixinsAndAccessorsCarryExpectedAnnotationsAndHelpersStayOutsideMixinPackage() throws Exception {
        for (Class<?> helper : new Class<?>[] {
            MixinRuntimeProbe.class,
            MycelialMixinPolicy.class,
            MycelialMixinHooks.class,
            MycelialClientMixinPolicy.class,
            MycelialClientMixinHooks.class
        }) {
            assertFalse(
                    helper.getPackageName().startsWith("com.alex.mycelialmind.mixin"),
                    helper.getSimpleName() + " must live outside com.alex.mycelialmind.mixin.*");
        }

        Map<String, Set<String>> livingMethods = inspectMethodAnnotations(LivingEntityMixin.class);
        assertTrue(livingMethods
                .getOrDefault("mycelialmind$adjustVisibilityPercent", Set.of())
                .contains("Lcom/llamalad7/mixinextras/injector/ModifyReturnValue;"));
        assertTrue(livingMethods
                .getOrDefault("mycelialmind$softenMycelialFallDamage", Set.of())
                .contains("Lcom/llamalad7/mixinextras/injector/ModifyReturnValue;"));
        assertTrue(livingMethods
                .getOrDefault("mycelialmind$applyChitinFreezeImmunity", Set.of())
                .contains("Lcom/llamalad7/mixinextras/injector/ModifyReturnValue;"));
        assertTrue(livingMethods
                .getOrDefault("mycelialmind$applyChitinAirConservation", Set.of())
                .contains("Lcom/llamalad7/mixinextras/injector/ModifyReturnValue;"));

        Map<String, Set<String>> entityMethods = inspectMethodAnnotations(EntityMixin.class);
        assertTrue(entityMethods
                .getOrDefault("mycelialmind$applyMycelialTraction", Set.of())
                .contains("Lcom/llamalad7/mixinextras/injector/ModifyReturnValue;"));

        Map<String, Set<String>> monsterMethods = inspectMethodAnnotations(MonsterMixin.class);
        assertTrue(monsterMethods
                .getOrDefault("mycelialmind$filterNaturalMycelialSpawn", Set.of())
                .contains("Lcom/llamalad7/mixinextras/injector/ModifyReturnValue;"));
        assertTrue(monsterMethods
                .getOrDefault("mycelialmind$filterAnyLightMycelialSpawn", Set.of())
                .contains("Lcom/llamalad7/mixinextras/injector/ModifyReturnValue;"));

        Map<String, Set<String>> foodMethods = inspectMethodAnnotations(FoodDataMixin.class);
        assertTrue(foodMethods
                .getOrDefault("mycelialmind$scaleSporeRotNaturalHeal", Set.of())
                .contains("Lcom/llamalad7/mixinextras/injector/wrapoperation/WrapOperation;"));

        Map<String, Set<String>> livingAccMethods = inspectMethodAnnotations(LivingEntityAccessor.class);
        assertTrue(livingAccMethods
                .getOrDefault("mycelialmind$getLastHurtByMobTimestamp", Set.of())
                .contains("Lorg/spongepowered/asm/mixin/gen/Accessor;"));
        assertTrue(livingAccMethods
                .getOrDefault("mycelialmind$getLastHurtMobTimestamp", Set.of())
                .contains("Lorg/spongepowered/asm/mixin/gen/Accessor;"));
        assertTrue(livingAccMethods
                .getOrDefault("mycelialmind$invokeGetBlockSpeedFactor", Set.of())
                .contains("Lorg/spongepowered/asm/mixin/gen/Invoker;"));
        assertTrue(livingAccMethods
                .getOrDefault("mycelialmind$invokeDecreaseAirSupply", Set.of())
                .contains("Lorg/spongepowered/asm/mixin/gen/Invoker;"));

        Map<String, Set<String>> mobAccMethods = inspectMethodAnnotations(MobAccessor.class);
        assertTrue(mobAccMethods
                .getOrDefault("mycelialmind$getGoalSelector", Set.of())
                .contains("Lorg/spongepowered/asm/mixin/gen/Accessor;"));
        assertTrue(mobAccMethods
                .getOrDefault("mycelialmind$getTargetSelector", Set.of())
                .contains("Lorg/spongepowered/asm/mixin/gen/Accessor;"));
        assertTrue(mobAccMethods
                .getOrDefault("mycelialmind$getSensing", Set.of())
                .contains("Lorg/spongepowered/asm/mixin/gen/Accessor;"));
        assertTrue(mobAccMethods
                .getOrDefault("mycelialmind$invokeResetAmbientSoundTime", Set.of())
                .contains("Lorg/spongepowered/asm/mixin/gen/Invoker;"));

        Map<String, Set<String>> soundAccMethods = inspectMethodAnnotations(SoundEngineAccessor.class);
        assertTrue(soundAccMethods
                .getOrDefault("mycelialmind$isLoaded", Set.of())
                .contains("Lorg/spongepowered/asm/mixin/gen/Accessor;"));
        assertTrue(soundAccMethods
                .getOrDefault("mycelialmind$getInstanceToChannel", Set.of())
                .contains("Lorg/spongepowered/asm/mixin/gen/Accessor;"));
        assertTrue(soundAccMethods
                .getOrDefault("mycelialmind$getExecutor", Set.of())
                .contains("Lorg/spongepowered/asm/mixin/gen/Accessor;"));

        Map<String, Set<String>> minecraftClientMethods = inspectMethodAnnotations(MinecraftMixin.class);
        assertTrue(minecraftClientMethods
                .getOrDefault("mycelialmind$applySynapticVisionGlow", Set.of())
                .contains("Lcom/llamalad7/mixinextras/injector/ModifyReturnValue;"));

        Map<String, Set<String>> lightTextureMethods = inspectMethodAnnotations(LightTextureMixin.class);
        assertTrue(lightTextureMethods
                .getOrDefault("mycelialmind$hasNightVisionOrSynapticVision", Set.of())
                .contains("Lcom/llamalad7/mixinextras/injector/wrapoperation/WrapOperation;"));
        assertTrue(lightTextureMethods
                .getOrDefault("mycelialmind$adjustSynapticNightVisionScale", Set.of())
                .contains("Lcom/llamalad7/mixinextras/injector/wrapoperation/WrapOperation;"));

        Map<String, Set<String>> heartTypeMethods = inspectMethodAnnotations(GuiHeartTypeMixin.class);
        assertTrue(heartTypeMethods
                .getOrDefault("mycelialmind$applyMycelialHeartType", Set.of())
                .contains("Lcom/llamalad7/mixinextras/injector/ModifyReturnValue;"));

        Map<String, Set<String>> soundManagerAccMethods = inspectMethodAnnotations(SoundManagerAccessor.class);
        assertTrue(soundManagerAccMethods
                .getOrDefault("mycelialmind$getSoundEngine", Set.of())
                .contains("Lorg/spongepowered/asm/mixin/gen/Accessor;"));

        Map<String, Set<String>> channelAccMethods = inspectMethodAnnotations(ChannelAccessor.class);
        assertTrue(channelAccMethods
                .getOrDefault("mycelialmind$getSource", Set.of())
                .contains("Lorg/spongepowered/asm/mixin/gen/Accessor;"));

        Map<String, Set<String>> entityColorMethods = inspectMethodAnnotations(EntityColorMixin.class);
        assertTrue(entityColorMethods
                .getOrDefault("mycelialmind$applySynapticVisionTeamColor", Set.of())
                .contains("Lcom/llamalad7/mixinextras/injector/ModifyReturnValue;"));

        Map<String, Set<String>> livingRendererMethods = inspectMethodAnnotations(LivingEntityRendererMixin.class);
        assertTrue(livingRendererMethods
                .getOrDefault("mycelialmind$applyDiegeticShake", Set.of())
                .contains("Lcom/llamalad7/mixinextras/injector/ModifyReturnValue;"));

        Map<String, Set<String>> musicManagerMethods = inspectMethodAnnotations(MusicManagerMixin.class);
        assertTrue(musicManagerMethods
                .getOrDefault("mycelialmind$suppressVanillaMusicDuringTenseSoundscape", Set.of())
                .contains("Lcom/llamalad7/mixinextras/injector/wrapoperation/WrapOperation;"));

        Map<String, Set<String>> guiFoodMethods = inspectMethodAnnotations(GuiFoodMixin.class);
        assertTrue(guiFoodMethods
                .getOrDefault("mycelialmind$showSporeRotFoodSprites", Set.of())
                .contains("Lcom/llamalad7/mixinextras/injector/wrapoperation/WrapOperation;"));
    }

    @Test
    void parchmentMappingsAreConfiguredForMinecraft1211() throws Exception {
        Properties props = new Properties();
        try (var reader = Files.newBufferedReader(Path.of("gradle.properties"))) {
            props.load(reader);
        }
        assertEquals("1.21.1", props.getProperty("parchment_minecraft_version"));
        assertEquals("2024.11.17", props.getProperty("parchment_mappings_version"));

        String buildGradle = Files.readString(Path.of("build.gradle"));
        assertTrue(buildGradle.contains("parchment {"), "build.gradle must configure neoForge.parchment");
        assertTrue(buildGradle.contains("project.parchment_mappings_version"));
        assertTrue(buildGradle.contains("project.parchment_minecraft_version"));
    }

    @Test
    void pheromoneCamouflageRespectsCapAndAntiCheeseLockouts() {
        double stealth = MycelialMixinPolicy.computePheromoneVisibility(1.0D, true, 4, 4, false, false, false, false);
        assertEquals(0.56D, stealth, 1e-6);
        assertTrue(stealth >= MycelialMixinPolicy.MIN_VISIBILITY_FLOOR);

        // Sprinting, burning, infection/rot, active combat, or boss/non-mycelial observers disable camouflage.
        assertEquals(
                1.0D,
                MycelialMixinPolicy.computePheromoneVisibility(1.0D, true, 4, 4, true, false, false, false),
                1e-6);
        assertEquals(
                1.0D,
                MycelialMixinPolicy.computePheromoneVisibility(1.0D, true, 4, 4, false, true, false, false),
                1e-6);
        assertEquals(
                1.0D,
                MycelialMixinPolicy.computePheromoneVisibility(1.0D, true, 4, 4, false, false, true, false),
                1e-6);
        assertEquals(
                1.0D,
                MycelialMixinPolicy.computePheromoneVisibility(1.0D, true, 4, 4, false, false, false, true),
                1e-6);
        assertEquals(
                1.0D,
                MycelialMixinPolicy.computePheromoneVisibility(1.0D, false, 4, 4, false, false, false, false),
                1e-6);
    }

    @Test
    void combatLockoutWindowExpiresAfterHundredTicks() {
        assertTrue(MycelialMixinPolicy.isRecentlyInCombat(150, 120, 0));
        assertTrue(MycelialMixinPolicy.isRecentlyInCombat(150, 0, 80));
        assertFalse(MycelialMixinPolicy.isRecentlyInCombat(250, 120, 80));
    }

    @Test
    void mycelialTractionIsBoundedAndIgnoredInAirOrLiquid() {
        assertEquals(
                1.08F, MycelialMixinPolicy.computeMycelialSpeedFactor(1.0F, true, true, false, false, false), 1e-5);
        assertEquals(
                1.10F, MycelialMixinPolicy.computeMycelialSpeedFactor(1.0F, true, false, true, false, false), 1e-5);
        assertEquals(
                1.06F, MycelialMixinPolicy.computeMycelialSpeedFactor(1.0F, true, false, false, true, false), 1e-5);
        // Anti-cheese: airborne, liquid, or already >= cap returns unchanged speed factor.
        assertEquals(1.0F, MycelialMixinPolicy.computeMycelialSpeedFactor(1.0F, true, true, true, true, true), 1e-5);
        assertEquals(1.0F, MycelialMixinPolicy.computeMycelialSpeedFactor(1.0F, false, true, true, true, false), 1e-5);
        assertEquals(
                1.25F, MycelialMixinPolicy.computeMycelialSpeedFactor(1.25F, true, false, true, false, false), 1e-5);
    }

    @Test
    void mycelialFallCushionReducesModerateFallsWithoutPreventingHighFallDamage() {
        // Moderate fall (8 blocks, 5 damage) -> -30% bare (=3), -45% with Chitin boots (=2).
        assertEquals(3, MycelialMixinPolicy.computeMycelialFallDamage(5, 8.0F, true, false));
        assertEquals(2, MycelialMixinPolicy.computeMycelialFallDamage(5, 8.0F, true, true));

        // High fall anti-MLG (>= 14 blocks): retains at least 50% damage and never becomes 0.
        int highFallWithBoots = MycelialMixinPolicy.computeMycelialFallDamage(17, 20.0F, true, true);
        assertEquals(9, highFallWithBoots);
        assertEquals(1, MycelialMixinPolicy.computeMycelialFallDamage(1, 16.0F, true, true));
        assertEquals(10, MycelialMixinPolicy.computeMycelialFallDamage(10, 15.0F, false, true));
    }

    @Test
    void naturalSpawnFilterRespectsVanillaMobsAndNonNaturalSpawnsInsidePylons() {
        assertFalse(MycelialMixinPolicy.allowMycelialSpawn(true, true, true, true));
        assertTrue(MycelialMixinPolicy.allowMycelialSpawn(true, false, true, true)); // vanilla mob farms untouched
        assertTrue(MycelialMixinPolicy.allowMycelialSpawn(true, true, false, true)); // spawner/spawn egg untouched
        assertTrue(MycelialMixinPolicy.allowMycelialSpawn(true, true, true, false)); // outside pylon untouched
        assertFalse(MycelialMixinPolicy.allowMycelialSpawn(false, true, true, false)); // respects vanilla denial
    }

    @Test
    void sporeRotFoodRegenPenaltyHalvesHealOutsidePylonOnly() {
        assertEquals(0.5F, MycelialMixinPolicy.computeNaturalFoodHeal(1.0F, true, false), 1e-6F);
        assertEquals(1.0F, MycelialMixinPolicy.computeNaturalFoodHeal(1.0F, true, true), 1e-6F);
        assertEquals(1.0F, MycelialMixinPolicy.computeNaturalFoodHeal(1.0F, false, false), 1e-6F);
        assertEquals(0.0F, MycelialMixinPolicy.computeNaturalFoodHeal(0.0F, true, false), 1e-6F);
    }

    @Test
    void evolvedChitinGrantsFreezeImmunityUnlessSporeRotted() {
        assertFalse(MycelialMixinPolicy.computeCanFreeze(true, 2, false));
        assertTrue(MycelialMixinPolicy.computeCanFreeze(true, 1, false));
        assertTrue(MycelialMixinPolicy.computeCanFreeze(true, 4, true)); // SPORE_ROT breaks immunity
        assertFalse(MycelialMixinPolicy.computeCanFreeze(false, 0, true));
    }

    @Test
    void chitinHelmetConservesAirSupplyWithinBoundsUnlessSporeRotted() {
        // MUTATED saves below 0.25, ELITE saves below 0.40, never saves if roll >= chance or SPORE_ROT active.
        assertEquals(100, MycelialMixinPolicy.computeConservedAirSupply(100, 99, 1, false, 0.20D));
        assertEquals(99, MycelialMixinPolicy.computeConservedAirSupply(100, 99, 1, false, 0.26D));
        assertEquals(100, MycelialMixinPolicy.computeConservedAirSupply(100, 99, 2, false, 0.35D));
        assertEquals(99, MycelialMixinPolicy.computeConservedAirSupply(100, 99, 2, false, 0.45D));
        assertEquals(99, MycelialMixinPolicy.computeConservedAirSupply(100, 99, 2, true, 0.05D));
        assertEquals(0, MycelialMixinPolicy.computeConservedAirSupply(0, 0, 2, false, 0.05D));
    }

    @Test
    void synapticVisionGlowRespectsRangeAndDisguisedMimicCounterplay() {
        // Non-mimic Mycelial mobs glow within 32 blocks, disabled beyond 32.
        assertTrue(MycelialClientMixinPolicy.shouldSynapticVisionGlow(false, true, true, false, 32.0D * 32.0D));
        assertFalse(MycelialClientMixinPolicy.shouldSynapticVisionGlow(false, true, true, false, 32.01D * 32.01D));

        // Disguised Synaptic Mimics only glow up close (<= 6 blocks), keeping counterplay intact.
        assertTrue(MycelialClientMixinPolicy.shouldSynapticVisionGlow(false, true, true, true, 6.0D * 6.0D));
        assertFalse(MycelialClientMixinPolicy.shouldSynapticVisionGlow(false, true, true, true, 6.01D * 6.01D));

        // Vanilla glow is always preserved; non-mycelial targets or missing vision never glow extra.
        assertTrue(MycelialClientMixinPolicy.shouldSynapticVisionGlow(true, false, false, false, 9999.0D));
        assertFalse(MycelialClientMixinPolicy.shouldSynapticVisionGlow(false, false, true, false, 4.0D));
        assertFalse(MycelialClientMixinPolicy.shouldSynapticVisionGlow(false, true, false, false, 4.0D));
    }

    @Test
    void synapticVisionNightClarityFadesSmoothlyAndPreservesStrongerVanillaNightVision() {
        assertTrue(MycelialClientMixinPolicy.shouldEnableSynapticNightVision(false, true));
        assertTrue(MycelialClientMixinPolicy.shouldEnableSynapticNightVision(true, false));
        assertFalse(MycelialClientMixinPolicy.shouldEnableSynapticNightVision(false, false));

        // Above 100 ticks or infinite duration (-1) gives subtle 0.35F clarity.
        assertEquals(0.35F, MycelialClientMixinPolicy.computeSynapticNightVisionScale(0.0F, true, 240, 0.0F), 1e-6F);
        assertEquals(0.35F, MycelialClientMixinPolicy.computeSynapticNightVisionScale(0.0F, true, -1, 0.5F), 1e-6F);

        // Final 100 ticks fade linearly (50 ticks remaining -> half of 0.35F = 0.175F).
        assertEquals(0.175F, MycelialClientMixinPolicy.computeSynapticNightVisionScale(0.0F, true, 50, 0.0F), 1e-6F);
        assertEquals(0.0F, MycelialClientMixinPolicy.computeSynapticNightVisionScale(0.0F, true, 0, 0.0F), 1e-6F);

        // Stronger vanilla Night Vision (1.0F) is never downgraded.
        assertEquals(1.0F, MycelialClientMixinPolicy.computeSynapticNightVisionScale(1.0F, true, 240, 0.0F), 1e-6F);
    }

    @Test
    void diegeticHeartStyleAppliesOnlyToNormalHeartsWithRotPriority() {
        assertEquals(
                MycelialClientMixinPolicy.DiegeticHeartStyle.SPORE_ROT,
                MycelialClientMixinPolicy.resolveDiegeticHeartStyle(true, true, true));
        assertEquals(
                MycelialClientMixinPolicy.DiegeticHeartStyle.MYCELIAL_INFECTION,
                MycelialClientMixinPolicy.resolveDiegeticHeartStyle(true, false, true));
        assertEquals(
                MycelialClientMixinPolicy.DiegeticHeartStyle.VANILLA,
                MycelialClientMixinPolicy.resolveDiegeticHeartStyle(true, false, false));
        // Already special vanilla hearts (frozen/absorbing/withered/poisoned/container) stay untouched.
        assertEquals(
                MycelialClientMixinPolicy.DiegeticHeartStyle.VANILLA,
                MycelialClientMixinPolicy.resolveDiegeticHeartStyle(false, true, true));
    }

    @Test
    void clientMixinPolicyClassAvoidsClientClassLoadingDependencies() throws Exception {
        String source =
                Files.readString(Path.of("src/main/java/com/alex/mycelialmind/util/MycelialClientMixinPolicy.java"));
        assertFalse(
                source.contains("import net.minecraft.client."),
                "Pure client mixin policy must stay headless and free of net.minecraft.client.* imports");
        assertFalse(
                source.contains("import net.neoforged.neoforge.client."),
                "Pure client mixin policy must stay headless and free of client NeoForge imports");
    }

    @Test
    void synapticOutlineColorMapsRolesAndRespectsVanillaTeamsAndMimicDisguise() {
        int vanillaColor = 0xFFFFFF;
        assertEquals(
                MycelialClientMixinPolicy.OUTLINE_COLOR_BOSS,
                MycelialClientMixinPolicy.resolveSynapticOutlineColor(
                        vanillaColor, false, true, false, MycelialClientMixinPolicy.OutlineCategory.BOSS));
        assertEquals(
                MycelialClientMixinPolicy.OUTLINE_COLOR_ELITE,
                MycelialClientMixinPolicy.resolveSynapticOutlineColor(
                        vanillaColor, false, true, false, MycelialClientMixinPolicy.OutlineCategory.ELITE));
        assertEquals(
                MycelialClientMixinPolicy.OUTLINE_COLOR_MUTATED,
                MycelialClientMixinPolicy.resolveSynapticOutlineColor(
                        vanillaColor, false, true, false, MycelialClientMixinPolicy.OutlineCategory.MUTATED));
        assertEquals(
                MycelialClientMixinPolicy.OUTLINE_COLOR_BASE,
                MycelialClientMixinPolicy.resolveSynapticOutlineColor(
                        vanillaColor, false, true, false, MycelialClientMixinPolicy.OutlineCategory.BASE));
        assertEquals(
                MycelialClientMixinPolicy.OUTLINE_COLOR_ALLY,
                MycelialClientMixinPolicy.resolveSynapticOutlineColor(
                        vanillaColor, false, true, false, MycelialClientMixinPolicy.OutlineCategory.ALLY));

        // Explicit vanilla scoreboard team, missing Synaptic Vision, or disguised mimic keeps vanilla color.
        assertEquals(
                0xFF5555,
                MycelialClientMixinPolicy.resolveSynapticOutlineColor(
                        0xFF5555, true, true, false, MycelialClientMixinPolicy.OutlineCategory.ELITE));
        assertEquals(
                vanillaColor,
                MycelialClientMixinPolicy.resolveSynapticOutlineColor(
                        vanillaColor, false, false, false, MycelialClientMixinPolicy.OutlineCategory.BOSS));
        assertEquals(
                vanillaColor,
                MycelialClientMixinPolicy.resolveSynapticOutlineColor(
                        vanillaColor, false, true, true, MycelialClientMixinPolicy.OutlineCategory.ELITE));
    }

    @Test
    void diegeticShakeTriggersOnSporeRotAndNonBossSuppressionOnly() {
        assertTrue(MycelialClientMixinPolicy.shouldEntityShake(false, true, false, 0));
        assertTrue(MycelialClientMixinPolicy.shouldEntityShake(false, false, true, 12));
        assertFalse(MycelialClientMixinPolicy.shouldEntityShake(false, false, true, 0));
        // Bosses or unrelated mobs without Spore Rot do not shake solely from Hive suppression.
        assertFalse(MycelialClientMixinPolicy.shouldEntityShake(false, false, false, 20));
        // Vanilla shaking (e.g. zombie conversion / strider) stays preserved.
        assertTrue(MycelialClientMixinPolicy.shouldEntityShake(true, false, false, 0));
    }

    @Test
    void vanillaMusicSuppressionTriggersOnlyDuringTenseSoundscapeStates() {
        assertTrue(MycelialClientMixinPolicy.shouldSuppressVanillaMusic(true, false, false, false));
        assertTrue(MycelialClientMixinPolicy.shouldSuppressVanillaMusic(false, true, false, false));
        assertTrue(MycelialClientMixinPolicy.shouldSuppressVanillaMusic(false, false, true, true));
        // Calm Deep Mycelium (STABLE homeostasis) or peaceful Overworld keeps vanilla music intact.
        assertFalse(MycelialClientMixinPolicy.shouldSuppressVanillaMusic(false, false, true, false));
        assertFalse(MycelialClientMixinPolicy.shouldSuppressVanillaMusic(false, false, false, true));
    }

    @Test
    void sporeRotFoodSpritesMirrorFoodHealPenaltyOutsidePylonsOnly() {
        assertTrue(MycelialClientMixinPolicy.shouldShowSporeRotFoodSprites(false, true, false));
        assertFalse(MycelialClientMixinPolicy.shouldShowSporeRotFoodSprites(false, true, true));
        assertFalse(MycelialClientMixinPolicy.shouldShowSporeRotFoodSprites(false, false, false));
        // Vanilla Hunger effect always wins even inside Pylons.
        assertTrue(MycelialClientMixinPolicy.shouldShowSporeRotFoodSprites(true, false, true));
    }

    private static Map<String, Set<String>> inspectMethodAnnotations(Class<?> clazz) throws Exception {
        Map<String, Set<String>> methodAnnotations = new HashMap<>();
        try (InputStream stream = clazz.getResourceAsStream(clazz.getSimpleName() + ".class")) {
            assertNotNull(stream, "Compiled class must exist on test classpath: " + clazz.getName());
            new ClassReader(stream)
                    .accept(
                            new ClassVisitor(Opcodes.ASM9) {
                                @Override
                                public MethodVisitor visitMethod(
                                        int access,
                                        String name,
                                        String descriptor,
                                        String signature,
                                        String[] exceptions) {
                                    Set<String> annotations =
                                            methodAnnotations.computeIfAbsent(name, ignored -> new HashSet<>());
                                    return new MethodVisitor(Opcodes.ASM9) {
                                        @Override
                                        public AnnotationVisitor visitAnnotation(String desc, boolean visible) {
                                            annotations.add(desc);
                                            return null;
                                        }
                                    };
                                }
                            },
                            ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
        return methodAnnotations;
    }
}
