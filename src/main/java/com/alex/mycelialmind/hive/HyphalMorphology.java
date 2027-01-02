package com.alex.mycelialmind.hive;

import java.util.List;

/**
 * Dynamic biological morphologies for {@code HyphalVeinEntity} strands:
 * exploratory tripwire filaments, peristaltic arterial conduits, and taut chitinous tendons.
 */
public enum HyphalMorphology {
    EXPLORATORY(0, "exploratory", 0.75F, 1.45D, 0.78F, 1.08F, 0.90F, 0.0040D, 0.065D),
    ARTERIAL(1, "arterial", 1.00F, 1.75D, 1.22F, 1.18F, 0.74F, 0.0018D, 0.020D),
    TENDON(2, "tendon", 1.35F, 2.05D, 1.08F, 1.12F, 0.56F, 0.0003D, 0.008D),
    SPORANGIAL(3, "sporangial", 1.15F, 1.55D, 1.12F, 1.10F, 0.86F, 0.0025D, 0.035D);

    public static final List<HyphalMorphology> VALUES = List.of(values());

    private final int id;
    private final String serializedName;
    private final float growthIntervalFactor;
    private final double maxTensionRatio;
    private final float widthScale;
    private final float mycelialSpeedBoost;
    private final float bareDragBase;
    private final double xpbdCompliance;
    private final double xpbdBendingCompliance;

    HyphalMorphology(
            int id,
            String serializedName,
            float growthIntervalFactor,
            double maxTensionRatio,
            float widthScale,
            float mycelialSpeedBoost,
            float bareDragBase,
            double xpbdCompliance,
            double xpbdBendingCompliance) {
        this.id = id;
        this.serializedName = serializedName;
        this.growthIntervalFactor = growthIntervalFactor;
        this.maxTensionRatio = maxTensionRatio;
        this.widthScale = widthScale;
        this.mycelialSpeedBoost = mycelialSpeedBoost;
        this.bareDragBase = bareDragBase;
        this.xpbdCompliance = xpbdCompliance;
        this.xpbdBendingCompliance = xpbdBendingCompliance;
    }

    public int id() {
        return id;
    }

    public String serializedName() {
        return serializedName;
    }

    public float growthIntervalFactor() {
        return growthIntervalFactor;
    }

    public double maxTensionRatio() {
        return maxTensionRatio;
    }

    public float widthScale() {
        return widthScale;
    }

    public float mycelialSpeedBoost() {
        return mycelialSpeedBoost;
    }

    public float bareDragBase() {
        return bareDragBase;
    }

    public double xpbdCompliance() {
        return xpbdCompliance;
    }

    public double xpbdBendingCompliance() {
        return xpbdBendingCompliance;
    }

    public boolean hasPeristalsis() {
        return this == ARTERIAL;
    }

    public boolean isSporangial() {
        return this == SPORANGIAL;
    }

    public String translationKey() {
        return "morphology.mycelialmind." + serializedName;
    }

    public double sensoryRadius() {
        return this == EXPLORATORY ? 2.6D : 0.0D;
    }

    public boolean snaresSprintingIntruders() {
        return this == TENDON;
    }

    public boolean resistsBareHandWhenUncauterized() {
        return this == TENDON;
    }

    public float waveDetachVulnerability() {
        return switch (this) {
            case EXPLORATORY -> 0.62F;
            case ARTERIAL -> 0.68F;
            case TENDON -> 0.85F;
            case SPORANGIAL -> 0.60F;
        };
    }

    public static HyphalMorphology fromId(int id) {
        for (HyphalMorphology m : VALUES) {
            if (m.id == id) {
                return m;
            }
        }
        return EXPLORATORY;
    }
}
