package com.sack.rpgroll.utilities.network;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DeviceGridTest {
    /** «t» une, «d» cuelga, lo demás no entra. */
    record Kind(String id) implements DeviceType {
        @Override public int tier() { return 0; }
        @Override public Material carrier() { return null; }
    }

    final DeviceGrid grid = new DeviceGrid(d -> switch (d.type.id()) {
        case "t" -> Optional.of(new DeviceGrid.Part(EnergyRole.CABLE, 0));
        case "d" -> Optional.of(new DeviceGrid.Part(EnergyRole.CONSUMER, 0));
        default -> Optional.empty();
    }, d -> d.data("shut") == null ? 0 : 1 << Integer.parseInt(d.data("shut")));
    final List<BlockPos> changes = new ArrayList<>();

    private Device put(String kind, int x) {
        Device d = new Device(UUID.randomUUID(), new Kind(kind), new BlockPos("w", x, 0, 0), new UUID(0, 1), "PRIVATE",
                DeviceState.OFF, new HashMap<>(), new DeviceInventory(0, null));
        grid.activate(d);
        return d;
    }

    private Set<BlockPos> hanging(Device tube) {
        return grid.graph().networkOf(tube.pos).orElseThrow().consumers();
    }

    @Test void whatIsNotPartOfItStaysOut() {
        grid.onChange(changes::add);
        long before = grid.version();
        Device other = put("x", 0);
        assertNull(grid.at(other.pos));
        assertEquals(before, grid.version());
        assertEquals(List.of(), changes);
        Device tube = put("t", 1);
        assertSame(tube, grid.at(tube.pos));
        assertTrue(grid.version() > before);
        assertEquals(List.of(tube.pos), changes);
    }

    @Test void theVersionGoesUpWhenSomethingLeaves() {
        Device tube = put("t", 0);
        long in = grid.version();
        grid.deactivate(tube);
        assertTrue(grid.version() > in);
        long out = grid.version();
        grid.deactivate(tube);
        grid.recheck();
        assertEquals(out, grid.version());
    }

    @Test void theClosedFaceDoesNotJoin() {
        Device tube = put("t", 0);
        Device open = put("d", 1);
        assertEquals(Set.of(open.pos), hanging(tube));
        open.data("shut", "3");                          // al oeste, donde está el tubo
        assertEquals(Set.of(open.pos), hanging(tube));   // hasta que se mira
        grid.recheck();
        assertEquals(Set.of(), hanging(tube));
        open.data("shut", "2");
        grid.recheck();
        assertEquals(Set.of(open.pos), hanging(tube));
        grid.deactivate(tube);
        assertTrue(grid.graph().networksOf(open.pos).isEmpty());
    }

    @Test void changingTheAccessIsSeenOnTheNextCheck() {
        grid.access((who, owner, access) -> who.equals(owner) || "PUBLIC".equals(access), () -> 0);
        Device tube = put("t", 0);
        Device mine = put("d", 1);
        mine.access = "PUBLIC";
        long before = grid.version();
        grid.recheck();
        assertTrue(grid.version() > before);
        long after = grid.version();
        grid.recheck();
        assertEquals(after, grid.version());
        assertEquals(Set.of(mine.pos), hanging(tube));
    }

    @Test void whatIsApartKeepsItsOwnNetwork() {
        DeviceGrid g = new DeviceGrid(d -> Optional.of(new DeviceGrid.Part(d.type.id().equals("d") ? EnergyRole.CONSUMER : EnergyRole.CABLE, 0)),
                d -> 0, d -> d.type.id().equals("v"));
        List<Device> row = new ArrayList<>();
        for (String k : List.of("t", "v", "t", "v", "d")) {
            Device d = new Device(UUID.randomUUID(), new Kind(k), new BlockPos("w", row.size(), 0, 0), new UUID(0, 1), "PRIVATE",
                    DeviceState.OFF, new HashMap<>(), new DeviceInventory(0, null));
            row.add(d);
            g.activate(d);
        }
        assertEquals(4, row.stream().limit(4).flatMap(d -> g.graph().networksOf(d.pos).stream()).distinct().count());
        assertEquals(Set.of(row.get(4).pos), g.graph().networkOf(row.get(3).pos).orElseThrow().consumers());
        assertTrue(g.borders(row.get(0).pos, row.get(1).pos));
        assertTrue(g.borders(row.get(1).pos, row.get(2).pos));
        assertFalse(g.borders(row.get(3).pos, row.get(4).pos)); // cuelga de ella: no hay nada que cruzar
        assertEquals(Set.of(row.get(1).pos, row.get(3).pos), g.apart());
        g.access((who, owner, access) -> false, () -> 0);
        assertFalse(g.borders(row.get(0).pos, row.get(1).pos));
        g.deactivate(row.get(1));
        assertEquals(Set.of(row.get(3).pos), g.apart());
    }

    /** Como un puente: une, pero solo por su frente. */
    @Test void severalFacesCanBeClosed() {
        DeviceGrid g = new DeviceGrid(d -> Optional.of(new DeviceGrid.Part(EnergyRole.CABLE, 0)),
                d -> d.data("front") == null ? 0 : 63 & ~(1 << Integer.parseInt(d.data("front"))));
        List<Device> row = new ArrayList<>();
        for (int x = 0; x < 3; x++) {
            Device d = new Device(UUID.randomUUID(), new Kind("t"), new BlockPos("w", x, 0, 0), new UUID(0, 1), "PRIVATE",
                    DeviceState.OFF, new HashMap<>(), new DeviceInventory(0, null));
            if (x == 1) d.data("front", "2");
            row.add(d);
            g.activate(d);
        }
        assertEquals(2, g.graph().networks().size());
        assertEquals(g.graph().networkOf(row.get(2).pos), g.graph().networkOf(row.get(1).pos)); // la de delante
        row.get(1).data("front", "3");
        g.recheck();
        assertEquals(2, g.graph().networks().size());
        assertEquals(g.graph().networkOf(row.get(0).pos), g.graph().networkOf(row.get(1).pos));
    }
}
