package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.LimitGroup;
import com.sack.rpgroll.utilities.device.BlockPos;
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

    /** Hacia un cofre, solo lo que lo une: una tubería, un conducto universal o un interruptor. */
    @Test void whatCarriesItemsReachesForAChest() {
        BlockPos chest = at(1, 0, 0);
        when(displays.flags(any(), anyList())).thenReturn(true);
        List<Integer> asked = new java.util.ArrayList<>();
        CableDisplays arms = new CableDisplays(index, displays, Runnable::run, Logger.getAnonymousLogger(), () -> CONFIG, p -> {
            asked.add(p.x());
            return p.equals(chest);
        });
        SwitchType sw = new SwitchType(TestBlocks.def("s", "{type: switch, tier: 1}"), () -> BlockLook.of("s"), new com.sack.rpgroll.utilities.world.FakeWorld(), d -> { });
        for (var t : List.of(PIPE, UNIVERSAL, sw)) {
            Device tube = put(t, 0, 0, 0);
            arms.refresh(tube.pos);
            verify(displays).flags(tube, List.of(false, false, true, false, false, false));
        }
        asked.clear();
        for (var t : List.of(FLUIDS, XP, TestBlocks.cable(1), SIGNAL)) {
            Device other = put(t, 0, 0, 0);
            arms.refresh(other.pos);
            verify(displays).flags(other, List.of(false, false, false, false, false, false));
        }
        assertEquals(List.of(), asked, "a los demás ni se les pregunta por el mundo");
    }

    @Test void theIndexerHangsFromThePipes() {
        assertEquals("X..X", "" + (Pipes.arm(device(PIPE, 0, 0, 0), device(INDEXER, 1, 0, 0), 2, () -> CONFIG) ? 'X' : '.')
                + (Pipes.arm(device(FLUIDS, 0, 0, 0), device(INDEXER, 1, 0, 0), 2, () -> CONFIG) ? 'X' : '.')
                + (Pipes.arm(device(XP, 0, 0, 0), device(INDEXER, 1, 0, 0), 2, () -> CONFIG) ? 'X' : '.')
                + (Pipes.arm(device(UNIVERSAL, 0, 0, 0), device(INDEXER, 1, 0, 0), 2, () -> CONFIG) ? 'X' : '.'));
        assertEquals(LimitGroup.TRANSPORT, INDEXER.limitGroup());
        assertEquals(0, INDEXER.inventorySize());
        assertNull(INDEXER.energy());
    }

    /** Encendido mientras alguien lo mira; el que se guardó encendido se apaga solo. */
    @Test void theIndexerIsLitWhileSomeoneLooks() {
        Device d = device(INDEXER, 0, 0, 0);
        INDEXER.watch(d, true);
        INDEXER.watch(d, true);
        INDEXER.watch(d, false);
        INDEXER.tick(d, 20);
        assertEquals(DeviceState.ON, d.state);
        INDEXER.watch(d, false);
        assertEquals(DeviceState.OFF, d.state);
        Device saved = device(INDEXER, 1, 0, 0);
        saved.state = DeviceState.ON;
        INDEXER.tick(saved, 20);
        assertEquals(DeviceState.OFF, saved.state);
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

    /** Fila: de dónde sale el brazo. Columna: tubería, fluidos, experiencia, universal, cable, tanque, seca, encantador, batería. */
    @Test void whoReachesForWhom() {
        List<com.sack.rpgroll.utilities.api.DeviceType> all = List.of(PIPE, FLUIDS, XP, UNIVERSAL, TestBlocks.cable(1), TANK, new Box(18), ENCHANTER,
                Box.battery());
        assertEquals("X..X.XXX.", row(PIPE, all));
        assertEquals(".X.X.X...", row(FLUIDS, all));
        assertEquals("..XX.X.X.", row(XP, all));
        assertEquals("XXXXXXXXX", row(UNIVERSAL, all));
    }

    private String row(com.sack.rpgroll.utilities.api.DeviceType from, List<com.sack.rpgroll.utilities.api.DeviceType> all) {
        StringBuilder out = new StringBuilder();
        for (var to : all) out.append(Pipes.arm(device(from, 0, 0, 0), device(to, 1, 0, 0), 2, () -> CONFIG) ? 'X' : '.');
        return out.toString();
    }

    @Test void aConduitDrawsEachOfItsArmsAndCablesReachBack() {
        when(displays.flags(any(), anyList())).thenReturn(true);
        Device middle = put(UNIVERSAL, 0, 0, 0);
        Device cable = put(TestBlocks.cable(1), 0, 0, -1);
        put(PIPE, 0, 0, 1);
        Device fluids = put(FLUIDS, 1, 0, 0);
        put(TANK, -1, 0, 0);
        put(XP, 2, 0, 0);
        put(TANK, 1, 1, 0);
        CableDisplays arms = new CableDisplays(index, displays, Runnable::run, Logger.getAnonymousLogger(), () -> CONFIG);
        arms.refresh(middle.pos);
        verify(displays).flags(middle, List.of(true, true, true, true, false, false));
        verify(displays).flags(cable, List.of(false, true, false, false, false, false));
        verify(displays).flags(fluids, List.of(false, false, false, true, true, false)); // la experiencia no
    }

    @Test void theFrontOfAnEndIsClosedForAUniversalToo() {
        Device toward = device(end("extractor", null), 1, 0, 0);
        Front.set(toward, 3);
        assertFalse(Pipes.arm(device(UNIVERSAL, 0, 0, 0), toward, 2, () -> CONFIG));
        Front.set(toward, 2);
        assertTrue(Pipes.arm(device(UNIVERSAL, 0, 0, 0), toward, 2, () -> CONFIG));
    }

    @Test void eachThingHasItsOwnNetwork() {
        Device tank = device(TANK, 2, 0, 0);
        Device tube = device(UNIVERSAL, 1, 0, 0);
        Device water = device(FLUIDS, 0, 0, 0);
        for (Carry c : List.of(Carry.ITEM, Carry.FLUID, Carry.EXPERIENCE)) {
            DeviceGrid grid = new DeviceGrid(d -> Pipes.part(d, c, () -> CONFIG), Pipes::closed);
            List.of(tank, tube, water).forEach(grid::activate);
            var net = grid.graph().networkOf(tube.pos).orElseThrow();
            assertEquals(Set.of(tank.pos), net.consumers(), c.name());
            assertEquals(c == Carry.FLUID ? 2 : 1, net.cables().size(), c.name());
        }
    }

    @Test void linksJoinOnEverySideAndABridgeOnlyBackAndFront() {
        for (var from : List.of(PIPE, FLUIDS, XP, UNIVERSAL)) for (int face = 0; face < 6; face++) {
            for (var to : List.of(SENDER, RECEIVER, PORTAL)) {
                assertTrue(Pipes.arm(device(from, 0, 0, 0), device(to, 1, 0, 0), face, () -> CONFIG), from.id() + " " + to.id());
            }
            Device bridge = device(BRIDGE, 1, 0, 0);
            Front.set(bridge, 2);
            assertEquals(face == 2 || face == 3, Pipes.arm(device(from, 0, 0, 0), bridge, face, () -> CONFIG), from.id() + " " + face);
            assertFalse(Pipes.arm(device(from, 0, 0, 0), device(SIGNAL, 1, 0, 0), face, () -> CONFIG));
        }
        Device cable = put(TestBlocks.cable(4), 0, 0, 0);
        put(SENDER, 0, 0, -1);
        Front.set(put(BRIDGE, 1, 0, 0), 2);
        Front.set(put(BRIDGE, -1, 0, 0), 0);
        put(SIGNAL, 0, 1, 0);
        assertEquals(List.of(true, false, true, false, false, false), arms(cable));
    }

    @Test void linksAreTubesOfEveryNetworkButDrawNoArms() {
        for (var t : List.of(SENDER, RECEIVER, PORTAL, BRIDGE)) {
            for (Carry c : Carry.values()) assertTrue(Pipes.pipe(device(t, 0, 0, 0), c), t.id() + c);
            Device d = put(t, 0, 0, 0);
            put(PIPE, 0, 0, 1);
            new CableDisplays(index, displays, Runnable::run, Logger.getAnonymousLogger()).refresh(d.pos);
            verify(displays, never()).flags(same(d), anyList());
        }
        for (Carry c : Carry.values()) assertFalse(Pipes.pipe(device(SIGNAL, 0, 0, 0), c));
    }
}
