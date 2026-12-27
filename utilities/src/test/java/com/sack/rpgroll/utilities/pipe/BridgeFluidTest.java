package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.machine.Faces;
import com.sack.rpgroll.utilities.world.Front;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.sack.rpgroll.utilities.pipe.PipeFixture.*;
import static org.junit.jupiter.api.Assertions.*;

/** origen (0) · conducto (1) · puente (2) hacia el este · conducto (3). */
class BridgeFluidTest extends FluidLine {
    private Device bridge(int x, int z, int face) {
        Device d = device(BRIDGE, x, 0, z);
        Front.set(d, face);
        return put(d);
    }

    @Test void eachLiquidHasItsButton() {
        Device water = source(pump(), "water", 0);
        put(UNIVERSAL, 1, 0);
        Device bridge = bridge(2, 0, EAST);
        put(UNIVERSAL, 3, 0);
        Device to = put(machine("water"), 3, -1);
        Device mage = put(ENCHANTER, 3, 1);
        Device orbs = put(pump(), 1, 1);
        load(orbs, "experience", 1_000);
        face(orbs, 0, Faces.Mode.OUT);
        Crossing.toggle(bridge, Carry.EXPERIENCE);
        push(water, orbs);
        assertEquals(List.of(250L, 0L), List.of(in(to), in(mage)));
        assertEquals(250, crossings.lastMinute(bridge, Carry.FLUID));
        Crossing.toggle(bridge, Carry.EXPERIENCE);
        Crossing.toggle(bridge, Carry.FLUID);
        now += 100;
        push(water, orbs);
        assertEquals(List.of(250L, 250L), List.of(in(to), in(mage)));
    }

    @Test void nothingComesBack() {
        Device from = source(pump(), "water", 0);
        put(FLUIDS, 1, 0);
        bridge(2, 0, WEST);                                // al revés
        put(FLUIDS, 3, 0);
        Device to = put(machine("water"), 3, -1);
        push(from);
        assertEquals(0, in(to));
    }

    @Test void aValveInTheSameWayStillCounts() {
        Device from = source(pump(), "water", 0);
        put(FLUIDS, 1, 0);
        Device valve = put(new ValveType(TestBlocks.def("valve", "{type: valve, tier: 2}"), () -> BlockLook.of("valve"), valves), 2, 0);
        valve.data(ValveType.LIMIT, "100");
        bridge(3, 0, EAST);
        put(FLUIDS, 4, 0);
        Device to = put(machine("water"), 4, -1);
        push(from);
        push(from);
        assertEquals(100, in(to));
        assertEquals(100, valves.lastMinute(valve));
    }

    @Test void aTankThatGivesReceivesIfThereIsNoWayBack() {
        Device mine = source(BIG, "water", 0);
        mine.fluids.load(java.util.Map.of(0, new com.sack.rpgroll.utilities.device.DeviceRow.FluidAmount("water", 16_000)));
        put(FLUIDS, 1, 0);
        bridge(2, 0, EAST);
        put(FLUIDS, 3, 0);
        Device home = put(BIG, 4, 0);
        face(home, SOUTH, Faces.Mode.OUT);
        put(FLUIDS, 4, 1);
        put(FLUIDS, 3, 1);                                 // su salida vuelve a la misma red
        push(mine);
        assertEquals(250, in(home));
        Device back = bridge(2, 1, WEST);
        put(FLUIDS, 1, 1);                                 // y ahora, a la de la mina
        now += 100;
        push(mine);
        assertEquals(250, in(home));
        Crossing.toggle(back, Carry.FLUID);                // cortada la vuelta
        now += 100;
        push(mine);
        assertEquals(500, in(home));
    }

    @Test void machinesGoBeforeTanksAlsoOnTheOtherSide() {
        Device from = source(pump(), "water", 0);
        put(FLUIDS, 1, 0);
        Device near = put(BIG, 1, -1);
        bridge(2, 0, EAST);
        put(FLUIDS, 3, 0);
        Device far = put(machine("water"), 3, -1);
        for (int i = 0; i < 5; i++) push(from);
        assertEquals(List.of(1_000L, 250L), List.of(in(far), in(near)));
    }

    @Test void aTankRightBehindTheBridge() {
        Device from = source(pump(), "water", 0);
        bridge(1, 0, EAST);
        Device to = put(machine("water"), 2, 0);
        push(from);
        assertEquals(250, in(to));
    }

    /** Sin conducto detrás, el tanque también cuenta como quien da. */
    @Test void theMeterKnowsWhatATankBehindGives() {
        Device from = source(pump(), "water", 0);
        Device bridge = bridge(1, 0, EAST);
        put(FLUIDS, 2, 0);
        Device to = put(machine("water"), 2, 1);
        put(machine("lava"), 2, -1);
        FluidRoutes water = routes.getFirst();
        assertEquals(List.of(FluidRoutes.Why.READY, FluidRoutes.Why.UNUSED), whys(water, to));
        assertEquals(List.of(bridge), List.copyOf(Crossings.touching(List.of(grid, xp), from.pos)));
        Crossing.toggle(bridge, Carry.FLUID);
        assertEquals(List.of(FluidRoutes.Why.NOTHING, FluidRoutes.Why.NOTHING), whys(water, to));
        Crossing.toggle(bridge, Carry.FLUID);
        face(from, EAST, Faces.Mode.IN);
        assertEquals(List.of(FluidRoutes.Why.NOTHING, FluidRoutes.Why.NOTHING), whys(water, to));
    }

    /** El de {@code first} y después el de los demás. */
    private static List<FluidRoutes.Why> whys(FluidRoutes r, Device first) {
        return r.view(at(2, 0, 0)).tanks().stream().sorted(java.util.Comparator.comparing(h -> h.device() != first)).map(FluidRoutes.Hanging::why).toList();
    }
}
