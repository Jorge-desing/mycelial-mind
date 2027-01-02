package com.alex.mycelialmind.client.hud;

import com.alex.mycelialmind.MycelialMind;
import com.alex.mycelialmind.client.ClientJuiceController;
import com.alex.mycelialmind.client.screen.MycelialUiPalette;
import com.alex.mycelialmind.compat.curios.MycelialCuriosCompat;
import com.alex.mycelialmind.config.MycelialClientConfig;
import com.alex.mycelialmind.entity.HiveCoreBossEntity;
import com.alex.mycelialmind.entity.MycelialBossMob;
import com.alex.mycelialmind.entity.SynapticMimicEntity;
import com.alex.mycelialmind.hive.AdaptationTrait;
import com.alex.mycelialmind.hive.BossCombatArchitectureEngine.BossAttackId;
import com.alex.mycelialmind.hive.BossCombatArchitectureEngine.BossCombatState;
import com.alex.mycelialmind.hive.HiveProgressionTier;
import com.alex.mycelialmind.hive.HiveSynergy;
import com.alex.mycelialmind.hive.ProgressionGoalEngine;
import com.alex.mycelialmind.hive.SynapticCommandSystem;
import com.alex.mycelialmind.hive.UxJuiceEngine;
import com.alex.mycelialmind.network.ClientDiscoveryCache;
import com.alex.mycelialmind.network.ClientExpeditionCache;
import com.alex.mycelialmind.network.ClientHiveCache;
import com.alex.mycelialmind.network.ClientSymbiosisCache;
import com.alex.mycelialmind.registry.ModEffects;
import com.alex.mycelialmind.registry.ModItems;
import com.alex.mycelialmind.symbiosis.SymbioticMutagen;
import com.alex.mycelialmind.util.MycelialText;
import com.alex.mycelialmind.util.perf.PackedColorArgb;
import com.alex.mycelialmind.world.DimensionalHomeostasisEngine.HomeostasisStage;
import com.alex.mycelialmind.world.ModDimensions;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * Displays Hive Mind threat level and active AdaptationTraits on the HUD
 * whenever the player carries or holds the Mycelial Bio-Scanner / Bio-Extractor.
 */
@EventBusSubscriber(modid = MycelialMind.MODID, value = Dist.CLIENT)
public final class BioScannerHudOverlay implements LayeredDraw.Layer {
    private static final ResourceLocation LAYER_ID =
            ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "bio_scanner_hud");
    private static final int MIMIC_SCAN_INTERVAL_TICKS = 10;
    private static float displayedThreat = -1.0F;
    private static int lastMimicScanTick = Integer.MIN_VALUE;
    private static boolean cachedMimicPresent = false;
    private static int bossPanelX, bossPanelY, bossPanelWidth, bossPanelHeight;

    public static void resetAnimationState() {
        displayedThreat = -1.0F;
        lastMimicScanTick = Integer.MIN_VALUE;
        cachedMimicPresent = false;
    }

    @SubscribeEvent
    public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, LAYER_ID, new BioScannerHudOverlay());
    }

    private static boolean isScannerOrExtractor(ItemStack stack) {
        return stack.is(ModItems.BIO_SCANNER.get()) || stack.is(ModItems.BIO_EXTRACTOR.get());
    }

    @Override
    public void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.options.hideGui) {
            return;
        }
        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();

        if (MycelialClientConfig.statusVignetteEnabled()) {
            boolean infected = player.hasEffect(ModEffects.MYCELIAL_INFECTION);
            boolean sporeRot = player.hasEffect(ModEffects.SPORE_ROT);
            boolean suppressed = ClientHiveCache.getSuppressionSecondsRemaining() > 0;
            boolean highThreat = ClientHiveCache.getThreatLevel() >= 75.0D;
            var vig = UxJuiceEngine.computeVignetteState(infected, sporeRot, suppressed, highThreat, 0.0F, 1.0F);
            if (vig.alpha() > 0.005F) {
                int edge = 5;
                int innerA = Math.max(2, Math.round(vig.alpha() * 0.40F * 255.0F)) & 0xFF;
                int innerCol = PackedColorArgb.withAlpha(vig.argb(), innerA);
                graphics.fill(0, 0, sw, edge, vig.argb());
                graphics.fill(0, sh - edge, sw, sh, vig.argb());
                graphics.fill(0, edge, edge, sh - edge, vig.argb());
                graphics.fill(sw - edge, edge, sw, sh - edge, vig.argb());
                graphics.fill(edge, edge, sw - edge, edge + 3, innerCol);
                graphics.fill(edge, sh - edge - 3, sw - edge, sh - edge, innerCol);
            }
        }

        if (MycelialClientConfig.reticleCuesEnabled()) {
            renderMinimalistReticleCues(graphics, player, sw / 2, sh / 2);
        }

        MobEffectInstance thermalVision = player.getEffect(ModEffects.SYNAPTIC_VISION);
        if (thermalVision != null) {
            int pulseSec = (thermalVision.getDuration() + 19) / 20;
            if (MycelialClientConfig.showSynapticVisionBorder()) {
                int borderCol = MycelialUiPalette.withAlpha(MycelialUiPalette.ACCENT_CYBER_CYAN, 0x55);
                graphics.fill(0, 0, sw, 2, borderCol);
                graphics.fill(0, sh - 2, sw, sh, borderCol);
                graphics.fill(0, 2, 2, sh - 2, borderCol);
                graphics.fill(sw - 2, 2, sw, sh - 2, borderCol);
            }
            Component visText = Component.translatable("hud.mycelialmind.synaptic_vision", pulseSec);
            int vw = mc.font.width(visText) + 10;
            int vx = sw - vw - 8;
            graphics.fill(vx, 8, vx + vw, 20, MycelialUiPalette.SURFACE_BASE);
            graphics.renderOutline(vx, 8, vw, 12, MycelialUiPalette.ACCENT_CYAN);
            graphics.drawString(mc.font, visText, vx + 5, 10, MycelialUiPalette.ACCENT_CYAN, true);
        }

        int bannerTop = Math.max(6, BossOverlaySpace.bottom() + 4);
        int tideSec = ClientHiveCache.getFungalTideSecondsRemaining();
        if (tideSec > 0) {
            int mins = tideSec / 60;
            int secs = tideSec % 60;
            Component banner = Component.translatable("hud.mycelialmind.fungal_tide", mins, secs);
            int bw = mc.font.width(banner) + 14;
            int bx = (sw - bw) / 2;
            graphics.fill(bx, bannerTop, bx + bw, bannerTop + 14, MycelialUiPalette.SURFACE_BASE);
            graphics.renderOutline(bx, bannerTop, bw, 14, MycelialUiPalette.STATUS_DANGER);
            graphics.drawCenteredString(mc.font, banner, sw / 2, bannerTop + 3, MycelialUiPalette.STATUS_DANGER);
        }

        boolean inDeepMycelium = player.level().dimension().equals(ModDimensions.DEEP_MYCELIUM_LEVEL);
        HomeostasisStage homeoStage = ClientHiveCache.getHomeostasisStage();
        double homeoStress = ClientHiveCache.getHomeostasisStress();
        if (inDeepMycelium && homeoStage != HomeostasisStage.STABLE) {
            int bannerY = bannerTop + (tideSec > 0 ? 17 : 0);
            Component exposureText = Component.translatable(
                    ClientHiveCache.isAcidRainExposed() ? "hud.mycelialmind.acid_rain" : "hud.mycelialmind.sheltered");
            Component banner = homeoStage == HomeostasisStage.IMMUNE_RESPONSE
                    ? Component.translatable(
                            "hud.mycelialmind.immune_response",
                            String.format(Locale.ROOT, "%.0f", homeoStress),
                            exposureText)
                    : Component.translatable(
                            "hud.mycelialmind.dimension_irritated", String.format(Locale.ROOT, "%.0f", homeoStress));
            int bw = mc.font.width(banner) + 14;
            int bx = (sw - bw) / 2;
            int bg = MycelialUiPalette.SURFACE_ELEVATED;
            int fg = homeoStage == HomeostasisStage.IMMUNE_RESPONSE
                    ? MycelialUiPalette.STATUS_DANGER
                    : MycelialUiPalette.STATUS_WARNING;
            graphics.fill(bx, bannerY, bx + bw, bannerY + 14, bg);
            graphics.renderOutline(bx, bannerY, bw, 14, homeoStage.argbColor());
            graphics.drawCenteredString(mc.font, banner, sw / 2, bannerY + 3, fg);
        }

        int remissionSec = ClientHiveCache.getMatriarchRemissionSecondsRemaining();
        if (remissionSec > 0) {
            int mins = remissionSec / 60;
            int secs = remissionSec % 60;
            int bannerY = bannerTop
                    + (tideSec > 0 ? 17 : 0)
                    + (inDeepMycelium && homeoStage != HomeostasisStage.STABLE ? 17 : 0);
            Component remBanner = Component.translatable("hud.mycelialmind.matriarch_remission", mins, secs);
            int bw = mc.font.width(remBanner) + 14;
            int bx = (sw - bw) / 2;
            graphics.fill(bx, bannerY, bx + bw, bannerY + 14, MycelialUiPalette.SURFACE_BASE);
            graphics.renderOutline(bx, bannerY, bw, 14, MycelialUiPalette.STATUS_SUCCESS);
            graphics.drawCenteredString(mc.font, remBanner, sw / 2, bannerY + 3, MycelialUiPalette.STATUS_SUCCESS);
        }

        bossPanelWidth = 0;
        bossPanelHeight = 0;
        boolean hasBossTelemetry = renderNearbyBossTelemetryBar(
                graphics,
                mc,
                player,
                sw,
                tideSec > 0,
                inDeepMycelium && homeoStage != HomeostasisStage.STABLE,
                remissionSec > 0);

        boolean hasScanner = MycelialCuriosCompat.hasEquippedScanner(player)
                || isScannerOrExtractor(player.getMainHandItem())
                || isScannerOrExtractor(player.getOffhandItem());
        if (!hasScanner && !MycelialClientConfig.isHudRequireHeld()) {
            for (ItemStack invStack : player.getInventory().items) {
                if (isScannerOrExtractor(invStack)) {
                    hasScanner = true;
                    break;
                }
            }
        }
        if (hasScanner) {
            boolean inActiveCombat = hasBossTelemetry
                    || tideSec > 0
                    || player.hurtTime > 0
                    || (player.getLastHurtByMobTimestamp() > 0
                            && (player.tickCount - player.getLastHurtByMobTimestamp()) < 100)
                    || (player.getLastHurtMobTimestamp() > 0
                            && (player.tickCount - player.getLastHurtMobTimestamp()) < 100);
            renderScannerPanel(
                    graphics,
                    mc,
                    player,
                    sw,
                    sh,
                    thermalVision,
                    inDeepMycelium,
                    homeoStage,
                    homeoStress,
                    inActiveCombat);
        }
        DiegeticToastManager.render(graphics, mc.font, sw, sh);
    }

    private static void renderScannerPanel(
            GuiGraphics graphics,
            Minecraft mc,
            Player player,
            int sw,
            int sh,
            MobEffectInstance thermalVision,
            boolean inDeepMycelium,
            HomeostasisStage homeoStage,
            double homeoStress,
            boolean inActiveCombat) {
        renderPinnedDestinationBanner(graphics, mc, player, sw, thermalVision, inDeepMycelium);

        double threat = ClientHiveCache.getThreatLevel();
        Set<AdaptationTrait> traits = ClientHiveCache.getActiveTraits();
        Set<AdaptationTrait> tier2 = ClientHiveCache.getTier2Traits();
        Set<HiveSynergy> synergies = ClientHiveCache.getActiveSynergies();
        boolean protectedZone = ClientHiveCache.isInProtectedZone();
        BlockPos nearestNode = ClientHiveCache.getNearestNodePos();
        int links = ClientHiveCache.getActiveNetworkLinks();
        int suppressedSec = ClientHiveCache.getSuppressionSecondsRemaining();
        Set<SymbioticMutagen> mutagens = ClientSymbiosisCache.getEquippedMutagens();
        int infectionLevel = ClientSymbiosisCache.getInfectionLevel();
        SynapticCommandSystem.SquadTacticalStatus squadStatus = ClientHiveCache.getSquadTacticalStatus();
        int squadSec = ClientHiveCache.getSquadStatusSecondsRemaining();
        int smotheredPylons = ClientHiveCache.getSmotheredPylonCount();
        MobEffectInstance sporeRotEffect = player.getEffect(ModEffects.SPORE_ROT);
        MobEffectInstance insightEffect = player.getEffect(ModEffects.SYNAPTIC_INSIGHT);
        boolean deceptionActive =
                ClientHiveCache.getFalseStimulus() != null && ClientHiveCache.getDeceptionSecondsRemaining() > 0;
        boolean mimicPresent = updateMimicPresenceCache(mc, player);
        boolean mimicExposed = thermalVision != null;

        boolean combatFocus = MycelialClientConfig.isHudContextualCombat() && inActiveCombat;
        boolean compact = MycelialClientConfig.shouldUseCombatCompactHud(
                MycelialClientConfig.isHudContextualCombat(), MycelialClientConfig.isHudCompact(), inActiveCombat);
        boolean cycleActive = com.alex.mycelialmind.network.ClientCycleCache.isCycleActive();
        boolean colonyActive = com.alex.mycelialmind.network.ClientColonyCache.hasColony();
        int unreadCodex =
                combatFocus ? 0 : com.alex.mycelialmind.client.screen.ClientUnreadCodexTracker.getTotalUnreadCount();
        boolean showGoalLine = !combatFocus;

        int width = compact ? 186 : 204;
        int extraEffectLines = countExtraEffectLines(sporeRotEffect, insightEffect, deceptionActive, mimicPresent);
        int extraHudLines = countExtraHudLines(cycleActive, colonyActive, unreadCodex, showGoalLine);
        int height = computeScannerPanelHeight(
                compact,
                traits,
                synergies,
                suppressedSec,
                mutagens,
                infectionLevel,
                squadStatus != SynapticCommandSystem.SquadTacticalStatus.NONE ? 1 : 0,
                (inDeepMycelium ? 1 : 0) + (smotheredPylons > 0 ? 1 : 0),
                extraEffectLines,
                extraHudLines);

        int[] pos = MycelialClientConfig.computeHudPosition(
                MycelialClientConfig.hudAnchor(),
                sw,
                sh,
                width,
                height,
                MycelialClientConfig.hudOffsetX(),
                MycelialClientConfig.hudOffsetY());
        pos = MycelialClientConfig.avoidHudOverlap(
                pos, width, height, sw, sh, bossPanelX, bossPanelY, bossPanelWidth, bossPanelHeight);
        int x = pos[0];
        int y = pos[1];

        Font font = mc.font;
        renderScannerHeaderAndThreatBar(graphics, font, x, y, width, height, threat, protectedZone);

        int lineY = y + 38;
        if (compact) {
            lineY = renderCompactSummaryLines(
                    graphics, font, x, lineY, player, nearestNode, links, suppressedSec, traits, tier2, synergies);
        } else {
            lineY = renderExpandedTraitsAndSymbiosis(
                    graphics,
                    font,
                    x,
                    lineY,
                    player,
                    nearestNode,
                    links,
                    suppressedSec,
                    traits,
                    tier2,
                    synergies,
                    mutagens);
        }
        lineY = drawStatusTailLines(
                graphics,
                font,
                infectionLevel,
                sporeRotEffect,
                insightEffect,
                deceptionActive,
                mimicPresent,
                mimicExposed,
                squadStatus,
                squadSec,
                inDeepMycelium,
                homeoStress,
                homeoStage,
                smotheredPylons,
                x + 6,
                lineY,
                width - 12);
        drawTailStatusExtensions(
                graphics, font, x + 6, lineY, width - 12, cycleActive, colonyActive, unreadCodex, showGoalLine);
    }

    private static void renderPinnedDestinationBanner(
            GuiGraphics graphics,
            Minecraft mc,
            Player player,
            int sw,
            @org.jetbrains.annotations.Nullable MobEffectInstance thermalVision,
            boolean inDeepMycelium) {
        BlockPos destination = ClientExpeditionCache.getDirectory().pinned();
        if (destination == null) {
            return;
        }
        Component destinationText = inDeepMycelium
                ? Component.translatable(
                        "hud.mycelialmind.enclave_destination",
                        destination.getX(),
                        destination.getY(),
                        destination.getZ(),
                        (int) Math.sqrt(destination.distSqr(player.blockPosition())))
                : Component.translatable(
                        "hud.mycelialmind.enclave_other_dimension",
                        destination.getX(),
                        destination.getY(),
                        destination.getZ());
        int destinationWidth = mc.font.width(destinationText) + 10;
        int destinationX = Math.max(4, sw - destinationWidth - 8);
        int destinationY = thermalVision != null ? 24 : 8;
        graphics.fill(
                destinationX,
                destinationY,
                destinationX + destinationWidth,
                destinationY + 12,
                MycelialUiPalette.withAlpha(MycelialUiPalette.SURFACE_SCAN_TINT, 0xBB));
        graphics.drawString(
                mc.font, destinationText, destinationX + 5, destinationY + 2, MycelialUiPalette.ACCENT_CYAN, true);
    }

    private static boolean updateMimicPresenceCache(Minecraft mc, Player player) {
        if (mc.level == null) {
            cachedMimicPresent = false;
            lastMimicScanTick = Integer.MIN_VALUE;
            return false;
        }
        if (lastMimicScanTick == Integer.MIN_VALUE
                || player.tickCount < lastMimicScanTick
                || (player.tickCount - lastMimicScanTick) >= MIMIC_SCAN_INTERVAL_TICKS) {
            lastMimicScanTick = player.tickCount;
            cachedMimicPresent = !mc.level
                    .getEntitiesOfClass(
                            SynapticMimicEntity.class,
                            player.getBoundingBox().inflate(24.0D),
                            m -> m.isAlive() && m.isInformationWarfareActive())
                    .isEmpty();
        }
        return cachedMimicPresent;
    }

    private static int countExtraEffectLines(
            @org.jetbrains.annotations.Nullable MobEffectInstance sporeRotEffect,
            @org.jetbrains.annotations.Nullable MobEffectInstance insightEffect,
            boolean deceptionActive,
            boolean mimicPresent) {
        return (sporeRotEffect != null ? 1 : 0)
                + (insightEffect != null ? 1 : 0)
                + (deceptionActive ? 1 : 0)
                + (mimicPresent ? 1 : 0);
    }

    private static int countExtraHudLines(
            boolean cycleActive, boolean colonyActive, int unreadCodex, boolean showGoalLine) {
        return (cycleActive ? 1 : 0) + (colonyActive ? 1 : 0) + (unreadCodex > 0 ? 1 : 0) - (showGoalLine ? 0 : 1);
    }

    private static int computeScannerPanelHeight(
            boolean compact,
            Set<AdaptationTrait> traits,
            Set<HiveSynergy> synergies,
            int suppressedSec,
            Set<SymbioticMutagen> mutagens,
            int infectionLevel,
            int squadLine,
            int homeoLines,
            int extraEffectLines,
            int extraHudLines) {
        if (compact) {
            int compactExtra = (infectionLevel > 0 ? 1 : 0) + squadLine + homeoLines + extraEffectLines + extraHudLines;
            return 73 + compactExtra * 10;
        }
        int extraLines = suppressedSec > 0 || !synergies.isEmpty() ? 1 + synergies.size() : 0;
        int symLines = 1
                + mutagens.size()
                + (infectionLevel > 0 ? 1 : 0)
                + squadLine
                + homeoLines
                + extraEffectLines
                + extraHudLines;
        return 70 + (traits.isEmpty() ? 10 : traits.size() * 10) + extraLines * 10 + symLines * 10;
    }

    private static void renderScannerHeaderAndThreatBar(
            GuiGraphics graphics,
            Font font,
            int x,
            int y,
            int width,
            int height,
            double threat,
            boolean protectedZone) {
        graphics.fill(x, y, x + width, y + height, MycelialUiPalette.SURFACE_BASE);
        graphics.renderOutline(
                x, y, width, height, protectedZone ? MycelialUiPalette.ACCENT_CYAN : MycelialUiPalette.BORDER_PANEL);

        HiveProgressionTier stage = ClientDiscoveryCache.getEffectiveActTier();
        graphics.drawString(
                font,
                Component.translatable(
                        "hud.mycelialmind.threat",
                        String.format(Locale.ROOT, "%.1f", threat),
                        MycelialText.progressionTier(stage)),
                x + 6,
                y + 6,
                MycelialUiPalette.TEXT_PRIMARY,
                true);

        int barX = x + 6;
        int barY = y + 17;
        int barW = width - 12;
        float shownThreat = computeShownThreat((float) threat);
        graphics.fill(barX, barY, barX + barW, barY + 6, MycelialUiPalette.SURFACE_INSET);
        int fillW = (int) Math.round(barW * Math.min(1.0, Math.max(0.0, shownThreat / 100.0)));
        int barColor = threat >= 75.0
                ? MycelialUiPalette.STATUS_DANGER
                : (threat >= 25.0 ? MycelialUiPalette.STATUS_WARNING : MycelialUiPalette.ACCENT_CYAN);
        graphics.fill(barX, barY, barX + fillW, barY + 6, barColor);
        float pulseAlpha = MycelialClientConfig.isReducedUiMotion()
                ? 0.0F
                : com.alex.mycelialmind.hive.UxJuiceEngine.computeBarPulseAlpha((float) threat - shownThreat);
        if (pulseAlpha > 0.05F && fillW > 1) {
            int pByte = Math.min(220, Math.round(pulseAlpha * 200.0F)) & 0xFF;
            graphics.fill(barX + Math.max(0, fillW - 2), barY, barX + fillW, barY + 6, (pByte << 24) | 0x00FFFFFF);
        }

        Component zoneText = Component.translatable(
                protectedZone ? "hud.mycelialmind.zone_protected" : "hud.mycelialmind.zone_exposed");
        int zoneColor = protectedZone ? MycelialUiPalette.ACCENT_CYAN : MycelialUiPalette.STATUS_WARNING;
        graphics.drawString(font, zoneText, x + 6, y + 27, zoneColor, true);
    }

    private static float computeShownThreat(float threat) {
        if (!MycelialClientConfig.smoothHudBarsEnabled()) {
            displayedThreat = threat;
            return threat;
        }
        displayedThreat = displayedThreat < 0.0F
                ? threat
                : com.alex.mycelialmind.hive.UxJuiceEngine.lerpBarValue(displayedThreat, threat, 0.18F);
        return displayedThreat;
    }

    private static int renderCompactSummaryLines(
            GuiGraphics graphics,
            Font font,
            int x,
            int lineY,
            Player player,
            @org.jetbrains.annotations.Nullable BlockPos nearestNode,
            int links,
            int suppressedSec,
            Set<AdaptationTrait> traits,
            Set<AdaptationTrait> tier2,
            Set<HiveSynergy> synergies) {
        if (suppressedSec > 0) {
            graphics.drawString(
                    font,
                    Component.translatable("hud.mycelialmind.suppressed", suppressedSec),
                    x + 6,
                    lineY,
                    MycelialUiPalette.ACCENT_SKY,
                    true);
        } else {
            graphics.drawString(
                    font,
                    Component.translatable(
                            "hud.mycelialmind.traits_compact", traits.size(), tier2.size(), synergies.size()),
                    x + 6,
                    lineY,
                    traits.isEmpty() ? MycelialUiPalette.ACCENT_MINT : MycelialUiPalette.ACCENT_GOLD,
                    true);
        }
        lineY += 10;
        drawNearestNodeLine(graphics, font, player, nearestNode, links, x + 6, lineY + 1);
        return lineY + 11;
    }

    private static int renderExpandedTraitsAndSymbiosis(
            GuiGraphics graphics,
            Font font,
            int x,
            int lineY,
            Player player,
            @org.jetbrains.annotations.Nullable BlockPos nearestNode,
            int links,
            int suppressedSec,
            Set<AdaptationTrait> traits,
            Set<AdaptationTrait> tier2,
            Set<HiveSynergy> synergies,
            Set<SymbioticMutagen> mutagens) {
        lineY = renderExpandedTraitsList(graphics, font, x, lineY, traits, tier2);
        lineY = renderExpandedSynergyLines(graphics, font, x, lineY, suppressedSec, synergies);
        drawNearestNodeLine(graphics, font, player, nearestNode, links, x + 6, lineY + 1);
        lineY += 11;
        graphics.drawString(
                font,
                Component.translatable("hud.mycelialmind.symbiosis", mutagens.size()),
                x + 6,
                lineY,
                mutagens.isEmpty() ? MycelialUiPalette.TEXT_SLATE : MycelialUiPalette.ACCENT_MINT_BRIGHT,
                true);
        lineY += 10;
        for (SymbioticMutagen m : mutagens) {
            graphics.drawString(
                    font,
                    Component.literal("  + ").append(MycelialText.mutagen(m)),
                    x + 6,
                    lineY,
                    MycelialUiPalette.ACCENT_CYAN,
                    true);
            lineY += 10;
        }
        return lineY;
    }

    private static int renderExpandedTraitsList(
            GuiGraphics graphics,
            Font font,
            int x,
            int lineY,
            Set<AdaptationTrait> traits,
            Set<AdaptationTrait> tier2) {
        if (traits.isEmpty()) {
            graphics.drawString(
                    font,
                    Component.translatable("hud.mycelialmind.traits_none"),
                    x + 6,
                    lineY,
                    MycelialUiPalette.ACCENT_MINT,
                    true);
            return lineY + 10;
        }
        for (AdaptationTrait trait : traits) {
            boolean isT2 = tier2.contains(trait);
            Component label = isT2
                    ? Component.literal("• ").append(MycelialText.trait(trait)).append(" [N2]")
                    : Component.literal("• ").append(MycelialText.trait(trait));
            graphics.drawString(
                    font,
                    label,
                    x + 6,
                    lineY,
                    isT2 ? MycelialUiPalette.STATUS_DANGER : MycelialUiPalette.ACCENT_AMBER,
                    true);
            lineY += 10;
        }
        return lineY;
    }

    private static int renderExpandedSynergyLines(
            GuiGraphics graphics, Font font, int x, int lineY, int suppressedSec, Set<HiveSynergy> synergies) {
        if (suppressedSec > 0) {
            graphics.drawString(
                    font,
                    Component.translatable("hud.mycelialmind.suppressed", suppressedSec),
                    x + 6,
                    lineY,
                    MycelialUiPalette.ACCENT_SKY,
                    true);
            return lineY + 10;
        }
        if (synergies.isEmpty()) {
            return lineY;
        }
        graphics.drawString(
                font,
                Component.translatable("hud.mycelialmind.synergies"),
                x + 6,
                lineY,
                MycelialUiPalette.ACCENT_RED_SOFT,
                true);
        lineY += 10;
        for (HiveSynergy syn : synergies) {
            graphics.drawString(
                    font,
                    Component.literal("  * ").append(MycelialText.synergy(syn)),
                    x + 6,
                    lineY,
                    MycelialUiPalette.ACCENT_ORANGE,
                    true);
            lineY += 10;
        }
        return lineY;
    }

    private static void drawTailStatusExtensions(
            GuiGraphics graphics,
            Font font,
            int x,
            int lineY,
            int maxWidth,
            boolean cycleActive,
            boolean colonyActive,
            int unreadCodex,
            boolean showGoalLine) {
        if (cycleActive) {
            graphics.drawString(
                    font,
                    Component.translatable(
                            "hud.mycelialmind.cycle_active",
                            com.alex.mycelialmind.network.ClientCycleCache.getActiveCycleNumber(),
                            com.alex.mycelialmind.hive.HiveCycleMutator.countActive(
                                    com.alex.mycelialmind.network.ClientCycleCache.getActiveMutatorMask())),
                    x,
                    lineY,
                    MycelialUiPalette.STATUS_DANGER,
                    true);
            lineY += 10;
        }
        if (colonyActive) {
            graphics.drawString(
                    font,
                    Component.translatable(
                            "hud.mycelialmind.colony_compact",
                            com.alex.mycelialmind.network.ClientColonyCache.getTier(),
                            com.alex.mycelialmind.network.ClientColonyCache.getWorkers()
                                    .size(),
                            com.alex.mycelialmind.network.ClientColonyCache.getPopCap(),
                            com.alex.mycelialmind.network.ClientColonyCache.getBiomass(),
                            com.alex.mycelialmind.network.ClientColonyCache.getMoralePct()),
                    x,
                    lineY,
                    MycelialUiPalette.ACCENT_EMERALD,
                    true);
            lineY += 10;
        }
        if (unreadCodex > 0) {
            graphics.drawString(
                    font,
                    Component.translatable("hud.mycelialmind.codex_unread", unreadCodex),
                    x,
                    lineY,
                    MycelialUiPalette.ACCENT_LIME,
                    true);
            lineY += 10;
        }
        if (showGoalLine) {
            drawGoalTrackerLine(graphics, font, x, lineY, maxWidth);
        }
    }

    private static void drawNearestNodeLine(
            GuiGraphics graphics, Font font, Player player, BlockPos nearestNode, int links, int x, int y) {
        if (nearestNode != null) {
            int dx = nearestNode.getX() - player.blockPosition().getX();
            int dz = nearestNode.getZ() - player.blockPosition().getZ();
            int dist = (int) Math.round(Math.sqrt(nearestNode.distSqr(player.blockPosition())));
            Component dir = MycelialText.cardinalDirection(dx, dz);
            graphics.drawString(
                    font,
                    Component.translatable("hud.mycelialmind.node_near", dist, dir, links),
                    x,
                    y,
                    MycelialUiPalette.ACCENT_CYAN,
                    true);
        } else {
            graphics.drawString(
                    font,
                    Component.translatable("hud.mycelialmind.node_none", links),
                    x,
                    y,
                    MycelialUiPalette.TEXT_SLATE,
                    true);
        }
    }

    private static int drawStatusTailLines(
            GuiGraphics graphics,
            Font font,
            int infectionLevel,
            MobEffectInstance sporeRotEffect,
            MobEffectInstance insightEffect,
            boolean deceptionActive,
            boolean mimicPresent,
            boolean mimicExposed,
            SynapticCommandSystem.SquadTacticalStatus squadStatus,
            int squadSec,
            boolean inDeepMycelium,
            double homeoStress,
            HomeostasisStage homeoStage,
            int smotheredPylons,
            int x,
            int lineY,
            int maxWidth) {
        if (infectionLevel > 0) {
            drawFittedStatusLine(
                    graphics,
                    font,
                    Component.translatable("hud.mycelialmind.infected", infectionLevel),
                    x,
                    lineY,
                    MycelialUiPalette.STATUS_DANGER,
                    maxWidth);
            lineY += 10;
        }
        if (sporeRotEffect != null) {
            int rotSec = Math.max(1, (int) Math.ceil(sporeRotEffect.getDuration() / 20.0));
            drawFittedStatusLine(
                    graphics,
                    font,
                    Component.translatable("hud.mycelialmind.spore_rot", rotSec),
                    x,
                    lineY,
                    MycelialUiPalette.ACCENT_RED_ALERT,
                    maxWidth);
            lineY += 10;
        }
        if (insightEffect != null) {
            int insSec = Math.max(1, (int) Math.ceil(insightEffect.getDuration() / 20.0));
            drawFittedStatusLine(
                    graphics,
                    font,
                    Component.translatable("hud.mycelialmind.synaptic_insight", insSec),
                    x,
                    lineY,
                    MycelialUiPalette.ACCENT_CYAN,
                    maxWidth);
            lineY += 10;
        }
        if (deceptionActive) {
            drawFittedStatusLine(
                    graphics,
                    font,
                    Component.translatable(
                            "hud.mycelialmind.deception_active",
                            MycelialText.stimulus(ClientHiveCache.getFalseStimulus()),
                            ClientHiveCache.getDeceptionSecondsRemaining()),
                    x,
                    lineY,
                    MycelialUiPalette.ACCENT_GREEN,
                    maxWidth);
            lineY += 10;
        }
        if (mimicPresent) {
            drawFittedStatusLine(
                    graphics,
                    font,
                    Component.translatable(
                            mimicExposed ? "hud.mycelialmind.mimic_exposed" : "hud.mycelialmind.mimic_interference"),
                    x,
                    lineY,
                    mimicExposed ? MycelialUiPalette.ACCENT_CYAN : MycelialUiPalette.ACCENT_CORAL,
                    maxWidth);
            lineY += 10;
        }
        if (squadStatus != SynapticCommandSystem.SquadTacticalStatus.NONE) {
            Component squadText =
                    switch (squadStatus) {
                        case SYNCED -> Component.translatable("hud.mycelialmind.squad_synced");
                        case DESYNCED -> Component.translatable("hud.mycelialmind.squad_desynced", squadSec);
                        case FRENZY -> Component.translatable("hud.mycelialmind.squad_frenzy", squadSec);
                        case NONE -> Component.empty();
                    };
            int squadColor =
                    switch (squadStatus) {
                        case SYNCED -> MycelialUiPalette.ACCENT_CORAL;
                        case DESYNCED -> MycelialUiPalette.ACCENT_CYAN;
                        case FRENZY -> MycelialUiPalette.STATUS_DANGER;
                        case NONE -> MycelialUiPalette.TEXT_PRIMARY;
                    };
            drawFittedStatusLine(graphics, font, squadText, x, lineY, squadColor, maxWidth);
            lineY += 10;
        }
        if (inDeepMycelium) {
            drawFittedStatusLine(
                    graphics,
                    font,
                    Component.translatable(
                            "hud.mycelialmind.homeostasis",
                            String.format("%.0f", homeoStress),
                            MycelialText.homeostasisStage(homeoStage),
                            ClientHiveCache.getHomeostasisSensitization()),
                    x,
                    lineY,
                    homeoStage.argbColor(),
                    maxWidth);
            lineY += 10;
        }
        if (smotheredPylons > 0) {
            drawFittedStatusLine(
                    graphics,
                    font,
                    Component.translatable("hud.mycelialmind.smothered_pylons", smotheredPylons),
                    x,
                    lineY,
                    MycelialUiPalette.ACCENT_RED_ALERT,
                    maxWidth);
            lineY += 10;
        }
        return lineY;
    }

    private static void drawFittedStatusLine(
            GuiGraphics graphics, Font font, Component text, int x, int y, int color, int maxWidth) {
        int textWidth = font.width(text);
        if (textWidth <= maxWidth || textWidth == 0) {
            graphics.drawString(font, text, x, y, color, true);
            return;
        }
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        float scale = (float) maxWidth / textWidth;
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.drawString(font, text, 0, 0, color, true);
        graphics.pose().popPose();
    }

    private static void drawGoalTrackerLine(GuiGraphics graphics, Font font, int x, int y, int maxWidth) {
        Minecraft mc = Minecraft.getInstance();
        ProgressionGoalEngine.ExpeditionGoal pinnedGoal = ClientDiscoveryCache.getPinnedExpeditionGoal();
        Component goalLine;
        int color;
        if (pinnedGoal != ProgressionGoalEngine.ExpeditionGoal.NONE) {
            ProgressionGoalEngine.ResearchNextStep step = ClientDiscoveryCache.resolveClientResearchNextStep(mc.player);
            Component stepText = step == ProgressionGoalEngine.ResearchNextStep.COMPLETED_NODE_DESTRUCTION
                    ? Component.translatable(
                            step.hudTranslationKey(), String.format("%.1f", ClientDiscoveryCache.getLastThreatDrop()))
                    : Component.translatable(step.hudTranslationKey());
            goalLine = Component.translatable(
                    "hud.mycelialmind.pinned_goal_tracker",
                    Component.translatable(pinnedGoal.translationKey()),
                    stepText);
            color = step.isWarning() ? MycelialUiPalette.STATUS_DANGER : MycelialUiPalette.ACCENT_CYAN;
        } else {
            HiveProgressionTier actTier = ClientDiscoveryCache.getEffectiveActTier();
            goalLine = Component.translatable(
                    "hud.mycelialmind.goal_tracker",
                    actTier.actNumber(),
                    Component.translatable(
                            ClientDiscoveryCache.getActiveShortTermGoal().translationKey()),
                    ClientDiscoveryCache.getLongTermMasteryPercent());
            color = MycelialUiPalette.ACCENT_AMBER;
        }
        com.alex.mycelialmind.client.screen.MycelialScreenDrawing.drawScaledText(
                graphics, font, goalLine, x, y, maxWidth, color, true);
    }

    private static boolean renderNearbyBossTelemetryBar(
            GuiGraphics graphics,
            Minecraft mc,
            Player player,
            int sw,
            boolean hasTideBanner,
            boolean hasHomeoBanner,
            boolean hasRemissionBanner) {
        if (mc.level == null) {
            return false;
        }
        var bosses = mc.level.getEntitiesOfClass(
                MycelialBossMob.class, player.getBoundingBox().inflate(48.0D), MycelialBossMob::isAlive);
        if (bosses.isEmpty()) {
            return false;
        }
        MycelialBossMob nearest = null;
        double bestDistSq = Double.MAX_VALUE;
        for (MycelialBossMob candidate : bosses) {
            double d = candidate.distanceToSqr(player);
            if (d < bestDistSq) {
                bestDistSq = d;
                nearest = candidate;
            }
        }
        if (nearest == null) {
            return false;
        }

        int topBanners = (hasTideBanner ? 1 : 0) + (hasHomeoBanner ? 1 : 0) + (hasRemissionBanner ? 1 : 0);
        Font font = mc.font;
        boolean broken = nearest.isCarapaceBroken();
        BossCombatState state = nearest.getCombatState();
        boolean telegraphLocked = state == BossCombatState.WINDUP && nearest.isTelegraphLocked();
        boolean comboActive = nearest.isComboActive();
        int remainingAnchors =
                nearest instanceof HiveCoreBossEntity hiveBoss ? hiveBoss.getSyncedRemainingAnchors() : 0;

        Component header = Component.translatable(
                "hud.mycelialmind.boss_header",
                nearest.getDisplayName(),
                nearest.getActiveBossPhase(),
                nearest.getMaxBossPhases());
        int carapacePct = Math.round(nearest.getCarapaceIntegrityRatio() * 100.0F);
        Component carapaceLabel = broken
                ? Component.translatable("hud.mycelialmind.boss_carapace_broken")
                : Component.translatable("hud.mycelialmind.boss_carapace_intact", carapacePct);
        int headerW = font.width(header);
        int labelW = font.width(carapaceLabel);

        int panelW = Math.min(sw - 16, Math.max(228, headerW + labelW + 18));
        int panelH = 38;
        int panelX = (sw - panelW) / 2;
        int panelY = Math.max(40, BossOverlaySpace.bottom() + 4) + topBanners * 17;
        if (panelW < 24 || panelY + panelH > graphics.guiHeight() - 8) {
            return false;
        }
        bossPanelX = panelX;
        bossPanelY = panelY;
        bossPanelWidth = panelW;
        bossPanelHeight = panelH;

        boolean flashToggle = !MycelialClientConfig.isReducedUiMotion() && ((player.tickCount / 2) % 2 == 0);
        int borderCol;
        if (telegraphLocked) {
            borderCol = flashToggle ? MycelialUiPalette.STATUS_DANGER : MycelialUiPalette.ACCENT_AMBER;
        } else if (broken) {
            borderCol = MycelialUiPalette.STATUS_WARNING;
        } else if (state == BossCombatState.WINDUP) {
            borderCol = MycelialUiPalette.STATUS_DANGER;
        } else {
            borderCol = MycelialUiPalette.BORDER_PANEL;
        }
        graphics.fill(panelX, panelY, panelX + panelW, panelY + panelH, MycelialUiPalette.SURFACE_BASE);
        graphics.renderOutline(panelX, panelY, panelW, panelH, borderCol);

        String fittedLabel = font.plainSubstrByWidth(carapaceLabel.getString(), Math.max(0, panelW / 2 - 8));
        int fittedLabelW = font.width(fittedLabel);
        graphics.drawString(
                font,
                font.plainSubstrByWidth(header.getString(), Math.max(0, panelW - fittedLabelW - 16)),
                panelX + 5,
                panelY + 4,
                MycelialUiPalette.TEXT_PRIMARY,
                true);
        int carapaceTextColor = broken ? MycelialUiPalette.STATUS_WARNING : MycelialUiPalette.ACCENT_CORAL;
        graphics.drawString(font, fittedLabel, panelX + panelW - fittedLabelW - 5, panelY + 4, carapaceTextColor, true);

        // Carapace Integrity Bar
        int barX = panelX + 5;
        int barW = panelW - 10;
        int carapaceBarY = panelY + 15;
        graphics.fill(barX, carapaceBarY, barX + barW, carapaceBarY + 4, MycelialUiPalette.SURFACE_INSET);
        if (broken) {
            float brokenRatio = Math.min(1.0F, nearest.getCarapaceBrokenTicksRemaining() / 160.0F);
            int fillW = Math.round(barW * brokenRatio);
            graphics.fill(barX, carapaceBarY, barX + fillW, carapaceBarY + 4, MycelialUiPalette.STATUS_WARNING);
        } else {
            int fillW = Math.round(barW * nearest.getCarapaceIntegrityRatio());
            graphics.fill(barX, carapaceBarY, barX + fillW, carapaceBarY + 4, MycelialUiPalette.ACCENT_CORAL);
        }

        // Telegraph / Combat State Line + Progress Bar
        BossAttackId activeAttack = nearest.getActiveAttack();
        Component attackName = Component.translatable(activeAttack.translationKey());
        Component stateText;
        int stateColor;
        int stateBarColor;
        float barFill;
        switch (state) {
            case WINDUP -> {
                stateText = telegraphLocked
                        ? Component.translatable("hud.mycelialmind.boss_telegraph_locked", attackName)
                        : Component.translatable("hud.mycelialmind.boss_telegraph_windup", attackName);
                stateColor = telegraphLocked ? MycelialUiPalette.STATUS_DANGER : MycelialUiPalette.ACCENT_CORAL;
                stateBarColor = telegraphLocked ? MycelialUiPalette.STATUS_DANGER : MycelialUiPalette.ACCENT_CORAL;
                barFill = nearest.getStateProgress();
            }
            case ACTIVE -> {
                stateText = Component.translatable("hud.mycelialmind.boss_telegraph_active", attackName);
                stateColor = MycelialUiPalette.STATUS_DANGER;
                stateBarColor = MycelialUiPalette.STATUS_DANGER;
                barFill = 1.0F;
            }
            case STAGGERED -> {
                stateText = Component.translatable("hud.mycelialmind.boss_telegraph_staggered");
                stateColor = MycelialUiPalette.ACCENT_CYAN;
                stateBarColor = MycelialUiPalette.ACCENT_CYAN;
                barFill = 1.0F - nearest.getStateProgress();
            }
            case RECOVERY -> {
                stateText = Component.translatable("hud.mycelialmind.boss_telegraph_recovery");
                stateColor = MycelialUiPalette.ACCENT_CORAL;
                stateBarColor = MycelialUiPalette.ACCENT_CORAL;
                barFill = 1.0F - nearest.getStateProgress();
            }
            default -> {
                stateText = Component.translatable("hud.mycelialmind.boss_telegraph_idle");
                stateColor = MycelialUiPalette.TEXT_MUTED;
                stateBarColor = MycelialUiPalette.BORDER_SUBTLE;
                barFill = 0.0F;
            }
        }
        int badgeWidth = remainingAnchors > 0
                ? font.width(Component.translatable("hud.mycelialmind.boss_anchors_badge", remainingAnchors, 3))
                : comboActive ? font.width(Component.translatable("hud.mycelialmind.boss_combo_badge")) : 0;
        graphics.drawString(
                font,
                font.plainSubstrByWidth(
                        stateText.getString(), Math.max(0, barW - (badgeWidth > 0 ? badgeWidth + 4 : 0))),
                barX,
                panelY + 22,
                stateColor,
                true);

        // Right-aligned live COMBO / Sentinel Anchors badge
        if (remainingAnchors > 0) {
            Component anchorsBadge = Component.translatable("hud.mycelialmind.boss_anchors_badge", remainingAnchors, 3);
            String fittedBadge = font.plainSubstrByWidth(anchorsBadge.getString(), barW);
            int badgeW = font.width(fittedBadge);
            graphics.drawString(
                    font, fittedBadge, panelX + panelW - badgeW - 5, panelY + 22, MycelialUiPalette.ACCENT_SKY, true);
        } else if (comboActive) {
            Component comboBadge = Component.translatable("hud.mycelialmind.boss_combo_badge");
            String fittedBadge = font.plainSubstrByWidth(comboBadge.getString(), barW);
            int badgeW = font.width(fittedBadge);
            graphics.drawString(
                    font, fittedBadge, panelX + panelW - badgeW - 5, panelY + 22, MycelialUiPalette.ACCENT_AMBER, true);
        }
        int stateBarY = panelY + 32;
        graphics.fill(barX, stateBarY, barX + barW, stateBarY + 3, MycelialUiPalette.SURFACE_VIOLET_TINT);
        int stateFillW = Math.round(barW * Math.max(0.0F, Math.min(1.0F, barFill)));
        if (stateFillW > 0) {
            graphics.fill(barX, stateBarY, barX + stateFillW, stateBarY + 3, stateBarColor);
        }
        return true;
    }

    private static void renderMinimalistReticleCues(GuiGraphics graphics, Player player, int cx, int cy) {
        float flashAlpha = ClientJuiceController.getReticleFlashAlpha();
        if (flashAlpha > 0.02F) {
            int alphaByte = Math.min(230, Math.max(12, Math.round(flashAlpha * 215.0F))) & 0xFF;
            int col = PackedColorArgb.withAlpha(ClientJuiceController.getReticleFlashArgb(), alphaByte);
            int gap = 6 + Math.round((1.0F - flashAlpha) * 4.0F);
            int arm = 3;
            // Top-left corner ticks
            graphics.fill(cx - gap - arm, cy - gap, cx - gap, cy - gap + 1, col);
            graphics.fill(cx - gap, cy - gap - arm, cx - gap + 1, cy - gap, col);
            // Top-right corner ticks
            graphics.fill(cx + gap, cy - gap, cx + gap + arm + 1, cy - gap + 1, col);
            graphics.fill(cx + gap, cy - gap - arm, cx + gap + 1, cy - gap, col);
            // Bottom-left corner ticks
            graphics.fill(cx - gap - arm, cy + gap, cx - gap, cy + gap + 1, col);
            graphics.fill(cx - gap, cy + gap + 1, cx - gap + 1, cy + gap + arm + 1, col);
            // Bottom-right corner ticks
            graphics.fill(cx + gap, cy + gap, cx + gap + arm + 1, cy + gap + 1, col);
            graphics.fill(cx + gap, cy + gap + 1, cx + gap + 1, cy + gap + arm + 1, col);
        }

        var arcs = ClientJuiceController.getActiveDirectionalArcs();
        if (arcs.isEmpty()) {
            return;
        }
        final float radius = 18.0F;
        for (ClientJuiceController.DirectionalArc arc : arcs) {
            float alpha = UxJuiceEngine.computeReticleFlashAlpha(arc.ticksLeft(), arc.maxTicks());
            if (alpha <= 0.02F) {
                continue;
            }
            int alphaByte = Math.min(220, Math.max(16, Math.round(alpha * 200.0F))) & 0xFF;
            int col = PackedColorArgb.withAlpha(arc.argb(), alphaByte);
            float bearing = UxJuiceEngine.computeRelativeThreatBearingRad(
                    player.getYRot(), arc.x() - player.getX(), arc.z() - player.getZ());
            for (int step = -1; step <= 1; step++) {
                double a = bearing + step * 0.20D;
                float r = step == 0 ? radius + 1.5F : radius;
                int px = cx + Math.round((float) Math.sin(a) * r);
                int py = cy - Math.round((float) Math.cos(a) * r);
                int size = step == 0 ? 2 : 1;
                graphics.fill(px - size / 2, py - size / 2, px - size / 2 + size, py - size / 2 + size, col);
            }
        }
    }
}
