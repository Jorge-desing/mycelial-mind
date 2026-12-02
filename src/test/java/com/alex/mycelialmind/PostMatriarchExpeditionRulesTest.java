package com.alex.mycelialmind;

import com.alex.mycelialmind.hive.PostMatriarchExpeditionRules;
import com.alex.mycelialmind.hive.StimulusType;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PostMatriarchExpeditionRulesTest {
    @Test
    void dominantStimulusSelectsStableFloraPalette() {
        assertEquals(PostMatriarchExpeditionRules.BASE_PALETTE, PostMatriarchExpeditionRules.paletteForStimuli(Map.of()));

        Map<StimulusType, Double> scores = new EnumMap<>(StimulusType.class);
        scores.put(StimulusType.PROJECTILE, 25.0);
        scores.put(StimulusType.FIRE, 40.0);
        assertEquals(PostMatriarchExpeditionRules.FIRE_PALETTE, PostMatriarchExpeditionRules.paletteForStimuli(scores));

        scores.put(StimulusType.MAGIC, 40.0);
        assertEquals(PostMatriarchExpeditionRules.FIRE_PALETTE, PostMatriarchExpeditionRules.paletteForStimuli(scores),
                "Tied scores keep the first StimulusType order for a repeatable color.");
    }

    @Test
    void routePulsesRequirePylonClearAreaAndCooldown() {
        assertFalse(PostMatriarchExpeditionRules.canStartNextRoutePulse(false, 0, 0, 0L, 0L));
        assertFalse(PostMatriarchExpeditionRules.canStartNextRoutePulse(true, 1, 0, 0L, 0L));
        assertTrue(PostMatriarchExpeditionRules.canStartNextRoutePulse(true, 0, 0, 0L, 0L));
        assertFalse(PostMatriarchExpeditionRules.canStartNextRoutePulse(
                true, 0, 1, 99L, 0L));
        assertTrue(PostMatriarchExpeditionRules.canStartNextRoutePulse(
                true, 0, 1, PostMatriarchExpeditionRules.ROUTE_PULSE_COOLDOWN_TICKS, 0L));
        assertFalse(PostMatriarchExpeditionRules.canStartNextRoutePulse(
                true, 0, PostMatriarchExpeditionRules.REQUIRED_ROUTE_PULSES, 1000L, 0L));
        assertFalse(PostMatriarchExpeditionRules.routeIsComplete(3, 1));
        assertTrue(PostMatriarchExpeditionRules.routeIsComplete(3, 0));
    }

    @Test
    void gardenCompletesAfterThreeLinkedFloraFoci() {
        assertFalse(PostMatriarchExpeditionRules.gardenIsComplete(2));
        assertTrue(PostMatriarchExpeditionRules.gardenIsComplete(3));
        assertTrue(PostMatriarchExpeditionRules.gardenIsComplete(4));
    }

    @Test
    void epigeneticPulseAndGardenRulesRespectBoundsAndAntiCheese() {
        assertEquals(1, PostMatriarchExpeditionRules.computePulseExtraAttackers(1, false, true));
        assertEquals(2, PostMatriarchExpeditionRules.computePulseExtraAttackers(1, true, true));
        assertEquals(PostMatriarchExpeditionRules.MAX_TOTAL_EXTRA_ATTACKERS,
                PostMatriarchExpeditionRules.computePulseExtraAttackers(5, true, true));

        assertEquals(0.18D,
                PostMatriarchExpeditionRules.computePulsePromotionChance(0.30D, true, false), 1.0E-6);
        assertEquals(0.40D,
                PostMatriarchExpeditionRules.computePulsePromotionChance(0.30D, false, true), 1.0E-6);
        assertEquals(0.0D,
                PostMatriarchExpeditionRules.computePulsePromotionChance(0.05D, true, false), 1.0E-6);
        assertEquals(0.95D,
                PostMatriarchExpeditionRules.computePulsePromotionChance(0.92D, false, true), 1.0E-6);
        assertEquals(0.0D,
                PostMatriarchExpeditionRules.computePulsePromotionChance(Double.NaN, false, false), 1.0E-6);

        assertEquals(PostMatriarchExpeditionRules.MAX_EPIGENETIC_COUNTER_TARGETS,
                PostMatriarchExpeditionRules.computeEpigeneticCounterTargetCap(true));
        assertEquals(0, PostMatriarchExpeditionRules.computeEpigeneticCounterTargetCap(false));

        assertEquals(0.0D, PostMatriarchExpeditionRules.computeGardenHomeostasisRelief(0.0F), 1.0E-6);
        assertEquals(0.0D, PostMatriarchExpeditionRules.computeGardenHomeostasisRelief(0.9F), 1.0E-6);
        assertEquals(0.0D, PostMatriarchExpeditionRules.computeGardenHomeostasisRelief(Float.NaN), 1.0E-6);
        assertEquals(PostMatriarchExpeditionRules.GARDEN_FOCUS_HOMEOSTASIS_CALM,
                PostMatriarchExpeditionRules.computeGardenHomeostasisRelief(4.5F), 1.0E-6);
    }
}
