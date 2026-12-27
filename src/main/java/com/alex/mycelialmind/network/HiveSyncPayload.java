package com.alex.mycelialmind.network;

import com.alex.mycelialmind.MycelialMind;
import com.alex.mycelialmind.block.entity.SynapticNodeBlockEntity;
import com.alex.mycelialmind.config.MycelialConfig;
import com.alex.mycelialmind.entity.SynapticMimicEntity;
import com.alex.mycelialmind.hive.AdaptationTrait;
import com.alex.mycelialmind.hive.HiveMindSavedData;
import com.alex.mycelialmind.hive.HiveSynergy;
import com.alex.mycelialmind.hive.PlayerHabit;
import com.alex.mycelialmind.hive.StimulusType;
import com.alex.mycelialmind.hive.SynapticCommandSystem;
import com.alex.mycelialmind.registry.ModEffects;
import com.alex.mycelialmind.util.EnumBitmask;
import com.alex.mycelialmind.world.DimensionalHomeostasisDirector;
import com.alex.mycelialmind.world.DimensionalHomeostasisEngine;
import com.alex.mycelialmind.world.DimensionalHomeostasisSavedData;
import com.alex.mycelialmind.world.PurificationZoneTracker;
import com.alex.mycelialmind.world.SynapticNodeType;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Synchronizes Hive Mind threat level, Tier 1 & Tier 2 traits, HiveSynergies,
 * 5 StimulusType scores, protection status, network links, and nearest Node to clients.
 */
public record HiveSyncPayload(
        double threatLevel,
        int traitMask,
        int tier2Mask,
        int synergyMask,
        boolean inProtectedZone,
        boolean hasNearestNode,
        BlockPos nearestNodePos,
        int activeNetworkLinks,
        int suppressionSecondsRemaining,
        double meleeScore,
        double projectileScore,
        double fireScore,
        double explosionScore,
        double magicScore,
        int totalNodes,
        int totalPylons,
        int pylonRadius,
        int linkRadius,
        BlockPos playerAnchorPos,
        List<NodeMarker> nearbyNodes,
        List<BlockPos> nearbyPylons,
        int fungalTideSecondsRemaining,
        double medicHabitScore,
        double mobilityHabitScore,
        double bastionHabitScore,
        double shadowHabitScore,
        double shieldHabitScore,
        double aerialHabitScore,
        double trapHabitScore,
        int falseStimulusOrdinal,
        int deceptionSecondsRemaining,
        int deceptionCooldownSecondsRemaining,
        double nearestVolatileBuffer,
        int squadTacticalStatus,
        int squadStatusSecondsRemaining,
        double homeostasisStress,
        int homeostasisStage,
        boolean acidRainExposed,
        int smotheredPylonCount,
        double traitActivationThreshold,
        double tier2ActivationThreshold,
        int homeostasisSensitization,
        List<BlockPos> smotheredPylons,
        List<InflamedChunkMarker> inflamedChunks,
        boolean deepMyceliumBreached,
        boolean matriarchDefeated,
        int matriarchRemissionSecondsRemaining)
        implements CustomPacketPayload {
    private static final int MAX_SYNC_NODES = 64;
    private static final int MAX_SYNC_PYLONS = 32;
    private static final int MAX_SYNC_INFLAMED_CHUNKS = 64;

    public record NodeMarker(BlockPos pos, SynapticNodeType type) {}

    public record InflamedChunkMarker(int chunkX, int chunkZ, int stressPercent, int stageId, int sensitization) {}

    public static final Type<HiveSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "hive_sync"));

    public static final StreamCodec<ByteBuf, HiveSyncPayload> STREAM_CODEC =
            StreamCodec.of(HiveSyncPayload::encode, HiveSyncPayload::decode);

    public static final HiveSyncPayload EMPTY = builder().build();

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private double threatLevel;
        private int traitMask;
        private int tier2Mask;
        private int synergyMask;
        private boolean inProtectedZone;
        private boolean hasNearestNode;
        private BlockPos nearestNodePos = BlockPos.ZERO;
        private int activeNetworkLinks;
        private int suppressionSecondsRemaining;
        private double meleeScore;
        private double projectileScore;
        private double fireScore;
        private double explosionScore;
        private double magicScore;
        private int totalNodes;
        private int totalPylons;
        private int pylonRadius = 24;
        private int linkRadius = 28;
        private BlockPos playerAnchorPos = BlockPos.ZERO;
        private List<NodeMarker> nearbyNodes = List.of();
        private List<BlockPos> nearbyPylons = List.of();
        private int fungalTideSecondsRemaining;
        private double medicHabitScore;
        private double mobilityHabitScore;
        private double bastionHabitScore;
        private double shadowHabitScore;
        private double shieldHabitScore;
        private double aerialHabitScore;
        private double trapHabitScore;
        private int falseStimulusOrdinal = -1;
        private int deceptionSecondsRemaining;
        private int deceptionCooldownSecondsRemaining;
        private double nearestVolatileBuffer;
        private int squadTacticalStatus;
        private int squadStatusSecondsRemaining;
        private double homeostasisStress;
        private int homeostasisStage;
        private boolean acidRainExposed;
        private int smotheredPylonCount;
        private double traitActivationThreshold = 70.0;
        private double tier2ActivationThreshold = 200.0;
        private int homeostasisSensitization;
        private List<BlockPos> smotheredPylons = List.of();
        private List<InflamedChunkMarker> inflamedChunks = List.of();
        private boolean deepMyceliumBreached;
        private boolean matriarchDefeated;
        private int matriarchRemissionSecondsRemaining;

        private Builder() {}

        public Builder threatLevel(double threatLevel) {
            this.threatLevel = threatLevel;
            return this;
        }

        public Builder traitMask(int traitMask) {
            this.traitMask = traitMask;
            return this;
        }

        public Builder traits(Set<AdaptationTrait> traits) {
            this.traitMask = encodeTraits(traits != null ? traits : Set.of());
            return this;
        }

        public Builder tier2Mask(int tier2Mask) {
            this.tier2Mask = tier2Mask;
            return this;
        }

        public Builder tier2Traits(Set<AdaptationTrait> traits) {
            this.tier2Mask = encodeTraits(traits != null ? traits : Set.of());
            return this;
        }

        public Builder synergyMask(int synergyMask) {
            this.synergyMask = synergyMask;
            return this;
        }

        public Builder synergies(Set<HiveSynergy> synergies) {
            this.synergyMask = encodeSynergies(synergies != null ? synergies : Set.of());
            return this;
        }

        public Builder inProtectedZone(boolean inProtectedZone) {
            this.inProtectedZone = inProtectedZone;
            return this;
        }

        public Builder hasNearestNode(boolean hasNearestNode) {
            this.hasNearestNode = hasNearestNode;
            return this;
        }

        public Builder nearestNodePos(BlockPos nearestNodePos) {
            this.nearestNodePos = nearestNodePos != null ? nearestNodePos : BlockPos.ZERO;
            return this;
        }

        public Builder nearestNode(BlockPos nearestNodePos) {
            this.hasNearestNode = nearestNodePos != null;
            this.nearestNodePos = nearestNodePos != null ? nearestNodePos : BlockPos.ZERO;
            return this;
        }

        public Builder activeNetworkLinks(int activeNetworkLinks) {
            this.activeNetworkLinks = activeNetworkLinks;
            return this;
        }

        public Builder suppressionSecondsRemaining(int suppressionSecondsRemaining) {
            this.suppressionSecondsRemaining = suppressionSecondsRemaining;
            return this;
        }

        public Builder meleeScore(double meleeScore) {
            this.meleeScore = meleeScore;
            return this;
        }

        public Builder projectileScore(double projectileScore) {
            this.projectileScore = projectileScore;
            return this;
        }

        public Builder fireScore(double fireScore) {
            this.fireScore = fireScore;
            return this;
        }

        public Builder explosionScore(double explosionScore) {
            this.explosionScore = explosionScore;
            return this;
        }

        public Builder magicScore(double magicScore) {
            this.magicScore = magicScore;
            return this;
        }

        public Builder totalNodes(int totalNodes) {
            this.totalNodes = totalNodes;
            return this;
        }

        public Builder totalPylons(int totalPylons) {
            this.totalPylons = totalPylons;
            return this;
        }

        public Builder pylonRadius(int pylonRadius) {
            this.pylonRadius = pylonRadius;
            return this;
        }

        public Builder linkRadius(int linkRadius) {
            this.linkRadius = linkRadius;
            return this;
        }

        public Builder playerAnchorPos(BlockPos playerAnchorPos) {
            this.playerAnchorPos = playerAnchorPos != null ? playerAnchorPos : BlockPos.ZERO;
            return this;
        }

        public Builder nearbyNodes(List<NodeMarker> nearbyNodes) {
            this.nearbyNodes = nearbyNodes != null ? nearbyNodes : List.of();
            return this;
        }

        public Builder nearbyPylons(List<BlockPos> nearbyPylons) {
            this.nearbyPylons = nearbyPylons != null ? nearbyPylons : List.of();
            return this;
        }

        public Builder fungalTideSecondsRemaining(int fungalTideSecondsRemaining) {
            this.fungalTideSecondsRemaining = fungalTideSecondsRemaining;
            return this;
        }

        public Builder medicHabitScore(double medicHabitScore) {
            this.medicHabitScore = medicHabitScore;
            return this;
        }

        public Builder mobilityHabitScore(double mobilityHabitScore) {
            this.mobilityHabitScore = mobilityHabitScore;
            return this;
        }

        public Builder bastionHabitScore(double bastionHabitScore) {
            this.bastionHabitScore = bastionHabitScore;
            return this;
        }

        public Builder shadowHabitScore(double shadowHabitScore) {
            this.shadowHabitScore = shadowHabitScore;
            return this;
        }

        public Builder shieldHabitScore(double shieldHabitScore) {
            this.shieldHabitScore = shieldHabitScore;
            return this;
        }

        public Builder aerialHabitScore(double aerialHabitScore) {
            this.aerialHabitScore = aerialHabitScore;
            return this;
        }

        public Builder trapHabitScore(double trapHabitScore) {
            this.trapHabitScore = trapHabitScore;
            return this;
        }

        public Builder falseStimulusOrdinal(int falseStimulusOrdinal) {
            this.falseStimulusOrdinal = falseStimulusOrdinal;
            return this;
        }

        public Builder deceptionSecondsRemaining(int deceptionSecondsRemaining) {
            this.deceptionSecondsRemaining = deceptionSecondsRemaining;
            return this;
        }

        public Builder deceptionCooldownSecondsRemaining(int deceptionCooldownSecondsRemaining) {
            this.deceptionCooldownSecondsRemaining = deceptionCooldownSecondsRemaining;
            return this;
        }

        public Builder nearestVolatileBuffer(double nearestVolatileBuffer) {
            this.nearestVolatileBuffer = nearestVolatileBuffer;
            return this;
        }

        public Builder squadTacticalStatus(int squadTacticalStatus) {
            this.squadTacticalStatus = squadTacticalStatus;
            return this;
        }

        public Builder squadStatusSecondsRemaining(int squadStatusSecondsRemaining) {
            this.squadStatusSecondsRemaining = squadStatusSecondsRemaining;
            return this;
        }

        public Builder homeostasisStress(double homeostasisStress) {
            this.homeostasisStress = homeostasisStress;
            return this;
        }

        public Builder homeostasisStage(int homeostasisStage) {
            this.homeostasisStage = homeostasisStage;
            return this;
        }

        public Builder acidRainExposed(boolean acidRainExposed) {
            this.acidRainExposed = acidRainExposed;
            return this;
        }

        public Builder smotheredPylonCount(int smotheredPylonCount) {
            this.smotheredPylonCount = smotheredPylonCount;
            return this;
        }

        public Builder traitActivationThreshold(double traitActivationThreshold) {
            this.traitActivationThreshold = traitActivationThreshold;
            return this;
        }

        public Builder tier2ActivationThreshold(double tier2ActivationThreshold) {
            this.tier2ActivationThreshold = tier2ActivationThreshold;
            return this;
        }

        public Builder homeostasisSensitization(int homeostasisSensitization) {
            this.homeostasisSensitization = homeostasisSensitization;
            return this;
        }

        public Builder smotheredPylons(List<BlockPos> smotheredPylons) {
            this.smotheredPylons = smotheredPylons != null ? smotheredPylons : List.of();
            return this;
        }

        public Builder inflamedChunks(List<InflamedChunkMarker> inflamedChunks) {
            this.inflamedChunks = inflamedChunks != null ? inflamedChunks : List.of();
            return this;
        }

        public Builder deepMyceliumBreached(boolean deepMyceliumBreached) {
            this.deepMyceliumBreached = deepMyceliumBreached;
            return this;
        }

        public Builder matriarchDefeated(boolean matriarchDefeated) {
            this.matriarchDefeated = matriarchDefeated;
            return this;
        }

        public Builder matriarchRemissionSecondsRemaining(int matriarchRemissionSecondsRemaining) {
            this.matriarchRemissionSecondsRemaining = matriarchRemissionSecondsRemaining;
            return this;
        }

        public HiveSyncPayload build() {
            return new HiveSyncPayload(
                    threatLevel,
                    traitMask,
                    tier2Mask,
                    synergyMask,
                    inProtectedZone,
                    hasNearestNode,
                    nearestNodePos,
                    activeNetworkLinks,
                    suppressionSecondsRemaining,
                    meleeScore,
                    projectileScore,
                    fireScore,
                    explosionScore,
                    magicScore,
                    totalNodes,
                    totalPylons,
                    pylonRadius,
                    linkRadius,
                    playerAnchorPos,
                    nearbyNodes,
                    nearbyPylons,
                    fungalTideSecondsRemaining,
                    medicHabitScore,
                    mobilityHabitScore,
                    bastionHabitScore,
                    shadowHabitScore,
                    shieldHabitScore,
                    aerialHabitScore,
                    trapHabitScore,
                    falseStimulusOrdinal,
                    deceptionSecondsRemaining,
                    deceptionCooldownSecondsRemaining,
                    nearestVolatileBuffer,
                    squadTacticalStatus,
                    squadStatusSecondsRemaining,
                    homeostasisStress,
                    homeostasisStage,
                    acidRainExposed,
                    smotheredPylonCount,
                    traitActivationThreshold,
                    tier2ActivationThreshold,
                    homeostasisSensitization,
                    smotheredPylons,
                    inflamedChunks,
                    deepMyceliumBreached,
                    matriarchDefeated,
                    matriarchRemissionSecondsRemaining);
        }
    }

    private static void encode(ByteBuf buf, HiveSyncPayload payload) {
        ByteBufCodecs.DOUBLE.encode(buf, payload.threatLevel());
        ByteBufCodecs.VAR_INT.encode(buf, payload.traitMask());
        ByteBufCodecs.VAR_INT.encode(buf, payload.tier2Mask());
        ByteBufCodecs.VAR_INT.encode(buf, payload.synergyMask());
        ByteBufCodecs.BOOL.encode(buf, payload.inProtectedZone());
        ByteBufCodecs.BOOL.encode(buf, payload.hasNearestNode());
        BlockPos.STREAM_CODEC.encode(buf, payload.nearestNodePos());
        ByteBufCodecs.VAR_INT.encode(buf, payload.activeNetworkLinks());
        ByteBufCodecs.VAR_INT.encode(buf, payload.suppressionSecondsRemaining());
        ByteBufCodecs.DOUBLE.encode(buf, payload.meleeScore());
        ByteBufCodecs.DOUBLE.encode(buf, payload.projectileScore());
        ByteBufCodecs.DOUBLE.encode(buf, payload.fireScore());
        ByteBufCodecs.DOUBLE.encode(buf, payload.explosionScore());
        ByteBufCodecs.DOUBLE.encode(buf, payload.magicScore());
        ByteBufCodecs.VAR_INT.encode(buf, payload.totalNodes());
        ByteBufCodecs.VAR_INT.encode(buf, payload.totalPylons());
        ByteBufCodecs.VAR_INT.encode(buf, payload.pylonRadius());
        ByteBufCodecs.VAR_INT.encode(buf, payload.linkRadius());
        BlockPos.STREAM_CODEC.encode(buf, payload.playerAnchorPos());

        NetworkCodecSupport.encodeBoundedList(buf, payload.nearbyNodes(), MAX_SYNC_NODES, (b, marker) -> {
            BlockPos.STREAM_CODEC.encode(b, marker.pos());
            ByteBufCodecs.VAR_INT.encode(b, marker.type().ordinal());
        });
        NetworkCodecSupport.encodeBoundedList(
                buf, payload.nearbyPylons(), MAX_SYNC_PYLONS, (b, pos) -> BlockPos.STREAM_CODEC.encode(b, pos));
        ByteBufCodecs.VAR_INT.encode(buf, payload.fungalTideSecondsRemaining());
        ByteBufCodecs.DOUBLE.encode(buf, payload.medicHabitScore());
        ByteBufCodecs.DOUBLE.encode(buf, payload.mobilityHabitScore());
        ByteBufCodecs.DOUBLE.encode(buf, payload.bastionHabitScore());
        ByteBufCodecs.DOUBLE.encode(buf, payload.shadowHabitScore());
        ByteBufCodecs.DOUBLE.encode(buf, payload.shieldHabitScore());
        ByteBufCodecs.DOUBLE.encode(buf, payload.aerialHabitScore());
        ByteBufCodecs.DOUBLE.encode(buf, payload.trapHabitScore());
        ByteBufCodecs.VAR_INT.encode(buf, payload.falseStimulusOrdinal());
        ByteBufCodecs.VAR_INT.encode(buf, payload.deceptionSecondsRemaining());
        ByteBufCodecs.VAR_INT.encode(buf, payload.deceptionCooldownSecondsRemaining());
        ByteBufCodecs.DOUBLE.encode(buf, payload.nearestVolatileBuffer());
        ByteBufCodecs.VAR_INT.encode(buf, payload.squadTacticalStatus());
        ByteBufCodecs.VAR_INT.encode(buf, payload.squadStatusSecondsRemaining());
        ByteBufCodecs.DOUBLE.encode(buf, payload.homeostasisStress());
        ByteBufCodecs.VAR_INT.encode(buf, payload.homeostasisStage());
        ByteBufCodecs.BOOL.encode(buf, payload.acidRainExposed());
        ByteBufCodecs.VAR_INT.encode(buf, payload.smotheredPylonCount());
        ByteBufCodecs.DOUBLE.encode(buf, payload.traitActivationThreshold());
        ByteBufCodecs.DOUBLE.encode(buf, payload.tier2ActivationThreshold());
        ByteBufCodecs.VAR_INT.encode(buf, payload.homeostasisSensitization());
        NetworkCodecSupport.encodeBoundedList(
                buf, payload.smotheredPylons(), MAX_SYNC_PYLONS, (b, pos) -> BlockPos.STREAM_CODEC.encode(b, pos));
        NetworkCodecSupport.encodeBoundedList(buf, payload.inflamedChunks(), MAX_SYNC_INFLAMED_CHUNKS, (b, ic) -> {
            ByteBufCodecs.VAR_INT.encode(b, ic.chunkX());
            ByteBufCodecs.VAR_INT.encode(b, ic.chunkZ());
            ByteBufCodecs.VAR_INT.encode(b, ic.stressPercent());
            ByteBufCodecs.VAR_INT.encode(b, ic.stageId());
            ByteBufCodecs.VAR_INT.encode(b, ic.sensitization());
        });
        ByteBufCodecs.BOOL.encode(buf, payload.deepMyceliumBreached());
        ByteBufCodecs.BOOL.encode(buf, payload.matriarchDefeated());
        ByteBufCodecs.VAR_INT.encode(buf, payload.matriarchRemissionSecondsRemaining());
    }

    private static HiveSyncPayload decode(ByteBuf buf) {
        double threat = ByteBufCodecs.DOUBLE.decode(buf);
        int t1 = ByteBufCodecs.VAR_INT.decode(buf);
        int t2 = ByteBufCodecs.VAR_INT.decode(buf);
        int syn = ByteBufCodecs.VAR_INT.decode(buf);
        boolean protectedZone = ByteBufCodecs.BOOL.decode(buf);
        boolean hasNearest = ByteBufCodecs.BOOL.decode(buf);
        BlockPos nearest = BlockPos.STREAM_CODEC.decode(buf);
        int links = ByteBufCodecs.VAR_INT.decode(buf);
        int supSeconds = ByteBufCodecs.VAR_INT.decode(buf);
        double melee = ByteBufCodecs.DOUBLE.decode(buf);
        double proj = ByteBufCodecs.DOUBLE.decode(buf);
        double fire = ByteBufCodecs.DOUBLE.decode(buf);
        double exp = ByteBufCodecs.DOUBLE.decode(buf);
        double magic = ByteBufCodecs.DOUBLE.decode(buf);
        int totalNodes = ByteBufCodecs.VAR_INT.decode(buf);
        int totalPylons = ByteBufCodecs.VAR_INT.decode(buf);
        int pylonRadius = ByteBufCodecs.VAR_INT.decode(buf);
        int linkRadius = ByteBufCodecs.VAR_INT.decode(buf);
        BlockPos anchor = BlockPos.STREAM_CODEC.decode(buf);

        SynapticNodeType[] types = SynapticNodeType.values();
        List<NodeMarker> nodes = NetworkCodecSupport.decodeBoundedList(buf, MAX_SYNC_NODES, "nearby nodes", b -> {
            BlockPos pos = BlockPos.STREAM_CODEC.decode(b);
            int ord = ByteBufCodecs.VAR_INT.decode(b);
            SynapticNodeType type = ord >= 0 && ord < types.length ? types[ord] : SynapticNodeType.RELAY;
            return new NodeMarker(pos, type);
        });
        List<BlockPos> pylons = NetworkCodecSupport.decodeBoundedList(
                buf, MAX_SYNC_PYLONS, "nearby pylons", BlockPos.STREAM_CODEC::decode);
        int tideSec = ByteBufCodecs.VAR_INT.decode(buf);
        double hMedic = ByteBufCodecs.DOUBLE.decode(buf);
        double hMob = ByteBufCodecs.DOUBLE.decode(buf);
        double hBastion = ByteBufCodecs.DOUBLE.decode(buf);
        double hShadow = ByteBufCodecs.DOUBLE.decode(buf);
        double hShield = ByteBufCodecs.DOUBLE.decode(buf);
        double hAerial = ByteBufCodecs.DOUBLE.decode(buf);
        double hTrap = ByteBufCodecs.DOUBLE.decode(buf);
        int falseOrd = ByteBufCodecs.VAR_INT.decode(buf);
        int decSec = ByteBufCodecs.VAR_INT.decode(buf);
        int decCd = ByteBufCodecs.VAR_INT.decode(buf);
        double nearestVol = ByteBufCodecs.DOUBLE.decode(buf);
        int squadStatus = ByteBufCodecs.VAR_INT.decode(buf);
        int squadSec = ByteBufCodecs.VAR_INT.decode(buf);
        double homeoStress = ByteBufCodecs.DOUBLE.decode(buf);
        int homeoStage = ByteBufCodecs.VAR_INT.decode(buf);
        boolean acidExposed = ByteBufCodecs.BOOL.decode(buf);
        int smotheredPylons = ByteBufCodecs.VAR_INT.decode(buf);
        double traitThreshold = ByteBufCodecs.DOUBLE.decode(buf);
        double tier2Threshold = ByteBufCodecs.DOUBLE.decode(buf);
        int homeoSens = ByteBufCodecs.VAR_INT.decode(buf);
        List<BlockPos> smotheredList = NetworkCodecSupport.decodeBoundedList(
                buf, MAX_SYNC_PYLONS, "smothered pylons", BlockPos.STREAM_CODEC::decode);
        List<InflamedChunkMarker> inflamedList = NetworkCodecSupport.decodeBoundedList(
                buf,
                MAX_SYNC_INFLAMED_CHUNKS,
                "inflamed chunks",
                b -> new InflamedChunkMarker(
                        ByteBufCodecs.VAR_INT.decode(b),
                        ByteBufCodecs.VAR_INT.decode(b),
                        ByteBufCodecs.VAR_INT.decode(b),
                        ByteBufCodecs.VAR_INT.decode(b),
                        ByteBufCodecs.VAR_INT.decode(b)));
        boolean breached = ByteBufCodecs.BOOL.decode(buf);
        boolean defeated = ByteBufCodecs.BOOL.decode(buf);
        int remissionSec = ByteBufCodecs.VAR_INT.decode(buf);
        return new HiveSyncPayload(
                threat,
                t1,
                t2,
                syn,
                protectedZone,
                hasNearest,
                nearest,
                links,
                supSeconds,
                melee,
                proj,
                fire,
                exp,
                magic,
                totalNodes,
                totalPylons,
                pylonRadius,
                linkRadius,
                anchor,
                nodes,
                pylons,
                tideSec,
                hMedic,
                hMob,
                hBastion,
                hShadow,
                hShield,
                hAerial,
                hTrap,
                falseOrd,
                decSec,
                decCd,
                nearestVol,
                squadStatus,
                squadSec,
                homeoStress,
                homeoStage,
                acidExposed,
                smotheredPylons,
                traitThreshold,
                tier2Threshold,
                homeoSens,
                smotheredList,
                inflamedList,
                breached,
                defeated,
                remissionSec);
    }

    public static HiveSyncPayload fromSavedData(HiveMindSavedData data) {
        return builder()
                .threatLevel(data.getThreatLevel())
                .traits(data.getActiveTraits())
                .tier2Traits(data.getTier2Traits())
                .synergies(data.getActiveSynergies())
                .meleeScore(data.getStimulusScore(StimulusType.MELEE))
                .projectileScore(data.getStimulusScore(StimulusType.PROJECTILE))
                .fireScore(data.getStimulusScore(StimulusType.FIRE))
                .explosionScore(data.getStimulusScore(StimulusType.EXPLOSION))
                .magicScore(data.getStimulusScore(StimulusType.MAGIC))
                .build();
    }

    public static HiveSyncPayload forPlayer(ServerLevel level, ServerPlayer player) {
        HiveMindSavedData data = HiveMindSavedData.get(level);
        PurificationZoneTracker tracker = PurificationZoneTracker.get(level);
        BlockPos anchor = player.blockPosition();
        boolean protectedZone = tracker.isProtected(anchor);
        BlockPos nearest = tracker.findNearestNode(anchor);
        int links = tracker.countActiveNetworkLinks();
        int suppressedSeconds = data.getSuppressionRemainingSeconds(level.getGameTime());

        List<NodeMarker> nearbyNodes = new ArrayList<>();
        for (Map.Entry<BlockPos, SynapticNodeType> entry : tracker.getNodesWithin(anchor, 128, 48)) {
            nearbyNodes.add(new NodeMarker(entry.getKey(), entry.getValue()));
        }
        if (!player.hasEffect(ModEffects.SYNAPTIC_VISION)) {
            for (SynapticMimicEntity mimic : level.getEntitiesOfClass(
                    SynapticMimicEntity.class,
                    player.getBoundingBox().inflate(24.0D),
                    m -> m.isAlive() && m.isInformationWarfareActive() && !m.isUnmasked())) {
                if (nearbyNodes.size() + 2 <= MAX_SYNC_NODES) {
                    nearbyNodes.add(new NodeMarker(mimic.blockPosition().offset(5, 0, -4), SynapticNodeType.INCUBATOR));
                    nearbyNodes.add(new NodeMarker(mimic.blockPosition().offset(-4, 0, 5), SynapticNodeType.SENTINEL));
                }
            }
        }
        List<BlockPos> nearbyPylons = tracker.getPylonsWithin(anchor, 128, 24);
        long now = level.getGameTime();
        double nearestVolatile = 0.0;
        if (nearest != null && level.getBlockEntity(nearest) instanceof SynapticNodeBlockEntity nearestBe) {
            nearestVolatile = nearestBe.getVolatileTotal();
        }
        StimulusType falseType = data.getFalseStimulus();
        int[] squadSummary = SynapticCommandSystem.summarizeSquadAround(level, anchor, 24.0D);
        double homeoStress = 0.0;
        int homeoStage = 0;
        boolean acidExposed = false;
        int smotheredPylons = tracker.countSmotheredPylons();
        int homeoSens = 0;
        List<BlockPos> smotheredList = new ArrayList<>();
        for (BlockPos pylonPos : nearbyPylons) {
            if (tracker.isPylonSmothered(pylonPos)) {
                smotheredList.add(pylonPos);
            }
        }
        List<InflamedChunkMarker> inflamedList = new ArrayList<>();
        if (DimensionalHomeostasisDirector.isHomeostasisDimension(level)) {
            DimensionalHomeostasisSavedData homeoData = DimensionalHomeostasisSavedData.get(level);
            ChunkPos playerChunk = new ChunkPos(anchor);
            homeoStress = homeoData.getEffectiveNeighborhoodStress(playerChunk);
            homeoSens = homeoData.getEffectiveNeighborhoodSensitization(playerChunk);
            DimensionalHomeostasisEngine.HomeostasisStage stage =
                    DimensionalHomeostasisEngine.stageForStress(homeoStress);
            homeoStage = stage.id();
            acidExposed = stage == DimensionalHomeostasisEngine.HomeostasisStage.IMMUNE_RESPONSE
                    && DimensionalHomeostasisDirector.isExposedToCeilingAcidRain(level, anchor);
            for (var snap : homeoData.getInflamedChunksWithin(playerChunk, 8, 64)) {
                inflamedList.add(new InflamedChunkMarker(
                        snap.chunkX(),
                        snap.chunkZ(),
                        (int) Math.round(snap.stress()),
                        snap.stage().id(),
                        snap.sensitization()));
            }
        } else {
            ChunkPos playerChunk = new ChunkPos(anchor);
            for (var snap : data.getDenseHyphalChunksWithin(playerChunk, 8, 64)) {
                inflamedList.add(new InflamedChunkMarker(
                        snap.chunkX(),
                        snap.chunkZ(),
                        (int) Math.round(snap.density()),
                        DimensionalHomeostasisEngine.stageForStress(snap.density())
                                .id(),
                        Math.min(3, snap.traversalCount() / 2)));
            }
        }

        return new HiveSyncPayload(
                data.getThreatLevel(),
                encodeTraits(data.getActiveTraits()),
                encodeTraits(data.getTier2Traits()),
                encodeSynergies(data.getActiveSynergies()),
                protectedZone,
                nearest != null,
                nearest != null ? nearest : BlockPos.ZERO,
                links,
                suppressedSeconds,
                data.getStimulusScore(StimulusType.MELEE),
                data.getStimulusScore(StimulusType.PROJECTILE),
                data.getStimulusScore(StimulusType.FIRE),
                data.getStimulusScore(StimulusType.EXPLOSION),
                data.getStimulusScore(StimulusType.MAGIC),
                tracker.countNodes(),
                tracker.countPylons(),
                MycelialConfig.readIntSafe(MycelialConfig.PYLON_PURIFICATION_RADIUS),
                MycelialConfig.readIntSafe(MycelialConfig.SYNAPTIC_NODE_LINK_RADIUS),
                anchor,
                nearbyNodes,
                nearbyPylons,
                data.getFungalTideRemainingSeconds(now),
                data.getHabitScore(PlayerHabit.COMBAT_MEDIC),
                data.getHabitScore(PlayerHabit.HIGH_MOBILITY),
                data.getHabitScore(PlayerHabit.BASTION_BUILDER),
                data.getHabitScore(PlayerHabit.SHADOW_INFILTRATOR),
                data.getHabitScore(PlayerHabit.SHIELD_TURTLE),
                data.getHabitScore(PlayerHabit.AERIAL_KITER),
                data.getHabitScore(PlayerHabit.TRAP_ENGINEER),
                falseType != null ? falseType.ordinal() : -1,
                data.getDeceptionRemainingSeconds(now),
                data.getDeceptionCooldownRemainingSeconds(now),
                nearestVolatile,
                squadSummary[0],
                squadSummary[1],
                homeoStress,
                homeoStage,
                acidExposed,
                smotheredPylons,
                MycelialConfig.readDoubleSafe(MycelialConfig.TRAIT_ACTIVATION_THRESHOLD),
                MycelialConfig.getEffectiveTier2ActivationThreshold(),
                homeoSens,
                smotheredList,
                inflamedList,
                data.isDeepMyceliumBreached(),
                data.isMatriarchDefeated(),
                data.getMatriarchRemissionRemainingSeconds(now));
    }

    public static int encodeTraits(Set<AdaptationTrait> traits) {
        return EnumBitmask.encode(traits);
    }

    public static int encodeSynergies(Set<HiveSynergy> synergies) {
        return EnumBitmask.encode(synergies);
    }

    public Set<AdaptationTrait> decodeTraits() {
        return AdaptationTrait.decodeMask(traitMask);
    }

    public Set<AdaptationTrait> decodeTier2Traits() {
        return AdaptationTrait.decodeMask(tier2Mask);
    }

    public Set<HiveSynergy> decodeSynergies() {
        return EnumBitmask.decode(HiveSynergy.class, synergyMask);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleOnClient(HiveSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientHiveCache.apply(payload));
    }
}
