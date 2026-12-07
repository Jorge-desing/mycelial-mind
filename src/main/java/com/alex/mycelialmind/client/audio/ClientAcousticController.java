package com.alex.mycelialmind.client.audio;

import com.alex.mycelialmind.MycelialMind;
import com.alex.mycelialmind.client.ClientSoundscapeDirector;
import com.alex.mycelialmind.config.MycelialClientConfig;
import com.alex.mycelialmind.hive.AcousticPhysicsEngine;
import com.alex.mycelialmind.hive.AcousticPhysicsEngine.AcousticEnvironment;
import com.alex.mycelialmind.hive.AcousticPhysicsEngine.MaterialAbsorption;
import com.alex.mycelialmind.hive.AcousticPhysicsEngine.SubmersionState;
import com.alex.mycelialmind.hive.AcousticPhysicsEngine.SwarmVoiceBudget;
import com.alex.mycelialmind.hive.AcousticPhysicsEngine.VoicePriority;
import com.alex.mycelialmind.mixin.client.SoundEngineAccessor;
import com.alex.mycelialmind.mixin.client.SoundManagerAccessor;
import com.alex.mycelialmind.network.ClientHiveCache;
import com.alex.mycelialmind.registry.ModBlocks;
import com.alex.mycelialmind.util.perf.DirectMappedPredicateCache;
import com.alex.mycelialmind.util.perf.MycelialDirections;
import com.alex.mycelialmind.world.DimensionalHomeostasisEngine;
import com.alex.mycelialmind.world.ModDimensions;
import com.mojang.blaze3d.audio.Channel;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundSourceEvent;
import net.neoforged.neoforge.client.event.sound.PlayStreamingSourceEvent;
import net.neoforged.neoforge.client.event.sound.SoundEngineLoadEvent;

/**
 * Client-side acoustic coordinator combining:
 * 1) Per-listener 6-direction room geometry classification & Sinkhole proximity scan;
 * 2) Main-thread multi-block material occlusion raycasting & medium submersion tracking;
 * 3) Sliding-window swarm anti-cacophony voice budget limiting;
 * 4) Thread-safe initial handoff & live periodic updates on active channels via {@link OpenAlEfxBridge}.
 */
public final class ClientAcousticController {
    private static final int ROOM_PROBE_INTERVAL_TICKS = 5;
    private static final int SINKHOLE_SCAN_INTERVAL_TICKS = 20;
    private static final int DYNAMIC_TRACKING_INTERVAL_TICKS = 4;
    private static final int MAX_RAY_DIST = 14;
    private static final int MAX_OCCLUSION_SAMPLES = 24;
    private static final int MAX_PENDING_SNAPSHOTS = 256;
    private static final int MAX_TRACKED_CHANNELS = 32;
    private static final long TRACKED_CHANNEL_TTL_MS = 18_000L;

    private static final SwarmVoiceBudget VOICE_BUDGET = new SwarmVoiceBudget();
    private static final AcousticPhysicsEngine.PlaybackHumanizer PLAYBACK_HUMANIZER =
            new AcousticPhysicsEngine.PlaybackHumanizer();
    private static final AcousticPhysicsEngine.EnvironmentHysteresis ENV_HYSTERESIS =
            new AcousticPhysicsEngine.EnvironmentHysteresis(2);
    private static final DirectMappedPredicateCache<BlockState> DENSE_BARRIER_CACHE = new DirectMappedPredicateCache<>(
            128,
            state -> state.is(ModBlocks.REINFORCED_BIO_BARRIER.get())
                    || state.is(ModBlocks.HIVE_ALTAR.get())
                    || state.is(ModBlocks.MATRIARCH_ALTAR.get())
                    || state.is(Blocks.OBSIDIAN)
                    || state.is(Blocks.CRYING_OBSIDIAN)
                    || state.is(Blocks.BEDROCK));
    private static final DirectMappedPredicateCache<BlockState> FOLIAGE_LATTICE_CACHE =
            new DirectMappedPredicateCache<>(
                    128,
                    state -> state.is(BlockTags.LEAVES)
                            || state.is(Blocks.GLASS)
                            || state.is(ModBlocks.SPORE_BULB.get())
                            || state.is(ModBlocks.MYCELIAL_TENDRILS.get())
                            || state.is(ModBlocks.BIO_CHITIN_LATTICE.get()));
    private static final DirectMappedPredicateCache<BlockState> SOIL_MOSS_CACHE = new DirectMappedPredicateCache<>(
            128,
            state -> state.is(ModBlocks.CREEPING_MYCELIUM.get())
                    || state.is(ModBlocks.ROOT_SAP_MOSS.get())
                    || state.is(ModBlocks.ROOT_CAP_SHELF.get())
                    || state.is(ModBlocks.ANTIBODY_CYST.get())
                    || state.is(BlockTags.DIRT)
                    || state.is(BlockTags.SAND)
                    || state.is(BlockTags.WOOL));
    private static final DirectMappedPredicateCache<BlockState> CHITIN_WOOD_CACHE = new DirectMappedPredicateCache<>(
            128,
            state -> state.is(BlockTags.LOGS)
                    || state.is(BlockTags.PLANKS)
                    || com.alex.mycelialmind.util.MycelialBlockChecks.isMycelialNode(state)
                    || state.is(ModBlocks.CHITIN_PILLAR.get())
                    || state.is(ModBlocks.EPHEMERAL_CHITIN.get()));
    private static final Map<SoundInstance, OpenAlEfxBridge.SourceAcousticSnapshot> PENDING_SNAPSHOTS =
            new ConcurrentHashMap<>();
    private static final Map<Channel, TrackedChannel> TRACKED_CHANNELS = new ConcurrentHashMap<>();

    private static volatile AcousticEnvironment currentEnvironment = AcousticEnvironment.OPEN_AIR;
    private static volatile SubmersionState currentSubmersion = SubmersionState.NONE;
    private static volatile float lastEnclosureRatio = 0.0F;
    private static volatile float lastAverageWallDistance = MAX_RAY_DIST;
    private static volatile float lastComputedOcclusion = 0.0F;
    private static volatile boolean playerNearSinkhole = false;
    private static volatile BlockPos nearestUpdraftVentPos = null;

    private static int roomProbeTicks = 0;
    private static int sinkholeScanTicks = 0;
    private static int dynamicTrackingTicks = 0;
    private static Executor cachedAudioExecutor;
    private static boolean audioExecutorResolved = false;

    private static final class TrackedChannel {
        final WeakReference<SoundInstance> soundRef;
        volatile double x;
        volatile double y;
        volatile double z;
        volatile float smoothedOcclusion;
        final float timbreDamping;
        final boolean applyReverb;
        final boolean bossCue;
        final long createdAtMs;

        TrackedChannel(
                SoundInstance sound,
                double x,
                double y,
                double z,
                float smoothedOcclusion,
                float timbreDamping,
                boolean applyReverb,
                boolean bossCue,
                long createdAtMs) {
            this.soundRef = new WeakReference<>(sound);
            this.x = x;
            this.y = y;
            this.z = z;
            this.smoothedOcclusion = smoothedOcclusion;
            this.timbreDamping = timbreDamping;
            this.applyReverb = applyReverb;
            this.bossCue = bossCue;
            this.createdAtMs = createdAtMs;
        }
    }

    private record ChannelUpdate(
            Channel channel, TrackedChannel tracked, OpenAlEfxBridge.SourceAcousticSnapshot snapshot) {}

    private ClientAcousticController() {}

    public static void onSoundEngineLoad(SoundEngineLoadEvent event) {
        PENDING_SNAPSHOTS.clear();
        TRACKED_CHANNELS.clear();
        audioExecutorResolved = false;
        cachedAudioExecutor = null;
        OpenAlEfxBridge.markNeedsReinit();
    }

    public static void resetSession() {
        VOICE_BUDGET.reset();
        PLAYBACK_HUMANIZER.reset();
        ENV_HYSTERESIS.reset();
        PENDING_SNAPSHOTS.clear();
        TRACKED_CHANNELS.clear();
        currentEnvironment = AcousticEnvironment.OPEN_AIR;
        currentSubmersion = SubmersionState.NONE;
        lastEnclosureRatio = 0.0F;
        lastAverageWallDistance = MAX_RAY_DIST;
        lastComputedOcclusion = 0.0F;
        playerNearSinkhole = false;
        nearestUpdraftVentPos = null;
        roomProbeTicks = 0;
        sinkholeScanTicks = 0;
        dynamicTrackingTicks = 0;
    }

    public static SubmersionState resolvePlayerSubmersion(Minecraft mc) {
        if (mc == null || mc.player == null || mc.level == null) {
            return SubmersionState.NONE;
        }
        if (mc.player.isUnderWater()) {
            return SubmersionState.WATER;
        }
        boolean inDeepMycelium = mc.level.dimension().equals(ModDimensions.DEEP_MYCELIUM_LEVEL);
        boolean denseHomeostasisFog = inDeepMycelium
                && ClientHiveCache.getHomeostasisStage() != DimensionalHomeostasisEngine.HomeostasisStage.STABLE;
        boolean tideFog = ClientHiveCache.getFungalTideSecondsRemaining() > 0 && !ClientHiveCache.isInProtectedZone();
        return denseHomeostasisFog || tideFog ? SubmersionState.SPORE_FOG : SubmersionState.NONE;
    }

    public static void onClientTick(Minecraft mc) {
        if (mc.level == null || mc.player == null || mc.isPaused()) {
            return;
        }
        currentSubmersion = resolvePlayerSubmersion(mc);
        if (++sinkholeScanTicks >= SINKHOLE_SCAN_INTERVAL_TICKS) {
            sinkholeScanTicks = 0;
            scanSinkholeProximity(mc.level, mc.player);
        }
        if (++roomProbeTicks >= ROOM_PROBE_INTERVAL_TICKS) {
            roomProbeTicks = 0;
            updateRoomEnvironment(mc.level, mc.player);
        }
        if (++dynamicTrackingTicks >= DYNAMIC_TRACKING_INTERVAL_TICKS) {
            dynamicTrackingTicks = 0;
            dispatchDynamicChannelUpdates(mc);
        }
        if (PENDING_SNAPSHOTS.size() > MAX_PENDING_SNAPSHOTS) {
            long cutoff = System.currentTimeMillis() - 2500L;
            PENDING_SNAPSHOTS.entrySet().removeIf(e -> e.getValue().createdAtMs() < cutoff);
        }
    }

    /**
     * Runs on the main client thread BEFORE SoundEngine dispatches the sound to its OpenAL executor thread.
     */
    public static void onPlaySound(PlaySoundEvent event) {
        SoundInstance sound = event.getSound();
        if (sound == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        Player player = mc.player;
        if (level == null || player == null) {
            return;
        }

        ResourceLocation loc = sound.getLocation();
        if (loc == null) {
            return;
        }
        String namespace = loc.getNamespace();
        String path = loc.getPath();

        // 1) Swarm anti-cacophony budget (applies to mycelialmind:* world sounds; never drops UI/loops/bosses/alerts)
        if (MycelialClientConfig.swarmVoiceLimitingEnabled()
                && MycelialMind.MODID.equals(namespace)
                && sound.getSource() != SoundSource.MASTER
                && sound.getSource() != SoundSource.MUSIC) {
            VoicePriority prio =
                    AcousticPhysicsEngine.classifySoundPriority(path, sound.isLooping(), sound.isRelative());
            double dx = sound.getX() - player.getX();
            double dy = sound.getY() - player.getEyeY();
            double dz = sound.getZ() - player.getZ();
            double distSq = sound.isRelative() ? 0.0D : (dx * dx + dy * dy + dz * dz);
            if (!VOICE_BUDGET.evaluate(path, prio, distSq, System.currentTimeMillis())) {
                event.setSound(null);
                return;
            }
        }

        // 2) Precompute OpenAL EFX snapshot safely on main client thread
        if (sound.isRelative() || sound.getSource() == SoundSource.MASTER || sound.getSource() == SoundSource.MUSIC) {
            return;
        }
        boolean inDeepMycelium = level.dimension().equals(ModDimensions.DEEP_MYCELIUM_LEVEL);
        boolean shouldApply = AcousticPhysicsEngine.shouldApplyEfx(
                namespace,
                inDeepMycelium,
                playerNearSinkhole,
                MycelialClientConfig.openAlEfxAcousticsEnabled(),
                MycelialClientConfig.openAlEfxVanillaInMycelialZones());
        if (!shouldApply) {
            return;
        }

        Vec3 listenerEye = player.getEyePosition();
        Vec3 sourcePos = new Vec3(sound.getX(), sound.getY(), sound.getZ());
        float distanceMeters = (float) listenerEye.distanceTo(sourcePos);
        float occlusion = 0.0F;
        if (MycelialClientConfig.caveSoundOcclusion()) {
            occlusion = computeMaterialOcclusion(level, listenerEye, sourcePos);
            lastComputedOcclusion = occlusion;
        }

        boolean isModSound = MycelialMind.MODID.equals(namespace);
        boolean bossCue = isModSound && AcousticPhysicsEngine.isBossLegendaryCue(path);
        if (bossCue) {
            ClientSoundscapeDirector.triggerBossCueDucking();
        }
        AcousticEnvironment effectiveEnv = bossCue
                ? AcousticPhysicsEngine.resolveEffectiveEnvironment(currentEnvironment, path)
                : currentEnvironment;
        SubmersionState submersion = resolvePlayerSubmersion(mc);
        currentSubmersion = submersion;
        boolean applyReverb = !sound.isLooping() || isModSound;
        long nowMs = System.currentTimeMillis();
        AcousticPhysicsEngine.HumanizedPlayback humanized = isModSound
                ? PLAYBACK_HUMANIZER.nextForSound(path, sound.isLooping(), sound.isRelative(), nowMs)
                : AcousticPhysicsEngine.HumanizedPlayback.IDENTITY;
        PENDING_SNAPSHOTS.put(
                sound,
                new OpenAlEfxBridge.SourceAcousticSnapshot(
                        effectiveEnv,
                        occlusion,
                        submersion,
                        applyReverb,
                        nowMs,
                        humanized.pitchMultiplier(),
                        humanized.gainMultiplier(),
                        humanized.timbreDamping(),
                        distanceMeters,
                        bossCue));
    }

    /**
     * Runs on the OpenAL SoundEngine executor thread right after static source playback begins.
     */
    public static void onPlaySoundSource(PlaySoundSourceEvent event) {
        applyPendingSnapshot(event.getChannel(), event.getSound());
    }

    /**
     * Runs on the OpenAL SoundEngine executor thread right after streaming source playback begins.
     */
    public static void onPlayStreamingSource(PlayStreamingSourceEvent event) {
        applyPendingSnapshot(event.getChannel(), event.getSound());
    }

    private static void applyPendingSnapshot(Channel channel, SoundInstance sound) {
        OpenAlEfxBridge.SourceAcousticSnapshot snap = PENDING_SNAPSHOTS.remove(sound);
        if (channel == null) {
            return;
        }
        if (snap != null) {
            if (OpenAlEfxBridge.applyToChannel(channel, snap)) {
                trackActiveChannel(channel, sound, snap);
            } else {
                TRACKED_CHANNELS.remove(channel);
            }
        } else {
            TRACKED_CHANNELS.remove(channel);
            OpenAlEfxBridge.resetChannel(channel);
        }
    }

    private static void trackActiveChannel(
            Channel channel, SoundInstance sound, OpenAlEfxBridge.SourceAcousticSnapshot snap) {
        if (channel == null
                || sound == null
                || sound.isRelative()
                || !MycelialClientConfig.openAlEfxDynamicTrackingEnabled()) {
            return;
        }
        if (TRACKED_CHANNELS.size() >= MAX_TRACKED_CHANNELS) {
            long now = System.currentTimeMillis();
            Channel oldestNonLoop = null;
            long oldestCreatedAt = Long.MAX_VALUE;
            for (Map.Entry<Channel, TrackedChannel> entry : TRACKED_CHANNELS.entrySet()) {
                TrackedChannel existing = entry.getValue();
                SoundInstance existingSnd = existing.soundRef.get();
                if ((existingSnd instanceof TickableSoundInstance t && t.isStopped())
                        || ((existingSnd == null || !existingSnd.isLooping())
                                && (now - existing.createdAtMs) > TRACKED_CHANNEL_TTL_MS)) {
                    TRACKED_CHANNELS.remove(entry.getKey(), existing);
                } else if ((existingSnd == null || !existingSnd.isLooping())
                        && existing.createdAtMs < oldestCreatedAt) {
                    oldestCreatedAt = existing.createdAtMs;
                    oldestNonLoop = entry.getKey();
                }
            }
            if (TRACKED_CHANNELS.size() >= MAX_TRACKED_CHANNELS && oldestNonLoop != null) {
                TRACKED_CHANNELS.remove(oldestNonLoop);
            }
            if (TRACKED_CHANNELS.size() >= MAX_TRACKED_CHANNELS) {
                return;
            }
        }
        TRACKED_CHANNELS.put(
                channel,
                new TrackedChannel(
                        sound,
                        sound.getX(),
                        sound.getY(),
                        sound.getZ(),
                        snap.occlusionFactor(),
                        snap.timbreDamping(),
                        snap.applyReverb(),
                        snap.bossCue(),
                        System.currentTimeMillis()));
    }

    private static void dispatchDynamicChannelUpdates(Minecraft mc) {
        if (!MycelialClientConfig.openAlEfxAcousticsEnabled()
                || !MycelialClientConfig.openAlEfxDynamicTrackingEnabled()) {
            TRACKED_CHANNELS.clear();
            return;
        }
        if (TRACKED_CHANNELS.isEmpty()) {
            return;
        }
        Executor audioExecutor = resolveAudioExecutor(mc.getSoundManager());
        if (audioExecutor == null) {
            return;
        }

        long now = System.currentTimeMillis();
        Vec3 listenerEye = mc.player.getEyePosition();
        AcousticEnvironment env = currentEnvironment;
        SubmersionState submersion = currentSubmersion;
        boolean occlusionEnabled = MycelialClientConfig.caveSoundOcclusion();
        List<ChannelUpdate> updates = new ArrayList<>();

        for (Map.Entry<Channel, TrackedChannel> entry : TRACKED_CHANNELS.entrySet()) {
            Channel ch = entry.getKey();
            TrackedChannel tc = entry.getValue();
            SoundInstance snd = tc.soundRef.get();
            if (snd instanceof TickableSoundInstance tickable && tickable.isStopped()) {
                TRACKED_CHANNELS.remove(ch, tc);
                continue;
            }
            if ((snd == null || !snd.isLooping()) && (now - tc.createdAtMs) > TRACKED_CHANNEL_TTL_MS) {
                TRACKED_CHANNELS.remove(ch, tc);
                continue;
            }
            if (snd != null) {
                tc.x = snd.getX();
                tc.y = snd.getY();
                tc.z = snd.getZ();
            }
            Vec3 sourcePos = new Vec3(tc.x, tc.y, tc.z);
            float distanceMeters = (float) listenerEye.distanceTo(sourcePos);
            float rawOcc = occlusionEnabled ? computeMaterialOcclusion(mc.level, listenerEye, sourcePos) : 0.0F;
            float smoothOcc = AcousticPhysicsEngine.smoothOcclusion(tc.smoothedOcclusion, rawOcc, 0.45F);
            tc.smoothedOcclusion = smoothOcc;
            AcousticEnvironment effectiveEnv =
                    tc.bossCue ? AcousticPhysicsEngine.resolveEffectiveEnvironment(env, "boss_dynamic") : env;
            updates.add(new ChannelUpdate(
                    ch,
                    tc,
                    new OpenAlEfxBridge.SourceAcousticSnapshot(
                            effectiveEnv,
                            smoothOcc,
                            submersion,
                            tc.applyReverb,
                            now,
                            1.0F,
                            1.0F,
                            tc.timbreDamping,
                            distanceMeters,
                            tc.bossCue)));
        }

        if (updates.isEmpty()) {
            return;
        }
        audioExecutor.execute(() -> {
            for (var item : updates) {
                if (!OpenAlEfxBridge.updateActiveChannel(item.channel(), item.snapshot())) {
                    TRACKED_CHANNELS.remove(item.channel(), item.tracked());
                }
            }
        });
    }

    private static Executor resolveAudioExecutor(SoundManager soundManager) {
        if (audioExecutorResolved) {
            return cachedAudioExecutor;
        }
        audioExecutorResolved = true;
        if (soundManager == null) {
            return null;
        }
        if (soundManager instanceof SoundManagerAccessor smAccessor) {
            SoundEngine engine = smAccessor.mycelialmind$getSoundEngine();
            if (engine instanceof SoundEngineAccessor seAccessor) {
                cachedAudioExecutor = seAccessor.mycelialmind$getExecutor();
                return cachedAudioExecutor;
            }
        }
        try {
            SoundEngine engine = null;
            for (Field f : SoundManager.class.getDeclaredFields()) {
                if (f.getType() == SoundEngine.class) {
                    f.setAccessible(true);
                    engine = (SoundEngine) f.get(soundManager);
                    break;
                }
            }
            if (engine == null) {
                return null;
            }
            for (Field f : SoundEngine.class.getDeclaredFields()) {
                if (Executor.class.isAssignableFrom(f.getType())) {
                    f.setAccessible(true);
                    cachedAudioExecutor = (Executor) f.get(engine);
                    return cachedAudioExecutor;
                }
            }
        } catch (Throwable ignored) {
            // Safe fallback: dynamic tracking yields gracefully if executor reflection fails
        }
        return null;
    }

    private static void scanSinkholeProximity(Level level, Player player) {
        BlockPos origin = player.blockPosition();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int[] accum = new int[1];
        double[] bestDist = {Double.MAX_VALUE};
        BlockPos[] bestVentRef = new BlockPos[1];

        var updraftVent = ModBlocks.SPORE_UPDRAFT_VENT.get();
        var rootSapMoss = ModBlocks.ROOT_SAP_MOSS.get();
        var rootCapShelf = ModBlocks.ROOT_CAP_SHELF.get();
        var amberVein = ModBlocks.LUMINESCENT_AMBER_VEIN.get();

        int ox = origin.getX();
        int oy = origin.getY();
        int oz = origin.getZ();
        int minY = Math.max(level.getMinBuildHeight(), oy - 8);
        int maxY = Math.min(level.getMaxBuildHeight() - 1, oy + 8);
        int minSecIdx = level.getSectionIndex(minY);
        int maxSecIdx = level.getSectionIndex(maxY);
        var chunkSource = level.getChunkSource();
        for (int cx = (ox - 16) >> 4; cx <= ((ox + 16) >> 4); cx++) {
            for (int cz = (oz - 16) >> 4; cz <= ((oz + 16) >> 4); cz++) {
                LevelChunk chunk = chunkSource.getChunkNow(cx, cz);
                if (chunk == null) {
                    continue;
                }
                scanSinkholeChunk(
                        level,
                        chunk,
                        origin,
                        minY,
                        maxY,
                        minSecIdx,
                        maxSecIdx,
                        cursor,
                        updraftVent,
                        rootSapMoss,
                        rootCapShelf,
                        amberVein,
                        accum,
                        bestDist,
                        bestVentRef);
            }
        }

        // Fine scan around the immediate player vicinity for exact block position if coarse scan saw no vent
        BlockPos bestVent = bestVentRef[0];
        if (bestVent == null) {
            for (int dx = -6; dx <= 6; dx++) {
                for (int dy = -4; dy <= 4; dy++) {
                    for (int dz = -6; dz <= 6; dz++) {
                        cursor.set(ox + dx, oy + dy, oz + dz);
                        if (level.hasChunkAt(cursor)
                                && level.getBlockState(cursor).is(updraftVent)) {
                            double dSq = cursor.distSqr(origin);
                            if (dSq < bestDist[0]) {
                                bestDist[0] = dSq;
                                bestVent = cursor.immutable();
                                accum[0] += 3;
                            }
                        }
                    }
                }
            }
        }

        nearestUpdraftVentPos = bestVent;
        playerNearSinkhole = (bestVent != null) || (accum[0] >= 4);
    }

    private static void scanSinkholeChunk(
            Level level,
            LevelChunk chunk,
            BlockPos origin,
            int minY,
            int maxY,
            int minSecIdx,
            int maxSecIdx,
            BlockPos.MutableBlockPos cursor,
            net.minecraft.world.level.block.Block updraftVent,
            net.minecraft.world.level.block.Block rootSapMoss,
            net.minecraft.world.level.block.Block rootCapShelf,
            net.minecraft.world.level.block.Block amberVein,
            int[] accum,
            double[] bestDist,
            BlockPos[] bestVentRef) {
        LevelChunkSection[] sections = chunk.getSections();
        int baseX = chunk.getPos().getMinBlockX();
        int baseZ = chunk.getPos().getMinBlockZ();
        int ox = origin.getX();
        int oy = origin.getY();
        int oz = origin.getZ();
        int xStart = alignStepStart(Math.max(0, (ox - 16) - baseX), baseX, ox);
        int xEnd = Math.min(15, (ox + 16) - baseX);
        int zStart = alignStepStart(Math.max(0, (oz - 16) - baseZ), baseZ, oz);
        int zEnd = Math.min(15, (oz + 16) - baseZ);
        for (int secIdx = minSecIdx; secIdx <= maxSecIdx; secIdx++) {
            if (secIdx < 0 || secIdx >= sections.length) {
                continue;
            }
            LevelChunkSection section = sections[secIdx];
            if (section == null || section.hasOnlyAir()) {
                continue;
            }
            int baseY = level.getSectionYFromSectionIndex(secIdx) << 4;
            int yStart = alignStepStart(Math.max(0, minY - baseY), baseY, oy);
            int yEnd = Math.min(15, maxY - baseY);
            scanSinkholeSection(
                    section,
                    origin,
                    baseX,
                    baseY,
                    baseZ,
                    xStart,
                    xEnd,
                    yStart,
                    yEnd,
                    zStart,
                    zEnd,
                    cursor,
                    updraftVent,
                    rootSapMoss,
                    rootCapShelf,
                    amberVein,
                    accum,
                    bestDist,
                    bestVentRef);
        }
    }

    private static void scanSinkholeSection(
            LevelChunkSection section,
            BlockPos origin,
            int baseX,
            int baseY,
            int baseZ,
            int xStart,
            int xEnd,
            int yStart,
            int yEnd,
            int zStart,
            int zEnd,
            BlockPos.MutableBlockPos cursor,
            net.minecraft.world.level.block.Block updraftVent,
            net.minecraft.world.level.block.Block rootSapMoss,
            net.minecraft.world.level.block.Block rootCapShelf,
            net.minecraft.world.level.block.Block amberVein,
            int[] accum,
            double[] bestDist,
            BlockPos[] bestVentRef) {
        for (int ly = yStart; ly <= yEnd; ly += 2) {
            int wy = baseY + ly;
            for (int lz = zStart; lz <= zEnd; lz += 2) {
                int wz = baseZ + lz;
                for (int lx = xStart; lx <= xEnd; lx += 2) {
                    BlockState state = section.getBlockState(lx, ly, lz);
                    if (!state.isAir()) {
                        recordSinkholeBlock(
                                state,
                                origin,
                                baseX + lx,
                                wy,
                                wz,
                                cursor,
                                updraftVent,
                                rootSapMoss,
                                rootCapShelf,
                                amberVein,
                                accum,
                                bestDist,
                                bestVentRef);
                    }
                }
            }
        }
    }

    private static void recordSinkholeBlock(
            BlockState state,
            BlockPos origin,
            int wx,
            int wy,
            int wz,
            BlockPos.MutableBlockPos cursor,
            net.minecraft.world.level.block.Block updraftVent,
            net.minecraft.world.level.block.Block rootSapMoss,
            net.minecraft.world.level.block.Block rootCapShelf,
            net.minecraft.world.level.block.Block amberVein,
            int[] accum,
            double[] bestDist,
            BlockPos[] bestVentRef) {
        if (state.is(updraftVent)) {
            accum[0] += 3;
            cursor.set(wx, wy, wz);
            double dSq = cursor.distSqr(origin);
            if (dSq < bestDist[0]) {
                bestDist[0] = dSq;
                bestVentRef[0] = cursor.immutable();
            }
        } else if (state.is(rootSapMoss) || state.is(rootCapShelf) || state.is(amberVein)) {
            accum[0]++;
        }
    }

    private static int alignStepStart(int localStart, int sectionBase, int originCoord) {
        return (((sectionBase + localStart - originCoord) & 1) == 0) ? localStart : (localStart + 1);
    }

    private static void updateRoomEnvironment(Level level, Player player) {
        BlockPos eyePos = BlockPos.containing(player.getEyePosition());
        boolean inDeepMycelium = level.dimension().equals(ModDimensions.DEEP_MYCELIUM_LEVEL);
        boolean hasSky = level.canSeeSky(eyePos);

        int hits = 0;
        float distSum = 0.0F;
        boolean sawSanctumBlock = false;
        var altarBlock = ModBlocks.HIVE_ALTAR.get();
        var matriarchAltar = ModBlocks.MATRIARCH_ALTAR.get();
        var bioBarrier = ModBlocks.REINFORCED_BIO_BARRIER.get();
        BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();
        int ex = eyePos.getX();
        int ey = eyePos.getY();
        int ez = eyePos.getZ();

        for (Direction dir : MycelialDirections.ALL) {
            int hitDist = MAX_RAY_DIST;
            int stepX = dir.getStepX();
            int stepY = dir.getStepY();
            int stepZ = dir.getStepZ();
            for (int step = 1; step <= MAX_RAY_DIST; step++) {
                probe.set(ex + stepX * step, ey + stepY * step, ez + stepZ * step);
                if (!level.hasChunkAt(probe)) {
                    break;
                }
                BlockState state = level.getBlockState(probe);
                if (state.is(altarBlock) || state.is(matriarchAltar) || state.is(bioBarrier)) {
                    sawSanctumBlock = true;
                }
                if (classifyBlockAbsorption(level, probe, state) != MaterialAbsorption.AIR) {
                    hits++;
                    hitDist = step;
                    break;
                }
            }
            distSum += hitDist;
        }

        float enclosure = hits / 6.0F;
        float avgWallDist = distSum / 6.0F;
        lastEnclosureRatio = enclosure;
        lastAverageWallDistance = avgWallDist;
        AcousticEnvironment candidateEnv = AcousticPhysicsEngine.classifyEnvironment(
                inDeepMycelium, playerNearSinkhole, sawSanctumBlock, hasSky, enclosure, avgWallDist);
        AcousticEnvironment stabilizedEnv = ENV_HYSTERESIS.update(candidateEnv);
        currentEnvironment = stabilizedEnv;
        if (stabilizedEnv != AcousticEnvironment.OPEN_AIR && MycelialClientConfig.openAlEfxAcousticsEnabled()) {
            Minecraft mc = Minecraft.getInstance();
            Executor audioExecutor = resolveAudioExecutor(mc.getSoundManager());
            if (audioExecutor != null) {
                float targetGain = AcousticPhysicsEngine.computeAdaptiveReverbGain(
                        stabilizedEnv, enclosure, avgWallDist, (float) MycelialClientConfig.openAlEfxReverbScale());
                audioExecutor.execute(() -> OpenAlEfxBridge.updateEnvironmentReverbGain(stabilizedEnv, targetGain));
            }
        }
    }

    private static float computeMaterialOcclusion(Level level, Vec3 listenerEye, Vec3 sourcePos) {
        double dist = listenerEye.distanceTo(sourcePos);
        if (dist <= 1.25D || dist > 64.0D) {
            return 0.0F;
        }
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        float centerOcc = traceSingleRayOcclusion(
                level, listenerEye.x, listenerEye.y, listenerEye.z, sourcePos.x, sourcePos.y, sourcePos.z, cursor);
        float occScale = (float) MycelialClientConfig.openAlEfxOcclusionScale();
        if (centerOcc <= 0.04F) {
            return AcousticPhysicsEngine.applyOcclusionStrengthScale(centerOcc, occScale);
        }
        double dx = sourcePos.x - listenerEye.x;
        double dz = sourcePos.z - listenerEye.z;
        double horizLen = Math.hypot(dx, dz);
        double px = horizLen > 0.25D ? (-dz / horizLen) * 0.65D : 0.65D;
        double pz = horizLen > 0.25D ? (dx / horizLen) * 0.65D : 0.0D;
        float leftOcc = traceSingleRayOcclusion(
                level,
                listenerEye.x + px,
                listenerEye.y,
                listenerEye.z + pz,
                sourcePos.x,
                sourcePos.y,
                sourcePos.z,
                cursor);
        float rightOcc = traceSingleRayOcclusion(
                level,
                listenerEye.x - px,
                listenerEye.y,
                listenerEye.z - pz,
                sourcePos.x,
                sourcePos.y,
                sourcePos.z,
                cursor);
        float blended = AcousticPhysicsEngine.computeDiffractedOcclusion(centerOcc, leftOcc, rightOcc);
        return AcousticPhysicsEngine.applyOcclusionStrengthScale(blended, occScale);
    }

    private static float traceSingleRayOcclusion(
            Level level,
            double startX,
            double startY,
            double startZ,
            double endX,
            double endY,
            double endZ,
            BlockPos.MutableBlockPos cursor) {
        double ddx = endX - startX;
        double ddy = endY - startY;
        double ddz = endZ - startZ;
        double dist = Math.sqrt(ddx * ddx + ddy * ddy + ddz * ddz);
        if (dist <= 1.25D) {
            return 0.0F;
        }
        int samples = Mth.clamp((int) Math.ceil(dist * 1.15D), 2, MAX_OCCLUSION_SAMPLES);
        double stepLen = dist / (double) samples;
        float cumulativeAbsorption = 0.0F;
        long lastBlockKey = Long.MIN_VALUE;

        for (int i = 1; i < samples; i++) {
            double frac = i / (double) samples;
            int bx = Mth.floor(Mth.lerp(frac, startX, endX));
            int by = Mth.floor(Mth.lerp(frac, startY, endY));
            int bz = Mth.floor(Mth.lerp(frac, startZ, endZ));
            long key = BlockPos.asLong(bx, by, bz);
            if (key == lastBlockKey) {
                continue;
            }
            lastBlockKey = key;
            cursor.set(bx, by, bz);
            if (!level.hasChunkAt(cursor)) {
                continue;
            }
            MaterialAbsorption mat = classifyBlockAbsorption(level, cursor, level.getBlockState(cursor));
            if (mat != MaterialAbsorption.AIR) {
                cumulativeAbsorption += mat.absorptionPerBlock() * (float) Math.max(0.45D, Math.min(1.5D, stepLen));
                if (cumulativeAbsorption >= 3.2F) {
                    break;
                }
            }
        }
        return AcousticPhysicsEngine.computeOcclusionFactor(cumulativeAbsorption);
    }

    private static MaterialAbsorption classifyBlockAbsorption(Level level, BlockPos pos, BlockState state) {
        if (state.isAir() || state.canBeReplaced()) {
            return MaterialAbsorption.AIR;
        }
        if (DENSE_BARRIER_CACHE.get(state)) {
            return MaterialAbsorption.DENSE_BARRIER_OBSIDIAN;
        }
        if (FOLIAGE_LATTICE_CACHE.get(state) || !state.isCollisionShapeFullBlock(level, pos)) {
            return state.blocksMotion() ? MaterialAbsorption.FOLIAGE_GLASS_WATER : MaterialAbsorption.AIR;
        }
        if (SOIL_MOSS_CACHE.get(state)) {
            return MaterialAbsorption.MYCELIUM_SOIL_MOSS;
        }
        if (CHITIN_WOOD_CACHE.get(state)) {
            return MaterialAbsorption.CHITIN_WOOD_BONE;
        }
        return MaterialAbsorption.STONE_DEEPSLATE_METAL;
    }

    public static AcousticEnvironment getCurrentEnvironment() {
        return currentEnvironment;
    }

    public static SubmersionState getCurrentSubmersionState() {
        return currentSubmersion;
    }

    public static int getTrackedChannelCount() {
        return TRACKED_CHANNELS.size();
    }

    public static float getLastEnclosureRatio() {
        return lastEnclosureRatio;
    }

    public static float getLastAverageWallDistance() {
        return lastAverageWallDistance;
    }

    public static float getLastComputedOcclusion() {
        return lastComputedOcclusion;
    }

    public static boolean isPlayerNearSinkhole() {
        return playerNearSinkhole;
    }

    public static BlockPos getNearestUpdraftVentPos() {
        return nearestUpdraftVentPos;
    }

    public static long getVoiceAcceptedCount() {
        return VOICE_BUDGET.getAcceptedCount();
    }

    public static long getVoiceSuppressedCount() {
        return VOICE_BUDGET.getSuppressedCount();
    }

    public static long getVoiceStolenCount() {
        return VOICE_BUDGET.getStolenCount();
    }

    public static long getHumanizedPlaybackCount() {
        return PLAYBACK_HUMANIZER.getHumanizedCount();
    }

    public static int getActiveVoiceWindowCount() {
        return VOICE_BUDGET.getActiveWindowCount(System.currentTimeMillis());
    }
}
