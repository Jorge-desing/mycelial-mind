package com.alex.mycelialmind.hive;

import com.alex.mycelialmind.world.SynapticNetworkTopology;
import java.util.Locale;
import javax.annotation.Nullable;

/**
 * Evaluates physical cognitive bandwidth from the active enemy Synaptic Node network topology.
 * Destroying or purifying nodes degrades the Hive Mind from full predictive adaptation down to
 * reactive or fragmented instinct.
 */
public final class HiveCognitiveBandwidth {
    public static final float FRAGMENTED_BANDWIDTH = 0.20F;
    public static final float REACTIVE_BASE_BANDWIDTH = 0.45F;
    public static final float PREDICTIVE_BASE_BANDWIDTH = 0.85F;

    public enum CognitiveTier {
        FRAGMENTED("fragmented"),
        REACTIVE("reactive"),
        PREDICTIVE("predictive");

        private final String id;

        CognitiveTier(String id) {
            this.id = id;
        }

        public String id() {
            return this.id;
        }
    }

    public record BandwidthSnapshot(
            CognitiveTier tier, float bandwidth, int enemyNodes, int activeLinks, int clusters, int criticalRelays) {
        public static final BandwidthSnapshot EMPTY =
                new BandwidthSnapshot(CognitiveTier.FRAGMENTED, FRAGMENTED_BANDWIDTH, 0, 0, 0, 0);

        public String formatCompact() {
            return String.format(
                    Locale.ROOT,
                    "%s(bw=%.2f, nodes=%d, links=%d, clusters=%d, relays=%d)",
                    this.tier.name(),
                    this.bandwidth,
                    this.enemyNodes,
                    this.activeLinks,
                    this.clusters,
                    this.criticalRelays);
        }
    }

    private HiveCognitiveBandwidth() {}

    /**
     * Pure deterministic evaluator suitable for both runtime updates and headless unit tests.
     */
    public static BandwidthSnapshot evaluate(@Nullable SynapticNetworkTopology.TopologySummary summary) {
        if (summary == null || summary.nodeCount() <= 0) {
            return BandwidthSnapshot.EMPTY;
        }
        int nodes = summary.nodeCount();
        int links = Math.max(0, summary.edgeCount());
        int clusters = Math.max(1, summary.clusterCount());
        int relays = summary.criticalNodes().size();

        int extraClusters = Math.max(0, clusters - 1);
        float clusterPenalty = Math.min(0.24F, extraClusters * 0.08F);
        float relayBonus = (clusters == 1 && relays > 0) ? Math.min(0.06F, relays * 0.02F) : 0.0F;

        if (nodes >= 3 && links >= 2) {
            float raw = PREDICTIVE_BASE_BANDWIDTH + Math.min(0.15F, (links - 2) * 0.03F) + relayBonus - clusterPenalty;
            if ((clusters >= 3 && links < nodes) || raw < PREDICTIVE_BASE_BANDWIDTH) {
                float demoted = Math.max(REACTIVE_BASE_BANDWIDTH, Math.min(0.78F, raw));
                return new BandwidthSnapshot(CognitiveTier.REACTIVE, demoted, nodes, links, clusters, relays);
            }
            float clamped = Math.max(PREDICTIVE_BASE_BANDWIDTH, Math.min(1.00F, raw));
            return new BandwidthSnapshot(CognitiveTier.PREDICTIVE, clamped, nodes, links, clusters, relays);
        }

        float reactive =
                REACTIVE_BASE_BANDWIDTH + Math.min(0.20F, nodes * 0.08F + links * 0.05F) - clusterPenalty * 0.5F;
        float clampedReactive = Math.max(REACTIVE_BASE_BANDWIDTH, Math.min(0.65F, reactive));
        return new BandwidthSnapshot(CognitiveTier.REACTIVE, clampedReactive, nodes, links, clusters, relays);
    }
}
