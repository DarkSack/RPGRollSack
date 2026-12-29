package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.FluidRole;
import com.sack.rpgroll.utilities.api.TankSpec;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceRow.FluidAmount;
import com.sack.rpgroll.utilities.machine.Faces;
import com.sack.rpgroll.utilities.network.DeviceGrid;
import com.sack.rpgroll.utilities.pipe.FluidRoutes.Why;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.sack.rpgroll.utilities.pipe.PipeFixture.*;
import static org.junit.jupiter.api.Assertions.*;

/** El reparto por la red de una cara. */
class FluidRoutesTest extends FluidLine {
    @Test void eachMachineTakesItsOwn() {
        Device water = source(pump(), "water", 0);
        Device lava = put(pump(), 1, 1);
        load(lava, "lava", 64_000);
        face(lava, 0, Faces.Mode.OUT);
        row(FLUIDS, 4, 0);
        Device washer = put(machine("water"), 2, -1);
        Device extruder = put(machine("lava"), 3, -1);
        for (int i = 0; i < 9; i++) push(water, lava);
        assertEquals("water", washer.fluids.fluid(0));
        assertEquals("lava", extruder.fluids.fluid(0));
        assertEquals(1_000, in(washer));
        assertEquals(1_000, in(extruder));
        assertEquals(63_000, in(water));
        assertEquals(63_000, in(lava));
    }

    @Test void machinesBeforeTanks() {
        Device from = source(pump(), "water", 0);
        row(FLUIDS, 3, 0);
        Device tank = put(BIG, 1, -1);
        Device machine = put(machine("water"), 3, -1);
        for (int i = 0; i < 4; i++) push(from);
        assertEquals(List.of(1_000L, 0L), List.of(in(machine), in(tank)));
        push(from);
        assertEquals(List.of(1_000L, 250L), List.of(in(machine), in(tank)));
    }

    @Test void byTurns() {
        Device from = source(pump(), "water", 0);
        row(FLUIDS, 3, 0);
        List<Device> three = List.of(put(machine("water"), 1, -1), put(machine("water"), 2, -1), put(machine("water"), 3, -1));
        for (int i = 0; i < 3; i++) push(from);
        for (Device d : three) assertEquals(250, in(d));
    }

    @Test void aChangeElsewhereDoesNotRestartTheTurns() {
        Device from = source(pump(), "water", 0);
        row(FLUIDS, 3, 0);
        List<Device> three = List.of(put(machine("water"), 1, -1), put(machine("water"), 2, -1), put(machine("water"), 3, -1));
        for (int i = 0; i < 3; i++) {
            push(from);
            row(FLUIDS, 1, 50 + 2 * i);
        }
        for (Device d : three) assertEquals(250, in(d));
    }

    @Test void onlyThroughAnOpenFaceAndIntoWhatIsReady() {
        Device from = source(pump(), "water", 0);
        row(FLUIDS, 1, 0);
        Device to = put(machine("water"), 1, -1);
        for (Faces.Mode closed : List.of(Faces.Mode.OUT, Faces.Mode.OFF)) {
            face(to, SOUTH, closed);
            push(from);
        }
        face(to, SOUTH, Faces.Mode.IN);
        to.busy = true;
        now += 100;
        push(from);
        to.busy = false;
        to.state = DeviceState.PENDING;
        now += 100;
        push(from);
        assertEquals(0, in(to));
        to.state = DeviceState.OFF;
        now += 100;
        push(from);
        assertEquals(250, in(to));
        assertEquals(63_750, in(from));
    }

    @Test void neverBackToWhereItCameFrom() {
        Device from = source(BIG, "water", 0); // las demás caras, en entrada
        row(FLUIDS, 1, 0);
        put(FLUIDS, 1, 1);
        put(FLUIDS, 0, 1);
        push(from);
        assertEquals(64_000, in(from));
        assertTrue(moved.isEmpty());
    }

    @Test void twoTanksThatGiveDoNotSwap() {
        Device a = source(BIG, "water", 0);
        load(a, "water", 5_000);
        row(FLUIDS, 2, 0);
        Device b = put(BIG, 2, -1);
        load(b, "water", 1_000);
        put(FLUIDS, 3, 0);
        put(FLUIDS, 3, -1);
        face(b, EAST, Faces.Mode.OUT);                 // recibe por el sur y da por el este a la misma red
        push(a, b);
        assertEquals(List.of(5_000L, 1_000L), List.of(in(a), in(b)));
        Device pump = put(pump(), 1, 1);
        load(pump, "water", 1_000);
        face(pump, 0, Faces.Mode.OUT);
        push(pump);
        assertEquals(1_250, in(b));                    // de una bomba, sí
        face(b, EAST, Faces.Mode.IN);
        now += 100;
        push(a);
        assertEquals(1_500, in(b));                    // y si solo recibe, de cualquiera
    }

    @Test void ownersNeedEachOther() {
        Device from = source(pump(), "water", 0);
        row(FLUIDS, 1, 0);
        Device other = device(machine("water"), at(1, 0, -1), new UUID(0, 9));
        other.access = "PUBLIC";
        put(other);
        push(from);
        assertEquals(0, in(other));
        mutual = (a, b) -> true;
        now += 100;
        push(from);
        assertEquals(250, in(other));
        assertEquals(List.of(List.of(from, other)), moved);
        assertTrue(from.dirty && other.dirty);
    }

    @Test void theNeighbourGoesFirstAndTheFaceSharesItsRate() {
        Device from = source(pump(), "water", 0);
        Device stuck = put(machine("water"), 1, 0);    // pegada a la misma cara que nada más: sin red
        load(stuck, "water", 900);
        push(from);
        assertEquals(1_000, in(stuck));
        // De varios bloques: una pieza toca a la vecina y otra, la red
        Device big = put(pump(), 0, 5);
        load(big, "water", 64_000);
        face(big, EAST, Faces.Mode.OUT);
        List<DeviceGrid> grids = List.of(grid, xp);
        grids.forEach(g -> g.extent(big, java.util.Set.of(at(0, 0, 6))));
        index.claim(big, java.util.Set.of(at(0, 0, 6)), List.of(List.of(), List.of(), List.of(at(1, 0, 5), at(1, 0, 6)), List.of(), List.of(), List.of()));
        Device near = put(machine("water"), 1, 5);
        load(near, "water", 900);
        put(FLUIDS, 1, 6);
        Device far = put(machine("water"), 2, 6);
        push(big);
        assertEquals(1_000, in(near));
        assertEquals(150, in(far));
        assertEquals(63_750, in(big));
    }

    @Test void experienceGoesByItsOwnConduit() {
        Device from = source(pump(), "experience", 0);
        row(FLUIDS, 1, 0);
        Device tank = put(BIG, 1, -1);
        push(from);
        assertEquals(0, in(tank));
        Device other = source(pump(), "experience", 4);
        row(XP, 1, 4);
        Device second = put(BIG, 1, 5);
        push(other);
        assertEquals(250, in(second));
        load(other, "water", 1_000);
        load(second, "water", 0);
        push(other);
        assertEquals(1_000, in(other));
    }

    @Test void aUniversalCarriesBoth() {
        Device from = put(wet(9, f -> true, new TankSpec(FluidRole.OUTPUT, 8_000), new TankSpec(FluidRole.OUTPUT, 8_000)), 0, 0);
        from.fluids.load(Map.of(0, new FluidAmount("water", 100), 1, new FluidAmount("experience", 8_000)));
        face(from, EAST, Faces.Mode.OUT);
        row(UNIVERSAL, 1, 0);
        Device washer = put(machine("water"), 1, -1);
        Device enchanter = put(machine("experience"), 1, 1);
        push(from);
        assertEquals(100, in(washer));
        assertEquals(150, in(enchanter));              // el tope es de la cara, no de cada red
    }

    @Test void itAsksLessAndLessWhileNothingFits() {
        Device from = source(pump(), "water", 0);
        row(FLUIDS, 1, 0);
        Device to = put(machine("water"), 1, -1);
        load(to, "water", 1_000);
        List<Long> asked = new ArrayList<>();
        mutual = (a, b) -> b != to || asked.add(now); // el conducto pegado también se mira
        for (int i = 0; i < 20; i++) push(from);
        assertEquals(List.of(0L, 20L, 60L, 100L, 140L, 180L), asked);
        load(to, "water", 0);
        for (int i = 0; i < 3; i++) push(from);        // toca en 220, y desde ahí al ritmo normal
        assertEquals(250, in(to));
        push(from);
        assertEquals(500, in(to));
    }

    @Test void aNewPieceWakesItUp() {
        Device from = source(pump(), "water", 0);
        row(FLUIDS, 1, 0);
        for (int i = 0; i < 6; i++) push(from);
        Device to = put(machine("water"), 1, -1);
        push(from);
        assertEquals(250, in(to));
    }

    private Why why(Device d) {
        return routes.get(0).view(at(1, 0, 0)).tanks().stream().filter(t -> t.device() == d).findFirst().orElseThrow().why();
    }

    @Test void theMeterSaysWhyEachOneIsAsItIs() {
        Device from = source(pump(), "water", 0);
        row(FLUIDS, 6, 0);
        Device ready = put(machine("water"), 1, -1);
        Device full = put(machine("water"), 2, -1);
        load(full, "water", 1_000);
        Device unused = put(machine("lava"), 3, -1);
        Device closed = put(machine("water"), 4, -1);
        face(closed, SOUTH, Faces.Mode.OFF);
        Device fixed = put(BIG, 5, -1);
        fixed.data(com.sack.rpgroll.utilities.fluid.TankType.FIXED, "lava");
        Device other = device(machine("water"), at(6, 0, -1), new UUID(0, 9));
        other.access = "PUBLIC";
        put(other);
        push(from);
        assertEquals(List.of(Why.GIVES, Why.READY, Why.FULL, Why.UNUSED, Why.CLOSED, Why.FIXED, Why.NO_PERMISSION),
                java.util.stream.Stream.of(from, ready, full, unused, closed, fixed, other).map(this::why).toList());
        FluidRoutes r = routes.get(0);
        assertEquals(List.of(6, 7, 0), List.of(r.view(at(1, 0, 0)).pieces(), r.view(at(1, 0, 0)).tanks().size(), r.view(at(1, 0, 0)).valves().size()));
        assertEquals(List.of(250L, 0L, 0L, 250L), List.of(r.given(from), r.received(from), r.given(ready), r.received(ready)));
        load(from, "water", 0);
        assertEquals(Why.NOTHING, why(ready));
        assertNull(r.view(at(9, 9, 9)));
        assertNull(routes.get(1).view(at(1, 0, 0)));   // por el de fluidos no va la experiencia
    }

    @Test void aMachineSaysWhatItWantsFromAConduit() {
        Device from = source(pump(), "water", 0);
        row(FLUIDS, 1, 0);
        boolean[] wants = {false};
        Device to = put(new Picky(() -> wants[0]), 1, -1);
        push(from);
        assertEquals(0, in(to));
        wants[0] = true;
        now += 100;
        push(from);
        assertEquals(250, in(to));
    }

    record Picky(java.util.function.BooleanSupplier wants) implements com.sack.rpgroll.utilities.machine.WorkMachine {
        @Override public String id() { return "picky"; }
        @Override public int tier() { return 1; }
        @Override public int inputSlots() { return 1; }
        @Override public int outputSlots() { return 1; }
        @Override public String menu() { return "m"; }
        @Override public List<TankSpec> tanks() { return List.of(new TankSpec(FluidRole.INPUT, 1_000)); }
        @Override public boolean pipeFluid(com.sack.rpgroll.utilities.api.DeviceView d, String fluid) { return wants.getAsBoolean(); }
    }


    @Test void theTrashOnlyGetsWhatNobodyHasRoomFor() {
        var type = new com.sack.rpgroll.utilities.store.TrashType(com.sack.rpgroll.utilities.block.TestBlocks.def("t", "{type: trash, tier: 1, of: fluid, rate: 25}"), () -> com.sack.rpgroll.utilities.block.BlockLook.of("t"), () -> CONFIG, () -> ITEMS, STACKS,
                new com.sack.rpgroll.utilities.store.TrashLog(org.mockito.Mockito.mock(com.sack.rpgroll.utilities.audit.AuditLog.class), STACKS::kind), d -> { });
        Device from = source(pump(), "water", 0);
        row(FLUIDS, 3, 0);
        Device bin = put(type, 1, -1);
        Device tank = put(BIG, 2, -1);
        push(from);
        assertEquals(List.of(250L, 0L), List.of(in(tank), in(bin)));
        load(tank, "water", 16_000);
        push(from);
        assertEquals(0, in(bin), "sin elegir");
        while (!"water".equals(type.fluid(bin))) type.nextFluid(bin, 1);
        load(tank, "water", 15_900);
        now += 100;
        push(from);
        assertEquals(List.of(16_000L, 150L), List.of(in(tank), in(bin)));
    }

    /** Lo que ya guarda un tanque no se tira, aunque dé al mismo conducto; ni una papelera pegada recibe de nadie. */
    @Test void aTankNeverEmptiesIntoTheTrash() {
        var type = new com.sack.rpgroll.utilities.store.TrashType(com.sack.rpgroll.utilities.block.TestBlocks.def("t", "{type: trash, tier: 1, of: fluid, rate: 25}"), () -> com.sack.rpgroll.utilities.block.BlockLook.of("t"), () -> CONFIG, () -> ITEMS, STACKS,
                new com.sack.rpgroll.utilities.store.TrashLog(org.mockito.Mockito.mock(com.sack.rpgroll.utilities.audit.AuditLog.class), STACKS::kind), d -> { });
        Device tank = source(BIG, "water", 0);
        row(FLUIDS, 2, 0);
        Device bin = put(type, 1, -1);
        Device beside = put(type, 0, 1);
        for (Device d : List.of(bin, beside)) while (!"water".equals(type.fluid(d))) type.nextFluid(d, 1);
        face(tank, SOUTH, Faces.Mode.OUT);
        push(tank);
        assertEquals(List.of(64_000L, 0L, 0L), List.of(in(tank), in(bin), in(beside)));
        Device well = source(pump(), "water", 5);
        face(well, SOUTH, Faces.Mode.OUT);
        Device near = put(type, 0, 6);
        while (!"water".equals(type.fluid(near))) type.nextFluid(near, 1);
        push(well);
        assertEquals(0, in(near));
    }

    @Test void theExperienceTankJoinsItsConduitAndTheUniversal() {
        var xpTank = new com.sack.rpgroll.utilities.fluid.TankType(com.sack.rpgroll.utilities.block.TestBlocks.def("tank_xp", "{type: tank, tier: 2, capacity: 64000, fluid: experience}"),
                () -> com.sack.rpgroll.utilities.block.BlockLook.of("tank_xp"), () -> CONFIG, () -> null, d -> { });
        Device t = put(xpTank, 1, 1);
        assertTrue(Pipes.part(t, Carry.FLUID, () -> CONFIG).isEmpty());
        assertTrue(Pipes.part(t, Carry.EXPERIENCE, () -> CONFIG).isPresent());
        assertEquals(0, t.fluids.fill("water", 100, false));
        assertEquals(100, t.fluids.fill("experience", 100, false));
        t.data("fluid", "water");
        assertEquals("experience", xpTank.fixed(t), "su archivo manda");
        Device from = source(BIG, "experience", 0);
        row(UNIVERSAL, 1, 0);
        push(from);
        assertEquals(350, in(t));
    }
}
