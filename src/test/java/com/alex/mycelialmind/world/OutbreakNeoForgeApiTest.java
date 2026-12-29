package com.alex.mycelialmind.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.alex.mycelialmind.event.MycelialOutbreakEvent;
import com.alex.mycelialmind.registry.ModDataMaps.OutbreakSubstrateData;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class OutbreakNeoForgeApiTest {

    @Test
    void outbreakSubstrateDataCodecAppliesDefaultsAndValidatesBounds() {
        JsonObject empty = new JsonObject();
        OutbreakSubstrateData defaults = OutbreakSubstrateData.CODEC
                .parse(JsonOps.INSTANCE, empty)
                .result()
                .orElseThrow();
        assertTrue(defaults.replaceable());
        assertEquals(1.0F, defaults.growthMultiplier(), 0.0001F);

        JsonObject custom = new JsonObject();
        custom.addProperty("replaceable", false);
        custom.addProperty("growth_multiplier", 1.5F);
        OutbreakSubstrateData decoded = OutbreakSubstrateData.CODEC
                .parse(JsonOps.INSTANCE, custom)
                .result()
                .orElseThrow();
        assertFalse(decoded.replaceable());
        assertEquals(1.5F, decoded.growthMultiplier(), 0.0001F);

        JsonObject outOfRange = new JsonObject();
        outOfRange.addProperty("growth_multiplier", 5.0F);
        assertTrue(
                OutbreakSubstrateData.CODEC.parse(JsonOps.INSTANCE, outOfRange).isError());
    }

    @Test
    void outbreakSubstrateDataHelpersRespectNullFallbackAndOverrides() {
        assertTrue(OutbreakSubstrateData.resolveReplaceable(null, true));
        assertFalse(OutbreakSubstrateData.resolveReplaceable(null, false));
        assertFalse(OutbreakSubstrateData.resolveReplaceable(new OutbreakSubstrateData(false, 0.0F), true));
        assertTrue(OutbreakSubstrateData.resolveReplaceable(new OutbreakSubstrateData(true, 1.5F), false));

        assertEquals(1.0F, OutbreakSubstrateData.resolveGrowthMultiplier(null), 0.0001F);
        assertEquals(
                0.75F, OutbreakSubstrateData.resolveGrowthMultiplier(new OutbreakSubstrateData(true, 0.75F)), 0.0001F);
    }

    @Test
    void outbreakEventsExposePayloadAndCancellationState() {
        BlockPos pos = new BlockPos(10, 64, -12);
        MycelialOutbreakEvent.PreSpawn preSpawn =
                new MycelialOutbreakEvent.PreSpawn(null, pos, SynapticNodeType.SENTINEL, true);
        assertEquals(pos, preSpawn.getPos());
        assertEquals(SynapticNodeType.SENTINEL, preSpawn.getNodeType());
        assertTrue(preSpawn.isSubterranean());
        assertFalse(preSpawn.isCanceled());
        preSpawn.setCanceled(true);
        assertTrue(preSpawn.isCanceled());

        BlockPos source = new BlockPos(10, 65, -12);
        MycelialOutbreakEvent.Growth growth = new MycelialOutbreakEvent.Growth(null, pos, source, null, 1.5F);
        assertEquals(pos, growth.getPos());
        assertEquals(source, growth.getSource());
        assertEquals(1.5F, growth.getGrowthMultiplier(), 0.0001F);
        assertFalse(growth.isCanceled());
        growth.setCanceled(true);
        assertTrue(growth.isCanceled());

        MycelialOutbreakEvent.PostSpawn postSpawn =
                new MycelialOutbreakEvent.PostSpawn(null, pos, SynapticNodeType.INCUBATOR, true, true);
        assertEquals(pos, postSpawn.getPos());
        assertEquals(SynapticNodeType.INCUBATOR, postSpawn.getNodeType());
        assertTrue(postSpawn.isSubterranean());
        assertTrue(postSpawn.isBioVaultPlaced());

        MycelialOutbreakEvent.SurfaceEmergence emergence =
                new MycelialOutbreakEvent.SurfaceEmergence(null, pos, source, true);
        assertEquals(pos, emergence.getPos());
        assertEquals(source, emergence.getSource());
        assertTrue(emergence.isSinkhole());
        assertFalse(emergence.isCanceled());
        emergence.setCanceled(true);
        assertTrue(emergence.isCanceled());
    }
}
