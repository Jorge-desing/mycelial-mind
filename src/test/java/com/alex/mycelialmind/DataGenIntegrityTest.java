package com.alex.mycelialmind;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Headless structural integrity checks guarding the boundary between hand-maintained/Python-studio
 * resources under {@code src/main/resources} and NeoForge DataGen outputs under {@code src/generated/resources}.
 */
class DataGenIntegrityTest {
    private static final Path REPO_ROOT = resolveRepoRoot();
    private static final Path MAIN_RESOURCES = REPO_ROOT.resolve("src/main/resources");
    private static final Path GENERATED_RESOURCES = REPO_ROOT.resolve("src/generated/resources");
    private static final Path REGISTRY_ROOT = REPO_ROOT.resolve("src/main/java/com/alex/mycelialmind/registry");
    private static final Pattern REGISTER_BLOCK_PATTERN = Pattern.compile("registerBlock\\(\\s*\"([a-z0-9_]+)\"");
    private static final Pattern REGISTER_ITEM_PATTERN = Pattern.compile("ITEMS\\.register\\(\\s*\"([a-z0-9_]+)\"");
    private static final Set<String> BLOCKS_WITHOUT_LOOT_TABLE = Set.of("mycelial_rift", "ephemeral_chitin");

    private static final Map<String, Map<String, Path>> JSON_DIR_CACHE = new ConcurrentHashMap<>();
    private static final Map<Path, JsonElement> PARSED_JSON_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, Set<String>> REGISTRY_ID_CACHE = new ConcurrentHashMap<>();

    private static Set<String> mainDataAndAssetFiles;
    private static Set<String> generatedDataAndAssetFiles;

    @BeforeAll
    static void warmIndexCaches() throws IOException {
        Set<String> mainFiles = new HashSet<>();
        collectRelativeFiles(MAIN_RESOURCES, "data", mainFiles);
        collectRelativeFiles(MAIN_RESOURCES, "assets", mainFiles);
        mainDataAndAssetFiles = Collections.unmodifiableSet(mainFiles);

        Set<String> generatedFiles = new HashSet<>();
        collectRelativeFiles(GENERATED_RESOURCES, "data", generatedFiles);
        collectRelativeFiles(GENERATED_RESOURCES, "assets", generatedFiles);
        generatedDataAndAssetFiles = Collections.unmodifiableSet(generatedFiles);
    }

    @Test
    void zeroFileOverlapsBetweenMainAndGeneratedResources() {
        Set<String> overlaps = new TreeSet<>(mainDataAndAssetFiles);
        overlaps.retainAll(generatedDataAndAssetFiles);
        assertTrue(overlaps.isEmpty(), "Duplicate resource paths across main and generated trees: " + overlaps);
    }

    @Test
    void allBlockstatesReferenceExistingBlockModels() throws Exception {
        Map<String, Path> blockstates = collectJsonByName("assets/mycelialmind/blockstates");
        assertEquals(28, blockstates.size(), "Expected 28 blockstate files across main + generated resources");

        Set<String> blockModels =
                collectJsonByName("assets/mycelialmind/models/block").keySet();
        assertEquals(37, blockModels.size(), "Expected 37 static block model files in models/block");

        for (Map.Entry<String, Path> entry : blockstates.entrySet()) {
            JsonElement parsed = parseJson(entry.getValue());
            List<String> referencedModels = new ArrayList<>();
            collectModelStrings(parsed, referencedModels);
            assertFalse(referencedModels.isEmpty(), "Blockstate has no model references: " + entry.getKey());
            for (String modelRef : referencedModels) {
                assertTrue(
                        modelRef.startsWith("mycelialmind:block/"),
                        "Unexpected model namespace in blockstate " + entry.getKey() + ": " + modelRef);
                String modelId = modelRef.substring("mycelialmind:block/".length());
                assertTrue(
                        blockModels.contains(modelId),
                        "Blockstate " + entry.getKey() + " references missing block model: " + modelRef);
            }
        }
    }

    @Test
    void allAdvancementsHaveValidParentsAndBilingualLangKeys() throws Exception {
        Map<String, Path> advancements = collectJsonByName("data/mycelialmind/advancement");
        assertEquals(35, advancements.size(), "Expected 35 progression advancements across main + generated resources");

        JsonObject enLang = parseJson(MAIN_RESOURCES.resolve("assets/mycelialmind/lang/en_us.json"))
                .getAsJsonObject();
        JsonObject esLang = parseJson(MAIN_RESOURCES.resolve("assets/mycelialmind/lang/es_es.json"))
                .getAsJsonObject();

        for (Map.Entry<String, Path> entry : advancements.entrySet()) {
            JsonObject adv = parseJson(entry.getValue()).getAsJsonObject();
            if (adv.has("parent")) {
                String parent = adv.get("parent").getAsString();
                assertTrue(
                        parent.startsWith("mycelialmind:"),
                        "Advancement " + entry.getKey() + " has non-mod parent: " + parent);
                String parentId = parent.substring("mycelialmind:".length());
                assertTrue(
                        advancements.containsKey(parentId),
                        "Advancement " + entry.getKey() + " references missing parent: " + parent);
            }
            JsonObject display = adv.getAsJsonObject("display");
            assertNotNull(display, "Missing display object on advancement " + entry.getKey());
            for (String field : List.of("title", "description")) {
                String key = display.getAsJsonObject(field).get("translate").getAsString();
                assertTrue(enLang.has(key), "Missing en_us translation key " + key + " for " + entry.getKey());
                assertTrue(esLang.has(key), "Missing es_es translation key " + key + " for " + entry.getKey());
            }
            JsonObject criteria = adv.getAsJsonObject("criteria");
            assertNotNull(criteria, "Missing criteria object on advancement " + entry.getKey());
            assertFalse(criteria.isEmpty(), "Empty criteria object on advancement " + entry.getKey());
        }
    }

    @Test
    void pythonStudioOwnedAssetsStayExclusiveToMainResources() throws Exception {
        Path mainModAssets = MAIN_RESOURCES.resolve("assets/mycelialmind");
        Path genModAssets = GENERATED_RESOURCES.resolve("assets/mycelialmind");

        assertTrue(Files.isRegularFile(mainModAssets.resolve("sounds.json")));
        assertTrue(Files.isRegularFile(mainModAssets.resolve("lang/en_us.json")));
        assertTrue(Files.isRegularFile(mainModAssets.resolve("lang/es_es.json")));
        assertFalse(Files.exists(genModAssets.resolve("sounds.json")), "sounds.json must stay owned by sound_studio");
        assertFalse(Files.exists(genModAssets.resolve("lang")), "lang must stay owned by Python studios");
        assertFalse(Files.exists(genModAssets.resolve("particles")), "particles must stay owned by particle_studio");

        long particleJsonCount;
        try (Stream<Path> stream = Files.list(mainModAssets.resolve("particles"))) {
            particleJsonCount = stream.filter(p -> p.getFileName().toString().endsWith(".json"))
                    .count();
        }
        assertTrue(particleJsonCount >= 34, "Expected >= 34 particle descriptors in main resources");

        assertTrue(
                Files.isRegularFile(GENERATED_RESOURCES.resolve("assets/minecraft/atlases/blocks.json")),
                "Expected generated blocks atlas under src/generated/resources");
        assertFalse(
                Files.exists(MAIN_RESOURCES.resolve("assets/minecraft/atlases/blocks.json")),
                "Duplicate static blocks.json atlas found under src/main/resources");
    }

    @Test
    void allRegisteredBlocksHaveBlockstatesAndExpectedLootTables() throws Exception {
        Set<String> registeredBlocks = extractMatches(REGISTRY_ROOT.resolve("ModBlocks.java"), REGISTER_BLOCK_PATTERN);
        assertEquals(28, registeredBlocks.size(), "Expected 28 registered blocks in ModBlocks.java");

        Set<String> blockstates =
                collectJsonByName("assets/mycelialmind/blockstates").keySet();
        Set<String> missingBlockstates = new TreeSet<>(registeredBlocks);
        missingBlockstates.removeAll(blockstates);
        assertTrue(missingBlockstates.isEmpty(), "Registered blocks missing blockstate JSON: " + missingBlockstates);

        Set<String> blockLootTables =
                collectJsonByName("data/mycelialmind/loot_table/blocks").keySet();
        Set<String> expectedLootBlocks = new TreeSet<>(registeredBlocks);
        expectedLootBlocks.removeAll(BLOCKS_WITHOUT_LOOT_TABLE);

        Set<String> missingLoot = new TreeSet<>(expectedLootBlocks);
        missingLoot.removeAll(blockLootTables);
        assertTrue(missingLoot.isEmpty(), "Blocks missing loot table JSON: " + missingLoot);
        assertTrue(
                Collections.disjoint(BLOCKS_WITHOUT_LOOT_TABLE, blockLootTables),
                "Blocks intentionally without loot tables unexpectedly have loot JSONs");
    }

    @Test
    void allRegisteredItemsAndBlockItemsHaveItemModels() throws Exception {
        Set<String> registeredItems = new TreeSet<>();
        registeredItems.addAll(extractMatches(REGISTRY_ROOT.resolve("ModBlocks.java"), REGISTER_BLOCK_PATTERN));
        registeredItems.addAll(extractMatches(REGISTRY_ROOT.resolve("ModItems.java"), REGISTER_ITEM_PATTERN));
        assertEquals(97, registeredItems.size(), "Expected 97 unique registered item + block-item IDs");

        Set<String> itemModels =
                collectJsonByName("assets/mycelialmind/models/item").keySet();
        Set<String> missingModels = new TreeSet<>(registeredItems);
        missingModels.removeAll(itemModels);
        assertTrue(missingModels.isEmpty(), "Registered items missing item model JSON: " + missingModels);

        Set<String> extraModels = new TreeSet<>(itemModels);
        extraModels.removeAll(registeredItems);
        assertTrue(extraModels.isEmpty(), "Orphan item model JSONs with no registered item: " + extraModels);
    }

    @Test
    void allGeneratedDataJsonFilesParseCleanly() throws Exception {
        Path genModData = GENERATED_RESOURCES.resolve("data/mycelialmind");
        List<String> categories = List.of(
                "recipe",
                "loot_table",
                "worldgen",
                "dimension",
                "dimension_type",
                "damage_type",
                "enchantment",
                "neoforge");
        int parsedFiles = 0;

        for (String category : categories) {
            Path categoryDir = genModData.resolve(category);
            assertTrue(Files.isDirectory(categoryDir), "Missing generated category directory: " + category);
            List<Path> jsonFiles;
            try (Stream<Path> walk = Files.walk(categoryDir)) {
                jsonFiles = walk.filter(Files::isRegularFile)
                        .filter(p -> p.getFileName().toString().endsWith(".json"))
                        .toList();
            }
            assertFalse(jsonFiles.isEmpty(), "Empty generated category directory: " + category);
            for (Path file : jsonFiles) {
                JsonElement parsed = parseJson(file);
                assertTrue(
                        parsed.isJsonObject() && !parsed.getAsJsonObject().isEmpty(),
                        "Generated JSON must be a non-empty JSON object: " + genModData.relativize(file));
                parsedFiles++;
            }
        }

        assertEquals(
                177,
                parsedFiles,
                "Expected 177 generated JSON files across recipes/loot/worldgen/dimension/damage_type/enchantment/neoforge");

        Path synapticRecipesDir = genModData.resolve("recipe/synaptic_synthesis");
        assertTrue(Files.isDirectory(synapticRecipesDir), "Missing generated recipe/synaptic_synthesis directory");
        List<Path> synapticFiles;
        try (Stream<Path> walk = Files.list(synapticRecipesDir)) {
            synapticFiles = walk.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().endsWith(".json"))
                    .toList();
        }
        assertEquals(15, synapticFiles.size(), "Expected 15 generated synaptic_synthesis recipes");
        for (Path synapticFile : synapticFiles) {
            JsonObject obj = parseJson(synapticFile).getAsJsonObject();
            assertEquals(
                    "mycelialmind:synaptic_synthesis",
                    obj.get("type").getAsString(),
                    "Unexpected recipe type in " + synapticFile.getFileName());
        }

        for (String customDataMap : List.of(
                "data_maps/damage_type/damage_stimulus.json",
                "data_maps/item/symbiotic_nutrient.json",
                "data_maps/item/pylon_fuel.json",
                "data_maps/item/turret_ammo.json",
                "data_maps/block/outbreak_substrate.json")) {
            Path path = genModData.resolve(customDataMap);
            assertTrue(Files.isRegularFile(path), "Missing custom DataMap JSON: " + customDataMap);
            JsonElement parsed = parseJson(path);
            assertTrue(
                    parsed.isJsonObject() && parsed.getAsJsonObject().has("values"),
                    "Custom DataMap JSON must have 'values' object: " + customDataMap);
        }
    }

    @Test
    void generatedDataMapsAndBlockTagsMatchRegistry() throws Exception {
        String dataMapsSource = Files.readString(REGISTRY_ROOT.resolve("ModDataMaps.java"), StandardCharsets.UTF_8);
        Matcher matcher = Pattern.compile("DataMapType\\.builder\\([^;]*?\"([a-z0-9_]+)\"", Pattern.DOTALL)
                .matcher(dataMapsSource);
        Set<String> registeredDataMaps = new TreeSet<>();
        while (matcher.find()) {
            registeredDataMaps.add(matcher.group(1));
        }
        assertEquals(5, registeredDataMaps.size(), "Expected 5 registered custom DataMaps in ModDataMaps.java");

        Path dataMapsDir = GENERATED_RESOURCES.resolve("data/mycelialmind/data_maps");
        Set<String> generatedDataMapIds = new TreeSet<>();
        try (Stream<Path> walk = Files.walk(dataMapsDir)) {
            for (Path file : walk.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().endsWith(".json"))
                    .toList()) {
                String name = file.getFileName().toString();
                generatedDataMapIds.add(name.substring(0, name.length() - ".json".length()));
                JsonObject obj = parseJson(file).getAsJsonObject();
                assertTrue(
                        obj.has("values") && !obj.getAsJsonObject("values").isEmpty(),
                        "Generated DataMap JSON must have non-empty 'values': " + name);
            }
        }
        assertEquals(
                registeredDataMaps,
                generatedDataMapIds,
                "Generated custom DataMap JSONs must match ModDataMaps.java 1:1");

        Path blockTagsDir = GENERATED_RESOURCES.resolve("data/mycelialmind/tags/block");
        for (String tagFile : List.of("outbreak_replaceable_substrates.json", "hive_protected_blocks.json")) {
            Path tagPath = blockTagsDir.resolve(tagFile);
            assertTrue(Files.isRegularFile(tagPath), "Missing generated custom block tag: " + tagFile);
            JsonObject tagObj = parseJson(tagPath).getAsJsonObject();
            assertTrue(
                    tagObj.has("values") && !tagObj.getAsJsonArray("values").isEmpty(),
                    "Generated block tag must have non-empty 'values': " + tagFile);
        }

        Path cacheDir = GENERATED_RESOURCES.resolve(".cache");
        assertTrue(Files.isDirectory(cacheDir), "Expected DataGen .cache directory under src/generated/resources");
        long cacheCount;
        try (Stream<Path> stream = Files.list(cacheDir)) {
            cacheCount = stream.filter(Files::isRegularFile).count();
        }
        assertTrue(cacheCount >= 1, "Expected at least one DataGen cache manifest in src/generated/resources/.cache");
    }

    private static Set<String> extractMatches(Path sourceFile, Pattern pattern) throws IOException {
        String key = sourceFile.toString() + "::" + pattern.pattern();
        Set<String> cached = REGISTRY_ID_CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        String content = Files.readString(sourceFile, StandardCharsets.UTF_8);
        Matcher matcher = pattern.matcher(content);
        Set<String> matches = new TreeSet<>();
        while (matcher.find()) {
            matches.add(matcher.group(1));
        }
        Set<String> unmodifiable = Collections.unmodifiableSet(matches);
        REGISTRY_ID_CACHE.put(key, unmodifiable);
        return unmodifiable;
    }

    private static Path resolveRepoRoot() {
        return TestRepoPaths.resolveRepoRoot();
    }

    private static void collectRelativeFiles(Path root, String subDir, Set<String> out) throws IOException {
        Path start = root.resolve(subDir);
        if (!Files.isDirectory(start)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(start)) {
            walk.filter(Files::isRegularFile)
                    .forEach(p -> out.add(root.relativize(p).toString().replace('\\', '/')));
        }
    }

    private static Map<String, Path> collectJsonByName(String relDir) throws IOException {
        Map<String, Path> cached = JSON_DIR_CACHE.get(relDir);
        if (cached != null) {
            return cached;
        }
        Map<String, Path> result = new HashMap<>();
        for (Path base : List.of(MAIN_RESOURCES, GENERATED_RESOURCES)) {
            Path dir = base.resolve(relDir);
            if (!Files.isDirectory(dir)) {
                continue;
            }
            try (Stream<Path> files = Files.list(dir)) {
                files.filter(Files::isRegularFile)
                        .filter(p -> p.getFileName().toString().endsWith(".json"))
                        .forEach(p -> {
                            String name = p.getFileName().toString();
                            result.put(name.substring(0, name.length() - ".json".length()), p);
                        });
            }
        }
        Map<String, Path> unmodifiable = Collections.unmodifiableMap(result);
        JSON_DIR_CACHE.put(relDir, unmodifiable);
        return unmodifiable;
    }

    private static JsonElement parseJson(Path path) throws IOException {
        JsonElement cached = PARSED_JSON_CACHE.get(path);
        if (cached != null) {
            return cached;
        }
        JsonElement parsed = JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8));
        PARSED_JSON_CACHE.put(path, parsed);
        return parsed;
    }

    private static void collectModelStrings(JsonElement element, List<String> out) {
        if (element.isJsonObject()) {
            JsonObject obj = element.getAsJsonObject();
            if (obj.has("model") && obj.get("model").isJsonPrimitive()) {
                out.add(obj.get("model").getAsString());
            }
            for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
                if (!"model".equals(entry.getKey())) {
                    collectModelStrings(entry.getValue(), out);
                }
            }
        } else if (element.isJsonArray()) {
            for (JsonElement child : element.getAsJsonArray()) {
                collectModelStrings(child, out);
            }
        }
    }
}
