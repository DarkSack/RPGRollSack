package com.sack.rpgroll.utilities.disk;

import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.disk.DiskRepository.Row;
import com.sack.rpgroll.utilities.disk.DiskStore.Ticket;
import com.sack.rpgroll.utilities.disk.DriveClicks.Did;
import com.sack.rpgroll.utilities.store.PlayerSaves;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class DriveClicksTest {
    private final FakeStacks stacks = new FakeStacks();
    /** Lo que la base tiene, y las preguntas que aún no contestó. */
    private final Map<UUID, Row> base = new HashMap<>();
    private final List<Runnable> asked = new ArrayList<>();
    private boolean slow;
    private final DiskRepository repo = mock(DiskRepository.class);
    private final AuditLog audit = mock(AuditLog.class);
    private final List<String> order = new ArrayList<>();
    private final PlayerSaves saves = new PlayerSaves(() -> order.add("base"), audit, stacks::kind);
    private final DiskFixture f = new DiskFixture(stacks, repo, Runnable::run, d -> { });
    private boolean standing = true;
    private final DriveClicks clicks = new DriveClicks(f.store, f.items, stacks, saves, audit, d -> standing);
    private final ItemStack[] mine = new ItemStack[36];
    private final Player player = player("Sack", mine);
    private final List<Did> did = new ArrayList<>();
    private final Device drive;

    DriveClicksTest() {
        when(repo.inside(any())).thenReturn(CompletableFuture.completedFuture(List.of()));
        when(repo.byId(any())).thenAnswer(i -> {
            CompletableFuture<Optional<Row>> out = new CompletableFuture<>();
            Runnable answer = () -> out.complete(Optional.ofNullable(base.get(i.<UUID>getArgument(0))));
            if (slow) asked.add(answer); else answer.run();
            return out;
        });
        drive = f.drive(new BlockPos("w", 0, 64, 0), UUID.randomUUID());
        f.touched.clear();
    }

    private Player player(String name, ItemStack[] slots) {
        Player p = mock(Player.class);
        PlayerInventory inv = mock(PlayerInventory.class);
        when(inv.getStorageContents()).thenAnswer(i -> slots.clone());
        when(inv.getItem(anyInt())).thenAnswer(i -> slots[i.<Integer>getArgument(0)]);
        doAnswer(i -> slots[i.<Integer>getArgument(0)] = i.getArgument(1)).when(inv).setItem(anyInt(), any());
        when(p.getInventory()).thenReturn(inv);
        when(p.getName()).thenReturn(name);
        when(p.getUniqueId()).thenReturn(UUID.nameUUIDFromBytes(name.getBytes()));
        when(p.isConnected()).thenReturn(true);
        doAnswer(i -> order.add(name)).when(p).saveData();
        return p;
    }

    /** Uno con 5 de piedra que la base tiene fuera de cualquier unidad. */
    private Ticket saved() {
        Ticket t = new Ticket(UUID.randomUUID(), "llave");
        base.put(t.id(), new Row(t.id(), "disk_1k", t.key(), null, null, null, true, Map.of(0, new com.sack.rpgroll.utilities.device.DeviceRow.BinAmount(stacks.toBytes(stacks.of("STONE", 1)), 5))));
        return t;
    }

    private Did put(int slot) {
        did.clear();
        clicks.put(player, drive, slot, did::add);
        return did.isEmpty() ? null : did.getFirst();
    }

    @Test void aBlankOneGoesInOneAtATime() {
        mine[3] = stacks.withAmount(f.disk("disk_1k"), 3);
        assertEquals(Did.PUT, put(3));
        assertEquals(2, mine[3].getAmount());
        assertEquals(1, drive.inventory.get(0).getAmount());
        assertEquals("disk_1k", f.type.kind(drive, 0));
        assertEquals(Did.NOTHING, put(4));
        mine[4] = stacks.of("STONE", 5);
        assertEquals(Did.NOTHING, put(4));
        verify(repo, never()).byId(any());
    }

    @Test void oneWithANumberAsksTheBase() {
        mine[0] = f.disk("disk_1k", saved());
        assertEquals(Did.PUT, put(0));
        assertTrue(stacks.empty(mine[0]));
        f.type.tick(drive, 1);
        assertEquals(Map.of("STONE", 5L), f.all(drive));
        mine[0] = f.disk("disk_1k", new Ticket(UUID.randomUUID(), "x"));
        assertEquals(Did.UNKNOWN, put(0));
        assertFalse(stacks.empty(mine[0]));
    }

    /** Mientras la base contesta, el disco se fue de la casilla, la unidad se rompió, o se llenó. */
    @Test void whatChangedMeanwhileMovesNothing() {
        slow = true;
        Ticket t = saved();
        ItemStack item = f.disk("disk_1k", t);
        mine[0] = item;
        assertNull(put(0));
        mine[0] = null;
        asked.removeFirst().run();
        assertEquals(List.of(Did.GONE), did);
        assertTrue(stacks.empty(drive.inventory.get(0)));
        mine[0] = item;
        standing = false;
        assertEquals(Did.GONE, put(0));
        standing = true;
        for (int i = 1; i <= 8; i++) mine[i] = f.disk("disk_64");
        for (int i = 1; i <= 8; i++) assertEquals(Did.PUT, put(i));
        assertEquals(Did.NO_ROOM, put(0));
        assertSame(item, mine[0]);
    }

    @Test void ofTwoCopiesOnlyOneGoesIn() {
        slow = true;
        Ticket t = saved();
        ItemStack[] theirs = new ItemStack[36];
        Player other = player("Otro", theirs);
        mine[0] = f.disk("disk_1k", t);
        theirs[0] = f.disk("disk_1k", t);
        List<Did> second = new ArrayList<>();
        clicks.put(player, drive, 0, did::add);
        clicks.put(other, drive, 0, second::add);
        asked.forEach(Runnable::run);
        assertEquals(List.of(Did.PUT), did);
        assertEquals(List.of(Did.INSIDE), second);
        assertFalse(stacks.empty(theirs[0]));
        verify(audit).record("Otro", "disk.copy", t.id().toString(), "INSIDE");
        assertEquals(Did.TOOK, clicks.take(player, drive, 0));
        clicks.put(other, drive, 0, second::add);
        assertEquals(Did.COPY, second.getLast(), "salió con otra llave");
        assertEquals(Did.PUT, put(0), "y la buena sigue valiendo");
    }

    @Test void takingOneOutChangesItsKeyAndSavesTheDriveBeforeThePlayer() {
        Ticket t = saved();
        mine[0] = f.disk("disk_1k", t);
        put(0);
        assertEquals(Did.TOOK, clicks.take(player, drive, 0));
        Ticket now = f.items.ticket(mine[0]).orElseThrow();
        assertEquals(t.id(), now.id());
        assertNotEquals(t.key(), now.key());
        assertTrue(stacks.empty(drive.inventory.get(0)));
        assertTrue(f.touched.contains(drive));
        when(player.getItemOnCursor()).thenReturn(null);
        saves.second();
        assertEquals(List.of("base", "Sack"), order);
        assertEquals(Did.NOTHING, clicks.take(player, drive, 0));
    }

    @Test void anEmptyOneComesOutBlank() {
        mine[0] = f.disk("disk_1k", saved());
        put(0);
        f.type.tick(drive, 1);
        f.type.take(drive, 0, 5);
        assertEquals(Did.TOOK, clicks.take(player, drive, 0));
        assertEquals("PAPER#disk_1k", stacks.kind(mine[0]));
    }

    @Test void withoutRoomItStaysAndWithoutEnergyItStillComesOut() {
        mine[0] = f.disk("disk_1k", saved());
        put(0);
        EnergySpec.setStored(drive, 0);
        f.type.tick(drive, 20);
        for (int i = 0; i < 36; i++) mine[i] = stacks.of("DIRT", 64);
        assertEquals(Did.INVENTORY_FULL, clicks.take(player, drive, 0));
        assertFalse(stacks.empty(drive.inventory.get(0)));
        mine[7] = null;
        assertEquals(Did.TOOK, clicks.take(player, drive, 0));
        assertEquals(Did.PUT, put(7));
    }

    @Test void untilItsDisksAreReadNothingGoesInOrOut() {
        f.store.unload(drive.id);
        mine[0] = f.disk("disk_1k");
        assertEquals(Did.LOADING, put(0));
        drive.inventory.set(0, f.disk("disk_1k"));
        assertEquals(Did.LOADING, clicks.take(player, drive, 0));
    }

    /** Se cerró a la vez que se guardaba: la unidad tiene el ítem y la base lo cree fuera, o lo dio por perdido. */
    @Test void aDiskThatIsInItsSlotWithItsKeyIsItsOwnAgain() {
        Ticket t = saved();
        Device d = f.drive(new BlockPos("w", 5, 64, 0), UUID.randomUUID());
        f.store.unload(d.id);
        d.inventory.set(0, f.disk("disk_1k", t));
        d.inventory.set(1, f.disk("disk_1k", new Ticket(t.id(), "otra")));
        Device again = new Device(d.id, d.type, d.pos, d.owner, "TRUSTED", d.state(), d.data, d.inventory);
        f.type.arrived(again);
        assertEquals(Map.of("STONE", 5L), f.all(again));
        assertTrue(f.type.disk(again, 1).filter(x -> f.type.disk(again, 0).orElseThrow() != x).isEmpty());
        verify(audit, never()).record(any(), eq("disk.copy"), any(), any());
    }
}
