package com.sack.rpgroll.mobs.encounter;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AltarShapeTest {

    private static final EncounterDefinition FOREST = EncounterParserTest.parse(EncounterParserTest.MINIMAL
            + "biomes: [FOREST]\n");
    private static final EncounterDefinition TAIGA = EncounterParserTest.parse(EncounterParserTest.MINIMAL
            .replace("id: guardian", "id: taiga") + "biomes: [TAIGA]\n");

    static Block block(Material type) {
        Block block = mock(Block.class);
        when(block.getType()).thenReturn(type);
        return block;
    }

    static Block altar(Material center, Material corner, Material lastCorner) {
        Block block = block(center);
        Block air = block(Material.AIR);
        Block side = block(corner);
        Block last = block(lastCorner);
        when(block.getRelative(anyInt(), anyInt(), anyInt())).thenReturn(air);
        when(block.getRelative(1, 0, 1)).thenReturn(side);
        when(block.getRelative(1, 0, -1)).thenReturn(side);
        when(block.getRelative(-1, 0, 1)).thenReturn(side);
        when(block.getRelative(-1, 0, -1)).thenReturn(last);
        return block;
    }

    @Test
    void needsTheFourCorners() {
        assertEquals(Optional.of(FOREST), AltarShape.find(List.of(FOREST),
                altar(Material.MOSSY_COBBLESTONE, Material.OAK_LOG, Material.OAK_LOG), "plains"));
        assertEquals(Optional.empty(), AltarShape.find(List.of(FOREST),
                altar(Material.MOSSY_COBBLESTONE, Material.OAK_LOG, Material.AIR), "forest"));
        assertEquals(Optional.empty(), AltarShape.find(List.of(FOREST),
                altar(Material.STONE, Material.OAK_LOG, Material.OAK_LOG), "forest"));
    }

    @Test
    void theOneOfThisBiomeWins() {
        Block altar = altar(Material.MOSSY_COBBLESTONE, Material.OAK_LOG, Material.OAK_LOG);
        assertEquals("taiga", AltarShape.find(List.of(FOREST, TAIGA), altar, "taiga").orElseThrow().id());
        assertEquals("guardian", AltarShape.find(List.of(FOREST, TAIGA), altar, "desert").orElseThrow().id());
    }

}
