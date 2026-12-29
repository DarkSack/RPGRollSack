package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.index.TerminalAccess;
import com.sack.rpgroll.utilities.index.WirelessReach;
import com.sack.rpgroll.utilities.index.WirelessReach.Why;
import com.sack.rpgroll.utilities.store.RangeType;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static com.sack.rpgroll.utilities.pipe.PipeFixture.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WirelessReachTest extends IndexerFixture {
    static final RangeType RANGE = new RangeType(TestBlocks.def("range_transmitter", "{type: range, tier: 3}"), () -> BlockLook.of("range_transmitter"));
    final Device terminal = put(TERMINAL, at(1, 0, -1));
    final Player player = mock(Player.class);
    final World here = mock(World.class);
    boolean may = true;
    boolean loaded = true;
    final WirelessReach reach = new WirelessReach(index, nets, new TerminalAccess((p, d) -> may, (p, at) -> true, index), p -> loaded);

    @BeforeEach void ready() {
        put(PIPE, at(1, 0, 0));
        when(here.getName()).thenReturn("w");
        when(player.getWorld()).thenReturn(here);
    }

    private Why at(double x) {
        when(player.getLocation()).thenReturn(new Location(null, x, 0.5, -0.5));
        return reach.of(player, terminal.id, terminal.pos);
    }

    private static BlockPos at(int x, int y, int z) { return PipeFixture.at(x, y, z); }

    @Test void nearTheTerminal() {
        assertEquals(Why.OK, at(1.5 + 64));
        assertEquals(Why.FAR, at(1.5 + 65));
        when(player.isDead()).thenReturn(true);
        assertEquals(Why.FAR, at(1.5));
    }

    @Test void nearATransmitterOfItsNetwork() {
        for (int x = 2; x <= 6; x++) put(PIPE, at(x, 0, 0));
        assertEquals(Why.FAR, at(70.5));
        Device t = put(RANGE, at(7, 0, 0));
        assertEquals(Why.OK, at(7.5 + 63.9));
        assertEquals(Why.FAR, at(7.5 + 64.5));
        put(PIPE, at(6, 0, 1));
        put(RANGE, at(7, 0, 1));
        assertEquals(Why.OK, at(7.5 + 63.9));
        grid.deactivate(t);
        grid.deactivate(grid.at(at(7, 0, 1)));
        assertEquals(Why.FAR, at(7.5 + 63.9), "sin cargar no vale");
        put(PIPE, at(60, 0, 0));
        put(RANGE, at(61, 0, 0));
        assertEquals(Why.FAR, at(100), "el de otra red tampoco");
    }

    @Test void notThroughWhatDoesNotLetThings() {
        put(BRIDGE, at(2, 0, 0), WEST);
        put(PIPE, at(3, 0, 0));
        put(RANGE, at(4, 0, 0));
        assertEquals(Why.OK, at(4.5 + 63.9));
        Crossing.toggle(grid.at(at(2, 0, 0)), Carry.ITEM);
        assertEquals(Why.FAR, at(4.5 + 63.9));
    }

    @Test void whyNot() {
        when(here.getName()).thenReturn("otro");
        assertEquals(Why.OTHER_WORLD, at(1));
        when(here.getName()).thenReturn("w");
        may = false;
        assertEquals(Why.DENIED, at(1));
        may = true;
        assertEquals(Why.GONE, reach.of(player, indexer.id, indexer.pos), "un indexador no");
        assertEquals(Why.GONE, reach.of(player, terminal.id, at(5, 5, 5)), "puesta en otro sitio");
        index.remove(terminal.id);
        assertEquals(Why.GONE, at(1));
        loaded = false;
        assertEquals(Why.UNLOADED, at(1));
    }

    /** Un transmisor no recibe nada ni sale en el menú. */
    @Test void aTransmitterOnlyListens() {
        Device t = put(RANGE, at(2, 0, 0));
        assertTrue(Pipes.looks(t) && Pipes.looks(terminal));
        assertEquals(0, routing[0].send(put(new Box(1), at(1, 1, 0)), 0, of(org.bukkit.Material.STONE, 1)));
        assertTrue(found().isEmpty());
    }
}
