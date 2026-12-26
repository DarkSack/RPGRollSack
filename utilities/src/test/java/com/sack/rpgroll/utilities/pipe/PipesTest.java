package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.LimitGroup;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceDisplays;
import com.sack.rpgroll.utilities.energy.CableDisplays;
import com.sack.rpgroll.utilities.multiblock.FrameType;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.network.DeviceGrid;
import com.sack.rpgroll.utilities.pipe.PipeFixture.Box;
import com.sack.rpgroll.utilities.world.Front;
import org.bukkit.block.BlockFace;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.logging.Logger;

import static com.sack.rpgroll.utilities.pipe.PipeFixture.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

class PipesTest {
    final ChunkIndex index = new ChunkIndex();
    final DeviceDisplays displays = mock(DeviceDisplays.class);

    private Device put(com.sack.rpgroll.utilities.api.DeviceType t, int x, int y, int z) {
        Device d = device(t, x, y, z);
        index.put(d);
        return d;
    }

    private List<Boolean> arms(Device tube) {
        when(displays.flags(any(), anyList())).thenReturn(true);
        new CableDisplays(index, displays, Runnable::run, Logger.getAnonymousLogger()).refresh(tube.pos);
        var flags = org.mockito.ArgumentCaptor.forClass(List.class);
        verify(displays).flags(same(tube), flags.capture());
        return List.copyOf(flags.getValue());
    }

    @Test void aPipeReachesForPipesAndForWhatHoldsItems() {
        Device tube = put(PIPE, 0, 0, 0);
        put(PIPE, 0, 0, -1);
        put(new Box(18), 0, 0, 1);
        put(Box.cable(), 1, 0, 0);
        put(Box.battery(), -1, 0, 0);
        put(new FrameType(TestBlocks.def("casing", "{type: frame, tier: 1}"), () -> BlockLook.of("casing")), 0, 1, 0);
        assertEquals(List.of(true, true, false, false, false, false), arms(tube));
    }

    @Test void aCableStillReachesOnlyForEnergy() {
        Device cable = put(Box.cable(), 0, 0, 0);
        put(PIPE, 0, 0, -1);
        put(new Box(18), 0, 0, 1);
        put(Box.battery(), -1, 0, 0);
        assertEquals(List.of(false, false, false, true, false, false), arms(cable));
    }

    @Test void theFrontOfAnEndIsForItsChest() {
        Device tube = put(PIPE, 0, 0, 0);
        Device toward = put(end("extractor", (d, t) -> { }), 0, 0, -1);
        Front.set(toward, 1);                            // mira al tubo
        Device away = put(end("inserter", (d, t) -> { }), 0, 0, 1);
        Front.set(away, 1);
        assertEquals(List.of(false, true, false, false, false, false), arms(tube));
        DeviceGrid grid = new DeviceGrid(Pipes::part, Pipes::closed);
        List.of(tube, toward, away).forEach(grid::activate);
        assertEquals(Set.of(away.pos), grid.graph().networkOf(tube.pos).orElseThrow().consumers());
    }

    @Test void eachPieceSpendsItsLimit() {
        assertEquals(LimitGroup.CABLE, PIPE.limitGroup());
        for (String t : List.of("extractor", "inserter", "transfer_node")) assertEquals(LimitGroup.TRANSPORT, end(t, null).limitGroup());
        assertEquals(LimitGroup.MACHINE, new Box(9).limitGroup());
    }

    @Test void whatEachEndDoes() {
        EndType out = end("extractor", null);
        EndType in = end("inserter", null);
        EndType node = end("transfer_node", null);
        assertEquals(List.of(true, false, false, true, true, true),
                List.of(out.takes(), out.puts(), in.takes(), in.puts(), node.takes(), node.puts()));
        assertEquals(List.of(16, 0, 64), List.of(out.rate(), in.rate(), node.rate()));
    }

    @Test void theFrontFacesTheSideItIsPlacedAgainst() {
        assertEquals(List.of(0, 1, 2, 3, 4, 5), java.util.stream.Stream.of(BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST,
                BlockFace.WEST, BlockFace.UP, BlockFace.DOWN).map(Front::toward).toList());
        assertTrue(Front.has(end("extractor", null)));
        assertFalse(Front.has(PIPE));
    }

    @Test void theFileSaysHowManyPerPass() {
        assertThrows(IllegalArgumentException.class, () -> TestBlocks.def("e", "{type: extractor, tier: 1}"));
        assertThrows(IllegalArgumentException.class, () -> TestBlocks.def("e", "{type: extractor, tier: 1, rate: 0}"));
        assertThrows(IllegalArgumentException.class, () -> TestBlocks.def("e", "{type: transfer_node, tier: 1, rate: 1025}"));
        assertEquals("e: rate", assertThrows(IllegalArgumentException.class,
                () -> TestBlocks.def("e", "{type: extractor, tier: 1, rate: x}")).getMessage());
        assertEquals(1024, TestBlocks.def("e", "{type: transfer_node, tier: 1, rate: 1024}").numbers().get("rate"));
        TestBlocks.def("i", "{type: inserter, tier: 1}");
    }
}
