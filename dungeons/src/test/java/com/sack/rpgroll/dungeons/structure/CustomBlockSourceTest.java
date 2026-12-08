package com.sack.rpgroll.dungeons.structure;

import com.sack.rpgroll.common.structure.SourceBlock;

import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.structure.Mirror;
import org.bukkit.block.structure.StructureRotation;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class CustomBlockSourceTest {

    private final Map<String, BlockData> parsed = new HashMap<>();

    private BlockData parse(String state) {
        return parsed.computeIfAbsent(state, s -> mock(BlockData.class));
    }

    private static StructureDefinition layout() {
        return new StructureDefinition("t", "t", "", Material.STONE, StructureSourceType.CUSTOM, 3, 1, 2, 1, 0, 1,
                Map.of('A', "minecraft:a", 'B', "minecraft:b", 'C', "minecraft:c", '.', "minecraft:air"),
                List.of(List.of("AB.", "C..")));
    }

    /** Dónde caía cada bloque con el pegado de un solo tick, relativo al punto de pegado. */
    private int[] placed(CustomBlockSource src, String state) {
        SourceBlock b = src.blocks().stream().filter(each -> each.data() == parsed.get(state)).findFirst()
                .orElseThrow();
        return new int[] { b.x() + src.offsetX(), b.y() + src.offsetY(), b.z() + src.offsetZ() };
    }

    @Test
    void rotationMatchesOldTransform() {
        CustomBlockSource src = CustomBlockSource.of(layout(), StructureRotation.CLOCKWISE_90, Mirror.FRONT_BACK,
                this::parse);

        assertEquals(List.of(-1, 0, -1), List.of(placed(src, "minecraft:a")[0], placed(src, "minecraft:a")[1],
                placed(src, "minecraft:a")[2]));
        assertEquals(-1, placed(src, "minecraft:b")[0]);
        assertEquals(0, placed(src, "minecraft:b")[2]);
        assertEquals(0, placed(src, "minecraft:c")[0]);
        assertEquals(-1, placed(src, "minecraft:c")[2]);
        assertEquals(2, src.width());
        assertEquals(1, src.height());
        assertEquals(3, src.length());
        assertTrue(src.blocks().stream().allMatch(b -> b.x() >= 0 && b.z() >= 0 && b.x() < 2 && b.z() < 3));
    }

    @Test
    void airCellsAreWrittenLikeBefore() {
        CustomBlockSource src = CustomBlockSource.of(layout(), StructureRotation.NONE, Mirror.NONE, this::parse);

        assertEquals(6, src.blocks().size());
        assertEquals(3, src.blocks().stream().filter(b -> b.data() == parsed.get("minecraft:air")).count());
        assertEquals(-1, src.offsetX());
        assertEquals(-1, src.offsetZ());
    }

    @Test
    void anUnknownCharacterIsSkipped() {
        StructureDefinition def = new StructureDefinition("t", "t", "", Material.STONE, StructureSourceType.CUSTOM,
                2, 1, 1, 0, 0, 0, Map.of('A', "minecraft:a"), List.of(List.of("AZ")));

        assertEquals(1, CustomBlockSource.of(def, StructureRotation.NONE, Mirror.NONE, this::parse).blocks().size());
    }
}
