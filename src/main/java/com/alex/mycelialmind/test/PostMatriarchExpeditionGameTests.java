package com.alex.mycelialmind.test;

import com.alex.mycelialmind.MycelialMind;
import com.alex.mycelialmind.hive.HiveMindSavedData;
import com.alex.mycelialmind.hive.PostMatriarchExpeditionData;
import com.alex.mycelialmind.hive.PostMatriarchExpeditionRules;
import com.alex.mycelialmind.block.entity.SynapticBenchBlockEntity;
import com.alex.mycelialmind.registry.ModBlocks;
import com.alex.mycelialmind.registry.ModItems;
import net.minecraft.world.item.ItemStack;
import com.alex.mycelialmind.network.PostMatriarchExpeditionSyncPayload;
import com.alex.mycelialmind.network.EnclaveDirectoryPayload;
import com.alex.mycelialmind.hive.PlayerDiscoveryData;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.List;
import java.util.UUID;

@PrefixGameTestTemplate(false)
public final class PostMatriarchExpeditionGameTests {
    private PostMatriarchExpeditionGameTests() {
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void expeditionClientCacheClearsBetweenWorlds(GameTestHelper helper) {
        var pos = new BlockPos(12, 50, -32);
        com.alex.mycelialmind.network.ClientExpeditionCache.update(new PostMatriarchExpeditionSyncPayload(
                true, true, pos.asLong(), 1, 2, 1, 0, 50, 1, pos, true, 2,
                List.of(new PostMatriarchExpeditionSyncPayload.Marker(pos, 1, 2, 0, true))));
        com.alex.mycelialmind.network.ClientExpeditionCache.updateDirectory(new EnclaveDirectoryPayload(
                1, 7, List.of(new EnclaveDirectoryPayload.Entry(pos, 1, 2, "Route")), pos));
        com.alex.mycelialmind.network.ClientExpeditionCache.clear();
        helper.assertTrue(!com.alex.mycelialmind.network.ClientExpeditionCache.isUnlocked()
                && !com.alex.mycelialmind.network.ClientExpeditionCache.hasActiveExpedition()
                && com.alex.mycelialmind.network.ClientExpeditionCache.getEnclaves().isEmpty()
                && com.alex.mycelialmind.network.ClientExpeditionCache.getDirectory().pinned() == null
                && com.alex.mycelialmind.network.ClientExpeditionCache.getDirectory().entries().isEmpty(),
                "Leaving a world clears its expedition, markers and personal destination");
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void personalDestinationsAndDirectoryPacketSurviveReload(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        BlockPos first = new BlockPos(-1234, -24, 7654);
        BlockPos second = new BlockPos(8042, 81, -2400);
        PlayerDiscoveryData one = new PlayerDiscoveryData();
        PlayerDiscoveryData two = new PlayerDiscoveryData();
        one.setPinnedEnclave(first);
        two.setPinnedEnclave(second);
        PlayerDiscoveryData restoredOne = new PlayerDiscoveryData();
        PlayerDiscoveryData restoredTwo = new PlayerDiscoveryData();
        restoredOne.deserializeNBT(registries, one.serializeNBT(registries));
        restoredTwo.deserializeNBT(registries, two.serializeNBT(registries));
        helper.assertTrue(first.equals(restoredOne.getPinnedEnclave()) && second.equals(restoredTwo.getPinnedEnclave()),
                "Each player keeps a separate destination after reload");
        var entries = List.of(new EnclaveDirectoryPayload.Entry(first, 1, 0, "Ruta a la Ciudadela"),
                new EnclaveDirectoryPayload.Entry(second, 2, 5, "Jardín"));
        var original = new EnclaveDirectoryPayload(3, 20, entries, second);
        var buffer = Unpooled.buffer();
        try {
            EnclaveDirectoryPayload.STREAM_CODEC.encode(buffer, original);
            helper.assertTrue(original.equals(EnclaveDirectoryPayload.STREAM_CODEC.decode(buffer)),
                    "Page, accented names, coordinates and the personal destination survive the packet");
        } finally {
            buffer.release();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void benchKeepsPartialOutputWhenInputsAreRefilled(GameTestHelper helper) {
        BlockPos local = new BlockPos(1, 1, 1);
        helper.setBlock(local, ModBlocks.SYNAPTIC_RESEARCH_BENCH.get());
        SynapticBenchBlockEntity bench = (SynapticBenchBlockEntity) helper.getBlockEntity(local);
        bench.setLabTier(2);
        ItemStack red = new ItemStack(ModItems.RECLAIMED_BLOOM_MELEE.get());
        ItemStack blue = new ItemStack(ModItems.RECLAIMED_BLOOM_PROJECTILE.get());
        bench.getInventory().setStackInSlot(SynapticBenchBlockEntity.SLOT_SAMPLE, red.copy());
        bench.getInventory().setStackInSlot(SynapticBenchBlockEntity.SLOT_BIOMASS, new ItemStack(ModItems.MYCELIAL_BIOMASS.get()));
        helper.assertTrue(ItemStack.isSameItemSameComponents(bench.extractOutputForAutomation(1, false), red), "First flower is red");
        bench.getInventory().setStackInSlot(SynapticBenchBlockEntity.SLOT_SAMPLE, blue.copy());
        bench.getInventory().setStackInSlot(SynapticBenchBlockEntity.SLOT_BIOMASS, new ItemStack(ModItems.MYCELIAL_BIOMASS.get()));
        CompoundTag saved = bench.saveWithoutMetadata(helper.getLevel().registryAccess());
        SynapticBenchBlockEntity restored = new SynapticBenchBlockEntity(bench.getBlockPos(), bench.getBlockState());
        restored.setLevel(helper.getLevel());
        restored.handleUpdateTag(saved, helper.getLevel().registryAccess());
        helper.assertTrue(ItemStack.isSameItemSameComponents(restored.extractOutputForAutomation(1, false), red),
                "Refilling inputs cannot replace the remaining red flower");
        ItemStack next = restored.extractOutputForAutomation(2, false);
        helper.assertTrue(ItemStack.isSameItemSameComponents(next, blue) && next.getCount() == 2,
                "The next recipe starts after the committed output is fully extracted");
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void expeditionTelemetryPacketPreservesSiteConditions(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        var marker = new PostMatriarchExpeditionSyncPayload.Marker(pos, 1, 2, 0, true);
        int flags = PostMatriarchExpeditionSyncPayload.TIDE | PostMatriarchExpeditionSyncPayload.PYLON_SMOTHERED;
        var original = new PostMatriarchExpeditionSyncPayload(true, true, pos.asLong(), 1, 2, 1, 0, 87, flags,
                pos.offset(3, 0, 0), true, 2, List.of(marker));
        var buffer = Unpooled.buffer();
        try {
            PostMatriarchExpeditionSyncPayload.STREAM_CODEC.encode(buffer, original);
            var decoded = PostMatriarchExpeditionSyncPayload.STREAM_CODEC.decode(buffer);
            helper.assertTrue(decoded.equals(original), "Site conditions and protected marker survive packet encoding");
        } finally {
            buffer.release();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void abandonedExpeditionCanBeReplacedWithoutStaleState(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        PostMatriarchExpeditionData data = PostMatriarchExpeditionData.load(new CompoundTag(), registries);
        BlockPos first = helper.absolutePos(new BlockPos(1, 1, 1));
        BlockPos second = helper.absolutePos(new BlockPos(2, 1, 1));
        data.start(first, PostMatriarchExpeditionData.Outcome.ROUTE, 2);
        data.beginPulse(second, List.of(UUID.randomUUID()), 100);
        helper.assertTrue(!data.abandon(second) && data.isPulseInProgress(), "A stale request cannot abandon another destination");
        helper.assertTrue(data.abandon(first), "The selected expedition can be cleared");
        PostMatriarchExpeditionData reloaded = PostMatriarchExpeditionData.load(data.save(new CompoundTag(), registries), registries);
        helper.assertTrue(!reloaded.hasActiveExpedition() && !reloaded.isPulseInProgress()
                && reloaded.getPulseAttackers().isEmpty(), "Abandonment survives reload and clears pulse state");
        helper.assertTrue(reloaded.start(second, PostMatriarchExpeditionData.Outcome.GARDEN, 0),
                "A new destination can be chosen after abandonment");
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void enclaveDirectoryPreservesMoreThanOneNetworkPage(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        CompoundTag saved = new CompoundTag();
        ListTag enclaves = new ListTag();
        for (int i = 0; i < 140; i++) {
            CompoundTag entry = new CompoundTag();
            entry.putLong("ActivePos", new BlockPos(i, 64, 0).asLong());
            entry.putInt("Outcome", 1);
            entry.putInt("Palette", 0);
            enclaves.add(entry);
        }
        saved.put("Enclaves", enclaves);
        PostMatriarchExpeditionData data = PostMatriarchExpeditionData.load(saved, registries);
        helper.assertTrue(data.getEnclaves().size() == 140, "All saved enclaves must load");
        helper.assertTrue(data.renameEnclave(new BlockPos(0, 64, 0), "Camino al portal"), "A shared name can be set");
        helper.assertTrue(!data.renameEnclave(new BlockPos(0, 64, 0), "x".repeat(33)), "Overlong names are rejected");
        PostMatriarchExpeditionData restored = PostMatriarchExpeditionData.load(data.save(new CompoundTag(), registries), registries);
        helper.assertTrue(restored.getEnclaves().size() == 140
                && restored.getEnclaves().get(0).name().equals("Camino al portal"),
                "Names and all enclaves survive reload");
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void benchReproducesAllBloomColorsThroughAutomation(GameTestHelper helper) {
        BlockPos local = new BlockPos(1, 1, 1);
        helper.setBlock(local, ModBlocks.SYNAPTIC_RESEARCH_BENCH.get());
        SynapticBenchBlockEntity bench = (SynapticBenchBlockEntity) helper.getBlockEntity(local);
        bench.setLabTier(2);
        ItemStack[] blooms = {
                new ItemStack(ModBlocks.RECLAIMED_BLOOM.get()),
                new ItemStack(ModItems.RECLAIMED_BLOOM_MELEE.get()),
                new ItemStack(ModItems.RECLAIMED_BLOOM_PROJECTILE.get()),
                new ItemStack(ModItems.RECLAIMED_BLOOM_FIRE.get()),
                new ItemStack(ModItems.RECLAIMED_BLOOM_EXPLOSION.get()),
                new ItemStack(ModItems.RECLAIMED_BLOOM_MAGIC.get())
        };
        bench.setLabTier(3);
        for (ItemStack bloom : blooms) {
            helper.assertTrue(SynapticBenchBlockEntity.isValidSlotInput(SynapticBenchBlockEntity.SLOT_SAMPLE, bloom),
                    "Each bloom must be accepted in the sample slot");
            bench.getInventory().setStackInSlot(SynapticBenchBlockEntity.SLOT_SAMPLE, bloom.copy());
            bench.getInventory().setStackInSlot(SynapticBenchBlockEntity.SLOT_BIOMASS, new ItemStack(ModItems.MYCELIAL_BIOMASS.get()));
            ItemStack preview = bench.extractOutputForAutomation(2, true);
            helper.assertTrue(ItemStack.isSameItemSameComponents(preview, bloom) && preview.getCount() == 2,
                    "Automation preview preserves the bloom variant");
            helper.assertTrue(!bench.getInventory().getStackInSlot(SynapticBenchBlockEntity.SLOT_BIOMASS).isEmpty(),
                    "Simulation cannot consume biomass");
            ItemStack first = bench.extractOutputForAutomation(1, false);
            ItemStack second = bench.extractOutputForAutomation(1, false);
            helper.assertTrue(ItemStack.isSameItemSameComponents(first, bloom)
                    && ItemStack.isSameItemSameComponents(second, bloom), "Both extracted flowers keep their color");
            helper.assertTrue(bench.getInventory().getStackInSlot(SynapticBenchBlockEntity.SLOT_SAMPLE).isEmpty()
                    && bench.getInventory().getStackInSlot(SynapticBenchBlockEntity.SLOT_BIOMASS).isEmpty()
                    && bench.extractOutputForAutomation(1, false).isEmpty(), "One recipe consumes one flower and biomass once");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void pulseSurvivesReloadAndRequiresEveryAttacker(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        PostMatriarchExpeditionData data = PostMatriarchExpeditionData.load(new CompoundTag(), level.registryAccess());
        BlockPos node = helper.absolutePos(new BlockPos(1, 2, 1));
        BlockPos pylon = helper.absolutePos(new BlockPos(3, 2, 1));
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        helper.assertTrue(data.start(node, PostMatriarchExpeditionData.Outcome.ROUTE, 0), "Start route");
        helper.assertTrue(data.beginPulse(pylon, List.of(first, second), 100), "Start pulse");
        helper.assertTrue(!data.bindDefensePylon(pylon.offset(1, 0, 0)) && pylon.equals(data.getDefensePylon()),
                "Another player cannot switch the defended pylon during a pulse");
        helper.assertTrue(!data.beginPulse(pylon, List.of(first), 100), "A second player cannot start the same pulse twice");
        helper.assertTrue(data.getPulsesCompleted() == 0 && !data.finishPulse(101), "Starting does not complete a pulse");
        PostMatriarchExpeditionData restored = PostMatriarchExpeditionData.load(
                data.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
        helper.assertTrue(restored.isPulseInProgress() && pylon.equals(restored.getDefensePylon())
                && restored.getPulseAttackers().size() == 2, "Pending attackers and pylon survive reload");
        helper.assertTrue(restored.resolveAttacker(first) && !restored.finishPulse(102), "One attacker remains");
        helper.assertTrue(!restored.resolveAttacker(first), "A death cannot be counted twice");
        helper.assertTrue(restored.resolveAttacker(second) && restored.finishPulse(103), "Both attackers resolved");
        helper.assertTrue(restored.getPulsesCompleted() == 1 && !restored.finishPulse(104), "Pulse recorded exactly once");
        restored.recordPulse(200);
        restored.recordPulse(300);
        helper.assertTrue(restored.complete() != null, "The route can be completed after three defended pulses");
        PostMatriarchExpeditionData completed = PostMatriarchExpeditionData.load(
                restored.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
        helper.assertTrue(pylon.equals(completed.getEnclaves().get(0).pylon()), "The route's pylon survives reload");
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void interruptedPulseKeepsOnlyDefendedProgress(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        PostMatriarchExpeditionData data = PostMatriarchExpeditionData.load(new CompoundTag(), registries);
        BlockPos node = helper.absolutePos(new BlockPos(1, 1, 1));
        BlockPos pylon = helper.absolutePos(new BlockPos(3, 1, 1));
        UUID attacker = UUID.randomUUID();
        data.start(node, PostMatriarchExpeditionData.Outcome.ROUTE, 0);
        data.recordPulse(50);
        helper.assertTrue(data.beginPulse(pylon, List.of(attacker), 100), "Start the second pulse");
        helper.assertTrue(data.interruptPulse().equals(List.of(attacker)), "The interrupted attackers are returned for cleanup");
        var restored = PostMatriarchExpeditionData.load(data.save(new CompoundTag(), registries), registries);
        helper.assertTrue(restored.getPulsesCompleted() == 1 && !restored.isPulseInProgress()
                && restored.getPulseAttackers().isEmpty(), "Only the defended pulse survives interruption and reload");
        helper.assertTrue(restored.consumeRetiredAttacker(attacker), "An unloaded attacker remains scheduled for cleanup after reload");
        helper.assertTrue(!restored.consumeRetiredAttacker(attacker), "Cleanup is consumed only once");
        BlockPos rebuiltPylon = pylon.offset(1, 0, 0);
        helper.assertTrue(restored.bindDefensePylon(rebuiltPylon), "A rebuilt pylon can be bound after interruption");
        helper.assertTrue(restored.beginPulse(rebuiltPylon, List.of(UUID.randomUUID()), 200), "The interrupted pulse can be retried");
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "defaultBatch")
    public static void expeditionProgressAndRecoveredEnclavesSurviveSaveReload(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        PostMatriarchExpeditionData data = PostMatriarchExpeditionData.load(new CompoundTag(), level.registryAccess());
        CompoundTag preExpeditionSave = new CompoundTag();
        preExpeditionSave.putBoolean("MatriarchDefeated", true);
        HiveMindSavedData legacyHive = HiveMindSavedData.load(preExpeditionSave, level.registryAccess());
        helper.assertTrue(PostMatriarchExpeditionRules.isUnlocked(legacyHive),
                "A legacy world with the saved Matriarch victory flag should unlock expeditions without new tags.");
        BlockPos routePos = helper.absolutePos(new BlockPos(1, 2, 1));
        BlockPos gardenPos = helper.absolutePos(new BlockPos(6, 2, 1));

        helper.assertTrue(data.start(routePos, PostMatriarchExpeditionData.Outcome.ROUTE,
                        PostMatriarchExpeditionRules.PROJECTILE_PALETTE),
                "A route expedition should start at a new enclave.");
        data.recordPulse(100L);
        CompoundTag activeSnapshot = data.save(new CompoundTag(), level.registryAccess());
        PostMatriarchExpeditionData reloaded = PostMatriarchExpeditionData.load(activeSnapshot, level.registryAccess());
        helper.assertTrue(reloaded.hasActiveExpedition()
                        && reloaded.getActivePos().equals(routePos)
                        && reloaded.getPulsesCompleted() == 1,
                "The active destination and completed pulse should survive a save and reload.");
        reloaded.recordPulse(200L);
        reloaded.recordPulse(300L);
        helper.assertTrue(reloaded.complete() != null,
                "A route should complete after its three persisted pulses.");

        helper.assertTrue(reloaded.start(gardenPos, PostMatriarchExpeditionData.Outcome.GARDEN,
                        PostMatriarchExpeditionRules.MAGIC_PALETTE),
                "A second destination should be available after the first enclave is recovered.");
        BlockPos firstFocus = gardenPos.offset(1, 0, 0);
        BlockPos secondFocus = gardenPos.offset(2, 0, 0);
        BlockPos thirdFocus = gardenPos.offset(3, 0, 0);
        helper.assertTrue(reloaded.addFlora(firstFocus), "The first flora focus should link.");
        helper.assertFalse(reloaded.addFlora(firstFocus),
                "Two participants scanning the same focus should not count it twice.");
        helper.assertTrue(reloaded.addFlora(secondFocus), "The second flora focus should link.");
        CompoundTag gardenSnapshot = reloaded.save(new CompoundTag(), level.registryAccess());
        PostMatriarchExpeditionData reconnected = PostMatriarchExpeditionData.load(gardenSnapshot, level.registryAccess());
        helper.assertTrue(reconnected.hasActiveExpedition() && reconnected.getLinkedFlora().size() == 2,
                "A reconnect during the garden should resume at the last linked flora focus.");
        helper.assertTrue(reconnected.complete() == null,
                "A garden with fewer than three linked flora foci must remain incomplete.");
        helper.assertTrue(reconnected.addFlora(thirdFocus), "The third flora focus should link.");
        helper.assertTrue(reconnected.complete() != null,
                "The garden should complete after three linked flora foci.");

        CompoundTag completedSnapshot = reconnected.save(new CompoundTag(), level.registryAccess());
        PostMatriarchExpeditionData completed = PostMatriarchExpeditionData.load(completedSnapshot, level.registryAccess());
        helper.assertTrue(!completed.hasActiveExpedition() && completed.getEnclaves().size() == 2,
                "Both recovered outcomes should be visible after a world reload.");
        helper.assertTrue(completed.hasCompletedEnclave(routePos) && completed.hasCompletedEnclave(gardenPos),
                "Recovered positions should remain reserved as enclave markers.");
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "expedition_epigenetic_endgame")
    public static void endgameEpigeneticCircuitCalmsHomeostasisAndBoundsSynthesis(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos anchor = helper.absolutePos(new BlockPos(2, 2, 2));
        net.minecraft.world.level.ChunkPos chunkPos = new net.minecraft.world.level.ChunkPos(anchor);
        var epigenetics = com.alex.mycelialmind.world.ChunkEpigeneticsData.get(level, anchor);
        var homeostasis = com.alex.mycelialmind.world.DimensionalHomeostasisSavedData.get(level);
        var cycles = com.alex.mycelialmind.hive.HiveCycleSavedData.get(level);

        long now = level.getGameTime();
        float prevSpore = epigenetics.getSporeSaturation();
        float prevTrauma = epigenetics.getPurificationTrauma();
        double prevStress = homeostasis.getStress(chunkPos);
        boolean hadActiveCycle = cycles.isCycleActive();

        try {
            epigenetics.consumePurificationTrauma(100.0F, now);
            epigenetics.assimilateSporeSaturation(100.0F, now);
            homeostasis.setStress(chunkPos, 30.0D, now);

            double zeroSporeCalm = com.alex.mycelialmind.hive.PostMatriarchExpeditionDirector
                    .applyGardenFocusEpigenetics(level, anchor);
            helper.assertTrue(zeroSporeCalm == 0.0D && Math.abs(homeostasis.getStress(chunkPos) - 30.0D) < 1.0E-6,
                    "Garden focus must not calm homeostasis without real chunk spores (anti-cheese).");

            epigenetics.recordSporeActivity(20.0F, now);
            double calmApplied = com.alex.mycelialmind.hive.PostMatriarchExpeditionDirector
                    .applyGardenFocusEpigenetics(level, anchor);
            helper.assertTrue(calmApplied >= PostMatriarchExpeditionRules.GARDEN_FOCUS_HOMEOSTASIS_CALM - 1.0E-6
                            && homeostasis.getStress(chunkPos) < 30.0D,
                    "Garden focus must metabolize real spores and reduce chunk homeostasis stress.");

            epigenetics.recordPurificationTrauma(60.0F, now);
            float traumaDrained = com.alex.mycelialmind.world.ChunkEpigeneticsData
                    .consumePurificationTrauma(level, anchor, PostMatriarchExpeditionRules.EPIGENETIC_PULSE_TRAUMA_COST);
            helper.assertTrue(Math.abs(traumaDrained - PostMatriarchExpeditionRules.EPIGENETIC_PULSE_TRAUMA_COST) < 1.0E-3,
                    "Epigenetic Counter-Pulse must consume bounded purification trauma.");

            if (!hadActiveCycle) {
                helper.assertTrue(cycles.startCycle(com.alex.mycelialmind.hive.HiveCycleMutator.HYPHAL_OVERLOAD.bitMask(), now),
                        "Cycle start must succeed in isolated endgame test.");
                int bonus = com.alex.mycelialmind.hive.HiveCycleEngine.computeEndgameSynthesisBonus(
                        true, 250L, epigenetics.isCauterizedScar(), true, 3);
                var result = cycles.completeCycle(now + 250L, bonus);
                helper.assertTrue(result != null && result.score() > 1000,
                        "Cycle completion must include bounded Endgame Synthesis bonus.");
            }
            helper.succeed();
        } finally {
            epigenetics.consumePurificationTrauma(100.0F, now);
            epigenetics.assimilateSporeSaturation(100.0F, now);
            if (prevSpore > 0.0F) {
                epigenetics.recordSporeActivity(prevSpore, now);
            }
            if (prevTrauma > 0.0F) {
                epigenetics.recordPurificationTrauma(prevTrauma, now);
            }
            homeostasis.setStress(chunkPos, prevStress, now);
            if (!hadActiveCycle && cycles.isCycleActive()) {
                cycles.abortCycle();
            }
        }
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "expedition_epigenetic_endgame")
    public static void synapseBiopsyCounterMeasuresAndResonantTriadSurviveReload(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var registries = level.registryAccess();
        PostMatriarchExpeditionData data = PostMatriarchExpeditionData.load(new CompoundTag(), registries);

        BlockPos routePos = helper.absolutePos(new BlockPos(0, 2, 0));
        BlockPos gardenPos = routePos.offset(36, 0, 0);
        BlockPos synapsePos = routePos.offset(0, 0, 36);

        helper.assertTrue(data.start(routePos, PostMatriarchExpeditionData.Outcome.ROUTE, 0), "Start route enclave");
        data.recordPulse(100L);
        data.recordPulse(250L);
        data.recordPulse(400L);
        helper.assertTrue(data.complete() != null, "Complete route enclave");

        helper.assertTrue(data.start(gardenPos, PostMatriarchExpeditionData.Outcome.GARDEN, 1), "Start garden enclave");
        data.addFlora(gardenPos.east());
        data.addFlora(gardenPos.west());
        data.addFlora(gardenPos.north());
        helper.assertTrue(data.complete() != null, "Complete garden enclave");

        helper.assertTrue(data.start(synapsePos, PostMatriarchExpeditionData.Outcome.SYNAPSE, 2), "Start synapse enclave");
        helper.assertTrue(data.switchOutcome(PostMatriarchExpeditionData.Outcome.ROUTE), "Can switch before progress");
        helper.assertTrue(data.switchOutcome(PostMatriarchExpeditionData.Outcome.SYNAPSE), "Can cycle back to SYNAPSE");

        helper.assertTrue(data.recordSynapseSample(0), "Stage 0 sample recorded");
        helper.assertTrue(!data.switchOutcome(PostMatriarchExpeditionData.Outcome.ROUTE), "Locked after SYNAPSE sample");
        helper.assertTrue(data.triggerCounterMeasure(
                PostMatriarchExpeditionRules.ExpeditionCounterMeasure.OVERPRESSURE_VEIN, 500L),
                "Trigger adaptive countermeasure");
        helper.assertTrue(!data.triggerCounterMeasure(
                PostMatriarchExpeditionRules.ExpeditionCounterMeasure.PYLON_SIPHON, 520L),
                "Active countermeasure blocks duplicate trigger");
        helper.assertTrue(data.resolveCounterMeasure() == PostMatriarchExpeditionRules.ExpeditionCounterMeasure.OVERPRESSURE_VEIN,
                "Resolve active countermeasure");

        java.util.UUID guardian = java.util.UUID.randomUUID();
        helper.assertTrue(data.beginSynapseGuardians(List.of(guardian)), "Track biopsy guardian");
        helper.assertTrue(data.recordSynapseSample(1), "Stage 1 combat biopsy sample recorded");
        helper.assertTrue(data.recordSynapseSample(2), "Stage 2 final attunement recorded");
        helper.assertTrue(data.complete() == null, "Cannot complete SYNAPSE while guardian remains");
        helper.assertTrue(data.resolveAttacker(guardian), "Clear guardian");
        data.clearFinishedSynapseGuardiansIfEmpty();

        PostMatriarchExpeditionData reloaded = PostMatriarchExpeditionData.load(
                data.save(new CompoundTag(), registries), registries);
        helper.assertTrue(reloaded.getSynapseSamples() == 3 && reloaded.getTotalCounterMeasuresResolved() == 1,
                "Synapse progress & countermeasure counts survive reload");
        helper.assertTrue(reloaded.complete() != null, "SYNAPSE completes once guardian is cleared");

        PostMatriarchExpeditionData finalReload = PostMatriarchExpeditionData.load(
                reloaded.save(new CompoundTag(), registries), registries);
        helper.assertTrue(finalReload.getEnclaves().size() == 3
                        && finalReload.hasResonantTriad()
                        && finalReload.countStableSynapseEnclaves() == 1,
                "Three separated enclaves form a Resonant Triad that survives save/reload");

        // Packet codec round-trip with new fields
        var marker = new PostMatriarchExpeditionSyncPayload.Marker(synapsePos, 3, 2, 0, true, 85);
        var pkt = new PostMatriarchExpeditionSyncPayload(
                true, true, synapsePos.asLong(), 3, 2, 0, 0, 42, 0,
                null, false, 0, List.of(marker), 2,
                PostMatriarchExpeditionRules.ExpeditionCounterMeasure.SYNAPTIC_INTERFERENCE.id(), true,
                PostMatriarchExpeditionRules.ExpeditionDirective.THERMAL_SILENCE.id(), false, 0,
                2, true, routePos, 3);
        var buf = Unpooled.buffer();
        try {
            PostMatriarchExpeditionSyncPayload.STREAM_CODEC.encode(buf, pkt);
            var decoded = PostMatriarchExpeditionSyncPayload.STREAM_CODEC.decode(buf);
            helper.assertTrue(decoded.equals(pkt)
                            && decoded.triadActive()
                            && decoded.synapseSamples() == 2
                            && decoded.directiveId() == PostMatriarchExpeditionRules.ExpeditionDirective.THERMAL_SILENCE.id()
                            && decoded.corridorCount() == 2
                            && decoded.siegeActive()
                            && routePos.equals(decoded.siegePos())
                            && decoded.siegeAttackersRemaining() == 3,
                    "Updated PostMatriarchExpeditionSyncPayload preserves SYNAPSE, directive, corridors, siege, and triad state");
        } finally {
            buf.release();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "expedition_epigenetic_endgame")
    public static void expeditionDirectivesCorridorsAndLiveSiegeSurviveReload(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var registries = level.registryAccess();
        PostMatriarchExpeditionData data = PostMatriarchExpeditionData.load(new CompoundTag(), registries);

        BlockPos enclaveA = helper.absolutePos(new BlockPos(1, 2, 1));
        BlockPos enclaveB = enclaveA.offset(48, 0, 0);

        helper.assertTrue(data.start(enclaveA, PostMatriarchExpeditionData.Outcome.SYNAPSE, 1, 100L), "Start enclave A");
        helper.assertTrue(data.setActiveDirective(PostMatriarchExpeditionRules.ExpeditionDirective.THERMAL_SILENCE, 120L),
                "Directive selectable before first milestone");
        helper.assertTrue(data.recordSynapseSample(0), "Stage 0 sample recorded");
        helper.assertTrue(!data.setActiveDirective(PostMatriarchExpeditionRules.ExpeditionDirective.EPIGENETIC_OVERDRIVE, 130L),
                "Anti-cheese blocks switching directive after first milestone");
        helper.assertTrue(data.triggerCounterMeasure(
                PostMatriarchExpeditionRules.ExpeditionCounterMeasure.SYNAPTIC_INTERFERENCE, 140L),
                "Trigger countermeasure");
        helper.assertTrue(data.resolveCounterMeasure() == PostMatriarchExpeditionRules.ExpeditionCounterMeasure.SYNAPTIC_INTERFERENCE,
                "Resolve countermeasure");
        data.recordSynapseSample(1);
        data.recordSynapseSample(2);
        helper.assertTrue(data.complete() != null, "Complete enclave A");
        data.recordDirectiveCompleted();
        data.addCounterMeasuresResolvedCredit(1);

        helper.assertTrue(data.start(enclaveB, PostMatriarchExpeditionData.Outcome.GARDEN, 2, 200L), "Start enclave B");
        data.addFlora(enclaveB.east());
        data.addFlora(enclaveB.west());
        data.addFlora(enclaveB.north());
        helper.assertTrue(data.complete() != null, "Complete enclave B");
        helper.assertTrue(data.getActiveCorridorCount() == 1
                        && data.countCorridorsForEnclave(enclaveA) == 1
                        && data.getConnectedEnclavePositions(enclaveA).contains(enclaveB),
                "Two stable enclaves 48 blocks apart form a live Mycorrhizal Corridor");

        UUID siegeMobA = UUID.randomUUID();
        UUID siegeMobB = UUID.randomUUID();
        helper.assertTrue(data.beginSiege(enclaveA, List.of(siegeMobA, siegeMobB), 500L), "Begin live siege");
        helper.assertTrue(!data.beginSiege(enclaveB, List.of(UUID.randomUUID()), 510L),
                "Concurrent sieges are blocked");
        PostMatriarchExpeditionData savedSiege = PostMatriarchExpeditionData.load(
                data.save(new CompoundTag(), registries), registries);
        helper.assertTrue(savedSiege.isSiegeActive()
                        && enclaveA.equals(savedSiege.getSiegeTargetPos())
                        && savedSiege.getSiegeAttackers().size() == 2,
                "Active siege state persists across save/load");
        helper.assertTrue(savedSiege.resolveSiegeAttacker(siegeMobA) && savedSiege.finishSiegeRepelled(520L) == null,
                "Siege stays active while attackers remain");
        helper.assertTrue(savedSiege.resolveSiegeAttacker(siegeMobB)
                        && enclaveA.equals(savedSiege.finishSiegeRepelled(540L)),
                "Clearing final attacker repels siege");
        PostMatriarchExpeditionData restoredFinal = PostMatriarchExpeditionData.load(
                savedSiege.save(new CompoundTag(), registries), registries);
        helper.assertTrue(!restoredFinal.isSiegeActive()
                        && restoredFinal.getTotalSiegesRepelled() == 1
                        && restoredFinal.getTotalDirectivesCompleted() == 1
                        && restoredFinal.getTotalCounterMeasuresResolved() == 2
                        && restoredFinal.getSiegeImmunityUntilGameTime() == 540L + PostMatriarchExpeditionRules.SIEGE_IMMUNITY_TICKS,
                "Repelled siege count, immunity window, directive count, and corridor state persist across reload");
        helper.succeed();
    }

    @GameTest(templateNamespace = MycelialMind.MODID, template = "empty", batch = "expedition_epigenetic_endgame")
    public static void interdimensionalAnchorsHazardsAndSyncPacketWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var registries = level.registryAccess();
        helper.assertTrue(com.alex.mycelialmind.hive.PostMatriarchExpeditionDirector
                        .isExpeditionDimension(net.minecraft.world.level.Level.OVERWORLD)
                        && com.alex.mycelialmind.hive.PostMatriarchExpeditionDirector
                        .isExpeditionDimension(net.minecraft.world.level.Level.NETHER)
                        && com.alex.mycelialmind.hive.PostMatriarchExpeditionDirector
                        .isExpeditionDimension(net.minecraft.world.level.Level.END)
                        && com.alex.mycelialmind.hive.PostMatriarchExpeditionDirector
                        .isExpeditionDimension(com.alex.mycelialmind.world.ModDimensions.DEEP_MYCELIUM_LEVEL),
                "All four dimensions must be eligible for expeditions");
        helper.assertTrue(com.alex.mycelialmind.hive.PostMatriarchExpeditionDirector
                        .hazardForDimension(net.minecraft.world.level.Level.NETHER)
                        == PostMatriarchExpeditionRules.ExpeditionDimensionHazard.THERMAL_CORROSION,
                "Nether maps to THERMAL_CORROSION");

        PostMatriarchExpeditionData data = PostMatriarchExpeditionData.load(new CompoundTag(), registries);
        BlockPos site = helper.absolutePos(new BlockPos(2, 2, 2));
        helper.assertTrue(!data.hasStableAnchorEnclave(), "Empty data has no resonant anchor");
        helper.assertTrue(data.start(site, PostMatriarchExpeditionData.Outcome.ROUTE, 0, 100L), "Start expedition");
        helper.assertTrue(data.triggerCounterMeasure(
                PostMatriarchExpeditionRules.ExpeditionCounterMeasure.OVERPRESSURE_VEIN,
                100L,
                PostMatriarchExpeditionRules.ExpeditionDimensionHazard.THERMAL_CORROSION),
                "First countermeasure succeeds in Nether hazard");
        data.resolveCounterMeasure();
        helper.assertTrue(!data.triggerCounterMeasure(
                PostMatriarchExpeditionRules.ExpeditionCounterMeasure.OVERPRESSURE_VEIN,
                227L,
                PostMatriarchExpeditionRules.ExpeditionDimensionHazard.THERMAL_CORROSION),
                "Nether 128t cooldown blocks trigger at +127t");
        helper.assertTrue(data.triggerCounterMeasure(
                PostMatriarchExpeditionRules.ExpeditionCounterMeasure.OVERPRESSURE_VEIN,
                228L,
                PostMatriarchExpeditionRules.ExpeditionDimensionHazard.THERMAL_CORROSION),
                "Nether 128t cooldown unlocks at +128t");
        data.recordPulse(230L);
        data.recordPulse(350L);
        data.recordPulse(500L);
        helper.assertTrue(data.complete() != null && data.hasStableAnchorEnclave(),
                "Completed enclave at 100 stability establishes a dimension anchor");
        data.adjustEnclaveStability(site, -60);
        helper.assertTrue(!data.hasStableAnchorEnclave(),
                "Degraded enclave below 50 stability ceases to anchor the dimension");

        var marker = new PostMatriarchExpeditionSyncPayload.Marker(site, 1, 0, 0, true, 90);
        var pkt = new PostMatriarchExpeditionSyncPayload(
                true, true, site.asLong(), 1, 0, 1, 0, 15, 0,
                null, false, 0, List.of(marker), 0, 0, false,
                0, false, 0, 1, false, null, 0,
                PostMatriarchExpeditionRules.ExpeditionDimensionHazard.THERMAL_CORROSION.id(),
                PostMatriarchExpeditionRules.ALL_ANCHOR_MASK);
        var buf = Unpooled.buffer();
        try {
            PostMatriarchExpeditionSyncPayload.STREAM_CODEC.encode(buf, pkt);
            var decoded = PostMatriarchExpeditionSyncPayload.STREAM_CODEC.decode(buf);
            helper.assertTrue(decoded.equals(pkt)
                            && decoded.dimensionHazardId() == PostMatriarchExpeditionRules.ExpeditionDimensionHazard.THERMAL_CORROSION.id()
                            && decoded.anchoredDimensionMask() == PostMatriarchExpeditionRules.ALL_ANCHOR_MASK,
                    "25-field expedition sync packet preserves dimension hazard and anchored dimension bitmask");
        } finally {
            buf.release();
        }

        net.minecraft.server.level.ServerPlayer advTester = null;
        try {
            advTester = new net.minecraft.server.level.ServerPlayer(
                    level.getServer(),
                    level,
                    new com.mojang.authlib.GameProfile(
                            java.util.UUID.fromString("55555555-5555-5555-5555-555555555555"),
                            "ExpeditionAdvTester"
                    ),
                    net.minecraft.server.level.ClientInformation.createDefault()
            );
            for (var adv : List.of(
                    com.alex.mycelialmind.registry.ModAdvancements.MYCORRHIZAL_CORRIDOR,
                    com.alex.mycelialmind.registry.ModAdvancements.TACTICAL_DIRECTIVE,
                    com.alex.mycelialmind.registry.ModAdvancements.SIEGE_BREAKER,
                    com.alex.mycelialmind.registry.ModAdvancements.INTERDIMENSIONAL_ANCHORS
            )) {
                var holder = level.getServer().getAdvancements().get(adv.id());
                boolean awarded = com.alex.mycelialmind.registry.ModAdvancements.award(advTester, adv);
                helper.assertTrue(holder != null && awarded
                                && advTester.getAdvancements().getOrStartProgress(holder).isDone(),
                        "Expedition milestone advancement must be registered and awardable: " + adv.id());
            }
        } finally {
            if (advTester != null) {
                com.alex.mycelialmind.registry.ModCriteriaTriggers.HIVE_MILESTONE.get()
                        .removePlayerListeners(advTester.getAdvancements());
            }
        }

        // Verify EcosystemSynergyEngine runtime integration: sap enclave infusion + contextual dimensional reward drops
        PostMatriarchExpeditionData liveData = PostMatriarchExpeditionData.get(level);
        try {
            helper.assertTrue(liveData.start(site, PostMatriarchExpeditionData.Outcome.ROUTE, 0, 100L), "Start live enclave");
            liveData.recordPulse(110L);
            liveData.recordPulse(220L);
            liveData.recordPulse(330L);
            helper.assertTrue(liveData.complete() != null, "Complete live enclave");
            liveData.adjustEnclaveStability(site, -30);
            int beforeInfuse = liveData.getEnclaves().stream()
                    .filter(e -> site.equals(e.pos()))
                    .mapToInt(PostMatriarchExpeditionData.Enclave::stability)
                    .findFirst().orElse(0);
            helper.assertTrue(com.alex.mycelialmind.hive.PostMatriarchExpeditionDirector.infuseEnclaveWithSap(level, site, true),
                    "Resonant elixir infusion must boost completed enclave stability");
            int afterInfuse = liveData.getEnclaves().stream()
                    .filter(e -> site.equals(e.pos()))
                    .mapToInt(PostMatriarchExpeditionData.Enclave::stability)
                    .findFirst().orElse(0);
            helper.assertTrue(afterInfuse == Math.min(100, beforeInfuse + com.alex.mycelialmind.hive.EcosystemSynergyEngine.RESONANT_ELIXIR_ENCLAVE_STABILITY),
                    "Elixir infusion must raise enclave stability cleanly");

            com.alex.mycelialmind.hive.PostMatriarchExpeditionDirector.spawnContextualDimensionalReward(
                    level, site, PostMatriarchExpeditionRules.ExpeditionDimensionHazard.THERMAL_CORROSION,
                    true, true);
            boolean hasResinReward = !level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(site).inflate(4.0D),
                    it -> it.getItem().is(com.alex.mycelialmind.registry.ModItems.ROOT_HEART_RESIN.get())
                            && it.getItem().getCount() == 2).isEmpty();
            helper.assertTrue(hasResinReward,
                    "Contextual Nether siege reward with hostile bonus must spawn 2 Root Heart Resin items");

            helper.assertTrue(
                    com.alex.mycelialmind.hive.PostMatriarchExpeditionDirector.disruptActiveSiegeByDialect(
                            level, null, site) == 0,
                    "Dialect siege disruption safely no-ops without active colony/siege");
            com.alex.mycelialmind.world.ChunkEpigeneticsData.recordPurificationTrauma(level, site, 95.0F);
            boolean scarNow = com.alex.mycelialmind.world.ChunkEpigeneticsData.get(level, site).isCauterizedScar();
            helper.assertTrue(scarNow
                            && com.alex.mycelialmind.hive.EcosystemSynergyEngine.shouldGrantBehemothTacticalBonus(
                                    true, false, false, scarNow)
                            && com.alex.mycelialmind.hive.EcosystemSynergyEngine.shouldGrantRootKeeperPurifiedBonus(
                                    true, false, false, scarNow),
                    "Cauterized scar chunk epigenetics unlocks tactical Behemoth & RootKeeper bonuses");
            com.alex.mycelialmind.world.ChunkEpigeneticsData.consumePurificationTrauma(level, site, 100.0F);
        } finally {
            for (var item : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(site).inflate(4.0D))) {
                item.discard();
            }
            liveData.abandon(site);
            liveData.removeEnclave(site);
        }
        helper.succeed();
    }
}
