package com.alex.mycelialmind.client;

import com.alex.mycelialmind.MycelialMind;
import com.alex.mycelialmind.block.AntibodyCystBlock;
import com.alex.mycelialmind.block.ReclaimedBloomBlock;
import com.alex.mycelialmind.block.entity.PurificationTurretBlockEntity;
import com.alex.mycelialmind.client.audio.ClientAcousticController;
import com.alex.mycelialmind.client.model.AcidSpitterModel;
import com.alex.mycelialmind.client.model.ApexMatriarchModel;
import com.alex.mycelialmind.client.model.BurrowerModel;
import com.alex.mycelialmind.client.model.ChitinBruteModel;
import com.alex.mycelialmind.client.model.ColonySymbiontModel;
import com.alex.mycelialmind.client.model.ColonyWardenModel;
import com.alex.mycelialmind.client.model.GoliathCarrierModel;
import com.alex.mycelialmind.client.model.HiveCoreModel;
import com.alex.mycelialmind.client.model.LeechParasiteModel;
import com.alex.mycelialmind.client.model.MycelialChimeraModel;
import com.alex.mycelialmind.client.model.MycelialStalkerModel;
import com.alex.mycelialmind.client.model.PurifierDroneModel;
import com.alex.mycelialmind.client.model.PyroShroomModel;
import com.alex.mycelialmind.client.model.RootKeeperModel;
import com.alex.mycelialmind.client.model.SporeArchitectModel;
import com.alex.mycelialmind.client.model.SporeBehemothModel;
import com.alex.mycelialmind.client.model.SporeGliderModel;
import com.alex.mycelialmind.client.model.SporelingModel;
import com.alex.mycelialmind.client.model.SynapseWeaverModel;
import com.alex.mycelialmind.client.model.SynapticMimicModel;
import com.alex.mycelialmind.client.renderer.GlowOrbProjectileRenderer;
import com.alex.mycelialmind.client.renderer.HyphalVeinRenderer;
import com.alex.mycelialmind.client.renderer.block.MonumentFocusRenderer;
import com.alex.mycelialmind.client.renderer.block.MonumentRenderParts;
import com.alex.mycelialmind.client.renderer.block.PurificationTurretRenderer;
import com.alex.mycelialmind.client.renderer.block.SovereignNexusRenderer;
import com.alex.mycelialmind.client.renderer.block.SynapticBenchRenderer;
import com.alex.mycelialmind.client.renderer.block.SynapticNodeRenderer;
import com.alex.mycelialmind.client.screen.ClientCodexOpener;
import com.alex.mycelialmind.client.screen.SynapticBenchScreen;
import com.alex.mycelialmind.colony.SymbiontCaste;
import com.alex.mycelialmind.config.MycelialClientConfig;
import com.alex.mycelialmind.entity.ColonySymbiontEntity;
import com.alex.mycelialmind.entity.HyphalVeinEntity;
import com.alex.mycelialmind.entity.MycelialChimeraEntity;
import com.alex.mycelialmind.entity.MycelialMob;
import com.alex.mycelialmind.entity.PurifierDroneEntity;
import com.alex.mycelialmind.hive.EvolutionRank;
import com.alex.mycelialmind.hive.SynapticCommandSystem;
import com.alex.mycelialmind.network.ClientDiplomacyCache;
import com.alex.mycelialmind.network.ClientDiscoveryCache;
import com.alex.mycelialmind.network.ClientExpeditionCache;
import com.alex.mycelialmind.network.ClientHiveCache;
import com.alex.mycelialmind.network.ClientSymbiosisCache;
import com.alex.mycelialmind.registry.ModBlockEntities;
import com.alex.mycelialmind.registry.ModBlocks;
import com.alex.mycelialmind.registry.ModEffects;
import com.alex.mycelialmind.registry.ModEntities;
import com.alex.mycelialmind.registry.ModItems;
import com.alex.mycelialmind.registry.ModMenuTypes;
import com.alex.mycelialmind.registry.ModParticles;
import com.alex.mycelialmind.util.perf.DirectMappedPredicateCache;
import com.alex.mycelialmind.world.DimensionalHomeostasisEngine;
import com.alex.mycelialmind.world.DimensionalHomeostasisEngine.HomeostasisStage;
import com.alex.mycelialmind.world.ModDimensions;
import com.alex.mycelialmind.world.SynapticNodeType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundSourceEvent;
import net.neoforged.neoforge.client.event.sound.PlayStreamingSourceEvent;
import net.neoforged.neoforge.client.event.sound.SoundEngineLoadEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Client-side custom 3D model layers, entity/projectile renderers, and emissive glow layers.
 */
@EventBusSubscriber(modid = MycelialMind.MODID, value = Dist.CLIENT)
public final class ClientSetup {
    private static final ResourceLocation ACID_SPIT_TEX =
            ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "textures/entity/acid_spit.png");
    private static final ResourceLocation NEUTRALIZING_SPORE_TEX =
            ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "textures/item/latent_spore.png");
    private static final ResourceLocation PURIFIER_GRENADE_TEX =
            ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "textures/item/purifier_grenade.png");

    private ClientSetup() {}

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        com.alex.mycelialmind.network.JuiceCuePayload.setClientHandler(ClientJuiceController::onJuiceCue);
    }

    @SubscribeEvent
    public static void onSoundEngineLoad(SoundEngineLoadEvent event) {
        ClientAcousticController.onSoundEngineLoad(event);
    }

    private static ResourceLocation entityTex(String name) {
        return ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "textures/entity/" + name + ".png");
    }

    private static ResourceLocation entityEmis(String name) {
        return ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "textures/entity/" + name + "_emissive.png");
    }

    @SubscribeEvent
    public static void registerBlockColors(RegisterColorHandlersEvent.Block event) {
        event.register(
                (state, level, pos, tintIndex) -> tintIndex == 0
                        ? ReclaimedBloomBlock.colorForPalette(state.getValue(ReclaimedBloomBlock.PALETTE))
                        : 0xFFFFFFFF,
                ModBlocks.RECLAIMED_BLOOM.get());
    }

    @SubscribeEvent
    public static void registerItemColors(RegisterColorHandlersEvent.Item event) {
        event.register(
                (stack, tintIndex) -> {
                    if (tintIndex != 0) {
                        return 0xFFFFFFFF;
                    }
                    if (stack.is(ModItems.RECLAIMED_BLOOM_MELEE.get())) {
                        return ReclaimedBloomBlock.colorForPalette(1);
                    }
                    if (stack.is(ModItems.RECLAIMED_BLOOM_PROJECTILE.get())) {
                        return ReclaimedBloomBlock.colorForPalette(2);
                    }
                    if (stack.is(ModItems.RECLAIMED_BLOOM_FIRE.get())) {
                        return ReclaimedBloomBlock.colorForPalette(3);
                    }
                    if (stack.is(ModItems.RECLAIMED_BLOOM_EXPLOSION.get())) {
                        return ReclaimedBloomBlock.colorForPalette(4);
                    }
                    if (stack.is(ModItems.RECLAIMED_BLOOM_MAGIC.get())) {
                        return ReclaimedBloomBlock.colorForPalette(5);
                    }
                    return ReclaimedBloomBlock.colorForPalette(0);
                },
                ModBlocks.RECLAIMED_BLOOM.get(),
                ModItems.RECLAIMED_BLOOM_MELEE.get(),
                ModItems.RECLAIMED_BLOOM_PROJECTILE.get(),
                ModItems.RECLAIMED_BLOOM_FIRE.get(),
                ModItems.RECLAIMED_BLOOM_EXPLOSION.get(),
                ModItems.RECLAIMED_BLOOM_MAGIC.get());
    }

    @SubscribeEvent
    public static void registerDimensionSpecialEffects(RegisterDimensionSpecialEffectsEvent event) {
        event.register(ModDimensions.DEEP_MYCELIUM_EFFECTS, new DeepMyceliumSpecialEffects());
    }

    @SubscribeEvent
    public static void registerItemDecorations(RegisterItemDecorationsEvent event) {
        MycelialItemDecorators.register(event);
    }

    @SubscribeEvent
    public static void registerTooltipFactories(RegisterClientTooltipComponentFactoriesEvent event) {
        MycelialClientTooltips.register(event);
    }

    @SubscribeEvent
    public static void registerClientExtensions(RegisterClientExtensionsEvent event) {
        MycelialClientExtensions.register(event);
    }

    @SubscribeEvent
    public static void onClientConfigReloading(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() != MycelialClientConfig.SPEC) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            ClientSoundscapeDirector.resetSession();
            ClientAcousticController.resetSession();
        });
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenuTypes.SYNAPTIC_BENCH.get(), SynapticBenchScreen::new);
        if (Boolean.getBoolean("mycelialmind.visualSmoke")) {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(VisualSmokeClient.class);
            if (Boolean.getBoolean("mycelialmind.particleBenchmark")) {
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(ParticleBenchmarkClient.class);
            }
        }
        if (Boolean.getBoolean("mycelialmind.structureVisualSmoke")) {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(StructureVisualSmokeClient.class);
        }
        if (Boolean.getBoolean("mycelialmind.hiveLifecycleSmoke")) {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(HiveLifecycleSmokeClient.class);
        }
    }

    @SubscribeEvent
    public static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(SporelingModel.LAYER_LOCATION, SporelingModel::createBodyLayer);
        event.registerLayerDefinition(LeechParasiteModel.LAYER_LOCATION, LeechParasiteModel::createBodyLayer);
        event.registerLayerDefinition(ChitinBruteModel.LAYER_LOCATION, ChitinBruteModel::createBodyLayer);
        event.registerLayerDefinition(MycelialStalkerModel.LAYER_LOCATION, MycelialStalkerModel::createBodyLayer);
        event.registerLayerDefinition(AcidSpitterModel.LAYER_LOCATION, AcidSpitterModel::createBodyLayer);
        event.registerLayerDefinition(BurrowerModel.LAYER_LOCATION, BurrowerModel::createBodyLayer);
        event.registerLayerDefinition(PyroShroomModel.LAYER_LOCATION, PyroShroomModel::createBodyLayer);
        event.registerLayerDefinition(SynapseWeaverModel.LAYER_LOCATION, SynapseWeaverModel::createBodyLayer);
        event.registerLayerDefinition(GoliathCarrierModel.LAYER_LOCATION, GoliathCarrierModel::createBodyLayer);
        event.registerLayerDefinition(ColonyWardenModel.LAYER_LOCATION, ColonyWardenModel::createBodyLayer);
        event.registerLayerDefinition(SporeArchitectModel.LAYER_LOCATION, SporeArchitectModel::createBodyLayer);
        event.registerLayerDefinition(SynapticMimicModel.LAYER_LOCATION, SynapticMimicModel::createBodyLayer);
        event.registerLayerDefinition(SporeBehemothModel.LAYER_LOCATION, SporeBehemothModel::createBodyLayer);
        event.registerLayerDefinition(PurifierDroneModel.LAYER_LOCATION, PurifierDroneModel::createBodyLayer);
        event.registerLayerDefinition(MycelialChimeraModel.LAYER_LOCATION, MycelialChimeraModel::createBodyLayer);
        event.registerLayerDefinition(ColonySymbiontModel.LAYER_LOCATION, ColonySymbiontModel::createBodyLayer);
        event.registerLayerDefinition(HiveCoreModel.LAYER_LOCATION, HiveCoreModel::createBodyLayer);
        event.registerLayerDefinition(ApexMatriarchModel.LAYER_LOCATION, ApexMatriarchModel::createBodyLayer);
        event.registerLayerDefinition(SporeGliderModel.LAYER_LOCATION, SporeGliderModel::createBodyLayer);
        event.registerLayerDefinition(RootKeeperModel.LAYER_LOCATION, RootKeeperModel::createBodyLayer);
        event.registerLayerDefinition(MonumentRenderParts.CRYSTAL_LAYER, MonumentRenderParts::createCrystalLayer);
        event.registerLayerDefinition(
                MonumentRenderParts.TURRET_HEAD_LAYER, MonumentRenderParts::createTurretHeadLayer);
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(
                ModEntities.SPORELING.get(),
                ctx -> buildMobRenderer(
                        ctx, new SporelingModel<>(ctx.bakeLayer(SporelingModel.LAYER_LOCATION)), 0.35F, "sporeling"));
        event.registerEntityRenderer(
                ModEntities.LEECH_PARASITE.get(),
                ctx -> buildMobRenderer(
                        ctx,
                        new LeechParasiteModel<>(ctx.bakeLayer(LeechParasiteModel.LAYER_LOCATION)),
                        0.28F,
                        "leech_parasite"));
        event.registerEntityRenderer(
                ModEntities.CHITIN_BRUTE.get(),
                ctx -> buildMobRenderer(
                        ctx,
                        new ChitinBruteModel<>(ctx.bakeLayer(ChitinBruteModel.LAYER_LOCATION)),
                        0.65F,
                        "chitin_brute"));
        event.registerEntityRenderer(
                ModEntities.MYCELIAL_STALKER.get(),
                ctx -> buildMobRenderer(
                        ctx,
                        new MycelialStalkerModel<>(ctx.bakeLayer(MycelialStalkerModel.LAYER_LOCATION)),
                        0.50F,
                        "mycelial_stalker"));
        event.registerEntityRenderer(
                ModEntities.ACID_SPITTER.get(),
                ctx -> buildMobRenderer(
                        ctx,
                        new AcidSpitterModel<>(ctx.bakeLayer(AcidSpitterModel.LAYER_LOCATION)),
                        0.60F,
                        "acid_spitter"));
        event.registerEntityRenderer(
                ModEntities.BURROWER.get(),
                ctx -> buildMobRenderer(
                        ctx, new BurrowerModel<>(ctx.bakeLayer(BurrowerModel.LAYER_LOCATION)), 0.70F, "burrower"));
        event.registerEntityRenderer(
                ModEntities.PYRO_SHROOM.get(),
                ctx -> buildMobRenderer(
                        ctx,
                        new PyroShroomModel<>(ctx.bakeLayer(PyroShroomModel.LAYER_LOCATION)),
                        0.55F,
                        "pyro_shroom"));
        event.registerEntityRenderer(
                ModEntities.SYNAPSE_WEAVER.get(),
                ctx -> buildMobRenderer(
                        ctx,
                        new SynapseWeaverModel<>(ctx.bakeLayer(SynapseWeaverModel.LAYER_LOCATION)),
                        0.50F,
                        "synapse_weaver"));
        event.registerEntityRenderer(
                ModEntities.GOLIATH_CARRIER.get(),
                ctx -> buildMobRenderer(
                        ctx,
                        new GoliathCarrierModel<>(ctx.bakeLayer(GoliathCarrierModel.LAYER_LOCATION)),
                        1.05F,
                        "goliath_carrier",
                        true,
                        1.10F));
        event.registerEntityRenderer(
                ModEntities.COLONY_WARDEN.get(),
                ctx -> buildMobRenderer(
                        ctx,
                        new ColonyWardenModel<>(ctx.bakeLayer(ColonyWardenModel.LAYER_LOCATION)),
                        1.05F,
                        "colony_warden",
                        true,
                        1.10F));
        event.registerEntityRenderer(
                ModEntities.SPORE_ARCHITECT.get(),
                ctx -> buildMobRenderer(
                        ctx,
                        new SporeArchitectModel<>(ctx.bakeLayer(SporeArchitectModel.LAYER_LOCATION)),
                        0.55F,
                        "spore_architect"));
        event.registerEntityRenderer(
                ModEntities.SYNAPTIC_MIMIC.get(),
                ctx -> buildMobRenderer(
                        ctx,
                        new SynapticMimicModel<>(ctx.bakeLayer(SynapticMimicModel.LAYER_LOCATION)),
                        0.55F,
                        "synaptic_mimic"));
        event.registerEntityRenderer(
                ModEntities.SPORE_BEHEMOTH.get(),
                ctx -> buildMobRenderer(
                        ctx,
                        new SporeBehemothModel<>(ctx.bakeLayer(SporeBehemothModel.LAYER_LOCATION)),
                        1.45F,
                        "spore_behemoth",
                        true,
                        1.45F));
        event.registerEntityRenderer(
                ModEntities.PURIFIER_DRONE.get(),
                ctx -> buildMobRenderer(
                        ctx,
                        new PurifierDroneModel<>(ctx.bakeLayer(PurifierDroneModel.LAYER_LOCATION)),
                        0.40F,
                        "purifier_drone",
                        false,
                        1.0F));
        event.registerEntityRenderer(
                ModEntities.MYCELIAL_CHIMERA.get(),
                ctx -> buildMobRenderer(
                        ctx,
                        new MycelialChimeraModel<>(ctx.bakeLayer(MycelialChimeraModel.LAYER_LOCATION)),
                        0.75F,
                        "mycelial_chimera",
                        true,
                        1.0F));
        event.registerEntityRenderer(ModEntities.COLONY_SYMBIONT.get(), ClientSetup::buildColonySymbiontRenderer);
        event.registerEntityRenderer(
                ModEntities.HIVE_CORE.get(),
                ctx -> buildMobRenderer(
                        ctx,
                        new HiveCoreModel<>(ctx.bakeLayer(HiveCoreModel.LAYER_LOCATION)),
                        1.85F,
                        "hive_core",
                        false,
                        1.70F));
        event.registerEntityRenderer(
                ModEntities.APEX_MATRIARCH.get(),
                ctx -> buildMobRenderer(
                        ctx,
                        new ApexMatriarchModel<>(ctx.bakeLayer(ApexMatriarchModel.LAYER_LOCATION)),
                        2.35F,
                        "apex_matriarch",
                        false,
                        1.90F));
        event.registerEntityRenderer(
                ModEntities.SPORE_GLIDER.get(),
                ctx -> buildMobRenderer(
                        ctx,
                        new SporeGliderModel<>(ctx.bakeLayer(SporeGliderModel.LAYER_LOCATION)),
                        0.45F,
                        "spore_glider",
                        false,
                        1.0F));
        event.registerEntityRenderer(
                ModEntities.SPORE_RAPTOR.get(),
                ctx -> buildMobRenderer(
                        ctx,
                        new SporeGliderModel<>(ctx.bakeLayer(SporeGliderModel.LAYER_LOCATION)),
                        0.55F,
                        "spore_raptor",
                        false,
                        1.0F));
        event.registerEntityRenderer(
                ModEntities.ROOT_KEEPER.get(),
                ctx -> buildMobRenderer(
                        ctx,
                        new RootKeeperModel<>(ctx.bakeLayer(RootKeeperModel.LAYER_LOCATION)),
                        0.78F,
                        "root_keeper",
                        true,
                        1.0F));

        event.registerEntityRenderer(
                ModEntities.ACID_SPIT.get(), ctx -> new GlowOrbProjectileRenderer<>(ctx, ACID_SPIT_TEX, 0.45F));
        event.registerEntityRenderer(
                ModEntities.NEUTRALIZING_SPORE.get(),
                ctx -> new GlowOrbProjectileRenderer<>(ctx, NEUTRALIZING_SPORE_TEX, 0.45F));
        event.registerEntityRenderer(
                ModEntities.PURIFIER_GRENADE.get(),
                ctx -> new GlowOrbProjectileRenderer<>(ctx, PURIFIER_GRENADE_TEX, 0.55F));
        event.registerEntityRenderer(ModEntities.HYPHAL_VEIN.get(), HyphalVeinRenderer::new);

        event.registerBlockEntityRenderer(ModBlockEntities.SYNAPTIC_NODE.get(), SynapticNodeRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.PURIFICATION_TURRET.get(), PurificationTurretRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SYNAPTIC_BENCH.get(), SynapticBenchRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.MONUMENT_FOCUS.get(), MonumentFocusRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SOVEREIGN_NEXUS.get(), SovereignNexusRenderer::new);
    }

    private static <T extends Mob, M extends EntityModel<T>> MobRenderer<T, M> buildMobRenderer(
            EntityRendererProvider.Context ctx, M model, float shadow, String id) {
        return buildMobRenderer(ctx, model, shadow, id, true, 1.0F);
    }

    private static <T extends Mob, M extends EntityModel<T>> MobRenderer<T, M> buildMobRenderer(
            EntityRendererProvider.Context ctx,
            M model,
            float shadow,
            String id,
            boolean rankVariants,
            float renderScale) {
        ResourceLocation baseTex = entityTex(id);
        ResourceLocation mutatedTex = rankVariants ? entityTex(id + "_mutated") : baseTex;
        ResourceLocation eliteTex = rankVariants ? entityTex(id + "_elite") : baseTex;

        ResourceLocation baseEmis = entityEmis(id);
        ResourceLocation mutatedEmis = rankVariants ? entityEmis(id + "_mutated") : baseEmis;
        ResourceLocation eliteEmis = rankVariants ? entityEmis(id + "_elite") : baseEmis;

        MobRenderer<T, M> renderer = new MobRenderer<>(ctx, model, shadow) {
            @Override
            public ResourceLocation getTextureLocation(T entity) {
                if (rankVariants) {
                    EvolutionRank rank = null;
                    if (entity instanceof MycelialMob mycelial) {
                        rank = mycelial.getEvolutionRank();
                    } else if (entity instanceof MycelialChimeraEntity chimera) {
                        rank = chimera.getEvolutionRank();
                    }
                    if (rank == EvolutionRank.MUTATED) {
                        return mutatedTex;
                    }
                    if (rank == EvolutionRank.ELITE) {
                        return eliteTex;
                    }
                }
                return baseTex;
            }

            @Override
            protected void scale(T livingEntity, PoseStack poseStack, float partialTickTime) {
                super.scale(livingEntity, poseStack, partialTickTime);
                if (renderScale != 1.0F) {
                    poseStack.scale(renderScale, renderScale, renderScale);
                }
            }
        };
        if (!Boolean.getBoolean("mycelialmind.animationVisualSmoke")
                || !Boolean.getBoolean("mycelialmind.animationHideEmissive")) {
            renderer.addLayer(new EmissiveOverlayLayer<>(renderer, baseEmis, mutatedEmis, eliteEmis));
        }
        return renderer;
    }

    private static MobRenderer<ColonySymbiontEntity, ColonySymbiontModel<ColonySymbiontEntity>>
            buildColonySymbiontRenderer(EntityRendererProvider.Context ctx) {
        ResourceLocation fallbackTex = entityTex("colony_symbiont");
        RenderType fallbackEmis = RenderType.eyes(entityEmis("colony_symbiont"));
        Map<SymbiontCaste, ResourceLocation> casteTextures = new EnumMap<>(SymbiontCaste.class);
        Map<SymbiontCaste, RenderType> casteEmissives = new EnumMap<>(SymbiontCaste.class);
        for (SymbiontCaste caste : SymbiontCaste.VALUES) {
            String variantId = "colony_symbiont_" + caste.id();
            casteTextures.put(caste, entityTex(variantId));
            casteEmissives.put(caste, RenderType.eyes(entityEmis(variantId)));
        }

        MobRenderer<ColonySymbiontEntity, ColonySymbiontModel<ColonySymbiontEntity>> renderer =
                new MobRenderer<>(
                        ctx, new ColonySymbiontModel<>(ctx.bakeLayer(ColonySymbiontModel.LAYER_LOCATION)), 0.48F) {
                    @Override
                    public ResourceLocation getTextureLocation(ColonySymbiontEntity entity) {
                        SymbiontCaste caste = entity.getCaste();
                        return caste != null ? casteTextures.getOrDefault(caste, fallbackTex) : fallbackTex;
                    }

                    @Override
                    protected void scale(ColonySymbiontEntity entity, PoseStack poseStack, float partialTickTime) {
                        float visualScale = entity.getRank().visualScale();
                        if (visualScale != 1.0F) {
                            poseStack.scale(visualScale, visualScale, visualScale);
                        }
                    }
                };
        if (!Boolean.getBoolean("mycelialmind.animationVisualSmoke")
                || !Boolean.getBoolean("mycelialmind.animationHideEmissive")) {
            renderer.addLayer(new RenderLayer<>(renderer) {
                @Override
                public void render(
                        PoseStack poseStack,
                        MultiBufferSource bufferSource,
                        int packedLight,
                        ColonySymbiontEntity entity,
                        float limbSwing,
                        float limbSwingAmount,
                        float partialTick,
                        float ageInTicks,
                        float netHeadYaw,
                        float headPitch) {
                    if (entity.isInvisible()) {
                        return;
                    }
                    SymbiontCaste caste = entity.getCaste();
                    RenderType activeType =
                            caste != null ? casteEmissives.getOrDefault(caste, fallbackEmis) : fallbackEmis;
                    VertexConsumer vertexConsumer = bufferSource.getBuffer(activeType);
                    this.getParentModel()
                            .renderToBuffer(
                                    poseStack, vertexConsumer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1);
                }
            });
        }
        return renderer;
    }

    private static final class EmissiveOverlayLayer<T extends Mob, M extends EntityModel<T>> extends RenderLayer<T, M> {
        private final RenderType baseRenderType;
        private final RenderType mutatedRenderType;
        private final RenderType eliteRenderType;

        private EmissiveOverlayLayer(
                RenderLayerParent<T, M> parent,
                ResourceLocation baseEmis,
                ResourceLocation mutatedEmis,
                ResourceLocation eliteEmis) {
            super(parent);
            this.baseRenderType = RenderType.eyes(baseEmis);
            this.mutatedRenderType = RenderType.eyes(mutatedEmis);
            this.eliteRenderType = RenderType.eyes(eliteEmis);
        }

        @Override
        public void render(
                PoseStack poseStack,
                MultiBufferSource bufferSource,
                int packedLight,
                T entity,
                float limbSwing,
                float limbSwingAmount,
                float partialTick,
                float ageInTicks,
                float netHeadYaw,
                float headPitch) {
            RenderType activeType = this.baseRenderType;
            float flashProgress = 0.0F;
            EvolutionRank rank = EvolutionRank.BASE;
            if (entity instanceof MycelialMob mycelial) {
                rank = mycelial.getEvolutionRank();
                if (rank == EvolutionRank.MUTATED) {
                    activeType = this.mutatedRenderType;
                } else if (rank == EvolutionRank.ELITE) {
                    activeType = this.eliteRenderType;
                }
                flashProgress = mycelial.getPromotionFlashProgress(partialTick);
            } else if (entity instanceof MycelialChimeraEntity chimera) {
                rank = chimera.getEvolutionRank();
                if (rank == EvolutionRank.MUTATED) {
                    activeType = this.mutatedRenderType;
                } else if (rank == EvolutionRank.ELITE) {
                    activeType = this.eliteRenderType;
                }
                flashProgress = chimera.getPromotionFlashProgress(partialTick);
            }

            VertexConsumer vertexConsumer = bufferSource.getBuffer(activeType);
            this.getParentModel()
                    .renderToBuffer(poseStack, vertexConsumer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1);

            if (flashProgress > 0.0F) {
                int targetRgb = rank == EvolutionRank.ELITE ? 0xFF4D8D : 0xFFC857;
                float tr = ((targetRgb >> 16) & 0xFF) / 255.0F;
                float tg = ((targetRgb >> 8) & 0xFF) / 255.0F;
                float tb = (targetRgb & 0xFF) / 255.0F;
                float mixToRank = 1.0F - flashProgress;
                float intensity = flashProgress;
                int r = Math.min(
                        255, Math.max(0, Math.round((1.0F * flashProgress + tr * mixToRank) * intensity * 255.0F)));
                int g = Math.min(
                        255, Math.max(0, Math.round((1.0F * flashProgress + tg * mixToRank) * intensity * 255.0F)));
                int b = Math.min(
                        255, Math.max(0, Math.round((1.0F * flashProgress + tb * mixToRank) * intensity * 255.0F)));
                int a = Math.min(255, Math.max(0, Math.round(intensity * 255.0F)));
                int flashColor = (a << 24) | (r << 16) | (g << 8) | b;

                VertexConsumer flashConsumer = bufferSource.getBuffer(activeType);
                this.getParentModel()
                        .renderToBuffer(
                                poseStack,
                                flashConsumer,
                                LightTexture.FULL_BRIGHT,
                                OverlayTexture.NO_OVERLAY,
                                flashColor);
            }
        }
    }

    @EventBusSubscriber(modid = MycelialMind.MODID, value = Dist.CLIENT)
    public static final class ClientAtmosphereHandler {
        private static final List<BlockPos> CACHED_THERMAL_CYSTS = new ArrayList<>();
        private static final List<BlockPos> CACHED_THERMAL_TURRETS = new ArrayList<>();
        private static final List<BlockPos> CACHED_THERMAL_NEXUSES = new ArrayList<>();
        private static final List<BlockPos> CACHED_THERMAL_VAULTS = new ArrayList<>();
        private static final List<BlockPos> CACHED_THERMAL_VEINS = new ArrayList<>();
        private static final List<BlockPos> CACHED_THERMAL_BLIND_SPOTS = new ArrayList<>();
        private static final List<BlockPos> CACHED_THERMAL_UPDRAFTS = new ArrayList<>();
        private static final List<BlockPos> CACHED_GARDEN_FLORA = new ArrayList<>();
        private static final DirectMappedPredicateCache<BlockState> GARDEN_FLORA_CANDIDATE_CACHE =
                new DirectMappedPredicateCache<>(
                        128,
                        state -> state.is(ModBlocks.BIOLUMINESCENT_MYCELIAL_CAP.get())
                                || state.is(ModBlocks.SPORE_BULB.get())
                                || state.is(ModBlocks.MYCELIAL_TENDRILS.get()));
        private static int gardenScanTick;
        private static int cystScanTick = 0;
        private static boolean clientSessionActive = false;

        private ClientAtmosphereHandler() {}

        @SubscribeEvent
        public static void onRegisterClientCommands(RegisterClientCommandsEvent event) {
            MycelialClientCommands.register(event);
        }

        @SubscribeEvent
        public static void onItemTooltip(ItemTooltipEvent event) {
            MycelialDataMapTooltips.onItemTooltip(event);
        }

        @SubscribeEvent
        public static void onPlaySound(PlaySoundEvent event) {
            ClientAcousticController.onPlaySound(event);
        }

        @SubscribeEvent
        public static void onPlaySoundSource(PlaySoundSourceEvent event) {
            ClientAcousticController.onPlaySoundSource(event);
        }

        @SubscribeEvent
        public static void onPlayStreamingSource(PlayStreamingSourceEvent event) {
            ClientAcousticController.onPlayStreamingSource(event);
        }

        @SubscribeEvent
        public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
            ClientJuiceController.applyCameraShake(event);
        }

        @SubscribeEvent
        public static void onComputeFov(ViewportEvent.ComputeFov event) {
            ClientJuiceController.applyFovPulse(event);
        }

        @SubscribeEvent
        public static void onComputeFogColor(ViewportEvent.ComputeFogColor event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null
                    && mc.player != null
                    && mc.level.dimension().equals(ModDimensions.DEEP_MYCELIUM_LEVEL)) {
                HomeostasisStage stage = ClientHiveCache.getHomeostasisStage();
                if (stage != HomeostasisStage.STABLE) {
                    if (mc.player.hasEffect(ModEffects.SYNAPTIC_VISION)) {
                        event.setRed(event.getRed() * 0.55F + 0.08F * 0.45F);
                        event.setGreen(event.getGreen() * 0.55F + 0.24F * 0.45F);
                        event.setBlue(event.getBlue() * 0.55F + 0.30F * 0.45F);
                        return;
                    }
                    if (stage == HomeostasisStage.IMMUNE_RESPONSE) {
                        event.setRed(event.getRed() * 0.18F + 0.22F * 0.82F);
                        event.setGreen(event.getGreen() * 0.18F + 0.30F * 0.82F);
                        event.setBlue(event.getBlue() * 0.18F + 0.14F * 0.82F);
                        return;
                    }
                    event.setRed(event.getRed() * 0.55F + 0.26F * 0.45F);
                    event.setGreen(event.getGreen() * 0.55F + 0.20F * 0.45F);
                    event.setBlue(event.getBlue() * 0.55F + 0.32F * 0.45F);
                    return;
                }
            }
            if (ClientHiveCache.getFungalTideSecondsRemaining() > 0 && !ClientHiveCache.isInProtectedZone()) {
                event.setRed(event.getRed() * 0.35F + 0.26F * 0.65F);
                event.setGreen(event.getGreen() * 0.35F + 0.08F * 0.65F);
                event.setBlue(event.getBlue() * 0.35F + 0.40F * 0.65F);
            }
        }

        @SubscribeEvent
        public static void onRenderFog(ViewportEvent.RenderFog event) {
            Minecraft mc = Minecraft.getInstance();
            boolean irisActive = com.alex.mycelialmind.compat.iris.MycelialIrisCompat.isShaderPackInUse();
            double fogScale = MycelialClientConfig.sporeFogDensityScale();
            if (mc.level != null
                    && mc.player != null
                    && mc.level.dimension().equals(ModDimensions.DEEP_MYCELIUM_LEVEL)) {
                HomeostasisStage stage = ClientHiveCache.getHomeostasisStage();
                if (stage != HomeostasisStage.STABLE) {
                    boolean thermal = mc.player.hasEffect(ModEffects.SYNAPTIC_VISION);
                    var range = DimensionalHomeostasisEngine.computeSporeFogRange(
                            stage, ClientHiveCache.getHomeostasisStress(), thermal, irisActive);
                    if (range != null) {
                        float scaledFar = MycelialClientConfig.computeScaledFogFarPlane(
                                range.farPlane(), range.nearPlane(), fogScale);
                        event.setNearPlaneDistance(Math.min(event.getNearPlaneDistance(), range.nearPlane()));
                        event.setFarPlaneDistance(Math.min(event.getFarPlaneDistance(), scaledFar));
                        event.setCanceled(true);
                        return;
                    }
                }
            }
            if (ClientHiveCache.getFungalTideSecondsRemaining() > 0 && !ClientHiveCache.isInProtectedZone()) {
                float near = irisActive ? 12.0F : 8.0F;
                float far = MycelialClientConfig.computeScaledFogFarPlane(irisActive ? 96.0F : 72.0F, near, fogScale);
                event.setNearPlaneDistance(Math.min(event.getNearPlaneDistance(), near));
                event.setFarPlaneDistance(Math.min(event.getFarPlaneDistance(), far));
                event.setCanceled(true);
            }
        }

        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || mc.player == null) {
                if (clientSessionActive) {
                    resetClientSessionState();
                }
                return;
            }
            clientSessionActive = true;
            ClientAcousticController.onClientTick(mc);
            ClientSoundscapeDirector.onClientTick(mc);
            if (mc.screen == null) {
                handleClientKeyBindings(mc);
            }
            if (mc.isPaused()) {
                return;
            }
            ClientJuiceController.tick(mc.player);
            if (mc.level.dimension().equals(ModDimensions.DEEP_MYCELIUM_LEVEL)) {
                spawnDeepMyceliumParticles(mc);
            }
            if (mc.player.hasEffect(ModEffects.SYNAPTIC_VISION)) {
                scanSynapticVisionTargets(mc);
            } else {
                clearSynapticVisionCachesIfNeeded();
            }
        }

        @SubscribeEvent
        public static void onClientLoggingOut(
                net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
            resetClientSessionState();
        }

        private static void resetClientSessionState() {
            ClientHiveCache.clear();
            ClientSymbiosisCache.clear();
            ClientDiplomacyCache.clear();
            ClientDiscoveryCache.clear();
            ClientExpeditionCache.clear();
            com.alex.mycelialmind.network.ClientColonyCache.reset();
            com.alex.mycelialmind.network.ClientCycleCache.clear();
            com.alex.mycelialmind.client.hud.DiegeticToastManager.clear();
            com.alex.mycelialmind.client.screen.ClientUnreadCodexTracker.clear();
            ClientSoundscapeDirector.resetSession();
            ClientAcousticController.resetSession();
            ClientJuiceController.reset();
            com.alex.mycelialmind.client.hud.BioScannerHudOverlay.resetAnimationState();
            CACHED_THERMAL_CYSTS.clear();
            CACHED_THERMAL_TURRETS.clear();
            CACHED_THERMAL_NEXUSES.clear();
            CACHED_THERMAL_VAULTS.clear();
            CACHED_THERMAL_VEINS.clear();
            CACHED_THERMAL_BLIND_SPOTS.clear();
            CACHED_THERMAL_UPDRAFTS.clear();
            CACHED_GARDEN_FLORA.clear();
            gardenScanTick = 0;
            cystScanTick = 0;
            clientSessionActive = false;
        }

        private static void handleClientKeyBindings(Minecraft mc) {
            while (MycelialKeyBindings.OPEN_CODEX.consumeClick()) {
                var action = com.alex.mycelialmind.item.MycelialCodexItem.resolveCodexKeyAction(
                        mc.player.isCreative(),
                        com.alex.mycelialmind.item.MycelialCodexItem.hasBioScanner(mc.player),
                        com.alex.mycelialmind.item.MycelialCodexItem.hasNonScannerAccessory(mc.player),
                        com.alex.mycelialmind.item.MycelialCodexItem.hasCodexBookInInventory(mc.player));
                switch (action) {
                    case OPEN_SCANNER -> ClientCodexOpener.openBioCodex();
                    case OPEN_BOOK -> ClientCodexOpener.openBookCodex();
                    case REQUIRE_BOOK -> mc.player.displayClientMessage(
                            Component.translatable("message.mycelialmind.codex_requires_book")
                                    .withStyle(ChatFormatting.YELLOW),
                            true);
                    case REQUIRE_SCANNER -> mc.player.displayClientMessage(
                            Component.translatable("message.mycelialmind.codex_requires_scanner")
                                    .withStyle(ChatFormatting.YELLOW),
                            true);
                }
            }
            while (MycelialKeyBindings.TOGGLE_HUD_COMPACT.consumeClick()) {
                boolean next = !MycelialClientConfig.isHudCompact();
                if (MycelialClientConfig.SPEC.isLoaded()) {
                    MycelialClientConfig.HUD_COMPACT_MODE.set(next);
                    MycelialClientConfig.SPEC.save();
                }
                mc.player.displayClientMessage(
                        Component.translatable(
                                        next
                                                ? "message.mycelialmind.hud_compact_on"
                                                : "message.mycelialmind.hud_compact_off")
                                .withStyle(ChatFormatting.AQUA),
                        true);
            }
        }

        private static void spawnDeepMyceliumParticles(Minecraft mc) {
            HomeostasisStage stage = ClientHiveCache.getHomeostasisStage();
            if (stage == HomeostasisStage.STABLE) {
                return;
            }
            int count = stage == HomeostasisStage.IMMUNE_RESPONSE ? 6 : 2;
            var rng = mc.level.random;
            var particle = stage == HomeostasisStage.IMMUNE_RESPONSE
                    ? ModParticles.SPORE_FALL.get()
                    : ModParticles.NECROTIC_MIST.get();
            for (int i = 0; i < count; i++) {
                double px = mc.player.getX() + (rng.nextDouble() - 0.5D) * 16.0D;
                double py = mc.player.getY() + (rng.nextDouble() - 0.3D) * 7.0D;
                double pz = mc.player.getZ() + (rng.nextDouble() - 0.5D) * 16.0D;
                mc.level.addParticle(particle, px, py, pz, 0.0D, -0.02D, 0.0D);
            }
        }

        private static void scanSynapticVisionTargets(Minecraft mc) {
            if (++gardenScanTick >= 40) {
                gardenScanTick = 0;
                scanGardenFlora(mc);
            }
            if (++cystScanTick >= 10) {
                cystScanTick = 0;
                scanThermalTargets(mc);
            }
        }

        @FunctionalInterface
        private interface SectionBlockVisitor {
            void visit(int wx, int wy, int wz, BlockState state, BlockPos.MutableBlockPos scratch);
        }

        private static void scanGardenFlora(Minecraft mc) {
            CACHED_GARDEN_FLORA.clear();
            BlockPos garden = ClientExpeditionCache.getActivePos();
            if (garden == null
                    || ClientExpeditionCache.getOutcomeId() != 2
                    || !mc.level.dimension().equals(ModDimensions.DEEP_MYCELIUM_LEVEL)
                    || !mc.level.hasChunkAt(garden)
                    || !mc.level.getBlockState(garden).is(ModBlocks.SYMBIOTIC_NODE.get())
                    || garden.distSqr(mc.player.blockPosition()) > 48 * 48) {
                return;
            }
            int gx = garden.getX();
            int gy = garden.getY();
            int gz = garden.getZ();
            BlockPos.MutableBlockPos mutablePos = new BlockPos.MutableBlockPos();
            forEachNonAirBlockInBox(
                    mc,
                    gx - 24,
                    gx + 24,
                    Math.max(mc.level.getMinBuildHeight(), gy - 24),
                    Math.min(mc.level.getMaxBuildHeight() - 1, gy + 24),
                    gz - 24,
                    gz + 24,
                    mutablePos,
                    (wx, wy, wz, state, scratch) -> {
                        int dx = wx - gx;
                        int dy = wy - gy;
                        int dz = wz - gz;
                        if (dx * dx + dy * dy + dz * dz <= 24 * 24 && GARDEN_FLORA_CANDIDATE_CACHE.get(state)) {
                            scratch.set(wx, wy, wz);
                            if (ModBlocks.RECLAIMED_BLOOM
                                    .get()
                                    .defaultBlockState()
                                    .canSurvive(mc.level, scratch)) {
                                CACHED_GARDEN_FLORA.add(scratch.immutable());
                            }
                        }
                    });
        }

        private static void scanThermalTargets(Minecraft mc) {
            CACHED_THERMAL_CYSTS.clear();
            CACHED_THERMAL_TURRETS.clear();
            CACHED_THERMAL_NEXUSES.clear();
            CACHED_THERMAL_VAULTS.clear();
            CACHED_THERMAL_VEINS.clear();
            CACHED_THERMAL_BLIND_SPOTS.clear();
            CACHED_THERMAL_UPDRAFTS.clear();
            BlockPos origin = mc.player.blockPosition();
            for (HyphalVeinEntity veinEntity :
                    mc.level.getEntitiesOfClass(HyphalVeinEntity.class, new AABB(origin).inflate(14.0D))) {
                if (CACHED_THERMAL_VEINS.size() >= 32) {
                    break;
                }
                if (veinEntity.isCharged() || veinEntity.getEffectiveStrength() >= 2) {
                    CACHED_THERMAL_VEINS.add(
                            BlockPos.containing(veinEntity.getMidpointNode()).immutable());
                }
            }
            BlockPos.MutableBlockPos mutablePos = new BlockPos.MutableBlockPos();
            forEachNonAirBlockInBox(
                    mc,
                    origin.getX() - 14,
                    origin.getX() + 14,
                    Math.max(mc.level.getMinBuildHeight(), origin.getY() - 6),
                    Math.min(mc.level.getMaxBuildHeight() - 1, origin.getY() + 6),
                    origin.getZ() - 14,
                    origin.getZ() + 14,
                    mutablePos,
                    (wx, wy, wz, state, scratch) -> {
                        scratch.set(wx, wy, wz);
                        classifyThermalBlock(mc, scratch, state);
                    });
        }

        private static void forEachNonAirBlockInBox(
                Minecraft mc,
                int minX,
                int maxX,
                int minY,
                int maxY,
                int minZ,
                int maxZ,
                BlockPos.MutableBlockPos mutablePos,
                SectionBlockVisitor visitor) {
            if (minY > maxY) {
                return;
            }
            int minSecIdx = mc.level.getSectionIndex(minY);
            int maxSecIdx = mc.level.getSectionIndex(maxY);
            var chunkSource = mc.level.getChunkSource();
            for (int cx = minX >> 4; cx <= (maxX >> 4); cx++) {
                for (int cz = minZ >> 4; cz <= (maxZ >> 4); cz++) {
                    LevelChunk chunk = chunkSource.getChunkNow(cx, cz);
                    if (chunk != null) {
                        visitChunkSections(
                                mc,
                                chunk,
                                minX,
                                maxX,
                                minY,
                                maxY,
                                minZ,
                                maxZ,
                                minSecIdx,
                                maxSecIdx,
                                mutablePos,
                                visitor);
                    }
                }
            }
        }

        private static void visitChunkSections(
                Minecraft mc,
                LevelChunk chunk,
                int minX,
                int maxX,
                int minY,
                int maxY,
                int minZ,
                int maxZ,
                int minSecIdx,
                int maxSecIdx,
                BlockPos.MutableBlockPos mutablePos,
                SectionBlockVisitor visitor) {
            LevelChunkSection[] sections = chunk.getSections();
            int baseX = chunk.getPos().getMinBlockX();
            int baseZ = chunk.getPos().getMinBlockZ();
            int xStart = Math.max(0, minX - baseX);
            int xEnd = Math.min(15, maxX - baseX);
            int zStart = Math.max(0, minZ - baseZ);
            int zEnd = Math.min(15, maxZ - baseZ);
            for (int secIdx = minSecIdx; secIdx <= maxSecIdx; secIdx++) {
                if (secIdx < 0 || secIdx >= sections.length) {
                    continue;
                }
                LevelChunkSection section = sections[secIdx];
                if (section == null || section.hasOnlyAir()) {
                    continue;
                }
                int baseY = mc.level.getSectionYFromSectionIndex(secIdx) << 4;
                visitSingleSection(
                        section,
                        baseX,
                        baseY,
                        baseZ,
                        xStart,
                        xEnd,
                        Math.max(0, minY - baseY),
                        Math.min(15, maxY - baseY),
                        zStart,
                        zEnd,
                        mutablePos,
                        visitor);
            }
        }

        private static void visitSingleSection(
                LevelChunkSection section,
                int baseX,
                int baseY,
                int baseZ,
                int xStart,
                int xEnd,
                int yStart,
                int yEnd,
                int zStart,
                int zEnd,
                BlockPos.MutableBlockPos mutablePos,
                SectionBlockVisitor visitor) {
            for (int ly = yStart; ly <= yEnd; ly++) {
                int wy = baseY + ly;
                for (int lz = zStart; lz <= zEnd; lz++) {
                    int wz = baseZ + lz;
                    for (int lx = xStart; lx <= xEnd; lx++) {
                        BlockState st = section.getBlockState(lx, ly, lz);
                        if (!st.isAir()) {
                            visitor.visit(baseX + lx, wy, wz, st, mutablePos);
                        }
                    }
                }
            }
        }

        private static void classifyThermalBlock(Minecraft mc, BlockPos p, BlockState st) {
            if (st.is(ModBlocks.ANTIBODY_CYST.get()) && CACHED_THERMAL_CYSTS.size() < 48) {
                CACHED_THERMAL_CYSTS.add(p.immutable());
            } else if (st.is(ModBlocks.PURIFICATION_TURRET.get()) && CACHED_THERMAL_TURRETS.size() < 24) {
                CACHED_THERMAL_TURRETS.add(p.immutable());
            } else if (st.is(ModBlocks.SOVEREIGN_NEXUS.get()) && CACHED_THERMAL_NEXUSES.size() < 8) {
                CACHED_THERMAL_NEXUSES.add(p.immutable());
            } else if (st.is(ModBlocks.SPORE_UPDRAFT_VENT.get()) && CACHED_THERMAL_UPDRAFTS.size() < 16) {
                CACHED_THERMAL_UPDRAFTS.add(p.immutable());
            } else if (st.is(net.minecraft.world.level.block.Blocks.CHEST)
                    && CACHED_THERMAL_VAULTS.size() < 8
                    && com.alex.mycelialmind.item.BioScannerItem.isSealedVaultChest(mc.level, p)) {
                CACHED_THERMAL_VAULTS.add(p.immutable());
            } else if (st.is(ModBlocks.SPORE_BULB.get())
                    && CACHED_THERMAL_BLIND_SPOTS.size() < 8
                    && isBlindSpotThermalCore(mc.level, p)) {
                CACHED_THERMAL_BLIND_SPOTS.add(p.immutable());
            }
        }

        private static void clearSynapticVisionCachesIfNeeded() {
            if (CACHED_THERMAL_CYSTS.isEmpty()
                    && CACHED_THERMAL_TURRETS.isEmpty()
                    && CACHED_THERMAL_NEXUSES.isEmpty()
                    && CACHED_THERMAL_VAULTS.isEmpty()
                    && CACHED_THERMAL_VEINS.isEmpty()
                    && CACHED_THERMAL_BLIND_SPOTS.isEmpty()
                    && CACHED_THERMAL_UPDRAFTS.isEmpty()
                    && CACHED_GARDEN_FLORA.isEmpty()) {
                return;
            }
            CACHED_THERMAL_CYSTS.clear();
            CACHED_THERMAL_TURRETS.clear();
            CACHED_THERMAL_NEXUSES.clear();
            CACHED_THERMAL_VAULTS.clear();
            CACHED_THERMAL_VEINS.clear();
            CACHED_THERMAL_BLIND_SPOTS.clear();
            CACHED_THERMAL_UPDRAFTS.clear();
            CACHED_GARDEN_FLORA.clear();
            gardenScanTick = 0;
            cystScanTick = 0;
        }

        @SubscribeEvent
        public static void onRenderLevelStage(RenderLevelStageEvent event) {
            if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || mc.player == null || !mc.player.hasEffect(ModEffects.SYNAPTIC_VISION)) {
                return;
            }
            PoseStack poseStack = event.getPoseStack();
            Vec3 cam = event.getCamera().getPosition();
            MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
            VertexConsumer lineConsumer = bufferSource.getBuffer(RenderType.lines());
            float pulse = 0.78F + 0.22F * (float) Math.sin(mc.level.getGameTime() * 0.25D);

            poseStack.pushPose();
            poseStack.translate(-cam.x, -cam.y, -cam.z);
            Frustum frustum = event.getFrustum();
            var look = event.getCamera().getLookVector();
            float lookX = look.x();
            float lookY = look.y();
            float lookZ = look.z();
            renderSynapticEntityOutlines(mc, poseStack, lineConsumer, frustum, pulse);
            renderSynapticNodeAndPylonOutlines(mc, poseStack, lineConsumer, cam, lookX, lookY, lookZ);
            renderCachedThermalOutlines(poseStack, lineConsumer, mc, cam, lookX, lookY, lookZ, pulse);
            poseStack.popPose();
            flushLinesWithoutFog(bufferSource);
        }

        private static void renderSynapticEntityOutlines(
                Minecraft mc, PoseStack poseStack, VertexConsumer lineConsumer, Frustum frustum, float pulse) {
            AABB scanBox = mc.player.getBoundingBox().inflate(32.0D);
            for (Entity entity : mc.level.getEntities(mc.player, scanBox, e -> e.isAlive())) {
                if (!frustum.isVisible(entity.getBoundingBox())) {
                    continue;
                }
                if (entity instanceof MycelialMob mob) {
                    renderMycelialMobOutline(poseStack, lineConsumer, mob, pulse);
                    renderBossMultipartOutlines(poseStack, lineConsumer, mob, pulse);
                } else if (entity instanceof Monster) {
                    renderInflatedBox(
                            poseStack, lineConsumer, entity.getBoundingBox(), 0.06D, 1.0F, 0.28F * pulse, 0.16F, 0.92F);
                } else if (isAlliedOrNeutralOutlineEntity(entity)) {
                    renderInflatedBox(
                            poseStack, lineConsumer, entity.getBoundingBox(), 0.05D, 0.20F, 0.95F, 0.72F, 0.85F);
                } else if (entity instanceof com.alex.mycelialmind.entity.SporeGliderEntity) {
                    renderInflatedBox(
                            poseStack,
                            lineConsumer,
                            entity.getBoundingBox(),
                            0.05D,
                            0.22F,
                            0.95F * pulse,
                            0.78F,
                            0.88F);
                }
            }
        }

        private static boolean isAlliedOrNeutralOutlineEntity(Entity entity) {
            return entity instanceof PurifierDroneEntity
                    || entity instanceof MycelialChimeraEntity
                    || entity instanceof com.alex.mycelialmind.entity.ColonySymbiontEntity
                    || entity instanceof Player;
        }

        private static void renderMycelialMobOutline(
                PoseStack poseStack, VertexConsumer lineConsumer, MycelialMob mob, float pulse) {
            AABB box = mob.getBoundingBox();
            if (mob instanceof com.alex.mycelialmind.entity.SynapticMimicEntity mimic) {
                renderInflatedBox(poseStack, lineConsumer, box, 0.11D, 0.95F, 0.18F * pulse, 1.0F, 0.98F);
                if (!mimic.isUnmasked()) {
                    renderInflatedBox(poseStack, lineConsumer, box, 0.15D, 1.0F, 0.55F, 0.95F, 0.90F);
                }
                return;
            }
            if (mob instanceof com.alex.mycelialmind.entity.MycelialBossMob bossMob
                    && bossMob.getCombatState()
                            == com.alex.mycelialmind.hive.BossCombatArchitectureEngine.BossCombatState.WINDUP) {
                renderInflatedBox(poseStack, lineConsumer, box, 0.14D, 1.0F, 0.36F * pulse, 0.08F, 0.98F);
                return;
            }
            if (mob.isPrimordialVariant()) {
                renderInflatedBox(poseStack, lineConsumer, box, 0.12D, 0.72F, 1.0F, 0.22F * pulse, 0.98F);
                return;
            }
            if (mob.getCommandRole() == SynapticCommandSystem.CommandRole.LEADER && !mob.isDesynced()) {
                renderInflatedBox(poseStack, lineConsumer, box, 0.10D, 0.96F, 0.76F * pulse, 0.24F, 0.96F);
                return;
            }
            renderInflatedBox(poseStack, lineConsumer, box, 0.06D, 1.0F, 0.28F * pulse, 0.16F, 0.92F);
        }

        private static void renderBossMultipartOutlines(
                PoseStack poseStack, VertexConsumer lineConsumer, MycelialMob mob, float pulse) {
            if (!mob.isMultipartEntity() || mob.getParts() == null) {
                return;
            }
            boolean bossCarapaceBroken =
                    mob instanceof com.alex.mycelialmind.entity.MycelialBossMob bossMob && bossMob.isCarapaceBroken();
            for (net.neoforged.neoforge.entity.PartEntity<?> part : mob.getParts()) {
                if (part instanceof com.alex.mycelialmind.entity.MycelialBossPart bossPart) {
                    renderSingleBossPartOutline(poseStack, lineConsumer, bossPart, bossCarapaceBroken, pulse);
                }
            }
        }

        private static void renderSingleBossPartOutline(
                PoseStack poseStack,
                VertexConsumer lineConsumer,
                com.alex.mycelialmind.entity.MycelialBossPart bossPart,
                boolean bossCarapaceBroken,
                float pulse) {
            AABB box = bossPart.getBoundingBox();
            if (bossPart.getRole() == com.alex.mycelialmind.entity.MycelialBossPart.PartRole.WEAK_POINT) {
                if (bossCarapaceBroken) {
                    renderInflatedBox(poseStack, lineConsumer, box, 0.10D, 1.0F, 0.85F * pulse, 0.16F, 1.0F);
                } else {
                    renderInflatedBox(poseStack, lineConsumer, box, 0.04D, 1.0F, 0.20F, 0.90F * pulse, 0.96F);
                }
                return;
            }
            if (bossCarapaceBroken) {
                renderInflatedBox(poseStack, lineConsumer, box, 0.01D, 0.55F, 0.35F, 0.25F, 0.35F);
            } else {
                renderInflatedBox(poseStack, lineConsumer, box, 0.02D, 0.75F, 0.55F, 0.25F, 0.85F);
            }
        }

        private static void renderSynapticNodeAndPylonOutlines(
                Minecraft mc,
                PoseStack poseStack,
                VertexConsumer lineConsumer,
                Vec3 cam,
                float lookX,
                float lookY,
                float lookZ) {
            BlockPos playerPos = mc.player.blockPosition();
            for (var marker : ClientHiveCache.getNearbyNodes()) {
                BlockPos np = marker.pos();
                if (np.distSqr(playerPos) > 36.0D * 36.0D || !isBlockInFrontOfCamera(np, cam, lookX, lookY, lookZ)) {
                    continue;
                }
                if (marker.type() == SynapticNodeType.SYMBIOTIC) {
                    renderBlockOutline(poseStack, lineConsumer, np, 0.03D, 0.25F, 1.0F, 0.45F, 0.85F);
                } else {
                    renderBlockOutline(poseStack, lineConsumer, np, 0.03D, 0.85F, 0.25F, 1.0F, 0.82F);
                }
            }
            for (BlockPos pylonPos : ClientHiveCache.getNearbyPylons()) {
                if (pylonPos.distSqr(playerPos) > 36.0D * 36.0D
                        || !isBlockInFrontOfCamera(pylonPos, cam, lookX, lookY, lookZ)) {
                    continue;
                }
                boolean smothered = AntibodyCystBlock.countAdjacentCysts(mc.level, pylonPos)
                        >= DimensionalHomeostasisEngine.SMOTHER_FACE_THRESHOLD;
                if (smothered) {
                    renderBlockOutline(poseStack, lineConsumer, pylonPos, 0.04D, 1.0F, 0.25F, 0.20F, 0.90F);
                } else {
                    renderBlockOutline(poseStack, lineConsumer, pylonPos, 0.04D, 0.20F, 0.95F, 1.0F, 0.88F);
                }
            }
        }

        private static void renderCachedThermalOutlines(
                PoseStack poseStack,
                VertexConsumer lineConsumer,
                Minecraft mc,
                Vec3 cam,
                float lookX,
                float lookY,
                float lookZ,
                float pulse) {
            for (BlockPos cystPos : CACHED_THERMAL_CYSTS) {
                if (isBlockInFrontOfCamera(cystPos, cam, lookX, lookY, lookZ)) {
                    renderBlockOutline(poseStack, lineConsumer, cystPos, 0.01D, 1.0F, 0.76F, 0.15F, 0.75F);
                }
            }
            for (BlockPos turretPos : CACHED_THERMAL_TURRETS) {
                if (!isBlockInFrontOfCamera(turretPos, cam, lookX, lookY, lookZ)) {
                    continue;
                }
                boolean jammed = mc.level.getBlockEntity(turretPos) instanceof PurificationTurretBlockEntity tbe
                        && tbe.isJammed();
                if (jammed) {
                    renderBlockOutline(poseStack, lineConsumer, turretPos, 0.04D, 1.0F, 0.45F * pulse, 0.10F, 0.92F);
                } else {
                    renderBlockOutline(poseStack, lineConsumer, turretPos, 0.04D, 0.20F, 0.95F, 1.0F, 0.85F);
                }
            }
            for (BlockPos nexusPos : CACHED_THERMAL_NEXUSES) {
                if (isBlockInFrontOfCamera(nexusPos, cam, lookX, lookY, lookZ)) {
                    renderBlockOutline(poseStack, lineConsumer, nexusPos, 0.06D, 0.30F, 1.0F, 0.78F * pulse, 0.92F);
                }
            }
            for (BlockPos vaultPos : CACHED_THERMAL_VAULTS) {
                if (isBlockInFrontOfCamera(vaultPos, cam, lookX, lookY, lookZ)) {
                    renderBlockOutline(poseStack, lineConsumer, vaultPos, 0.05D, 1.0F, 0.84F * pulse, 0.18F, 0.95F);
                }
            }
            for (BlockPos veinPos : CACHED_THERMAL_VEINS) {
                if (!isBlockInFrontOfCamera(veinPos, cam, lookX, lookY, lookZ)) {
                    continue;
                }
                LevelRenderer.renderLineBox(
                        poseStack,
                        lineConsumer,
                        veinPos.getX(),
                        veinPos.getY(),
                        veinPos.getZ(),
                        veinPos.getX() + 1.0D,
                        veinPos.getY() + 0.12D,
                        veinPos.getZ() + 1.0D,
                        0.68F,
                        0.22F * pulse,
                        1.0F,
                        0.85F);
            }
            for (BlockPos blindPos : CACHED_THERMAL_BLIND_SPOTS) {
                if (isBlockInFrontOfCamera(blindPos, cam, lookX, lookY, lookZ)) {
                    renderBlockOutline(poseStack, lineConsumer, blindPos, 0.06D, 1.0F, 0.18F, 0.72F * pulse, 0.96F);
                }
            }
            for (BlockPos updraftPos : CACHED_THERMAL_UPDRAFTS) {
                if (isBlockInFrontOfCamera(updraftPos, cam, lookX, lookY, lookZ)) {
                    renderBlockOutline(poseStack, lineConsumer, updraftPos, 0.05D, 0.20F, 0.92F * pulse, 0.96F, 0.92F);
                }
            }
            for (BlockPos flora : CACHED_GARDEN_FLORA) {
                if (isBlockInFrontOfCamera(flora, cam, lookX, lookY, lookZ)) {
                    renderBlockOutline(poseStack, lineConsumer, flora, 0.05D, 0.35F, 1.0F, 0.35F, 0.95F);
                }
            }
        }

        private static boolean isBlockInFrontOfCamera(BlockPos pos, Vec3 cam, float lookX, float lookY, float lookZ) {
            double dx = (pos.getX() + 0.5D) - cam.x;
            double dy = (pos.getY() + 0.5D) - cam.y;
            double dz = (pos.getZ() + 0.5D) - cam.z;
            return (dx * lookX + dy * lookY + dz * lookZ) >= -1.75D;
        }

        private static void renderInflatedBox(
                PoseStack poseStack,
                VertexConsumer lineConsumer,
                AABB box,
                double inflate,
                float r,
                float g,
                float b,
                float a) {
            LevelRenderer.renderLineBox(
                    poseStack,
                    lineConsumer,
                    box.minX - inflate,
                    box.minY - inflate,
                    box.minZ - inflate,
                    box.maxX + inflate,
                    box.maxY + inflate,
                    box.maxZ + inflate,
                    r,
                    g,
                    b,
                    a);
        }

        private static void renderBlockOutline(
                PoseStack poseStack,
                VertexConsumer lineConsumer,
                BlockPos pos,
                double inflate,
                float r,
                float g,
                float b,
                float a) {
            LevelRenderer.renderLineBox(
                    poseStack,
                    lineConsumer,
                    pos.getX() - inflate,
                    pos.getY() - inflate,
                    pos.getZ() - inflate,
                    pos.getX() + 1.0D + inflate,
                    pos.getY() + 1.0D + inflate,
                    pos.getZ() + 1.0D + inflate,
                    r,
                    g,
                    b,
                    a);
        }

        private static void flushLinesWithoutFog(MultiBufferSource.BufferSource bufferSource) {
            float prevFogStart = RenderSystem.getShaderFogStart();
            float prevFogEnd = RenderSystem.getShaderFogEnd();
            RenderSystem.setShaderFogStart(Float.MAX_VALUE);
            RenderSystem.setShaderFogEnd(Float.MAX_VALUE);
            try {
                bufferSource.endBatch(RenderType.lines());
            } finally {
                RenderSystem.setShaderFogStart(prevFogStart);
                RenderSystem.setShaderFogEnd(prevFogEnd);
            }
        }

        private static boolean isBlindSpotThermalCore(net.minecraft.world.level.Level level, BlockPos pos) {
            return !level.getEntitiesOfClass(HyphalVeinEntity.class, new AABB(pos).inflate(2.2D))
                    .isEmpty();
        }
    }
}
