package com.alex.mycelialmind.compat.jade;

import com.alex.mycelialmind.MycelialMind;
import com.alex.mycelialmind.block.AntibodyCystBlock;
import com.alex.mycelialmind.block.BioluminescentMycelialCapBlock;
import com.alex.mycelialmind.block.EphemeralChitinBlock;
import com.alex.mycelialmind.block.HiveAltarBlock;
import com.alex.mycelialmind.block.IncubatorNodeBlock;
import com.alex.mycelialmind.block.LuminescentAmberVeinBlock;
import com.alex.mycelialmind.block.MatriarchAltarBlock;
import com.alex.mycelialmind.block.MycelialNodeBlock;
import com.alex.mycelialmind.block.MycelialRiftBlock;
import com.alex.mycelialmind.block.MycelialTendrilsBlock;
import com.alex.mycelialmind.block.PurificationPylonBlock;
import com.alex.mycelialmind.block.PurificationTurretBlock;
import com.alex.mycelialmind.block.ReclaimedBloomBlock;
import com.alex.mycelialmind.block.RootCapShelfBlock;
import com.alex.mycelialmind.block.RootSapMossBlock;
import com.alex.mycelialmind.block.SentinelNodeBlock;
import com.alex.mycelialmind.block.SovereignNexusBlock;
import com.alex.mycelialmind.block.SporeBulbBlock;
import com.alex.mycelialmind.block.SporeUpdraftVentBlock;
import com.alex.mycelialmind.block.SporeVentBlock;
import com.alex.mycelialmind.block.SymbioticNodeBlock;
import com.alex.mycelialmind.block.SynapticResearchBenchBlock;
import com.alex.mycelialmind.block.entity.MonumentFocusBlockEntity;
import com.alex.mycelialmind.block.entity.PurificationTurretBlockEntity;
import com.alex.mycelialmind.block.entity.SovereignNexusBlockEntity;
import com.alex.mycelialmind.block.entity.SynapticBenchBlockEntity;
import com.alex.mycelialmind.block.entity.SynapticNodeBlockEntity;
import com.alex.mycelialmind.colony.ColonySymbioticResonance;
import com.alex.mycelialmind.colony.SovereignColonyData;
import com.alex.mycelialmind.colony.SovereignColonySavedData;
import com.alex.mycelialmind.config.MycelialConfig;
import com.alex.mycelialmind.entity.ColonySymbiontEntity;
import com.alex.mycelialmind.entity.HyphalVeinEntity;
import com.alex.mycelialmind.entity.MycelialChimeraEntity;
import com.alex.mycelialmind.entity.MycelialMob;
import com.alex.mycelialmind.entity.PurifierDroneEntity;
import com.alex.mycelialmind.entity.SporeGliderEntity;
import com.alex.mycelialmind.entity.SynapticMimicEntity;
import com.alex.mycelialmind.hive.EvolutionRank;
import com.alex.mycelialmind.hive.SynapticCommandSystem;
import com.alex.mycelialmind.network.ClientDiscoveryCache;
import com.alex.mycelialmind.network.ClientExpeditionCache;
import com.alex.mycelialmind.registry.ModEffects;
import com.alex.mycelialmind.util.MycelialText;
import com.alex.mycelialmind.world.ChunkEpigeneticsData;
import com.alex.mycelialmind.world.DimensionalHomeostasisEngine;
import com.alex.mycelialmind.world.SynapticNodeType;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

/**
 * Optional Jade integration exposing localized live Hive entity and block telemetry.
 */
@WailaPlugin
public final class MycelialJadePlugin implements IWailaPlugin {
    public static final ResourceLocation ENTITY_UID =
            ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "entity_info");
    public static final ResourceLocation BLOCK_UID =
            ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "block_info");
    public static final ResourceLocation NEXUS_DATA_UID =
            ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "nexus_data");
    public static final ResourceLocation EPIGENETICS_DATA_UID =
            ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "epigenetics_data");

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(NexusServerDataProvider.INSTANCE, SovereignNexusBlockEntity.class);
        registration.registerBlockDataProvider(EpigeneticsServerDataProvider.INSTANCE, SynapticNodeBlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerEntityComponent(EntityProvider.INSTANCE, MycelialMob.class);
        registration.registerEntityComponent(EntityProvider.INSTANCE, MycelialChimeraEntity.class);
        registration.registerEntityComponent(EntityProvider.INSTANCE, PurifierDroneEntity.class);
        registration.registerEntityComponent(EntityProvider.INSTANCE, ColonySymbiontEntity.class);
        registration.registerEntityComponent(EntityProvider.INSTANCE, SporeGliderEntity.class);
        registration.registerEntityComponent(EntityProvider.INSTANCE, HyphalVeinEntity.class);

        registration.registerBlockComponent(BlockProvider.INSTANCE, MycelialNodeBlock.class);
        registration.registerBlockComponent(BlockProvider.INSTANCE, IncubatorNodeBlock.class);
        registration.registerBlockComponent(BlockProvider.INSTANCE, SentinelNodeBlock.class);
        registration.registerBlockComponent(BlockProvider.INSTANCE, SymbioticNodeBlock.class);
        registration.registerBlockComponent(BlockProvider.INSTANCE, PurificationTurretBlock.class);
        registration.registerBlockComponent(BlockProvider.INSTANCE, PurificationPylonBlock.class);
        registration.registerBlockComponent(BlockProvider.INSTANCE, AntibodyCystBlock.class);
        registration.registerBlockComponent(BlockProvider.INSTANCE, EphemeralChitinBlock.class);
        registration.registerBlockComponent(BlockProvider.INSTANCE, SynapticResearchBenchBlock.class);
        registration.registerBlockComponent(BlockProvider.INSTANCE, MycelialRiftBlock.class);
        registration.registerBlockComponent(BlockProvider.INSTANCE, HiveAltarBlock.class);
        registration.registerBlockComponent(BlockProvider.INSTANCE, MatriarchAltarBlock.class);
        registration.registerBlockComponent(BlockProvider.INSTANCE, SporeVentBlock.class);
        registration.registerBlockComponent(BlockProvider.INSTANCE, BioluminescentMycelialCapBlock.class);
        registration.registerBlockComponent(BlockProvider.INSTANCE, MycelialTendrilsBlock.class);
        registration.registerBlockComponent(BlockProvider.INSTANCE, SporeBulbBlock.class);
        registration.registerBlockComponent(BlockProvider.INSTANCE, ReclaimedBloomBlock.class);
        registration.registerBlockComponent(BlockProvider.INSTANCE, SovereignNexusBlock.class);
        registration.registerBlockComponent(BlockProvider.INSTANCE, SporeUpdraftVentBlock.class);
        registration.registerBlockComponent(BlockProvider.INSTANCE, RootSapMossBlock.class);
        registration.registerBlockComponent(BlockProvider.INSTANCE, RootCapShelfBlock.class);
        registration.registerBlockComponent(BlockProvider.INSTANCE, LuminescentAmberVeinBlock.class);
    }

    public enum EntityProvider implements IEntityComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
            var entity = accessor.getEntity();
            if (entity instanceof MycelialMob mob) {
                appendMycelialMobTooltip(tooltip, mob);
            } else if (entity instanceof MycelialChimeraEntity chimera) {
                appendChimeraTooltip(tooltip, chimera);
            } else if (entity instanceof PurifierDroneEntity drone) {
                appendDroneTooltip(tooltip, drone);
            } else if (entity instanceof ColonySymbiontEntity symbiont) {
                appendSymbiontTooltip(tooltip, symbiont);
            } else if (entity instanceof SporeGliderEntity) {
                tooltip.add(Component.translatable("jade.mycelialmind.spore_glider_pollinator"));
            } else if (entity instanceof HyphalVeinEntity vein) {
                appendVeinTooltip(tooltip, vein);
            }
        }

        private static void appendMycelialMobTooltip(ITooltip tooltip, MycelialMob mob) {
            if (mob instanceof SynapticMimicEntity mimic && isMimicSpoofingHidden(mimic)) {
                tooltip.add(Component.translatable("jade.mycelialmind.rank", MycelialText.rank(EvolutionRank.BASE)));
                tooltip.add(Component.translatable(
                        "jade.mycelialmind.strain", MycelialText.strain(mimic.getSpoofedStrain())));
                tooltip.add(Component.translatable("jade.mycelialmind.allied_escort"));
                return;
            }
            tooltip.add(Component.translatable("jade.mycelialmind.rank", MycelialText.rank(mob.getEvolutionRank())));
            if (mob.getHiveStrain().isSchismStrain()) {
                tooltip.add(
                        Component.translatable("jade.mycelialmind.strain", MycelialText.strain(mob.getHiveStrain())));
            }
            appendMobTraitsAndSynergies(tooltip, mob);
            appendMobCommandAndExposure(tooltip, mob);
            if (mob instanceof SynapticMimicEntity mimic) {
                appendMimicTooltip(tooltip, mimic);
            }
        }

        private static boolean isMimicSpoofingHidden(SynapticMimicEntity mimic) {
            Minecraft mc = Minecraft.getInstance();
            boolean hasVision = mc.player != null && mc.player.hasEffect(ModEffects.SYNAPTIC_VISION);
            return mimic.isSpoofingAlliance() && !hasVision;
        }

        private static void appendMobTraitsAndSynergies(ITooltip tooltip, MycelialMob mob) {
            appendMobTraitsTooltip(tooltip, mob);
            appendMobSynergiesTooltip(tooltip, mob);
        }

        private static void appendMobTraitsTooltip(ITooltip tooltip, MycelialMob mob) {
            MutableComponent list = com.alex.mycelialmind.compat.MycelialCompatTooltipSupport.formatMobTraitsList(mob);
            if (list != null) {
                tooltip.add(Component.translatable("jade.mycelialmind.traits", list));
            }
        }

        private static void appendMobSynergiesTooltip(ITooltip tooltip, MycelialMob mob) {
            MutableComponent synList =
                    com.alex.mycelialmind.compat.MycelialCompatTooltipSupport.formatMobSynergiesList(mob);
            if (synList != null) {
                tooltip.add(Component.translatable("jade.mycelialmind.synergies", synList));
            }
        }

        private static void appendMobCommandAndExposure(ITooltip tooltip, MycelialMob mob) {
            if (mob.isDesynced()) {
                tooltip.add(Component.translatable(
                        "jade.mycelialmind.desync", (int) Math.ceil(mob.getDesyncTicks() / 20.0)));
            } else if (mob.getCommandRole() == SynapticCommandSystem.CommandRole.LEADER) {
                tooltip.add(Component.translatable("jade.mycelialmind.leader"));
            }
            if (mob.isPhalanxActive()) {
                tooltip.add(Component.translatable("jade.mycelialmind.phalanx"));
            }
            if (mob.isFrenzyActive()) {
                tooltip.add(Component.translatable(
                        "jade.mycelialmind.frenzy", (int) Math.ceil(mob.getFrenzyTicks() / 20.0)));
            }
            var exposedStimulus = mob.getExposedStimulus();
            if (exposedStimulus != null && mob.isAdaptationExposed()) {
                tooltip.add(Component.translatable(
                        "jade.mycelialmind.adaptation_exposed",
                        MycelialText.stimulus(exposedStimulus),
                        Math.max(1, (int) Math.ceil(mob.getAdaptationExposureTicks() / 20.0))));
            }
            if (mob.isPrimordialVariant()) {
                tooltip.add(Component.translatable("jade.mycelialmind.primordial"));
            }
        }

        private static void appendMimicTooltip(ITooltip tooltip, SynapticMimicEntity mimic) {
            tooltip.add(Component.translatable(
                    "jade.mycelialmind.mimic_state",
                    Component.translatable(mimic.getMimicPersona().translationKey()),
                    Component.translatable(mimic.getMimicStance().translationKey())));
            if (mimic.getParasitizedMutagen() != null) {
                tooltip.add(Component.translatable(
                        "jade.mycelialmind.mimic_mutagen", MycelialText.mutagen(mimic.getParasitizedMutagen())));
            }
        }

        private static void appendChimeraTooltip(ITooltip tooltip, MycelialChimeraEntity chimera) {
            tooltip.add(
                    Component.translatable("jade.mycelialmind.rank", MycelialText.rank(chimera.getEvolutionRank())));
            tooltip.add(Component.translatable(
                    "jade.mycelialmind.chimera_genes",
                    MycelialText.trait(chimera.getChassisGene()),
                    MycelialText.trait(chimera.getMutationGene())));
            tooltip.add(Component.translatable(
                    "jade.mycelialmind.chimera_mode",
                    MycelialText.chimeraMode(chimera.getCommandMode()),
                    MycelialText.rank(chimera.getEvolutionRank())));
        }

        private static void appendDroneTooltip(ITooltip tooltip, PurifierDroneEntity drone) {
            tooltip.add(Component.translatable(
                    "jade.mycelialmind.drone_mode",
                    Component.translatable(
                            drone.isPatrolMode()
                                    ? "chimera_mode.mycelialmind.patrol"
                                    : "chimera_mode.mycelialmind.follow")));
            if (drone.isJammed()) {
                tooltip.add(Component.translatable(
                        "jade.mycelialmind.drone_jammed", (int) Math.ceil(drone.getJammedTicks() / 20.0)));
            }
        }

        private static void appendSymbiontTooltip(ITooltip tooltip, ColonySymbiontEntity symbiont) {
            tooltip.add(Component.translatable(
                    "jade.mycelialmind.symbiont_role",
                    Component.translatable(symbiont.getCaste().nameKey()),
                    Component.translatable(symbiont.getRank().nameKey())));
            tooltip.add(Component.translatable("jade.mycelialmind.symbiont_morale", Math.round(symbiont.getMorale())));
            if (symbiont.isStandby()) {
                tooltip.add(Component.translatable("jade.mycelialmind.symbiont_standby"));
            }
            if ("dialect_observing".equals(symbiont.getTaskState())) {
                tooltip.add(Component.translatable("jade.mycelialmind.symbiont_dialect_observing"));
            }
        }

        private static void appendVeinTooltip(ITooltip tooltip, HyphalVeinEntity vein) {
            tooltip.add(Component.translatable(
                    vein.isCharged()
                            ? "jade.mycelialmind.hyphal_vein_charged"
                            : "jade.mycelialmind.hyphal_vein_dormant"));
            tooltip.add(
                    Component.translatable("jade.mycelialmind.hyphal_vein_strength", vein.getEffectiveStrength() + 1));
            tooltip.add(Component.translatable("jade.mycelialmind.hyphal_vein_nutrient", vein.getNutrient()));
            tooltip.add(Component.translatable(
                    "jade.mycelialmind.hyphal_vein_turgor", Math.round(vein.getTurgor() * 100.0F)));
            tooltip.add(Component.translatable(
                    vein.hasRoot() ? "jade.mycelialmind.hyphal_vein_root_yes" : "jade.mycelialmind.hyphal_vein_root_no",
                    vein.getNodeCount()));
            for (Component line :
                    com.alex.mycelialmind.compat.MycelialCompatTooltipSupport.buildHyphalVeinMorphologyLines(vein)) {
                tooltip.add(line);
            }
            int deceptionSecs = com.alex.mycelialmind.network.ClientHiveCache.getDeceptionSecondsRemaining();
            if (deceptionSecs > 0) {
                tooltip.add(Component.translatable("jade.mycelialmind.hyphal_vein_deception_hijacked", deceptionSecs));
            }
        }

        @Override
        public ResourceLocation getUid() {
            return ENTITY_UID;
        }
    }

    public enum BlockProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            if (!tryAppendBlockEntityTooltip(tooltip, accessor)
                    && !tryAppendSpecialBlockTooltip(tooltip, accessor, accessor.getBlock())) {
                appendFloraOrSimpleBlockTooltip(tooltip, accessor, accessor.getBlock());
            }
            boolean isExpeditionDim =
                    com.alex.mycelialmind.hive.PostMatriarchExpeditionRules.ExpeditionDimensionHazard.fromDimensionId(
                                    accessor.getLevel().dimension().location().toString())
                            != null;
            if (!isExpeditionDim) {
                return;
            }
            if (ClientExpeditionCache.hasActiveExpedition()) {
                appendActiveExpeditionTooltip(tooltip, accessor);
            }
            if (!ClientExpeditionCache.getEnclaves().isEmpty()) {
                appendExpeditionEnclaveTooltip(tooltip, accessor);
            }
        }

        private static boolean tryAppendBlockEntityTooltip(ITooltip tooltip, BlockAccessor accessor) {
            if (accessor.getBlockEntity() instanceof SynapticNodeBlockEntity node) {
                appendSynapticNodeTooltip(tooltip, accessor, node);
                return true;
            }
            if (accessor.getBlockEntity() instanceof PurificationTurretBlockEntity turret) {
                appendTurretTooltip(tooltip, turret);
                return true;
            }
            if (accessor.getBlockEntity() instanceof SynapticBenchBlockEntity bench) {
                appendBenchTooltip(tooltip, bench);
                return true;
            }
            return false;
        }

        private static void appendSynapticNodeTooltip(
                ITooltip tooltip, BlockAccessor accessor, SynapticNodeBlockEntity node) {
            tooltip.add(Component.translatable(
                    "jade.mycelialmind.node_info",
                    MycelialText.nodeType(node.getNodeType()),
                    node.getBiomassCharge(),
                    MycelialText.strain(node.getSchismStrain())));
            var serverData = accessor.getServerData();
            if (node.isOutbreakOrigin() && serverData.contains("EdaphicFrontier")) {
                tooltip.add(Component.translatable(
                        "jade.mycelialmind.edaphic_node_frontier", serverData.getInt("EdaphicFrontier")));
            }
            if (serverData.getBoolean("AssimilationCauterized")) {
                tooltip.add(Component.translatable(
                        "jade.mycelialmind.structure_cauterized",
                        Component.translatable(
                                "mycelialmind.structure_archetype." + serverData.getString("AssimilatedArchetype"))));
            } else if (serverData.contains("AssimilatedArchetype")
                    && !"none".equals(serverData.getString("AssimilatedArchetype"))) {
                tooltip.add(Component.translatable(
                        "jade.mycelialmind.structure_assimilation",
                        Component.translatable(
                                "mycelialmind.structure_archetype." + serverData.getString("AssimilatedArchetype")),
                        serverData.getInt("AssimilationProgress")));
            }
            if (node.getNodeType() != SynapticNodeType.SYMBIOTIC) {
                return;
            }
            tooltip.add(Component.translatable("jade.mycelialmind.node_stability", node.getSymbioticStability()));
            var nodePos = accessor.getPosition();
            var site = com.alex.mycelialmind.network.ClientColonyCache.getSiteMemories().stream()
                    .filter(s -> s.sitePos().equals(nodePos))
                    .findFirst()
                    .orElse(null);
            if (site == null) {
                return;
            }
            int callCount = Integer.bitCount(site.escortCall())
                    + Integer.bitCount(site.restCall())
                    + Integer.bitCount(site.pickupCall());
            if (callCount > 0 || site.lessonStage() >= 0) {
                tooltip.add(Component.translatable("jade.mycelialmind.node_dialect_calls", callCount));
            }
        }

        private static void appendTurretTooltip(ITooltip tooltip, PurificationTurretBlockEntity turret) {
            tooltip.add(Component.translatable(
                    "jade.mycelialmind.turret_info", turret.getTier(), (int) Math.round(turret.getRangeRadius())));
            tooltip.add(Component.translatable(
                    "jade.mycelialmind.turret_ammo",
                    turret.getAmmo(),
                    com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.TURRET_MAX_AMMO));
            if (turret.getFeBuffer() > 0) {
                tooltip.add(Component.translatable(
                        "jade.mycelialmind.fe_buffer", turret.getFeBuffer(), turret.getMaxFeBuffer()));
            }
            if (turret.isJammed()) {
                tooltip.add(Component.translatable(
                        "jade.mycelialmind.turret_jammed", (int) Math.ceil(turret.getJammedTicks() / 20.0)));
            }
        }

        private static void appendBenchTooltip(ITooltip tooltip, SynapticBenchBlockEntity bench) {
            tooltip.add(Component.translatable("jade.mycelialmind.bench_tier", bench.getLabTier()));
            var out = bench.getInventory().getStackInSlot(SynapticBenchBlockEntity.SLOT_OUTPUT);
            if (!out.isEmpty()) {
                tooltip.add(Component.translatable("jade.mycelialmind.bench_output", out.getHoverName()));
                return;
            }
            var details = bench.computeSynthesisDetails(ClientDiscoveryCache.getEffectiveActTier());
            if (details.blockedByAct() != null) {
                tooltip.add(Component.translatable(
                        "gui.mycelialmind.bench.requires_act",
                        details.blockedByAct().actNumber(),
                        MycelialText.progressionTier(details.blockedByAct())));
            } else {
                tooltip.add(Component.translatable("jade.mycelialmind.bench_ready"));
            }
        }

        private static boolean tryAppendSpecialBlockTooltip(
                ITooltip tooltip, BlockAccessor accessor, net.minecraft.world.level.block.Block block) {
            if (block instanceof PurificationPylonBlock) {
                appendPylonTooltip(tooltip, accessor);
                return true;
            }
            if (block instanceof AntibodyCystBlock) {
                appendCystTooltip(tooltip, accessor);
                return true;
            }
            if (block instanceof ReclaimedBloomBlock) {
                appendReclaimedBloomTooltip(tooltip, accessor);
                return true;
            }
            if (block instanceof SovereignNexusBlock) {
                appendNexusTooltip(tooltip, accessor);
                return true;
            }
            return false;
        }

        private static void appendPylonTooltip(ITooltip tooltip, BlockAccessor accessor) {
            MonumentFocusBlockEntity focus =
                    accessor.getBlockEntity() instanceof MonumentFocusBlockEntity mf ? mf : null;
            boolean smothered = AntibodyCystBlock.countAdjacentCysts(accessor.getLevel(), accessor.getPosition())
                    >= DimensionalHomeostasisEngine.SMOTHER_FACE_THRESHOLD;
            boolean depleted = focus != null && focus.isDepleted();
            tooltip.add(Component.translatable(
                    smothered
                            ? "jade.mycelialmind.pylon_smothered"
                            : (depleted ? "jade.mycelialmind.pylon_depleted" : "jade.mycelialmind.pylon_active")));
            int tier = focus != null ? focus.getTier() : 1;
            int radius = focus != null
                    ? focus.getEffectiveRadius(MycelialConfig.PYLON_PURIFICATION_RADIUS.get())
                    : MycelialConfig.PYLON_PURIFICATION_RADIUS.get();
            tooltip.add(Component.translatable("jade.mycelialmind.pylon_tier", tier, radius));
            int charge = focus != null
                    ? focus.getPurificationCharge()
                    : com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.PYLON_MAX_CHARGE;
            tooltip.add(Component.translatable(
                    "jade.mycelialmind.pylon_charge",
                    charge,
                    com.alex.mycelialmind.hive.AcquisitionDifficultyEngine.PYLON_MAX_CHARGE));
            if (focus != null && focus.getFeBuffer() > 0) {
                tooltip.add(Component.translatable(
                        "jade.mycelialmind.fe_buffer", focus.getFeBuffer(), focus.getMaxFeBuffer()));
            }
        }

        private static void appendCystTooltip(ITooltip tooltip, BlockAccessor accessor) {
            boolean active = accessor.getBlockState().hasProperty(AntibodyCystBlock.ACTIVE)
                    && accessor.getBlockState().getValue(AntibodyCystBlock.ACTIVE);
            tooltip.add(Component.translatable(
                    active ? "jade.mycelialmind.cyst_active" : "jade.mycelialmind.cyst_withered"));
            int sens = com.alex.mycelialmind.network.ClientHiveCache.getHomeostasisSensitization();
            if (sens > 0) {
                tooltip.add(Component.translatable("jade.mycelialmind.sensitization", sens));
            }
        }

        private static void appendReclaimedBloomTooltip(ITooltip tooltip, BlockAccessor accessor) {
            tooltip.add(Component.translatable(
                    accessor.getBlockState().getValue(ReclaimedBloomBlock.MATURE)
                            ? "jade.mycelialmind.flora_mature"
                            : "jade.mycelialmind.flora_regrowing"));
            boolean anchored = com.alex.mycelialmind.block.LuminescentAmberVeinBlock.hasAdjacentConduit(
                    accessor.getLevel(), accessor.getPosition());
            var belowState =
                    accessor.getLevel().getBlockState(accessor.getPosition().below());
            boolean fertileSoil = belowState.is(com.alex.mycelialmind.registry.ModBlocks.MYCELIAL_STONE.get())
                    || belowState.is(com.alex.mycelialmind.registry.ModBlocks.CREEPING_MYCELIUM.get());
            tooltip.add(Component.translatable(
                    anchored
                            ? "jade.mycelialmind.bloom_anchored"
                            : (fertileSoil
                                    ? "jade.mycelialmind.bloom_soil_ok"
                                    : "jade.mycelialmind.bloom_needs_soil")));
        }

        private static void appendNexusTooltip(ITooltip tooltip, BlockAccessor accessor) {
            CompoundTag serverData = accessor.getServerData();
            if (!serverData.contains("ColonyTier")) {
                tooltip.add(Component.translatable("jade.mycelialmind.sovereign_nexus_dormant"));
                return;
            }
            tooltip.add(Component.translatable(
                    "jade.mycelialmind.sovereign_nexus_info",
                    serverData.getInt("ColonyTier"),
                    serverData.getInt("Workers"),
                    serverData.getInt("PopCap"),
                    serverData.getInt("Biomass")));
            tooltip.add(
                    Component.translatable("jade.mycelialmind.sovereign_nexus_morale", serverData.getInt("Morale")));
            int cautionSecs = serverData.getInt("CautionSecs");
            if (cautionSecs > 0) {
                tooltip.add(Component.translatable("jade.mycelialmind.colony_caution", cautionSecs));
            } else if (serverData.getBoolean("ColonyActive")) {
                tooltip.add(Component.translatable("jade.mycelialmind.colony_resonance_active"));
            }
            int tacticalEchoSecs = serverData.getInt("TacticalEchoSecs");
            if (tacticalEchoSecs > 0) {
                tooltip.add(Component.translatable("jade.mycelialmind.colony_tactical_echo", tacticalEchoSecs));
            }
            if (serverData.contains("EpigeneticState")) {
                tooltip.add(Component.translatable(
                        "jade.mycelialmind.colony_epigenetic_soil",
                        Component.translatable(
                                "mycelialmind.epigenetic_state." + serverData.getString("EpigeneticState")),
                        serverData.getInt("ChunkSpore"),
                        serverData.getInt("ChunkTrauma")));
            }
        }

        private static void appendFloraOrSimpleBlockTooltip(
                ITooltip tooltip, BlockAccessor accessor, net.minecraft.world.level.block.Block block) {
            String key = resolveSimpleBlockKey(accessor, block);
            if (key != null) {
                tooltip.add(Component.translatable(key));
            }
        }

        @org.jetbrains.annotations.Nullable
        private static String resolveSimpleBlockKey(
                BlockAccessor accessor, net.minecraft.world.level.block.Block block) {
            String floraOrVentKey = resolveStatePropertyBlockKey(accessor, block);
            return floraOrVentKey != null ? floraOrVentKey : resolveStaticBlockKey(block);
        }

        @org.jetbrains.annotations.Nullable
        private static String resolveStatePropertyBlockKey(
                BlockAccessor accessor, net.minecraft.world.level.block.Block block) {
            if (block instanceof BioluminescentMycelialCapBlock) {
                boolean mature = accessor.getBlockState().hasProperty(BioluminescentMycelialCapBlock.MATURE)
                        && accessor.getBlockState().getValue(BioluminescentMycelialCapBlock.MATURE);
                return mature ? "jade.mycelialmind.flora_mature" : "jade.mycelialmind.flora_regrowing";
            }
            if (block instanceof MycelialTendrilsBlock) {
                boolean mature = accessor.getBlockState().hasProperty(MycelialTendrilsBlock.MATURE)
                        && accessor.getBlockState().getValue(MycelialTendrilsBlock.MATURE);
                return mature ? "jade.mycelialmind.flora_mature" : "jade.mycelialmind.flora_regrowing";
            }
            if (block instanceof SporeUpdraftVentBlock) {
                boolean active = accessor.getBlockState().hasProperty(SporeUpdraftVentBlock.ACTIVE)
                        && accessor.getBlockState().getValue(SporeUpdraftVentBlock.ACTIVE);
                return active
                        ? "jade.mycelialmind.spore_updraft_vent_active"
                        : "jade.mycelialmind.spore_updraft_vent_inactive";
            }
            if (block instanceof RootSapMossBlock) {
                boolean ready = accessor.getBlockState().hasProperty(RootSapMossBlock.SAP_READY)
                        && accessor.getBlockState().getValue(RootSapMossBlock.SAP_READY);
                return ready ? "jade.mycelialmind.root_sap_moss_ready" : "jade.mycelialmind.root_sap_moss_depleted";
            }
            if (block instanceof LuminescentAmberVeinBlock) {
                boolean linked = LuminescentAmberVeinBlock.hasAdjacentSymbioticAnchor(
                        accessor.getLevel(), accessor.getPosition());
                return linked ? "jade.mycelialmind.amber_vein_linked" : "jade.mycelialmind.amber_vein_idle";
            }
            return null;
        }

        @org.jetbrains.annotations.Nullable
        private static String resolveStaticBlockKey(net.minecraft.world.level.block.Block block) {
            return com.alex.mycelialmind.compat.MycelialCompatTooltipSupport.resolveStaticBlockTooltipKey(block);
        }

        private static void appendActiveExpeditionTooltip(ITooltip tooltip, BlockAccessor accessor) {
            var pos = accessor.getPosition();
            if (pos.equals(ClientExpeditionCache.getActivePos())) {
                appendExpeditionSiteHeader(tooltip);
            }
            if (pos.equals(ClientExpeditionCache.getDefensePylon())) {
                tooltip.add(Component.translatable(
                        "jade.mycelialmind.expedition_pylon", ClientExpeditionCache.getProgress(), 3));
                if (ClientExpeditionCache.isPulseInProgress()) {
                    tooltip.add(Component.translatable(
                            "jade.mycelialmind.expedition_attackers", ClientExpeditionCache.getAttackersRemaining()));
                }
            }
            CompoundTag expServerData = accessor.getServerData();
            if ((pos.equals(ClientExpeditionCache.getActivePos())
                            || pos.equals(ClientExpeditionCache.getDefensePylon()))
                    && expServerData.contains("EpigeneticState")) {
                tooltip.add(Component.translatable(
                        "jade.mycelialmind.expedition_epigenetic_soil",
                        Component.translatable(
                                "mycelialmind.epigenetic_state." + expServerData.getString("EpigeneticState")),
                        expServerData.getInt("ChunkSpore"),
                        expServerData.getInt("ChunkTrauma")));
            }
        }

        private static void appendExpeditionSiteHeader(ITooltip tooltip) {
            switch (ClientExpeditionCache.getOutcomeId()) {
                case 2 -> tooltip.add(Component.translatable(
                        "jade.mycelialmind.expedition_garden", ClientExpeditionCache.getLinkedFlora(), 3));
                case 3 -> tooltip.add(Component.translatable(
                        "jade.mycelialmind.expedition_synapse", ClientExpeditionCache.getSynapseSamples(), 3));
                default -> tooltip.add(Component.translatable(
                        "jade.mycelialmind.expedition_route", ClientExpeditionCache.getProgress(), 3));
            }
            var dimHazard = com.alex.mycelialmind.hive.PostMatriarchExpeditionRules.ExpeditionDimensionHazard.byId(
                    ClientExpeditionCache.getDimensionHazardId());
            tooltip.add(Component.translatable(
                    "jade.mycelialmind.expedition_hazard",
                    Component.translatable("codex.mycelialmind.expedition.hazard." + dimHazard.key())));
            int cmId = ClientExpeditionCache.getCounterMeasureId();
            if (cmId > 0) {
                var cm = com.alex.mycelialmind.hive.PostMatriarchExpeditionRules.ExpeditionCounterMeasure.byId(cmId);
                tooltip.add(Component.translatable(
                        "jade.mycelialmind.expedition_countermeasure",
                        Component.translatable("codex.mycelialmind.expedition.countermeasure." + cm.key())));
            }
            int dirId = ClientExpeditionCache.getDirectiveId();
            if (dirId > 0) {
                var dir = com.alex.mycelialmind.hive.PostMatriarchExpeditionRules.ExpeditionDirective.byId(dirId);
                tooltip.add(Component.translatable(
                        ClientExpeditionCache.isDirectiveFailed()
                                ? "jade.mycelialmind.expedition_directive_failed"
                                : "jade.mycelialmind.expedition_directive",
                        Component.translatable("codex.mycelialmind.expedition.directive." + dir.key())));
            }
        }

        private static void appendExpeditionEnclaveTooltip(ITooltip tooltip, BlockAccessor accessor) {
            var pos = accessor.getPosition();
            var markers = ClientExpeditionCache.getEnclaves();
            int foundIdx = -1;
            for (int i = 0; i < markers.size(); i++) {
                if (markers.get(i).pos().equals(pos)) {
                    foundIdx = i;
                    break;
                }
            }
            if (foundIdx < 0) {
                return;
            }
            var snapshots = com.alex.mycelialmind.compat.MycelialCompatTooltipSupport.toEnclaveSnapshots(markers);
            int corridors =
                    com.alex.mycelialmind.hive.PostMatriarchExpeditionRules.countCorridorsForIndex(snapshots, foundIdx);
            tooltip.add(Component.translatable(
                    "jade.mycelialmind.expedition_enclave_network",
                    markers.get(foundIdx).stability(),
                    corridors));
            int anchorCount = ClientExpeditionCache.getAnchoredDimensionCount();
            if (anchorCount >= 2) {
                tooltip.add(Component.translatable("jade.mycelialmind.expedition_anchors", anchorCount));
            }
            if (ClientExpeditionCache.isSiegeActive() && pos.equals(ClientExpeditionCache.getSiegePos())) {
                tooltip.add(Component.translatable(
                        "jade.mycelialmind.expedition_enclave_siege",
                        ClientExpeditionCache.getSiegeAttackersRemaining()));
            }
            var dimHazard =
                    com.alex.mycelialmind.hive.PostMatriarchExpeditionRules.ExpeditionDimensionHazard.fromDimensionId(
                            accessor.getLevel().dimension().location().toString());
            var mutMods = com.alex.mycelialmind.hive.EcosystemSynergyEngine.computeMutagenExpeditionModifiers(
                    com.alex.mycelialmind.network.ClientSymbiosisCache.encodeMask(), dimHazard);
            if (Math.abs(mutMods.elitePromotionDelta()) >= 0.01D) {
                int pct = (int) Math.round(mutMods.elitePromotionDelta() * 100.0D);
                tooltip.add(Component.translatable(
                        pct < 0
                                ? "jade.mycelialmind.expedition_mutagen_synergy"
                                : "jade.mycelialmind.expedition_mutagen_friction",
                        (pct > 0 ? "+" : "") + pct));
            }
        }

        @Override
        public ResourceLocation getUid() {
            return BLOCK_UID;
        }
    }

    public enum NexusServerDataProvider implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getLevel() instanceof ServerLevel serverLevel)) {
                return;
            }
            SovereignColonyData colony =
                    SovereignColonySavedData.get(serverLevel).getByNexus(accessor.getPosition());
            if (colony == null) {
                return;
            }
            data.putInt("ColonyTier", colony.getTier());
            data.putInt("Workers", colony.getRoster().size());
            data.putInt("PopCap", colony.getPopulationCap());
            data.putInt("Biomass", colony.getBiomassStored());
            data.putInt("Morale", (int) Math.round(colony.getColonyMorale()));
            data.putBoolean(
                    "ColonyActive", SovereignNexusBlockEntity.isColonyActive(serverLevel, colony.getNexusPos()));
            data.putInt(
                    "CautionSecs",
                    ColonySymbioticResonance.getCautionRemainingSeconds(
                            serverLevel, colony, serverLevel.getGameTime()));
            data.putInt(
                    "TacticalEchoSecs",
                    ColonySymbioticResonance.getTacticalEchoRemainingSeconds(
                            serverLevel, colony, serverLevel.getGameTime()));
            appendChunkEpigeneticsTag(data, serverLevel, accessor.getPosition());
        }

        @Override
        public ResourceLocation getUid() {
            return NEXUS_DATA_UID;
        }
    }

    private static void appendChunkEpigeneticsTag(
            CompoundTag data, ServerLevel serverLevel, net.minecraft.core.BlockPos pos) {
        ChunkEpigeneticsData epigenetics = ChunkEpigeneticsData.get(serverLevel, pos);
        epigenetics.applyPassiveDecay(serverLevel.getGameTime());
        data.putInt("ChunkSpore", Math.round(epigenetics.getSporeSaturation()));
        data.putInt("ChunkTrauma", Math.round(epigenetics.getPurificationTrauma()));
        data.putString("EpigeneticState", epigenetics.getEpigeneticStateId());
        data.putString(
                "AssimilatedArchetype", epigenetics.getAssimilatedArchetype().id());
        data.putInt("AssimilationProgress", Math.round(epigenetics.getAssimilationProgress()));
        data.putBoolean("AssimilationCauterized", epigenetics.isAssimilationCauterized(serverLevel.getGameTime()));
    }

    public enum EpigeneticsServerDataProvider implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getLevel() instanceof ServerLevel serverLevel)) {
                return;
            }
            if (accessor.getBlockEntity() instanceof SynapticNodeBlockEntity node && node.isOutbreakOrigin()) {
                data.putInt("EdaphicFrontier", node.getEdaphicFrontierSize());
            }
            appendChunkEpigeneticsTag(data, serverLevel, accessor.getPosition());
        }

        @Override
        public ResourceLocation getUid() {
            return EPIGENETICS_DATA_UID;
        }
    }
}
