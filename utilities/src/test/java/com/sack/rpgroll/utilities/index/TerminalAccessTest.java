package com.sack.rpgroll.utilities.index;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.index.TerminalAccess.Right;
import com.sack.rpgroll.utilities.pipe.IndexerType;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TerminalAccessTest {
    static final IndexerType TERMINAL = new IndexerType(TestBlocks.def("terminal_storage", "{type: terminal, tier: 3}"), () -> BlockLook.of("terminal_storage"));
    static final IndexerType INDEXER = new IndexerType(TestBlocks.def("indexer", "{type: indexer, tier: 4}"), () -> BlockLook.of("indexer"));

    private final UUID owner = UUID.randomUUID();
    private final ChunkIndex index = new ChunkIndex();
    private final Set<UUID> users = new HashSet<>();
    private final Set<BlockPos> open = new HashSet<>();
    private final TerminalAccess access = new TerminalAccess((p, d) -> users.contains(p.getUniqueId()), (p, at) -> open.contains(at), index);
    private final Device terminal = device(TERMINAL, 0, owner);
    private final Device own = device(INDEXER, 1, owner);
    private final Device other = device(INDEXER, 2, UUID.randomUUID());
    private final BlockPos chest = new BlockPos("w", 3, 0, 0);

    private Device device(DeviceType t, int x, UUID who) {
        Device d = new Device(UUID.randomUUID(), t, new BlockPos("w", x, 0, 0), who, "PRIVATE", DeviceState.OFF, new HashMap<>(), new DeviceInventory(0, new FakeStacks()));
        index.put(d);
        return d;
    }

    private Player player(UUID id, boolean permission) {
        Player p = mock(Player.class);
        when(p.getUniqueId()).thenReturn(id);
        when(p.hasPermission("rpgutilities.machine.use")).thenReturn(permission);
        return p;
    }

    private Set<Right> all(Player p, Device d) {
        Set<Right> out = EnumSet.noneOf(Right.class);
        for (Right r : Right.values()) if (access.may(p, d, r)) out.add(r);
        return out;
    }

    @Test void whoCanDoWhat() {
        Player ana = player(UUID.randomUUID(), true);
        assertEquals(Set.of(), all(ana, terminal));
        TerminalAccess.set(terminal, ana.getUniqueId(), EnumSet.of(Right.SEE, Right.PUT));
        assertEquals(EnumSet.of(Right.SEE, Right.PUT), all(ana, terminal));
        users.add(ana.getUniqueId());
        assertEquals(EnumSet.of(Right.SEE, Right.PUT), all(ana, terminal), "la lista también quita a quien tiene confianza");
        TerminalAccess.set(terminal, ana.getUniqueId(), EnumSet.of(Right.PUT, Right.TAKE));
        assertEquals(Set.of(), all(ana, terminal), "sin mirar, nada");
        TerminalAccess.set(terminal, ana.getUniqueId(), null);
        assertEquals(EnumSet.allOf(Right.class), all(ana, terminal));
        assertTrue(TerminalAccess.people(terminal).isEmpty());
        assertNull(terminal.data("people"));
    }

    /** Una lista de antes de que se pudiera pedir: nadie en ella puede; quien tiene confianza y no está, sí. */
    @Test void anOldListLetsNobodyOrder() {
        Player ana = player(UUID.randomUUID(), true);
        terminal.data("people", ana.getUniqueId() + ":spt");
        assertEquals(EnumSet.of(Right.SEE, Right.PUT, Right.TAKE), all(ana, terminal));
        Player leo = player(UUID.randomUUID(), true);
        users.add(leo.getUniqueId());
        assertTrue(access.may(leo, terminal, Right.ORDER));
        TerminalAccess.set(terminal, ana.getUniqueId(), EnumSet.of(Right.SEE, Right.ORDER));
        assertTrue(access.may(ana, terminal, Right.ORDER));
        assertFalse(access.may(ana, terminal, Right.TAKE));
        assertEquals(ana.getUniqueId() + ":so", terminal.data("people"));
    }

    @Test void theOwnerIgnoresTheListAndNobodySkipsThePermission() {
        users.add(owner);
        TerminalAccess.set(terminal, owner, EnumSet.noneOf(Right.class));
        assertEquals(EnumSet.allOf(Right.class), all(player(owner, true), terminal));
        Player ana = player(UUID.randomUUID(), false);
        TerminalAccess.set(terminal, ana.getUniqueId(), EnumSet.allOf(Right.class));
        assertEquals(Set.of(), all(ana, terminal));
    }

    @Test void whatEachOneReaches() {
        Player listed = player(UUID.randomUUID(), true);
        Player trusted = player(UUID.randomUUID(), true);
        TerminalAccess.set(terminal, listed.getUniqueId(), EnumSet.allOf(Right.class));
        users.add(trusted.getUniqueId());
        for (Player p : new Player[]{listed, trusted}) {
            open.clear();
            assertEquals(p == listed, access.reaches(p, terminal, own.pos));
            assertFalse(access.reaches(p, terminal, other.pos));
            assertFalse(access.reaches(p, terminal, chest));
            open.addAll(Set.of(own.pos, other.pos, chest));
            assertTrue(access.reaches(p, terminal, own.pos) && access.reaches(p, terminal, other.pos) && access.reaches(p, terminal, chest));
        }
    }

    @Test void anIndexerHasNoList() {
        Player ana = player(UUID.randomUUID(), true);
        own.data("people", ana.getUniqueId() + ":spt");
        assertTrue(TerminalAccess.people(own).isEmpty());
        assertEquals(Set.of(), all(ana, own));
        assertFalse(access.reaches(ana, own, terminal.pos));
    }

    @Test void theyAreKeptInOrderAndUpToAMaximum() {
        UUID first = UUID.randomUUID();
        for (int i = 0; i < TerminalAccess.MAX; i++) assertTrue(TerminalAccess.set(terminal, i == 0 ? first : UUID.randomUUID(), EnumSet.of(Right.SEE)));
        assertFalse(TerminalAccess.set(terminal, UUID.randomUUID(), EnumSet.of(Right.SEE)));
        assertTrue(TerminalAccess.set(terminal, first, EnumSet.noneOf(Right.class)), "cambiar a uno que ya está sí");
        Map<UUID, Set<Right>> all = TerminalAccess.people(terminal);
        assertEquals(TerminalAccess.MAX, all.size());
        assertEquals(first, all.keySet().iterator().next());
        terminal.data("people", "roto;x:s;" + first + ":t;:");
        assertEquals(Map.of(first, EnumSet.of(Right.TAKE)), TerminalAccess.people(terminal));
    }
}
