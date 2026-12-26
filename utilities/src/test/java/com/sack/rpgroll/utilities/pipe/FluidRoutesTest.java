package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.FluidRole;
import com.sack.rpgroll.utilities.api.TankSpec;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceRow.FluidAmount;
import com.sack.rpgroll.utilities.fluid.FluidPusher;
import com.sack.rpgroll.utilities.fluid.TankType;
import com.sack.rpgroll.utilities.machine.Faces;
import com.sack.rpgroll.utilities.machine.ItemPusher;
import com.sack.rpgroll.utilities.network.DeviceGrid;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiPredicate;

import static com.sack.rpgroll.utilities.pipe.PipeFixture.*;
import static org.junit.jupiter.api.Assertions.*;

/** El reparto por la red de una cara, con el empuje de verdad: 250 mB por cara. */
class FluidRoutesTest {
    static final int SOUTH = 1;
    static final int EAST = 2;
    static final int WEST = 3;
    static final DeviceType BIG = new TankType(TestBlocks.def("tank", "{type: tank, tier: 1, capacity: 16000}"), () -> BlockLook.of("tank"),
            () -> CONFIG, () -> null, d -> { });

    final ChunkIndex index = new ChunkIndex();
    final DeviceGrid grid = new DeviceGrid(d -> Pipes.part(d, Carry.FLUID, () -> CONFIG), Pipes::closed);
    final DeviceGrid xp = new DeviceGrid(d -> Pipes.part(d, Carry.EXPERIENCE, () -> CONFIG), Pipes::closed);
    final List<List<Device>> moved = new ArrayList<>();
    long now;
    BiPredicate<Device, Device> mutual = (a, b) -> a.owner.equals(b.owner);
    final ItemPusher pusher = new ItemPusher(index, (a, b) -> mutual.test(a, b), (a, b) -> moved.add(List.of(a, b)),
            new FluidPusher(() -> CONFIG, tier -> 250, List.of(routes(Carry.FLUID, grid), routes(Carry.EXPERIENCE, xp))));

    private FluidRoutes routes(Carry c, DeviceGrid g) {
        return new FluidRoutes(c, g, (a, b) -> mutual.test(a, b), (a, b) -> moved.add(List.of(a, b)), () -> now);
    }

    Device put(DeviceType t, int x, int z) { return put(device(t, x, 0, z)); }

    Device put(Device d) {
        index.put(d);
        grid.activate(d);
        xp.activate(d);
        return d;
    }

    static DeviceType machine(String... fluids) { return wet(18, List.of(fluids)::contains, new TankSpec(FluidRole.INPUT, 1_000)); }

    static DeviceType pump() { return wet(9, f -> true, new TankSpec(FluidRole.OUTPUT, 64_000)); }

    static void load(Device d, String fluid, long n) { d.fluids.load(Map.of(0, new FluidAmount(fluid, n))); }

    static void face(Device d, int face, Faces.Mode mode) { while (Faces.mode(d, face) != mode) Faces.cycle(d, face); }

    /** Origen al oeste de una fila de conductos en z = 0. */
    Device source(DeviceType t, String fluid, int z) {
        Device d = put(t, 0, z);
        load(d, fluid, 64_000);
        face(d, EAST, Faces.Mode.OUT);
        return d;
    }

    void row(DeviceType conduit, int to, int z) { for (int x = 1; x <= to; x++) put(conduit, x, z); }

    void push(Device... from) {
        for (Device d : from) pusher.push(d);
        now += 10;
    }

    static long in(Device d) { return d.fluids.amount(0); }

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
}
