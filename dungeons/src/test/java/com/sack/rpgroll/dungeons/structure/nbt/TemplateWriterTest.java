package com.sack.rpgroll.dungeons.structure.nbt;

import com.sack.rpgroll.dungeons.structure.StructureDefinition;
import com.sack.rpgroll.dungeons.structure.StructureSourceType;

import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TemplateWriterTest {

    private static StructureDefinition custom(Map<Character, String> extra, List<List<String>> layers) {
        Map<Character, String> palette = new LinkedHashMap<>();
        palette.put('.', "minecraft:air");
        palette.put(' ', "minecraft:air");
        palette.putAll(extra);
        int depth = layers.get(0).size();
        int width = layers.get(0).get(0).length();
        return new StructureDefinition("t", "t", "", Material.STONE, StructureSourceType.CUSTOM,
                width, layers.size(), depth, 1, 0, 1, palette, layers);
    }

    /** El cubo hueco 3×3×3 de structures/_reference_full.yml. */
    private static StructureDefinition cube() {
        return custom(Map.of('#', "minecraft:stone_bricks", 'G', "minecraft:glowstone"), List.of(
                List.of("###", "###", "###"),
                List.of("###", "#.#", "###"),
                List.of("###", "#G#", "###")));
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> list(Map<String, Object> root, String key) {
        return (List<Map<String, Object>>) root.get(key);
    }

    @Test
    void sizeMatchesLayers() throws Exception {
        Map<String, Object> root = NbtTestReader.read(TemplateWriter.fromCustom(cube()));

        assertEquals(List.of(3, 3, 3), root.get("size"));
        assertEquals(27, list(root, "blocks").size());
        assertEquals(List.of(), root.get("entities"));
    }

    @Test
    void dotWritesAirSpaceWritesNothing() throws Exception {
        StructureDefinition def = custom(Map.of('#', "minecraft:stone"), List.of(List.of("#. ")));
        Map<String, Object> root = NbtTestReader.read(TemplateWriter.fromCustom(def));

        List<Map<String, Object>> palette = list(root, "palette");
        List<Map<String, Object>> blocks = list(root, "blocks");
        assertEquals(2, blocks.size());
        Map<String, Object> second = blocks.get(1);
        assertEquals(List.of(1, 0, 0), second.get("pos"));
        assertEquals("minecraft:air", palette.get((Integer) second.get("state")).get("Name"));
    }

    @Test
    void blockStateSplitsNameAndProperties() throws Exception {
        StructureDefinition def = custom(Map.of('S', "minecraft:stone_brick_stairs[facing=north,half=bottom]"),
                List.of(List.of("S")));
        Map<String, Object> entry = list(NbtTestReader.read(TemplateWriter.fromCustom(def)), "palette").get(0);

        assertEquals("minecraft:stone_brick_stairs", entry.get("Name"));
        assertEquals(Map.of("facing", "north", "half", "bottom"), entry.get("Properties"));
    }

    @Test
    void paletteHasNoDuplicates() throws Exception {
        Map<String, Object> root = NbtTestReader.read(TemplateWriter.fromCustom(cube()));

        List<Object> names = list(root, "palette").stream().map(entry -> entry.get("Name")).toList();
        assertEquals(List.of("minecraft:stone_bricks", "minecraft:air", "minecraft:glowstone"), names);
    }

    @Test
    void positionsIgnoreAnchor() throws Exception {
        Map<String, Object> root = NbtTestReader.read(TemplateWriter.fromCustom(cube()));

        assertEquals(List.of(0, 0, 0), list(root, "blocks").get(0).get("pos"));
        assertEquals(List.of(1, 2, 1), list(root, "blocks").stream()
                .filter(block -> ((Integer) block.get("state")) == 2).findFirst().orElseThrow().get("pos"));
    }

    @Test
    void writesTheVersionOfItsFormatSoNewerServersConvertIt() throws Exception {
        // Name/Properties es el formato de 26.1 (4790); 26.3 usa id/properties y solo convierte si la versión es vieja.
        assertEquals(4790, NbtTestReader.read(TemplateWriter.fromCustom(cube())).get("DataVersion"));
    }
}
