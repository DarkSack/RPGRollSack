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
    }, d -> d.data("shut") == null ? -1 : Integer.parseInt(d.data("shut")));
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
}
