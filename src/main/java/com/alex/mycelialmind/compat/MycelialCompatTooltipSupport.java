package com.alex.mycelialmind.compat;

import com.alex.mycelialmind.block.EphemeralChitinBlock;
import com.alex.mycelialmind.block.HiveAltarBlock;
import com.alex.mycelialmind.block.MatriarchAltarBlock;
import com.alex.mycelialmind.block.MycelialRiftBlock;
import com.alex.mycelialmind.block.RootCapShelfBlock;
import com.alex.mycelialmind.block.SporeBulbBlock;
import com.alex.mycelialmind.block.SporeVentBlock;
import com.alex.mycelialmind.entity.HyphalVeinEntity;
import com.alex.mycelialmind.entity.MycelialMob;
import com.alex.mycelialmind.hive.AdaptationTrait;
import com.alex.mycelialmind.hive.HiveSynergy;
import com.alex.mycelialmind.hive.PostMatriarchExpeditionRules;
import com.alex.mycelialmind.network.PostMatriarchExpeditionSyncPayload;
import com.alex.mycelialmind.util.MycelialText;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.block.Block;

/**
 * Shared common-safe HUD/tooltip formatting helpers for Jade, The One Probe, and JourneyMap integrations.
 * Intentionally carries zero third-party compat imports to preserve ArchUnit mod isolation boundaries.
 */
public final class MycelialCompatTooltipSupport {
    private MycelialCompatTooltipSupport() {}

    @Nullable
    public static MutableComponent formatMobTraitsList(MycelialMob mob) {
        var traits = mob.getTraits();
        if (traits.isEmpty()) {
            return null;
        }
        var tier2 = mob.getTier2Traits();
        MutableComponent list = Component.empty();
        boolean first = true;
        for (AdaptationTrait trait : traits) {
            if (!first) {
                list.append(", ");
            }
            list.append(MycelialText.trait(trait));
            if (tier2.contains(trait)) {
                list.append(" [N2]");
            }
            first = false;
        }
        return list;
    }

    @Nullable
    public static MutableComponent formatMobSynergiesList(MycelialMob mob) {
        var synergies = mob.getSynergies();
        if (synergies.isEmpty()) {
            return null;
        }
        MutableComponent list = Component.empty();
        boolean first = true;
        for (HiveSynergy synergy : synergies) {
            if (!first) {
                list.append(", ");
            }
            list.append(MycelialText.synergy(synergy));
            first = false;
        }
        return list;
    }

    @Nullable
    public static String resolveStaticBlockTooltipKey(Block block) {
        if (block instanceof SporeBulbBlock) {
            return "jade.mycelialmind.spore_bulb";
        }
        if (block instanceof EphemeralChitinBlock) {
            return "jade.mycelialmind.ephemeral_chitin";
        }
        if (block instanceof MycelialRiftBlock) {
            return "jade.mycelialmind.mycelial_rift";
        }
        if (block instanceof HiveAltarBlock) {
            return "jade.mycelialmind.hive_altar";
        }
        if (block instanceof MatriarchAltarBlock) {
            return "jade.mycelialmind.matriarch_altar";
        }
        if (block instanceof SporeVentBlock) {
            return "jade.mycelialmind.spore_vent";
        }
        if (block instanceof RootCapShelfBlock) {
            return "jade.mycelialmind.root_cap_shelf";
        }
        return null;
    }

    public static List<PostMatriarchExpeditionRules.EnclaveSnapshot> toEnclaveSnapshots(
            List<PostMatriarchExpeditionSyncPayload.Marker> markers) {
        List<PostMatriarchExpeditionRules.EnclaveSnapshot> snapshots = new ArrayList<>(markers.size());
        for (var marker : markers) {
            snapshots.add(new PostMatriarchExpeditionRules.EnclaveSnapshot(
                    marker.outcomeId(), marker.pos().getX(), marker.pos().getZ(), marker.stability()));
        }
        return snapshots;
    }

    public static List<Component> buildHyphalVeinMorphologyLines(HyphalVeinEntity vein) {
        List<Component> lines = new ArrayList<>(4);
        lines.add(Component.translatable(
                "jade.mycelialmind.hyphal_vein_morphology",
                Component.translatable(vein.getMorphology().translationKey())));
        if (vein.isSymbioticGraft()) {
            lines.add(Component.translatable("jade.mycelialmind.hyphal_vein_state_symbiotic"));
        }
        if (vein.isAnastomosed()) {
            lines.add(Component.translatable("jade.mycelialmind.hyphal_vein_state_anastomosed"));
        }
        if (vein.isTendonPrimed()) {
            lines.add(Component.translatable("jade.mycelialmind.hyphal_vein_state_primed"));
        }
        if (vein.getMorphology().isSporangial() && !vein.isCauterized()) {
            lines.add(Component.translatable(
                    "jade.mycelialmind.hyphal_vein_sporangial_charge",
                    Math.round(vein.getSporangialCharge() * 100.0F)));
        }
        if (vein.isCauterized()) {
            lines.add(Component.translatable("jade.mycelialmind.hyphal_vein_state_cauterized"));
        }
        return lines;
    }

    public static Component formatEdaphicProfileLine(
            com.alex.mycelialmind.world.EdaphicPropagationEngine.EdaphicProfile profile, float effectiveMoisture) {
        if (!profile.replaceable() || profile.growthMultiplier() <= 0.0F) {
            return Component.translatable("jade.mycelialmind.edaphic_barrier");
        }
        return Component.translatable(
                "jade.mycelialmind.edaphic_profile",
                Math.round(profile.porosity() * 100.0F),
                Math.round(effectiveMoisture * 100.0F),
                String.format(java.util.Locale.ROOT, "%.1f", profile.nutrientYield()));
    }
}
