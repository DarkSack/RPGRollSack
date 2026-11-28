package com.sack.rpgroll.utilities.device;

import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DeviceInventoryTest {
    final FakeStacks fake = new FakeStacks();

    @Test void simulateDoesNotChangeContents() {
        DeviceInventory inv = new DeviceInventory(2, fake);
        assertEquals(30, inv.insert(fake.of("A", 30), true));
        assertTrue(fake.empty(inv.get(0)));
        inv.insert(fake.of("A", 30), false);
        assertEquals(10, inv.extract(0, 10, true).getAmount());
        assertEquals(30, inv.get(0).getAmount());
    }

    @Test void insertStacksUpToMaxStackSize() {
        DeviceInventory inv = new DeviceInventory(2, fake);
        assertEquals(128, inv.insert(fake.of("A", 150), false));
        assertEquals(64, inv.get(0).getAmount());
        assertEquals(64, inv.get(1).getAmount());
    }

    @Test void insertNeverMergesDifferentItems() {
        DeviceInventory inv = new DeviceInventory(2, fake);
        inv.insert(fake.of("A", 10), false);
        assertEquals(5, inv.insert(fake.of("B", 5), false));
        assertEquals(10, inv.get(0).getAmount());
        assertEquals(5, inv.get(1).getAmount());
        assertEquals(0, inv.insert(fake.of("C", 5), false)); // sin ranura libre
    }

    @Test void extractReturnsAtMostWhatIsThere() {
        DeviceInventory inv = new DeviceInventory(2, fake);
        inv.insert(fake.of("A", 7), false);
        assertEquals(7, inv.extract(0, 50, false).getAmount());
        assertTrue(fake.empty(inv.extract(0, 5, false)));
    }

    @Test void simulatedAndRealInsertReturnTheSameAmount() {
        DeviceInventory inv = new DeviceInventory(2, fake);
        inv.insert(fake.of("A", 60), false);
        ItemStack in = fake.of("A", 100);
        int sim = inv.insert(in, true);
        assertEquals(sim, inv.insert(in, false));
    }

    @Test void snapshotAndLoadRoundTrip() {
        DeviceInventory inv = new DeviceInventory(3, fake);
        inv.insert(fake.of("A", 9), false);
        byte[][] snap = inv.snapshot();
        assertNull(snap[1]);
        DeviceInventory copy = new DeviceInventory(3, fake);
        copy.load(snap);
        assertEquals(9, copy.get(0).getAmount());
        assertTrue(fake.empty(copy.get(2)));
    }

    @Test void unchangedSlotsAreNotReserialized() {
        DeviceInventory inv = new DeviceInventory(3, fake);
        inv.insert(fake.of("A", 64), false);
        inv.insert(fake.of("B", 10), false);
        inv.snapshot();
        assertEquals(2, inv.serializations);
        inv.snapshot();
        assertEquals(2, inv.serializations, "nada cambió: nada se reserializa");
        inv.extract(1, 3, false); // solo cambia la ranura 1
        byte[][] s = inv.snapshot();
        assertEquals(3, inv.serializations);
        assertEquals("B:7", new String(s[1]));
        assertEquals("A:64", new String(s[0]));
    }
}
