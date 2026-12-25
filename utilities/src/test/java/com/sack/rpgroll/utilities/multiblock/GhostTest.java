package com.sack.rpgroll.utilities.multiblock;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Device.Standing;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.multiblock.Multiblocks.Need;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GhostTest {
    private final Map<BlockPos, Need> missing = new LinkedHashMap<>();
    private final TreeSet<String> seen = new TreeSet<>();
    private boolean live = true;
    private final Ghost ghost = new Ghost(d -> Map.copyOf(missing), (d, p) -> "frame", d -> live, new Ghost.View() {
        @Override public Object show(Player p, BlockPos at, String piece, boolean blocked) {
            String s = p.getName() + " " + at.x() + " " + (blocked ? "rojo" : piece);
            assertEquals(true, seen.add(s), s);
            return s;
        }
        @Override public void hide(Object shown) { assertEquals(true, seen.remove(shown)); }
    });
    private final Player ana = player("ana");
    private final Player leo = player("leo");
    private final Device big = new Device(UUID.randomUUID(), MultiblocksTest.big(Pattern.parse(List.of(List.of("C##")), Map.of('#', "frame"))),
            new BlockPos("w", 0, 64, 0), UUID.randomUUID(), "TRUSTED", DeviceState.OFF, new HashMap<>(), new DeviceInventory(18, null));

    GhostTest() {
        missing.put(at(1), Need.MISSING);
        missing.put(at(2), Need.BLOCKED);
        big.standing = Standing.INCOMPLETE;
    }

    private static BlockPos at(int x) {
        return new BlockPos("w", x, 64, 0);
    }

    private static Player player(String name) {
        Player p = mock(Player.class);
        World w = mock(World.class);
        when(w.getName()).thenReturn("w");
        when(p.getName()).thenReturn(name);
        when(p.getUniqueId()).thenReturn(UUID.nameUUIDFromBytes(name.getBytes()));
        when(p.getWorld()).thenReturn(w);
        when(p.isConnected()).thenReturn(true);
        return p;
    }

    private void seconds(int n) {
        for (int i = 0; i < n; i++) ghost.tick();
    }

    @Test void onlyWhoAskedSeesItForAMinute() {
        ghost.show(ana, big);
        assertEquals("[ana 1 frame, ana 2 rojo]", seen.toString());
        seconds(30);
        ghost.show(leo, big);
        assertEquals(4, seen.size());
        seconds(30);
        assertEquals("[leo 1 frame, leo 2 rojo]", seen.toString());
        ghost.show(leo, big); // otra vez: empieza de nuevo, sin repetir nada
        seconds(59);
        assertEquals(2, seen.size());
        seconds(1);
        assertEquals(0, seen.size());
    }

    @Test void itFollowsWhatIsMissing() {
        ghost.show(ana, big);
        missing.remove(at(1));
        missing.put(at(2), Need.MISSING); // quitaron lo que estorbaba
        ghost.changed(big);
        assertEquals("[ana 2 frame]", seen.toString());
        missing.put(at(1), Need.FOREIGN);
        ghost.changed(big);
        assertEquals("[ana 1 rojo, ana 2 frame]", seen.toString());
        missing.clear();
        ghost.changed(big);
        assertEquals("[]", seen.toString());
        missing.put(at(1), Need.MISSING); // aún no estaba montada: puede volver a faltar
        ghost.changed(big);
        assertEquals("[ana 1 frame]", seen.toString());
        missing.clear();
        big.standing = Standing.WHOLE;
        ghost.changed(big);
        missing.put(at(1), Need.MISSING);
        ghost.changed(big);
        assertEquals("[]", seen.toString()); // completa: se acabó
    }

    @Test void itGoesAwayWithThePlayerTheWorldOrTheMachine() {
        ghost.show(ana, big);
        when(ana.isConnected()).thenReturn(false);
        seconds(1);
        assertEquals("[]", seen.toString());
        ghost.show(leo, big);
        World other = mock(World.class);
        when(other.getName()).thenReturn("nether");
        when(leo.getWorld()).thenReturn(other);
        seconds(1);
        assertEquals("[]", seen.toString());
        Player eva = player("eva");
        ghost.show(eva, big);
        live = false;
        seconds(1);
        assertEquals("[]", seen.toString());
        live = true;
        ghost.show(eva, big);
        ghost.clear();
        assertEquals("[]", seen.toString());
    }
}
