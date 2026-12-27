package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.ChunkKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.sack.rpgroll.utilities.pipe.PipeFixture.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ChestArmsTest {
    private final ChunkIndex index = new ChunkIndex();
    private final List<BlockPos> drawn = new ArrayList<>();
    private int forgotten;
    private Block chest;
    private final ChestArms arms = new ChestArms(index, drawn::add, () -> forgotten++, b -> b == chest);

    private static Block block(int x) {
        World w = mock(World.class);
        when(w.getName()).thenReturn("w");
        Block b = mock(Block.class);
        when(b.getWorld()).thenReturn(w);
        when(b.getX()).thenReturn(x);
        return b;
    }

    @Test void aChestThatComesOrGoes() {
        chest = block(3);
        arms.changed(block(9));
        assertEquals(List.of(), drawn);
        arms.changed(chest);
        assertEquals(List.of(at(3, 0, 0)), drawn);
        assertEquals(1, forgotten);
    }

    /** Las del borde de los chunks de al lado: el cofre que tocan acaba de cargar. */
    @Test void theOnesAtTheEdgeOfAChunkThatLoads() {
        index.put(device(PIPE, 15, 0, 5));
        index.put(device(PIPE, 14, 0, 5));
        index.put(device(FLUIDS, 15, 0, 6));
        index.put(device(PIPE, 32, 0, 5));
        index.put(device(PIPE, 20, 0, -1));
        index.put(device(PIPE, 20, 0, 16));
        index.put(device(PIPE, 20, 0, 5));                 // dentro: ya se dibuja al activarse
        arms.loaded(new ChunkKey("w", 1, 0));
        assertEquals(java.util.Set.of(at(15, 0, 5), at(32, 0, 5), at(20, 0, -1), at(20, 0, 16)), java.util.Set.copyOf(drawn));
        assertEquals(4, drawn.size());
        assertEquals(1, forgotten);
        arms.loaded(new ChunkKey("w", 50, 50));
        assertEquals(1, forgotten);
    }
}
