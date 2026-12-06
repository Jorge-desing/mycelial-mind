package com.alex.mycelialmind.entity.ai.brain.steering;

import net.minecraft.world.phys.Vec3;

/**
 * Pure clean-room 8-slot Context Steering engine for 2D XZ ground flanking and
 * 3D altitude-aware hazard avoidance without heap allocations on neighbor loops.
 */
public final class HiveContextSteering {
    public static final int DIRECTIONS = 8;
    private static final double[] DIR_X = new double[DIRECTIONS];
    private static final double[] DIR_Z = new double[DIRECTIONS];

    static {
        for (int i = 0; i < DIRECTIONS; i++) {
            double angle = (Math.PI * 2.0D * i) / DIRECTIONS;
            DIR_X[i] = Math.cos(angle);
            DIR_Z[i] = Math.sin(angle);
        }
    }

    private HiveContextSteering() {}

    public static Vec3 computeContextDirection2D(
            double ox,
            double oz,
            double goalX,
            double goalZ,
            double[] hazardX,
            double[] hazardZ,
            double[] hazardRadius,
            int hazardCount,
            double[] allyX,
            double[] allyZ,
            int allyCount,
            float flankAngleBiasRadians) {
        double gx = goalX - ox;
        double gz = goalZ - oz;
        double goalLenSq = gx * gx + gz * gz;
        if (goalLenSq < 1.0E-8D && hazardCount <= 0) {
            return Vec3.ZERO;
        }
        double dirGoalX = 0.0D;
        double dirGoalZ = 0.0D;
        if (goalLenSq >= 1.0E-8D) {
            double invGoal = 1.0D / Math.sqrt(goalLenSq);
            double rawGx = gx * invGoal;
            double rawGz = gz * invGoal;
            if (Math.abs(flankAngleBiasRadians) > 1.0E-4F) {
                double cosB = Math.cos(flankAngleBiasRadians);
                double sinB = Math.sin(flankAngleBiasRadians);
                dirGoalX = rawGx * cosB - rawGz * sinB;
                dirGoalZ = rawGx * sinB + rawGz * cosB;
            } else {
                dirGoalX = rawGx;
                dirGoalZ = rawGz;
            }
        }

        int safeHazards = (hazardX != null && hazardZ != null && hazardRadius != null)
                ? Math.min(hazardCount, Math.min(hazardX.length, Math.min(hazardZ.length, hazardRadius.length)))
                : 0;
        int safeAllies =
                (allyX != null && allyZ != null) ? Math.min(allyCount, Math.min(allyX.length, allyZ.length)) : 0;

        double[] netScores = new double[DIRECTIONS];
        double bestScore = -Double.MAX_VALUE;
        int bestSlot = -1;

        for (int i = 0; i < DIRECTIONS; i++) {
            double sx = DIR_X[i];
            double sz = DIR_Z[i];
            double interest = goalLenSq >= 1.0E-8D ? Math.max(0.0D, sx * dirGoalX + sz * dirGoalZ) : 0.25D;
            double danger = 0.0D;

            for (int h = 0; h < safeHazards; h++) {
                double hx = hazardX[h] - ox;
                double hz = hazardZ[h] - oz;
                double distSq = hx * hx + hz * hz;
                double r = Math.max(1.0D, hazardRadius[h]);
                if (distSq < r * r && distSq > 1.0E-8D) {
                    double dist = Math.sqrt(distSq);
                    double proximity = 1.0D - (dist / r);
                    double align = Math.max(0.0D, sx * (hx / dist) + sz * (hz / dist));
                    danger = Math.max(danger, (align * align) * (0.70D + 0.80D * proximity));
                }
            }

            for (int a = 0; a < safeAllies; a++) {
                double ax = allyX[a] - ox;
                double az = allyZ[a] - oz;
                double distSq = ax * ax + az * az;
                if (distSq < 9.0D && distSq > 1.0E-8D) {
                    double dist = Math.sqrt(distSq);
                    double align = Math.max(0.0D, sx * (ax / dist) + sz * (az / dist));
                    danger = Math.max(danger, align * (1.0D - dist / 3.0D) * 0.55D);
                }
            }

            double rawSlotScore = interest - danger;
            netScores[i] = Math.max(0.0D, rawSlotScore);
            if (rawSlotScore > bestScore) {
                bestScore = rawSlotScore;
                bestSlot = i;
            }
        }

        if (bestSlot < 0) {
            return Vec3.ZERO;
        }
        int left = (bestSlot + DIRECTIONS - 1) % DIRECTIONS;
        int right = (bestSlot + 1) % DIRECTIONS;
        double wCenter = Math.max(0.25D, netScores[bestSlot]);
        double wLeft = netScores[left] * 0.5D;
        double wRight = netScores[right] * 0.5D;
        double blendX = DIR_X[bestSlot] * wCenter + DIR_X[left] * wLeft + DIR_X[right] * wRight;
        double blendZ = DIR_Z[bestSlot] * wCenter + DIR_Z[left] * wLeft + DIR_Z[right] * wRight;
        double lenSq = blendX * blendX + blendZ * blendZ;
        if (lenSq > 1.0E-6D) {
            double invLen = 1.0D / Math.sqrt(lenSq);
            return new Vec3(blendX * invLen, 0.0D, blendZ * invLen);
        }
        return new Vec3(DIR_X[bestSlot], 0.0D, DIR_Z[bestSlot]);
    }

    public static Vec3 computeContextDirection3D(
            double ox,
            double oy,
            double oz,
            double goalX,
            double goalY,
            double goalZ,
            double[] hazardX,
            double[] hazardY,
            double[] hazardZ,
            double[] hazardRadius,
            int hazardCount,
            double preferredAltitudeOffset) {
        Vec3 horiz = computeContextDirection2D(
                ox, oz, goalX, goalZ, hazardX, hazardZ, hazardRadius, hazardCount, null, null, 0, 0.0F);
        double dy = (goalY + preferredAltitudeOffset) - oy;
        int safeHazards = (hazardX != null && hazardY != null && hazardZ != null && hazardRadius != null)
                ? Math.min(
                        hazardCount,
                        Math.min(
                                hazardX.length,
                                Math.min(hazardY.length, Math.min(hazardZ.length, hazardRadius.length))))
                : 0;
        double verticalAvoid = 0.0D;
        for (int h = 0; h < safeHazards; h++) {
            double dx = ox - hazardX[h];
            double dh = oy - hazardY[h];
            double dz = oz - hazardZ[h];
            double r = Math.max(1.0D, hazardRadius[h]);
            double distSq = dx * dx + dh * dh + dz * dz;
            if (distSq < r * r) {
                double proximity = 1.0D - (Math.sqrt(distSq) / r);
                verticalAvoid += (dh >= 0.0D ? 0.65D : -0.35D) * proximity;
            }
        }
        double clampedY = Math.max(-0.85D, Math.min(0.85D, (dy * 0.25D) + verticalAvoid));
        Vec3 raw = new Vec3(horiz.x, clampedY, horiz.z);
        double lenSq = raw.lengthSqr();
        if (lenSq < 1.0E-8D) {
            return Vec3.ZERO;
        }
        return raw.scale(1.0D / Math.sqrt(lenSq));
    }
}
