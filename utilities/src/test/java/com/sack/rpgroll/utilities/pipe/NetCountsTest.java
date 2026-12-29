package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.index.FarChests;
import com.sack.rpgroll.utilities.index.NetCounts;
import com.sack.rpgroll.utilities.store.MonitorType;
import com.sack.rpgroll.utilities.world.ZoneWorld;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.OptionalLong;
import java.util.UUID;

import static com.sack.rpgroll.utilities.pipe.PipeFixture.*;
import static org.bukkit.Material.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

/** Lo que cuentan los monitores: la red de {@link FarFixture}, con un cofre a cada lado. */
class NetCountsTest extends FarFixture {
    private static final OptionalLong UNKNOWN = OptionalLong.empty();
    private final MonitorType type = new MonitorType(TestBlocks.def("storage_monitor", "{type: monitor, tier: 2}"), () -> BlockLook.of("storage_monitor"),
            (d, s) -> UNKNOWN, mock(ZoneWorld.class), () -> ITEMS, STACKS, d -> { });
    private NetCounts counts;

    private NetCounts counts() { return counts(memory); }

    private NetCounts counts(FarChests far) {
        return counts = new NetCounts(nets, chests, (a, b) -> a.owner.equals(b.owner), world, () -> ITEMS, STACKS, STACKS::kind, () -> 0, far);
    }

    private Device monitor(int x, UUID owner) {
        Device d = new Device(UUID.randomUUID(), type, at(x, 0, -1), owner, "PRIVATE", DeviceState.OFF, new HashMap<>(), new DeviceInventory(0, STACKS));
        grid.activate(d);
        index.put(d);
        row(d.id);
        counts.arrived(d);
        return d;
    }

    /** Un recuento entero, con lo que llegue de la base. */
    private void round() {
        counts.tick(100, 1_000);
        db.submit(c -> null).join();
        main.drain();
    }

    private OptionalLong of(Device d, Material m) { return counts.of(d, "k:" + m.name()); }

    @Test void theWholeNetwork() {
        counts();
        Device m = monitor(3, OWNER);
        assertEquals(UNKNOWN, of(m, STONE));
        round();
        round();
        assertEquals(OptionalLong.of(5), of(m, STONE));
        assertEquals(OptionalLong.of(70), of(m, IRON_INGOT));
        assertEquals(OptionalLong.of(0), of(m, GOLD_INGOT));
        boxes.get(near)[1] = EndFixture.of(STONE, 10);
        counts.tick(99, 1_000);
        assertEquals(OptionalLong.of(5), of(m, STONE), "cada cinco segundos");
        round();
        assertEquals(OptionalLong.of(15), of(m, STONE));
    }

    @Test void oneReadForAllThoseOfTheSameOwner() {
        counts(null);
        Device d = drive(at(2, 1, 0), "disk_1k");
        for (int x = 3; x < 13; x++) monitor(x, OWNER);
        nets.forget();
        storesRead = 0;
        round();
        assertEquals(1, storesRead);
        disks.type.insert(d, EndFixture.of(STONE, 1), false);
        round();
        assertEquals(2, storesRead);
        Device other = monitor(13, new UUID(0, 2));
        round();
        assertEquals(OptionalLong.of(5), of(other, STONE), "la unidad no es suya, el cofre se puede romper");
        counts.left(other);
        assertEquals(UNKNOWN, of(other, STONE));
    }

    @Test void withoutMonitorsNothingIsRead() {
        counts(null);
        drive(at(2, 1, 0), "disk_1k");
        nets.forget();
        round();
        round();
        assertEquals(0, storesRead);
        assertEquals(0, world.asked);
    }

    /** Irse no cambia la cuenta. */
    @Test void whatIsNotLoadedCountsAsItWas() {
        counts();
        Device m = monitor(3, OWNER);
        look(m);
        round();
        round();
        assertEquals(OptionalLong.of(70), of(m, IRON_INGOT));
        unload(far);
        nets.forget();
        counts.tick(100, 1_000);                        // lo recordado aún no llegó de la base
        assertEquals(UNKNOWN, of(m, IRON_INGOT));
        db.submit(c -> null).join();
        main.drain();
        round();
        assertEquals(OptionalLong.of(70), of(m, IRON_INGOT));
        assertEquals(OptionalLong.of(5), of(m, STONE));
    }

    @Test void aChestNobodyCouldBeAskedAboutLeavesItHalfDone() {
        counts(null);
        world.online = false;
        Device m = monitor(3, OWNER);
        round();
        assertEquals(UNKNOWN, of(m, STONE));
        world.online = true;
        world.locked.add(far);
        round();
        assertEquals(OptionalLong.of(5), of(m, STONE));
        assertEquals(OptionalLong.of(0), of(m, IRON_INGOT), "el que no puede romper no cuenta");
        world.online = false;
        for (int i = 0; i < 30; i++) round();
        assertEquals(OptionalLong.of(5), of(m, STONE), "vale lo que se le contestó la última vez");
        world.online = true;
        world.locked.clear();
        for (int i = 0; i < 13; i++) round();
        assertEquals(OptionalLong.of(70), of(m, IRON_INGOT), "se vuelve a preguntar");
    }

    /** Recién cargada, una unidad tarda un momento en encenderse. */
    @Test void aDriveThatIsStillStartingLeavesItHalfDone() {
        counts(null);
        Device d = drive(at(2, 1, 0), "disk_1k");
        disks.type.insert(d, EndFixture.of(DIRT, 9), false);
        Device m = monitor(3, OWNER);
        nets.forget();
        d.setState(DeviceState.OFF);
        round();
        assertEquals(UNKNOWN, of(m, STONE));
        disks.type.tick(d, 1);
        round();
        assertEquals(OptionalLong.of(10), of(m, DIRT));
        d.setState(DeviceState.NO_ENERGY);
        round();
        assertEquals(OptionalLong.of(1), of(m, DIRT), "sin energía no se podría sacar");
    }

    @Test void aCutNetworkCountsApart() {
        counts(null);
        Device m = monitor(3, OWNER);
        Device b = monitor(18, OWNER);
        round();
        grid.deactivate(grid.at(at(10, 0, 0)));
        nets.forget();
        round();
        assertEquals(OptionalLong.of(0), of(m, IRON_INGOT));
        assertEquals(OptionalLong.of(70), of(b, IRON_INGOT));
        assertEquals(OptionalLong.of(0), of(b, STONE));
    }
}
