package com.alex.mycelialmind;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.alex.mycelialmind.hive.BossPhaseOrganPolicy;
import org.junit.jupiter.api.Test;

class BossPhaseOrganPolicyTest {
    @Test
    void sporeBehemothThermalOrganTogglesAndFlipsToOverheatWhenBroken() {
        assertFalse(BossPhaseOrganPolicy.isBehemothThermalOrganActive(1, false, false));
        assertEquals(1.0F, BossPhaseOrganPolicy.behemothIncomingDamageScale(1, false, false), 1e-5F);
        assertEquals(1.0F, BossPhaseOrganPolicy.behemothIncomingDamageScale(1, true, false), 1e-5F);

        assertTrue(BossPhaseOrganPolicy.isBehemothThermalOrganActive(2, false, false));
        assertEquals(
                BossPhaseOrganPolicy.BEHEMOTH_INTACT_DAMAGE_SCALE,
                BossPhaseOrganPolicy.behemothIncomingDamageScale(2, false, false),
                1e-5F);

        assertFalse(BossPhaseOrganPolicy.isBehemothThermalOrganActive(2, true, false));
        assertEquals(
                BossPhaseOrganPolicy.BEHEMOTH_OVERHEAT_DAMAGE_SCALE,
                BossPhaseOrganPolicy.behemothIncomingDamageScale(2, true, false),
                1e-5F);

        assertFalse(BossPhaseOrganPolicy.isBehemothThermalOrganActive(2, false, true));
        assertEquals(1.0F, BossPhaseOrganPolicy.behemothIncomingDamageScale(2, false, true), 1e-5F);
    }

    @Test
    void hiveCoreResonanceOrganAcceleratesCooldownsOnlyWhenIntactInPhaseThree() {
        assertFalse(BossPhaseOrganPolicy.isHiveCoreResonanceOrganActive(2, false, false));
        assertEquals(0, BossPhaseOrganPolicy.hiveCoreExtraCooldownDecay(2, false, false, 0));

        assertTrue(BossPhaseOrganPolicy.isHiveCoreResonanceOrganActive(3, false, false));
        assertEquals(1, BossPhaseOrganPolicy.hiveCoreExtraCooldownDecay(3, false, false, 0));
        assertEquals(0, BossPhaseOrganPolicy.hiveCoreExtraCooldownDecay(3, false, false, 1));
        assertEquals(0, BossPhaseOrganPolicy.hiveCoreExtraCooldownDecay(3, false, false, 2));
        assertEquals(1, BossPhaseOrganPolicy.hiveCoreExtraCooldownDecay(3, false, false, 3));

        assertFalse(BossPhaseOrganPolicy.isHiveCoreResonanceOrganActive(3, true, false));
        assertEquals(0, BossPhaseOrganPolicy.hiveCoreExtraCooldownDecay(3, true, false, 3));
        assertFalse(BossPhaseOrganPolicy.isHiveCoreResonanceOrganActive(3, false, true));
        assertEquals(0, BossPhaseOrganPolicy.hiveCoreExtraCooldownDecay(3, false, true, 6));
    }

    @Test
    void apexMatriarchChoirEmpowersPhaseThreePsychicBurstsAndSilencesWhenBroken() {
        assertFalse(BossPhaseOrganPolicy.isMatriarchChoirOrganActive(2, false, false));
        assertEquals(1.0F, BossPhaseOrganPolicy.matriarchPsychicDamageScale(2, false, false), 1e-5F);

        assertTrue(BossPhaseOrganPolicy.isMatriarchChoirOrganActive(3, false, false));
        assertEquals(
                BossPhaseOrganPolicy.MATRIARCH_CHOIR_ACTIVE_DAMAGE_SCALE,
                BossPhaseOrganPolicy.matriarchPsychicDamageScale(3, false, false),
                1e-5F);

        assertFalse(BossPhaseOrganPolicy.isMatriarchChoirOrganActive(3, true, false));
        assertEquals(
                BossPhaseOrganPolicy.MATRIARCH_CHOIR_SILENCED_DAMAGE_SCALE,
                BossPhaseOrganPolicy.matriarchPsychicDamageScale(3, true, false),
                1e-5F);

        assertFalse(BossPhaseOrganPolicy.isMatriarchChoirOrganActive(3, false, true));
        assertEquals(1.0F, BossPhaseOrganPolicy.matriarchPsychicDamageScale(3, false, true), 1e-5F);
    }
}
