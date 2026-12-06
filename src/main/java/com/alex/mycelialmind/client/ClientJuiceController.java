package com.alex.mycelialmind.client;

import com.alex.mycelialmind.config.MycelialClientConfig;
import com.alex.mycelialmind.entity.MycelialBossMob;
import com.alex.mycelialmind.hive.BossCombatArchitectureEngine.BossCombatState;
import com.alex.mycelialmind.hive.UxJuiceEngine;
import com.alex.mycelialmind.network.ClientHiveCache;
import com.alex.mycelialmind.network.JuiceCuePayload;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Client-side controller coordinating quadratic trauma camera shake, directional damage roll,
 * punctual elastic FOV kicks (never breathing continuously), and minimalist crosshair/arc cues.
 */
public final class ClientJuiceController {
    public record DirectionalArc(double x, double y, double z, int argb, int ticksLeft, int maxTicks) {}

    private static final int MAX_DIRECTIONAL_ARCS = 3;

    private static float trauma = 0.0F;
    private static float lateralRollSign = 0.0F;
    private static UxJuiceEngine.FovPulseState fovPulse = UxJuiceEngine.FovPulseState.ZERO;
    private static double lastThreat = -1.0D;
    private static int lastSuppressedSec = 0;
    private static int lastHurtTime = 0;
    private static float timeTicks = 0.0F;

    private static int reticleFlashArgb = 0;
    private static int reticleFlashTicks = 0;
    private static int reticleFlashMaxTicks = 0;
    private static final List<DirectionalArc> directionalArcs = new ArrayList<>(MAX_DIRECTIONAL_ARCS);

    private ClientJuiceController() {}

    public static void reset() {
        trauma = 0.0F;
        lateralRollSign = 0.0F;
        fovPulse = UxJuiceEngine.FovPulseState.ZERO;
        lastThreat = -1.0D;
        lastSuppressedSec = 0;
        lastHurtTime = 0;
        timeTicks = 0.0F;
        reticleFlashArgb = 0;
        reticleFlashTicks = 0;
        reticleFlashMaxTicks = 0;
        directionalArcs.clear();
    }

    public static void triggerShake(float amount) {
        if (Float.isFinite(amount) && amount > 0.0F) {
            trauma = Math.min(1.0F, Math.max(trauma, amount));
        }
    }

    public static void addTrauma(float amount) {
        if (Float.isFinite(amount) && amount > 0.0F) {
            trauma = Math.min(1.0F, trauma + amount);
        }
    }

    public static void triggerFovKick(float velocityImpulseDegPerTick) {
        if (!Float.isFinite(velocityImpulseDegPerTick) || Math.abs(velocityImpulseDegPerTick) < 1e-4F) {
            return;
        }
        float nextVel = Math.max(-8.0F, Math.min(8.0F, fovPulse.velocityDegPerTick() + velocityImpulseDegPerTick));
        fovPulse = new UxJuiceEngine.FovPulseState(fovPulse.offsetDeg(), nextVel);
    }

    public static void onJuiceCue(JuiceCuePayload payload) {
        if (payload == null) {
            return;
        }
        UxJuiceEngine.JuiceCueType cue = payload.resolveType();
        float intensity =
                Float.isFinite(payload.intensity()) ? Math.max(0.0F, Math.min(1.5F, payload.intensity())) : 1.0F;

        addTrauma(cue.defaultTrauma() * intensity);
        if (Math.abs(cue.defaultFovKickDeg()) > 0.01F) {
            triggerFovKick(cue.defaultFovKickDeg() * intensity * 0.45F);
        }
        if (cue.flashDurationTicks() > 0) {
            reticleFlashArgb = cue.reticleArgb();
            reticleFlashMaxTicks = cue.flashDurationTicks();
            reticleFlashTicks = cue.flashDurationTicks();
        }
        if (payload.hasSource() && cue.arcDurationTicks() > 0) {
            if (directionalArcs.size() >= MAX_DIRECTIONAL_ARCS) {
                directionalArcs.remove(0);
            }
            directionalArcs.add(new DirectionalArc(
                    payload.sourceX(),
                    payload.sourceY(),
                    payload.sourceZ(),
                    cue.reticleArgb(),
                    cue.arcDurationTicks(),
                    cue.arcDurationTicks()));
        }
        if (MycelialClientConfig.uiAudioFeedbackEnabled()) {
            switch (cue) {
                case WEAKPOINT_CRIT -> ClientUiAudio.playReticleCue(1.28F, 0.30F);
                case CARAPACE_BREAK -> ClientUiAudio.playReticleCue(0.72F, 0.36F);
                case PROJECTILE_DEFLECT -> ClientUiAudio.playReticleCue(0.82F, 0.28F);
                case RELIC_PULSE -> ClientUiAudio.playReticleCue(1.18F, 0.26F);
                case MYCORRHIZAL_TRAVEL -> ClientUiAudio.playReticleCue(1.38F, 0.22F);
                case BOSS_TELEGRAPH -> ClientUiAudio.playReticleCue(0.64F, 0.30F);
                case AMBUSH_ALERT -> ClientUiAudio.playReticleCue(0.92F, 0.28F);
            }
        }
    }

    public static void tick(@Nullable Player player) {
        timeTicks += 1.0F;
        trauma = UxJuiceEngine.computeShakeDecay(trauma, 0.055F);
        lateralRollSign *= 0.80F;
        if (Math.abs(lateralRollSign) < 0.01F) {
            lateralRollSign = 0.0F;
        }
        fovPulse = UxJuiceEngine.stepFovPulse(fovPulse, 0.28F, 0.68F);

        if (reticleFlashTicks > 0) {
            reticleFlashTicks--;
        }
        if (!directionalArcs.isEmpty()) {
            for (int i = directionalArcs.size() - 1; i >= 0; i--) {
                DirectionalArc arc = directionalArcs.get(i);
                if (arc.ticksLeft() <= 1) {
                    directionalArcs.remove(i);
                } else {
                    directionalArcs.set(
                            i,
                            new DirectionalArc(
                                    arc.x(), arc.y(), arc.z(), arc.argb(), arc.ticksLeft() - 1, arc.maxTicks()));
                }
            }
        }

        if (player == null) {
            return;
        }
        if (player.hurtTime > lastHurtTime && player.hurtTime >= 7) {
            triggerShake(0.55F);
            DamageSource lastDamage = player.getLastDamageSource();
            if (lastDamage != null && lastDamage.getSourcePosition() != null) {
                Vec3 src = lastDamage.getSourcePosition();
                float bearing = UxJuiceEngine.computeRelativeThreatBearingRad(
                        player.getYRot(), src.x - player.getX(), src.z - player.getZ());
                lateralRollSign = (float) Math.sin(bearing);
            }
        }
        lastHurtTime = player.hurtTime;

        int supSec = ClientHiveCache.getSuppressionSecondsRemaining();
        if (supSec > lastSuppressedSec + 2) {
            triggerShake(0.45F);
        }
        lastSuppressedSec = supSec;

        double threat = ClientHiveCache.getThreatLevel();
        if (lastThreat >= 0.0D && threat - lastThreat >= 4.0D) {
            triggerShake(0.32F);
        }
        lastThreat = threat;

        if (player.level() != null && ((int) timeTicks & 3) == 0) {
            for (MycelialBossMob boss : player.level()
                    .getEntitiesOfClass(
                            MycelialBossMob.class, player.getBoundingBox().inflate(24.0D), MycelialBossMob::isAlive)) {
                if (boss.getCombatState() == BossCombatState.ACTIVE) {
                    triggerShake(0.28F);
                    break;
                }
            }
        }
    }

    public static void applyCameraShake(ViewportEvent.ComputeCameraAngles event) {
        float scale = (float) MycelialClientConfig.screenShakeScale();
        if (trauma <= 0.001F || scale <= 0.0F) {
            return;
        }
        float[] delta = UxJuiceEngine.computeTraumaShake(trauma, timeTicks + (float) event.getPartialTick(), scale);
        float dirRoll = UxJuiceEngine.computeDirectionalDamageRoll(trauma, lateralRollSign, scale);
        event.setYaw(event.getYaw() + delta[0]);
        event.setPitch(event.getPitch() + delta[1]);
        event.setRoll(event.getRoll() + delta[2] + dirRoll);
    }

    public static void applyFovPulse(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov()) {
            return;
        }
        float fovScale = (float) MycelialClientConfig.fovPulseScale();
        if (fovScale <= 0.001F || Math.abs(fovPulse.offsetDeg()) < 0.01F) {
            return;
        }
        float clampedDelta = UxJuiceEngine.computeClampedFovDelta(fovPulse.offsetDeg(), fovScale);
        if (Math.abs(clampedDelta) > 0.005F) {
            event.setFOV(event.getFOV() + clampedDelta);
        }
    }

    public static float getReticleFlashAlpha() {
        return UxJuiceEngine.computeReticleFlashAlpha(reticleFlashTicks, reticleFlashMaxTicks);
    }

    public static int getReticleFlashArgb() {
        return reticleFlashArgb;
    }

    public static List<DirectionalArc> getActiveDirectionalArcs() {
        return directionalArcs.isEmpty() ? List.of() : Collections.unmodifiableList(directionalArcs);
    }
}
