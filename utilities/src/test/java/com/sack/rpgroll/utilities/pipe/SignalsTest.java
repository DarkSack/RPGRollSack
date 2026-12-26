package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.machine.WorkMachine;
import com.sack.rpgroll.utilities.network.DeviceGrid;
import com.sack.rpgroll.utilities.world.FakeWorld;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static com.sack.rpgroll.utilities.pipe.PipeFixture.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SignalsTest {
    final DeviceGrid grid = new DeviceGrid(Signals::part);
    final Set<BlockPos> powered = new HashSet<>();
    int asked;
    final Signals signals = new Signals(grid, p -> {
        asked++;
        return powered.contains(p);
    });

    private Device put(DeviceType t, int x, int y, UUID owner) {
        Device d = device(t, at(x, y, 0), owner);
        grid.activate(d);
        return d;
    }

    private Device put(DeviceType t, int x, int y) { return put(t, x, y, OWNER); }

    private List<Device> cables(int from, int to) {
        List<Device> out = new ArrayList<>();
        for (int x = from; x <= to; x++) out.add(put(SIGNAL, x, 0));
        return out;
    }

    private void ticks(int n) { for (int i = 0; i < n; i++) signals.tick(); }

    @Test void twoHundredCablesInHalfASecond() {
        List<Device> all = cables(0, 199);
        Device far = put(PipeFixture.BRIDGE, 200, 0);
        ticks(10);
        assertFalse(signals.on(far.pos));
        powered.add(at(0, 0, 0));
        ticks(10);
        assertTrue(signals.on(far.pos) && signals.on(all.get(150).pos));
        assertEquals(Optional.of(at(0, 0, 0)), signals.source(all.get(150).pos));
        asked = 0;
        ticks(10);
        assertEquals(10, asked);                           // encendida, basta con mirar esa
        powered.clear();
        ticks(10);
        assertFalse(signals.on(far.pos));
        assertEquals(Optional.empty(), signals.source(all.get(150).pos));
        asked = 0;
        ticks(10);
        assertEquals(200, asked);
    }

    @Test void twoInputs() {
        List<Device> all = cables(0, 99);
        powered.add(at(5, 0, 0));
        powered.add(at(95, 0, 0));
        ticks(10);
        powered.remove(signals.source(all.getFirst().pos).orElseThrow());
        for (int i = 0; i < 30; i++) {
            ticks(1);
            assertTrue(signals.on(all.getFirst().pos));
        }
        powered.clear();
        ticks(10);
        assertFalse(signals.on(all.getFirst().pos));
    }

    @Test void theHalfWithoutAnInputGoesOff() {
        List<Device> all = cables(0, 20);
        powered.add(at(0, 0, 0));
        ticks(10);
        grid.deactivate(all.get(10));
        ticks(1);
        assertTrue(signals.on(all.get(3).pos));            // sin parpadear
        ticks(10);
        assertTrue(signals.on(all.get(3).pos));
        assertFalse(signals.on(all.get(15).pos));
        assertFalse(signals.on(all.get(10).pos));
        grid.activate(all.get(10));
        ticks(10);
        assertTrue(signals.on(all.get(15).pos));
    }

    @Test void strangersDoNotHearEachOther() {
        grid.access((who, owner, access) -> who.equals(owner), () -> 0);
        cables(0, 2);
        Device foreign = put(SIGNAL, 3, 0, new UUID(0, 2));
        Device bridge = put(BRIDGE, 1, 1, new UUID(0, 2));
        Device mine = put(BRIDGE, 2, 1);
        powered.add(at(0, 0, 0));
        ticks(10);
        assertEquals(List.of(false, false, true), List.of(signals.on(foreign.pos), signals.on(bridge.pos), signals.on(mine.pos)));
    }

    @Test void aBigMachineHearsThroughAnyOfItsPieces() {
        WorkMachine miner = mock(WorkMachine.class);
        when(miner.redstone()).thenReturn(true);
        Device big = device(miner, 0, 5, 0);
        grid.extent(big, Set.of(at(1, 5, 0), at(1, 4, 0)));
        grid.activate(big);
        put(SIGNAL, 1, 3);
        powered.add(at(1, 3, 0));
        ticks(10);
        assertTrue(signals.on(big.pos));
    }

    /** Solo quien hoy ya mira la redstone. */
    @Test void whoListens() {
        FakeWorld world = new FakeWorld();
        WorkMachine front = mock(WorkMachine.class);
        when(front.redstone()).thenReturn(true);
        WorkMachine crusher = mock(WorkMachine.class);
        List<DeviceType> hear = List.of(BRIDGE, SENDER, PORTAL, end("extractor", (d, t) -> { }), front,
                new ValveType(TestBlocks.def("valve", "{type: valve, tier: 2}"), () -> BlockLook.of("valve"), new Valves(world, () -> 0)),
                new SwitchType(TestBlocks.def("switch", "{type: switch, tier: 1}"), () -> BlockLook.of("switch"), world, d -> { }));
        for (DeviceType t : hear) assertTrue(Signals.listens(device(t, 0, 0, 0)), t.id());
        for (DeviceType t : List.of(TANK, crusher, PIPE, FLUIDS, SIGNAL, TestBlocks.cable(1))) assertFalse(Signals.listens(device(t, 0, 0, 0)), t.id());
        for (int f = 0; f < 6; f++) for (DeviceType t : hear) assertTrue(Pipes.arm(device(SIGNAL, 0, 0, 0), device(t, 1, 0, 0), f, () -> CONFIG));
        assertTrue(Pipes.arm(device(SIGNAL, 0, 0, 0), device(SIGNAL, 1, 0, 0), 2, () -> CONFIG));
        for (DeviceType t : List.of(TANK, crusher, PIPE)) assertFalse(Pipes.arm(device(SIGNAL, 0, 0, 0), device(t, 1, 0, 0), 2, () -> CONFIG));
    }

    /** El estado de cada cable, que es su modelo, lo pone su red cuando cambia: mil cables quietos no gastan su turno. */
    @Test void theCablesLightUpAndGoOutWithoutTicking() {
        List<Device> all = cables(0, 99);
        assertEquals(0, SIGNAL.tickInterval());
        powered.add(at(0, 0, 0));
        ticks(20);
        assertTrue(all.stream().allMatch(d -> d.state() == DeviceState.ON));
        all.forEach(Device::clearChanged);
        ticks(20);
        assertTrue(all.stream().noneMatch(Device::unsaved));
        grid.deactivate(all.get(50));
        ticks(20);
        assertEquals(List.of(DeviceState.ON, DeviceState.OFF), List.of(all.get(49).state(), all.get(51).state()));
        powered.clear();
        ticks(20);
        assertEquals(DeviceState.OFF, all.getFirst().state());
    }

    /** Como al cargar el chunk de uno que se guardó encendido. */
    @Test void aCableLeftOnGoesOut() {
        Device d = device(SIGNAL, 0, 0, 0);
        d.setState(DeviceState.ON);
        grid.activate(d);
        ticks(2);
        assertEquals(DeviceState.OFF, d.state());
    }
}
