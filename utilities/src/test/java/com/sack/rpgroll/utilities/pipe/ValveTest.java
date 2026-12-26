package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.LimitGroup;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.machine.Faces;
import com.sack.rpgroll.utilities.pipe.Valves.Why;
import com.sack.rpgroll.utilities.world.Redstone;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.sack.rpgroll.utilities.pipe.PipeFixture.*;
import static org.junit.jupiter.api.Assertions.*;

/** origen (0) · conducto (1) · válvula (2) · conducto (3), y la máquina al norte del último. */
class ValveTest extends FluidLine {
    final ValveType type = new ValveType(TestBlocks.def("valve", "{type: valve, tier: 2}"), () -> new BlockLook("a:off", "a:on", "valve"), valves);
    Device from;
    Device valve;
    Device to;

    @BeforeEach void line() {
        from = source(pump(), "water", 0);
        put(FLUIDS, 1, 0);
        valve = put(type, 2, 0);
        put(FLUIDS, 3, 0);
        to = put(wet(18, f -> true, new com.sack.rpgroll.utilities.api.TankSpec(com.sack.rpgroll.utilities.api.FluidRole.INPUT, 1_000_000)), 3, -1);
    }

    private void run(int pushes) { for (int i = 0; i < pushes; i++) push(from); }

    @Test void openItLetsEverythingThrough() {
        run(2);
        assertEquals(500, in(to));
        assertEquals(63_500, in(from));
        assertEquals(500, valves.lastMinute(valve));
        assertEquals(Why.OPEN, valves.why(valve));
    }

    @Test void closedNothingCrosses() {
        ValveType.toggle(valve);
        run(3);
        assertEquals(0, in(to));
        assertEquals(Why.CLOSED, valves.why(valve));
        Device near = put(machine("water"), 1, -1);
        run(5);
        assertEquals(1_000, in(near));                 // el resto de la red no se entera
        ValveType.toggle(valve);
        now += 100;
        run(1);
        assertEquals(250, in(to));
    }

    @Test void theSignalDecides() {
        Redstone.cycle(valve);                         // solo con señal
        run(1);
        assertEquals(0, in(to));
        assertEquals(Why.NO_SIGNAL, valves.why(valve));
        world.powered = true;
        now += 100;
        run(1);
        assertEquals(250, in(to));
    }

    @Test void onlyTheChosenLiquid() {
        valve.data(ValveType.FLUID, "lava");
        run(1);
        assertEquals(0, in(to));
        assertEquals(Why.OTHER_FLUID, valves.why(valve));
        load(from, "lava", 64_000);
        now += 100;
        run(1);
        assertEquals(250, in(to));
    }

    @Test void whatPassesWeighsMoreThanWhatIsRefused() {
        valve.data(ValveType.FLUID, "water");
        run(1);
        assertEquals(0, valves.room(valve, "lava"));   // otra fuente lo intenta después
        assertEquals(Why.OPEN, valves.why(valve));
        now += 100;
        assertEquals(0, valves.room(valve, "lava"));
        assertEquals(Why.OTHER_FLUID, valves.why(valve));
    }

    @Test void theLimitIsPerSecondAndBothWays() {
        valve.data(ValveType.LIMIT, "100");
        run(1);
        assertEquals(100, in(to));
        assertEquals(Why.LIMIT, valves.why(valve));
        run(1);
        assertEquals(100, in(to));                     // aún no ha pasado un segundo
        run(58);
        assertEquals(3_000, in(to));                   // 30 segundos
        // Desde el otro lado gasta del mismo cupo
        Device back = put(pump(), 4, 0);
        load(back, "water", 64_000);
        face(back, WEST, Faces.Mode.OUT);
        Device other = put(machine("water"), 1, -1);
        load(other, "water", 1_000);                   // llena: lo suyo cruza
        run(1);
        load(to, "water", 1_000_000);
        load(other, "water", 0);
        push(back);
        assertEquals(0, in(other));
        push(back);                                    // otro segundo
        assertEquals(100, in(other));
    }

    @Test void inARowTheNarrowestRules() {
        put(type, 4, 0).data(ValveType.LIMIT, "100");
        valve.data(ValveType.LIMIT, "500");
        put(FLUIDS, 5, 0);
        Device far = put(machine("water"), 5, -1);
        load(to, "water", 1_000_000);
        run(20);
        assertEquals(1_000, in(far));
    }

    @Test void inParallelBothAreUsed() {
        // otra al lado: (1,1) conducto, (2,1) válvula, (3,1) conducto
        put(FLUIDS, 1, 1);
        Device second = put(type, 2, 1);
        put(FLUIDS, 3, 1);
        valve.data(ValveType.LIMIT, "100");
        second.data(ValveType.LIMIT, "100");
        run(1);
        assertEquals(200, in(to));
        run(1);
        assertEquals(200, in(to));
        assertEquals(63_800, in(from));
    }

    @Test void aLoopEndsAndLosesNothing() {
        put(FLUIDS, 1, 1);
        put(type, 1, 2);
        put(FLUIDS, 2, 2);
        put(type, 3, 2);
        put(FLUIDS, 3, 1);
        run(4);
        assertEquals(1_000, in(to));
        assertEquals(63_000, in(from));
    }

    @Test void againstADeviceOrAnotherValveItWorksToo() {
        Device tank = source(pump(), "water", 5);
        Device a = put(type, 1, 5);
        put(type, 2, 5);
        Device end = put(machine("water"), 3, 5);
        push(tank);
        assertEquals(250, in(end));
        ValveType.toggle(a);
        now += 100;
        push(tank);
        assertEquals(250, in(end));
    }

    @Test void twoTanksDoNotSwapThroughIt() {
        Device a = source(BIG, "water", 5);
        load(a, "water", 5_000);
        put(FLUIDS, 1, 5);
        put(type, 2, 5);
        put(FLUIDS, 3, 5);
        Device b = put(BIG, 3, 4);
        load(b, "water", 1_000);
        put(FLUIDS, 4, 5);
        put(FLUIDS, 4, 4);
        face(b, EAST, Faces.Mode.OUT);                 // recibe por el sur y da por el este
        push(a, b);
        assertEquals(List.of(5_000L, 1_000L), List.of(in(a), in(b)));
        face(b, EAST, Faces.Mode.IN);
        now += 100;
        push(a);
        assertEquals(1_250, in(b));
    }

    @Test void waterAndExperienceDoNotMix() {
        Device water = source(pump(), "water", 5);
        put(FLUIDS, 1, 5);
        put(type, 2, 5);
        put(XP, 3, 5);
        Device tank = put(BIG, 3, 4);
        push(water);
        assertEquals(0, in(tank));
    }

    @Test void theMeterShowsItAndWhatArrivesThroughIt() {
        FluidRoutes r = routes.get(0);
        assertEquals(List.of(valve), r.view(at(1, 0, 0)).valves());
        assertEquals(FluidRoutes.Why.READY, r.view(at(3, 0, 0)).tanks().get(0).why());
        ValveType.toggle(valve);
        assertEquals(FluidRoutes.Why.NOTHING, r.view(at(3, 0, 0)).tanks().get(0).why());
        assertEquals(List.of(valve), r.view(valve.pos).valves()); // y desde ella misma
    }

    @Test void aSpentLimitDoesNotHideWhatArrives() {
        valve.data(ValveType.LIMIT, "100");
        run(1);
        assertEquals(Why.LIMIT, valves.why(valve));
        assertEquals(FluidRoutes.Why.READY, routes.get(0).view(at(3, 0, 0)).tanks().get(0).why());
    }

    @Test void itIsAPieceThatStacks() {
        assertTrue(type.plainDrop());
        assertEquals(LimitGroup.CABLE, type.limitGroup());
        assertTrue(Pipes.arm(device(FLUIDS, 0, 0, 0), valve, 2, () -> CONFIG));
        assertTrue(Pipes.arm(valve, device(XP, 0, 0, 0), 2, () -> CONFIG));
        assertTrue(Pipes.arm(valve, to, 2, () -> CONFIG));
        assertFalse(Pipes.arm(valve, device(PIPE, 0, 0, 0), 2, () -> CONFIG));
        type.tick(valve, 10);
        assertEquals(DeviceState.ON, valve.state);
        ValveType.toggle(valve);
        type.tick(valve, 10);
        assertEquals(DeviceState.OFF, valve.state);
        assertNotEquals(type.model(DeviceState.ON), type.model(DeviceState.OFF));
    }

    @Test void itWarnsBetweenTwoUniversals() {
        assertFalse(ValveType.cuts(valve, index));
        put(UNIVERSAL, 1, 5);
        Device middle = put(type, 2, 5);
        assertFalse(ValveType.cuts(middle, index));
        put(UNIVERSAL, 3, 5);
        assertTrue(ValveType.cuts(middle, index));
    }
}
