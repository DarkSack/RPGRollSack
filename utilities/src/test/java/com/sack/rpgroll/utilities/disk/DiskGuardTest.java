package com.sack.rpgroll.utilities.disk;

import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.disk.DiskStore.Ticket;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import org.bukkit.entity.Item;
import org.bukkit.event.entity.EntityRemoveEvent;
import org.bukkit.event.entity.EntityRemoveEvent.Cause;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.*;

class DiskGuardTest {
    private final FakeStacks stacks = new FakeStacks();
    private final DiskFixture f = new DiskFixture(stacks, d -> { });
    private final UtilitiesItems items = mock(UtilitiesItems.class, i -> Optional.empty());
    private final DiskStore store = mock(DiskStore.class);
    private final DiskGuard guard = new DiskGuard(f.items, items, store, "disk_drive"::equals);
    private final Ticket ticket = new Ticket(UUID.randomUUID(), "k");
    private final UUID id = UUID.randomUUID();
    private final ItemStack disk = f.disk("disk_1k", ticket);
    private final ItemStack drive = stacks.of("DRIVE", 1);

    DiskGuardTest() {
        doReturn(Optional.of("disk_drive")).when(items).idOf(drive);
        doReturn(Optional.of(id)).when(items).boundId(drive);
    }

    private Item entity(ItemStack s) {
        Item i = mock(Item.class);
        when(i.getItemStack()).thenReturn(s);
        return i;
    }

    private Item spawn(ItemStack s) {
        Item i = entity(s);
        ItemSpawnEvent e = mock(ItemSpawnEvent.class);
        when(e.getEntity()).thenReturn(i);
        guard.onSpawn(e);
        return i;
    }

    private void remove(ItemStack s, Cause c) {
        Item i = entity(s);
        EntityRemoveEvent e = mock(EntityRemoveEvent.class);
        when(e.getEntity()).thenReturn(i);
        when(e.getCause()).thenReturn(c);
        guard.onRemove(e);
    }

    @Test void onTheGroundTheyLast() {
        for (ItemStack s : new ItemStack[]{disk, drive}) {
            Item i = spawn(s);
            verify(i).setInvulnerable(true);
            verify(i).setUnlimitedLifetime(true);
        }
        for (ItemStack s : new ItemStack[]{f.disk("disk_1k"), stacks.of("STONE", 1)}) verify(spawn(s), never()).setInvulnerable(anyBoolean());
    }

    @Test void seenDestroyedTheyAreMarked() {
        for (Cause c : new Cause[]{Cause.OUT_OF_WORLD, Cause.DEATH, Cause.DESPAWN, Cause.EXPLODE}) remove(disk, c);
        verify(store, times(4)).lost(ticket);
        remove(drive, Cause.OUT_OF_WORLD);
        verify(store).lostDrive(id);
    }

    @Test void pickedMergedOrUnloadedTheyAreNot() {
        for (Cause c : new Cause[]{Cause.PICKUP, Cause.MERGE, Cause.UNLOAD, Cause.PLAYER_QUIT}) {
            remove(disk, c);
            remove(drive, c);
        }
        remove(f.disk("disk_1k"), Cause.DEATH);
        verify(store, never()).lost(any());
        verify(store, never()).lostDrive(any());
    }
}
