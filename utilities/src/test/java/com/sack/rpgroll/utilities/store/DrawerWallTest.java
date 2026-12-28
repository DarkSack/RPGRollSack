package com.sack.rpgroll.utilities.store;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.ChunkKey;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DrawerWallTest extends StoreFixture {
    private final ChunkIndex index = new ChunkIndex();
    private final UUID owner = new UUID(0, 1);
    private long now;
    private final DrawerWall wall = new DrawerWall(index, (a, b) -> a.owner.equals(b.owner), () -> now);
    private final DrawerType drawer = single();
    private final ControllerType type = new ControllerType(TestBlocks.def("c", "{type: drawer_controller, tier: 2}"), () -> BlockLook.of("c"), wall, stacks);

    private Device put(DeviceType t, int x, int y, int z, UUID who) {
        Device d = new Device(UUID.randomUUID(), t, new BlockPos("w", x, y, z), who, "PRIVATE", DeviceState.OFF, new HashMap<>(), new DeviceInventory(0, stacks));
        index.put(d);
        wall.changed();
        return d;
    }

    private Device at(int x, int y, int z) { return put(drawer, x, y, z, owner); }

    private Device controller(int x) { return put(type, x, 0, 0, owner); }

    @Test void theOnesInAChainAndNotTheDiagonal() {
        Device c = controller(0);
        Device a = at(1, 0, 0);
        Device b = at(2, 0, 0);
        Device up = at(2, 1, 0);
        at(-1, 1, 0);
        at(4, 0, 0);
        assertEquals(List.of(a, b, up), wall.of(c));
    }

    @Test void sixteenBlocksAndNoMore() {
        Device c = controller(0);
        for (int x = 1; x <= 18; x++) at(x, 0, 0);
        assertEquals(16, wall.of(c).size());
        assertEquals(List.of(new ChunkKey("w", 0, 0), new ChunkKey("w", 1, 0)), wall.pieces(c).getLast().way());
    }

    @Test void aHundredAndTwentyEightTheNearestFirst() {
        Device c = controller(0);
        for (int x = 1; x <= 15; x++) for (int y = 0; y < 10; y++) at(x, y, 0);
        List<Device> all = wall.of(c);
        assertEquals(128, all.size());
        assertEquals(128, new java.util.HashSet<>(all).size());
        assertEquals(1, all.getFirst().pos.x());
    }

    @Test void someoneElsesIsOutAndCutsTheWay() {
        Device c = controller(0);
        Device a = at(1, 0, 0);
        put(drawer, 2, 0, 0, new UUID(0, 9));
        at(3, 0, 0);
        assertEquals(List.of(a), wall.of(c));
    }

    @Test void takingOutTheMiddleOneSplitsTheWall() {
        Device c = controller(0);
        Device a = at(1, 0, 0);
        Device mid = at(2, 0, 0);
        at(3, 0, 0);
        assertEquals(3, wall.of(c).size());
        mid.busy = true; // se está rompiendo: ya no cuenta, aunque nadie haya avisado
        assertFalse(wall.of(c).contains(mid));
        index.remove(mid.id);
        wall.changed();
        assertEquals(List.of(a), wall.of(c));
    }

    @Test void aChangeOfTrustIsSeenLater() {
        boolean[] trusted = {true};
        DrawerWall w = new DrawerWall(index, (a, b) -> trusted[0], () -> now);
        Device c = controller(0);
        at(1, 0, 0);
        assertEquals(1, w.of(c).size());
        trusted[0] = false;
        now += 100;
        assertEquals(0, w.of(c).size());
    }

    @Test void theControllerIsAllItsDrawersTogether() {
        Device c = controller(0);
        Device a = at(1, 0, 0);
        Device b = at(2, 0, 0);
        Device high = at(3, 0, 0);
        a.bins.add(0, of("STONE", 1), 2040, false);
        b.bins.add(0, of("DIRT", 1), 5, false);
        high.bins.add(0, of("STONE", 1), 2046, false);
        StorePriority.cycle(high);
        assertEquals(3, type.slots(c));
        assertEquals("DIRT", stacks.kind(type.item(c, 1)));
        assertEquals(4086, type.count(c, of("STONE", 1)));
        assertEquals(6, type.insert(c, of("STONE", 6), true));
        assertEquals(6, type.insert(c, of("STONE", 6), false));
        assertEquals(List.of(2044L, 2048L), List.of(a.bins.amount(0), high.bins.amount(0)));
        assertEquals(0, type.insert(c, of("GOLD", 6), false));
        assertEquals(5, type.take(c, 1, 64));
        assertEquals(0, type.take(c, 7, 64));
        assertEquals(0, type.amount(c, 7));
    }

    /** Un clic con algo en la mano guarda lo que ya tiene cajón, menos la barra. */
    @Test void aClickStowsWhatAlreadyHasADrawer() {
        Device c = controller(0);
        Device a = at(1, 0, 0);
        Device other = at(2, 0, 0);
        a.bins.add(0, of("STONE", 1), 2000, false);
        mine[0] = of("STONE", 64);
        mine[9] = of("STONE", 40);
        mine[20] = of("STONE", 20);
        mine[21] = of("DIRT", 7);
        PlayerSaves saves = new PlayerSaves(() -> { }, org.mockito.Mockito.mock(com.sack.rpgroll.utilities.audit.AuditLog.class), stacks::kind);
        DrawerClicks clicks = new DrawerClicks(stacks, () -> now, saves);
        assertEquals(48, clicks.stow(player, wall.of(c)));
        assertEquals(2048, a.bins.amount(0));
        assertEquals(64 + 12, has("STONE"));
        assertEquals(7, has("DIRT"));
        assertEquals(64, mine[0].getAmount());
        assertTrue(other.bins.free(0));
        assertFalse(saves.saved(player));
        assertEquals(0, clicks.stow(player, wall.of(c)));
    }
}
