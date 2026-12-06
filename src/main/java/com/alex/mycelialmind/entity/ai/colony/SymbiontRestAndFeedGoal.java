package com.alex.mycelialmind.entity.ai.colony;

import com.alex.mycelialmind.colony.ColonySiteHabit;
import com.alex.mycelialmind.colony.ColonySiteMemory;
import com.alex.mycelialmind.colony.SovereignColonyData;
import com.alex.mycelialmind.colony.SovereignColonyEngine;
import com.alex.mycelialmind.colony.SovereignColonySavedData;
import com.alex.mycelialmind.entity.ColonySymbiontEntity;
import com.alex.mycelialmind.registry.ModParticles;
import com.alex.mycelialmind.registry.ModSounds;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;

/**
 * Clean-room upkeep AI goal: when a Symbiont's fatigue rises or nutrition/HP drops,
 * it releases active order leases, returns to the Sovereign Nexus (or nearest linked outpost),
 * consumes 1 biomass if needed, rests, and recovers before resuming colony duties.
 */
public class SymbiontRestAndFeedGoal extends Goal {
    private final ColonySymbiontEntity worker;
    private BlockPos restAnchor;
    private int restTicks = 0;
    private boolean earlyMemoryRest;

    public SymbiontRestAndFeedGoal(ColonySymbiontEntity worker) {
        this.worker = worker;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (!(worker.level() instanceof ServerLevel level)) {
            return false;
        }
        if (worker.isStandby()
                || !com.alex.mycelialmind.entity.ai.brain.core.HiveHtnGate.allows(
                        worker, "REST_AND_FEED", level.getGameTime())) {
            return false;
        }
        SovereignColonyData colony = worker.getColonyData(level);
        if (colony == null) {
            return false;
        }
        if (worker.canRetreatToRest() || worker.hasDialectRestRequest()) {
            return true;
        }
        if (worker.getTarget() != null || worker.getFatigue() < 60.0F || worker.getNutrition() <= 20.0F) {
            return false;
        }
        BlockPos site = colony.findNearestMemorySite(worker.blockPosition(), 16.0D);
        return site != null && colony.usesSiteHabit(site, ColonySiteHabit.REST_BEFORE_RETURN);
    }

    @Override
    public boolean canContinueToUse() {
        if (!(worker.level() instanceof ServerLevel level)) {
            return false;
        }
        if (worker.isStandby()
                || !com.alex.mycelialmind.entity.ai.brain.core.HiveHtnGate.allows(
                        worker, "REST_AND_FEED", level.getGameTime())) {
            return false;
        }
        boolean recovered = SovereignColonyEngine.isRecoveredFromRest(worker.getFatigue(), worker.getNutrition())
                && worker.getHealth() >= worker.getMaxHealth() * 0.85F;
        return (!recovered || restTicks == 0) && restTicks < 240 && worker.getColonyData(level) != null;
    }

    @Override
    public void start() {
        restTicks = 0;
        worker.consumeDialectRestRequest();
        earlyMemoryRest = !worker.canRetreatToRest() && worker.getTarget() == null && worker.getFatigue() >= 60.0F;
        worker.setResting(true);
        worker.setTaskState("resting");
        if (worker.level() instanceof ServerLevel level) {
            SovereignColonyData colony = worker.getColonyData(level);
            if (colony != null) {
                colony.getOrderBoard().releaseWorkerReservations(worker.getUUID());
                restAnchor = findNearestAnchor(colony);
                BlockPos site = colony.findNearestMemorySite(worker.blockPosition(), 16.0D);
                if (site != null) {
                    ColonySiteMemory memory = colony.getSiteMemory(site);
                    if (earlyMemoryRest) {
                        worker.markEarlyRestAt(site);
                    } else if (worker.getTarget() == null
                            && worker.getFatigue() >= 80.0F
                            && worker.getNutrition() > 20.0F
                            && memory != null) {
                        boolean startedTrial =
                                memory.recordIncident(ColonySiteHabit.REST_BEFORE_RETURN, 2, level.getGameTime());
                        if (startedTrial) {
                            level.sendParticles(
                                    ModParticles.PSYCHIC_WAVE.get(),
                                    site.getX() + 0.5D,
                                    site.getY() + 1.0D,
                                    site.getZ() + 0.5D,
                                    1,
                                    0.0D,
                                    0.0D,
                                    0.0D,
                                    0.0D);
                        }
                        SovereignColonySavedData.get(level).setDirty();
                    }
                }
            } else {
                restAnchor = worker.getHomeAnchor();
            }
        }
    }

    @Override
    public void stop() {
        worker.setResting(false);
        worker.setTaskState("idle");
        restAnchor = null;
        earlyMemoryRest = false;
    }

    @Override
    public void tick() {
        if (!(worker.level() instanceof ServerLevel level) || restAnchor == null) {
            return;
        }
        restTicks++;
        double distSq = worker.blockPosition().distSqr(restAnchor);
        if (distSq > 9.0D) {
            if (restTicks % 15 == 1 || worker.getNavigation().isDone()) {
                worker.getNavigation()
                        .moveTo(restAnchor.getX() + 0.5D, restAnchor.getY() + 0.2D, restAnchor.getZ() + 0.5D, 1.15D);
            }
            return;
        }

        worker.getNavigation().stop();
        worker.getLookControl().setLookAt(restAnchor.getX() + 0.5D, restAnchor.getY() + 0.5D, restAnchor.getZ() + 0.5D);
        worker.setFatigue(Math.max(0.0F, worker.getFatigue() - 4.0F));
        worker.heal(1.5F);

        if (worker.getNutrition() < 75.0F && restTicks % 20 == 0) {
            SovereignColonyData colony = worker.getColonyData(level);
            if (colony != null && colony.consumeBiomass(SovereignColonyEngine.getRestBiomassCost())) {
                worker.setNutrition(100.0F);
                worker.setMorale(worker.getMorale() + 6.0F);
                worker.markRestedAt(level.getGameTime());
                SovereignColonySavedData.get(level).setDirty();
                level.sendParticles(
                        ModParticles.BIO_LUME.get(),
                        worker.getX(),
                        worker.getY() + 0.6,
                        worker.getZ(),
                        8,
                        0.25,
                        0.25,
                        0.25,
                        0.02);
                level.playSound(
                        null,
                        worker.blockPosition(),
                        ModSounds.SYMBIOTIC_NODE_CHARGE.get(),
                        worker.getSoundSource(),
                        0.45F,
                        1.3F);
            } else {
                worker.setNutrition(Math.min(75.0F, worker.getNutrition() + 5.0F));
            }
            worker.syncRosterToColony();
        }
    }

    private BlockPos findNearestAnchor(SovereignColonyData colony) {
        BlockPos best = colony.getNexusPos();
        double bestDist = worker.blockPosition().distSqr(best);
        for (BlockPos outpost : colony.getLinkedOutposts()) {
            double d = worker.blockPosition().distSqr(outpost);
            if (d < bestDist) {
                bestDist = d;
                best = outpost;
            }
        }
        return best;
    }
}
