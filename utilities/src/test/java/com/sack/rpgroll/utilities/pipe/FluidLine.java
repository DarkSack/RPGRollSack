package com.sack.rpgroll.utilities.pipe;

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
import com.sack.rpgroll.utilities.world.FakeWorld;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;

import static com.sack.rpgroll.utilities.pipe.PipeFixture.*;

/** Una fila de conductos con el empuje de verdad: 250 mB por cara. */
abstract class FluidLine {
    static final int SOUTH = 1;
    static final int EAST = 2;
    static final int WEST = 3;
    static final DeviceType BIG = new TankType(TestBlocks.def("tank", "{type: tank, tier: 1, capacity: 16000}"), () -> BlockLook.of("tank"),
            () -> CONFIG, () -> null, d -> { });

    final ChunkIndex index = new ChunkIndex();
    final DeviceGrid grid = new DeviceGrid(d -> Pipes.part(d, Carry.FLUID, () -> CONFIG), Pipes::closed, Pipes::apart);
    final DeviceGrid xp = new DeviceGrid(d -> Pipes.part(d, Carry.EXPERIENCE, () -> CONFIG), Pipes::closed, Pipes::apart);
    final List<List<Device>> moved = new ArrayList<>();
    long now;
    final FakeWorld world = new FakeWorld();
    final Valves valves = new Valves(world, () -> now);
    final Crossings crossings = crossings(world, () -> now);
    BiPredicate<Device, Device> mutual = (a, b) -> a.owner.equals(b.owner);
    final List<FluidRoutes> routes = List.of(routes(Carry.FLUID, grid), routes(Carry.EXPERIENCE, xp));
    final ItemPusher pusher = new ItemPusher(index, (a, b) -> mutual.test(a, b), (a, b) -> moved.add(List.of(a, b)),
            new FluidPusher(() -> CONFIG, tier -> 250, routes));

    private FluidRoutes routes(Carry c, DeviceGrid g) {
        return new FluidRoutes(c, g, (a, b) -> mutual.test(a, b), (a, b) -> moved.add(List.of(a, b)), () -> now, valves, crossings);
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
}
