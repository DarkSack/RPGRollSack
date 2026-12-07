package com.sack.rpgroll.dungeons.natural.datapack;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sack.rpgroll.dungeons.natural.NaturalDefinition;
import com.sack.rpgroll.dungeons.natural.NaturalDefinition.Placement;
import com.sack.rpgroll.dungeons.natural.NaturalDefinition.PlacementType;
import com.sack.rpgroll.dungeons.natural.NaturalDefinition.Terrain;
import com.sack.rpgroll.dungeons.natural.Naturals;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.SortedMap;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class DatapackContentTest {

    private static final byte[] NBT = { 1, 2, 3 };

    private static JsonObject json(SortedMap<String, byte[]> files, String path) {
        return JsonParser.parseString(new String(files.get(path), StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static final String STRUCTURE = "data/rpgroll_dungeons/worldgen/structure/forgotten_crypt.json";
    private static final String SET = "data/rpgroll_dungeons/worldgen/structure_set/forgotten_crypt.json";
    private static final String POOL = "data/rpgroll_dungeons/worldgen/template_pool/forgotten_crypt/start.json";
    private static final String TAG = "data/rpgroll_dungeons/tags/worldgen/biome/has_structure/forgotten_crypt.json";
    private static final String NBT_PATH = "data/rpgroll_dungeons/structure/forgotten_crypt.nbt";

    @Test
    void fivePathsPerNatural() {
        assertEquals(List.of(NBT_PATH, TAG, STRUCTURE, SET, POOL),
                List.copyOf(DatapackContent.filesFor(Naturals.crypt(), true, NBT).keySet()));
        assertEquals(TAG, DatapackContent.biomeTagPath("forgotten_crypt"));
        assertEquals(List.of(NBT_PATH, TAG, STRUCTURE, SET, POOL), DatapackContent.pathsFor("forgotten_crypt"));
    }

    @Test
    void surfaceStructureJson() {
        JsonObject s = json(DatapackContent.filesFor(Naturals.crypt(), true, NBT), STRUCTURE);

        assertEquals("minecraft:jigsaw", s.get("type").getAsString());
        assertEquals("#rpgroll_dungeons:has_structure/forgotten_crypt", s.get("biomes").getAsString());
        assertEquals("surface_structures", s.get("step").getAsString());
        assertEquals(new JsonObject(), s.get("spawn_overrides"));
        assertEquals("bury", s.get("terrain_adaptation").getAsString());
        assertEquals("rpgroll_dungeons:forgotten_crypt/start", s.get("start_pool").getAsString());
        assertEquals(1, s.get("size").getAsInt());
        assertEquals(-6, s.getAsJsonObject("start_height").get("absolute").getAsInt());
        assertEquals("WORLD_SURFACE_WG", s.get("project_start_to_heightmap").getAsString());
        assertEquals(80, s.get("max_distance_from_center").getAsInt());
        assertFalse(s.get("use_expansion_hack").getAsBoolean());
    }

    @Test
    void fixedHeightStructureJson() {
        NaturalDefinition n = Naturals.withPlacement(Naturals.crypt(),
                new Placement(PlacementType.FIXED_HEIGHT, 0, 30, 90), Terrain.BURY);
        JsonObject s = json(DatapackContent.filesFor(n, true, NBT), STRUCTURE);

        assertEquals("underground_structures", s.get("step").getAsString());
        JsonObject height = s.getAsJsonObject("start_height");
        assertEquals("minecraft:uniform", height.get("type").getAsString());
        assertEquals(30, height.getAsJsonObject("min_inclusive").get("absolute").getAsInt());
        assertEquals(90, height.getAsJsonObject("max_inclusive").get("absolute").getAsInt());
        assertFalse(s.has("project_start_to_heightmap"));
    }

    @Test
    void structureSetWithAvoid() {
        JsonObject set = json(DatapackContent.filesFor(Naturals.crypt(), true, NBT), SET);

        JsonArray structures = set.getAsJsonArray("structures");
        assertEquals(1, structures.size());
        assertEquals("rpgroll_dungeons:forgotten_crypt", structures.get(0).getAsJsonObject().get("structure").getAsString());
        assertEquals(1, structures.get(0).getAsJsonObject().get("weight").getAsInt());
        JsonObject placement = set.getAsJsonObject("placement");
        assertEquals("minecraft:random_spread", placement.get("type").getAsString());
        assertEquals(40, placement.get("spacing").getAsInt());
        assertEquals(16, placement.get("separation").getAsInt());
        assertEquals(123, placement.get("salt").getAsInt());
        JsonObject zone = placement.getAsJsonObject("exclusion_zone");
        assertEquals("minecraft:villages", zone.get("other_set").getAsString());
        assertEquals(6, zone.get("chunk_count").getAsInt());
    }

    @Test
    void structureSetWithoutAvoid() {
        NaturalDefinition n = Naturals.withoutAvoid(Naturals.crypt());

        assertFalse(json(DatapackContent.filesFor(n, true, NBT), SET).getAsJsonObject("placement").has("exclusion_zone"));
    }

    @Test
    void biomeEntriesAreOptional() {
        JsonArray values = json(DatapackContent.filesFor(Naturals.crypt(), true, NBT), TAG).getAsJsonArray("values");

        assertEquals(4, values.size());
        assertEquals("#minecraft:is_forest", values.get(0).getAsJsonObject().get("id").getAsString());
        for (int i = 0; i < values.size(); i++) {
            assertFalse(values.get(i).getAsJsonObject().get("required").getAsBoolean());
        }
    }

    @Test
    void inactiveHasEmptyBiomeTag() {
        assertEquals(0, json(DatapackContent.filesFor(Naturals.crypt(), false, NBT), TAG).getAsJsonArray("values").size());
        assertArrayEquals(DatapackContent.biomeTag(List.of()),
                DatapackContent.filesFor(Naturals.crypt(), false, NBT).get(TAG));
    }

    @Test
    void poolPointsAtTemplate() {
        JsonObject pool = json(DatapackContent.filesFor(Naturals.crypt(), true, NBT), POOL);

        assertEquals("minecraft:empty", pool.get("fallback").getAsString());
        JsonArray elements = pool.getAsJsonArray("elements");
        assertEquals(1, elements.size());
        assertEquals(1, elements.get(0).getAsJsonObject().get("weight").getAsInt());
        JsonObject element = elements.get(0).getAsJsonObject().getAsJsonObject("element");
        assertEquals("minecraft:single_pool_element", element.get("element_type").getAsString());
        assertEquals("rpgroll_dungeons:forgotten_crypt", element.get("location").getAsString());
        assertEquals("rigid", element.get("projection").getAsString());
        assertEquals(0, element.getAsJsonObject("processors").getAsJsonArray("processors").size());
    }

    @Test
    void templateBytesCopiedAsIs() {
        assertArrayEquals(NBT, DatapackContent.filesFor(Naturals.crypt(), true, NBT).get(NBT_PATH));
    }

    @Test
    void packMcmetaDeclaresTestedRange() {
        JsonObject pack = JsonParser.parseString(DatapackContent.PACK_MCMETA).getAsJsonObject().getAsJsonObject("pack");

        assertEquals("[101,0]", pack.get("min_format").toString());
        assertEquals("[121,0]", pack.get("max_format").toString());
    }
}
