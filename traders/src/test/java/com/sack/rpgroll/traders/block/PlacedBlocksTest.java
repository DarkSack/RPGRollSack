package com.sack.rpgroll.traders.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.traders.fakes.FakeChunks;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

class PlacedBlocksTest {

    final FakeChunks chunks = new FakeChunks();
    final PlacedBlocks placed = new PlacedBlocks();
    final Block board = chunks.block(3, 64, -5, Material.LECTERN);
    final Block camp = chunks.block(4, 64, -5, Material.CAMPFIRE);

    @Test
    void twoInTheSameChunk() {
        placed.put(board, "tablero");
        placed.put(camp, "campamento");
        assertEquals(Map.of("0,-1", List.of("tablero@3,64,-5:LECTERN", "campamento@4,64,-5:CAMPFIRE")), chunks.stored);
        assertEquals(Optional.of("tablero"), placed.at(board));
        assertEquals(Optional.of("campamento"), placed.at(camp));
        assertEquals(Optional.empty(), placed.at(chunks.block(3, 65, -5, Material.LECTERN)));
        assertEquals(Optional.of("tablero"), placed.remove(board));
        assertEquals(Optional.empty(), placed.at(board));
        assertEquals(Optional.of("campamento"), placed.at(camp));
        placed.remove(camp);
        assertEquals(Map.of(), chunks.stored);
    }

    @Test
    void puttingAnotherInTheSamePlaceReplacesIt() {
        placed.put(board, "viejo");
        placed.put(board, "nuevo");
        assertEquals(List.of("nuevo@3,64,-5:LECTERN"), chunks.stored.get("0,-1"));
    }

    /** Quitado con WorldEdit o /setblock y luego otro bloque en el hueco: ese no es el tablero. */
    @Test
    void anotherBlockThereIsNotIt() {
        placed.put(board, "tablero");
        when(board.getType()).thenReturn(Material.STONE);
        assertEquals(Optional.empty(), placed.at(board));
        when(board.getType()).thenReturn(Material.LECTERN);
        assertEquals(Optional.empty(), placed.at(board));
        assertEquals(Map.of(), chunks.stored);
    }

    @Test
    void whatIsNotUnderstoodIsIgnored() {
        chunks.stored.put("0,-1", List.of("", "nada", "a@b:c", "x@1,2:STONE", "tablero@3,64,-5:LECTERN"));
        assertEquals(Optional.of("tablero"), placed.at(board));
        assertTrue(near(0, (id, b) -> id.equals("tablero")));
    }

    boolean near(int dx, java.util.function.BiPredicate<String, Block> test) {
        return placed.any(new Location(chunks.world, 3.5 + dx, 64, -4.5), 48, test);
    }

    @Test
    void searchesAroundWithoutLoadingChunks() {
        placed.put(board, "tablero");
        assertTrue(near(0, (id, b) -> b == board));
        assertTrue(near(47, (id, b) -> b == board));
        assertFalse(near(49, (id, b) -> true));
        assertFalse(near(0, (id, b) -> false));
        when(board.getType()).thenReturn(Material.AIR);
        assertFalse(near(0, (id, b) -> true));
        when(board.getType()).thenReturn(Material.LECTERN);
        chunks.unloaded.add("0,-1");
        assertFalse(near(0, (id, b) -> true));
        verify(chunks.world, never()).loadChunk(anyInt(), anyInt());
    }
}
