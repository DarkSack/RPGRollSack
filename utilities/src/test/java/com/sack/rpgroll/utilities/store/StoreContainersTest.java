package com.sack.rpgroll.utilities.store;

import com.sack.rpgroll.common.block.ItemContainer;
import com.sack.rpgroll.common.block.ItemContainerEvent;
import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class StoreContainersTest extends StoreFixture {
    private final ChunkIndex index = new ChunkIndex();
    private final List<String> events = new ArrayList<>();
    private boolean allowed = true;
    private final StoreContainers stores = new StoreContainers(index, (p, d) -> allowed, (ItemContainerEvent e) ->
            events.add(e.change() + " " + e.container().amount(0) + " " + index.at(new com.sack.rpgroll.utilities.device.BlockPos("w", 0, 64, 0)).isPresent()));
    private final Device d = drawer(single());
    private final Block block = mock(Block.class);
    private final World world = mock(World.class);
    private MockedStatic<Bukkit> bukkit;

    @BeforeEach void put() {
        when(world.getName()).thenReturn("w");
        when(world.getBlockAt(0, 64, 0)).thenReturn(block);
        when(block.getWorld()).thenReturn(world);
        when(block.getY()).thenReturn(64);
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(() -> Bukkit.getWorld("w")).thenReturn(world);
        d.bins.add(0, of("STONE", 1), 100, false);
        index.put(d);
    }

    @AfterEach void close() { bukkit.close(); }

    @Test void whatGoesInAndOutIsNotedToBeSaved() {
        ItemContainer c = stores.at(block).orElseThrow();
        assertSame(block, c.anchor());
        assertEquals(List.of(block), c.cells());
        assertNull(c.data());
        assertEquals(10, c.insert(of("STONE", 10), true));
        assertTrue(touched.isEmpty());
        assertEquals(10, c.insert(of("STONE", 10), false));
        assertEquals(30, c.take(0, 30));
        assertEquals(List.of(d, d), touched);
        assertEquals(80, c.amount(0));
        assertEquals("STONE", stacks.kind(c.item(0)));
    }

    @Test void oneBeingBrokenOrPlacedDoesNotAnswer() {
        ItemContainer before = stores.at(block).orElseThrow();
        d.busy = true;
        assertTrue(stores.at(block).isEmpty());
        assertEquals(0, before.take(0, 5));
        assertEquals(0, before.insert(of("STONE", 5), false));
        d.busy = false;
        d.state = DeviceState.PENDING;
        assertTrue(stores.at(block).isEmpty());
    }

    @Test void whoMayUseItIsAskedToTheDevice() {
        assertTrue(stores.at(block).orElseThrow().may(player));
        allowed = false;
        assertFalse(stores.at(block).orElseThrow().may(player));
    }

    @Test void itSaysWhenItComesAndGoes() {
        stores.arrived(d);
        stores.arrived(d);
        Chunk chunk = mock(Chunk.class);
        when(chunk.getWorld()).thenReturn(world);
        stores.onUnload(new ChunkUnloadEvent(chunk));
        index.remove(d.id);
        stores.left(d); // ya se avisó
        index.put(d);
        stores.arrived(d);
        d.busy = true;
        stores.left(d);
        assertEquals(List.of("APPEARED 100 true", "UNLOADED 100 true", "APPEARED 100 true", "REMOVED 100 true"), events);
    }
}
