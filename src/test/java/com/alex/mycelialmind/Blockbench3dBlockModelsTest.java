package com.alex.mycelialmind;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Validates the Blockbench-exported 3D block models for Minecraft 1.21.1 schema compliance,
 * texture references, element bounds, and variant distinction.
 */
class Blockbench3dBlockModelsTest {
    private static final Path BLOCK_MODELS_DIR = Path.of("src/main/resources/assets/mycelialmind/models/block");
    private static final List<String> TARGET_MODELS = List.of(
            "sovereign_nexus",
            "spore_updraft_vent",
            "spore_updraft_vent_inactive",
            "antibody_cyst",
            "antibody_cyst_withered",
            "root_sap_moss",
            "root_sap_moss_depleted",
            "luminescent_amber_vein");

    @Test
    void exportedBlockbenchModelsHaveValid1211SchemaAndBounds() throws IOException {
        for (String name : TARGET_MODELS) {
            Path modelPath = BLOCK_MODELS_DIR.resolve(name + ".json");
            assertTrue(Files.exists(modelPath), "Missing model JSON: " + modelPath);
            JsonObject json = JsonParser.parseString(Files.readString(modelPath, StandardCharsets.UTF_8))
                    .getAsJsonObject();

            assertFalse(json.has("format_version"), name + " must not retain Bedrock/Blockbench format_version");
            assertEquals("minecraft:block/block", json.get("parent").getAsString(), name + " parent");

            JsonObject textures = json.getAsJsonObject("textures");
            assertTrue(textures.has("particle"), name + " missing particle texture");
            for (var entry : textures.entrySet()) {
                assertTrue(
                        entry.getValue().getAsString().startsWith("mycelialmind:block/"),
                        name + " texture " + entry.getKey() + " must use mycelialmind:block/");
            }

            JsonArray elements = json.getAsJsonArray("elements");
            assertTrue(elements.size() >= 4, name + " should have sculpted multi-element 3D geometry");
            for (JsonElement elemEl : elements) {
                JsonObject elem = elemEl.getAsJsonObject();
                JsonArray from = elem.getAsJsonArray("from");
                JsonArray to = elem.getAsJsonArray("to");
                for (int axis = 0; axis < 3; axis++) {
                    double min = from.get(axis).getAsDouble();
                    double max = to.get(axis).getAsDouble();
                    assertTrue(min >= 0.0 && max <= 16.0 && min < max, name + " invalid bounds on axis " + axis);
                }
            }
        }
    }

    @Test
    void blockbenchStateVariantsHaveDistinctGeometryOrTextures() throws IOException {
        JsonObject activeCyst = readModel("antibody_cyst");
        JsonObject witheredCyst = readModel("antibody_cyst_withered");
        assertNotEquals(
                activeCyst.getAsJsonArray("elements"),
                witheredCyst.getAsJsonArray("elements"),
                "antibody_cyst active vs withered must have distinct 3D geometry");

        JsonObject readyMoss = readModel("root_sap_moss");
        JsonObject depletedMoss = readModel("root_sap_moss_depleted");
        assertNotEquals(
                readyMoss.getAsJsonArray("elements"),
                depletedMoss.getAsJsonArray("elements"),
                "root_sap_moss ready vs depleted must have distinct 3D geometry");

        JsonObject activeVent = readModel("spore_updraft_vent");
        JsonObject inactiveVent = readModel("spore_updraft_vent_inactive");
        assertNotEquals(
                activeVent.getAsJsonObject("textures"),
                inactiveVent.getAsJsonObject("textures"),
                "spore_updraft_vent active vs inactive must use distinct top textures");
    }

    private static JsonObject readModel(String name) throws IOException {
        Path modelPath = BLOCK_MODELS_DIR.resolve(name + ".json");
        return JsonParser.parseString(Files.readString(modelPath, StandardCharsets.UTF_8))
                .getAsJsonObject();
    }
}
