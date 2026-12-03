package com.sack.rpgroll.utilities.device;

import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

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

    /** Un inventario cargado con esas pilas («tipo:cantidad»; null = ranura vacía). */
    private DeviceInventory loaded(String... slots) {
        DeviceInventory inv = new DeviceInventory(slots.length, fake);
        inv.load(Arrays.stream(slots).map(s -> s == null ? null : s.getBytes(StandardCharsets.UTF_8))
                .toArray(byte[][]::new));
        return inv;
    }

    private static List<String> text(byte[][] snapshot) {
        return Arrays.stream(snapshot).map(b -> b == null ? "-" : new String(b, StandardCharsets.UTF_8)).toList();
    }

    /** Similares y después huecos, con el filtro en cada ranura; solo se invalidan las que cambian. */
    @Test void insertFillsSimilarThenHolesAndTouchesOnlyThoseSlots() {
        DeviceInventory inv = loaded(null, "B:5", "A:62", "A:70", "A:10", null, null, null);
        List<Integer> asked = new ArrayList<>();
        inv.setFilter((slot, item) -> {
            asked.add(slot);
            return slot != 0 && slot != 4; // un hueco y una similar no admiten nada
        });
        byte[][] before = inv.snapshot();

        assertEquals(100, inv.insert(fake.of("A", 100), true));
        assertEquals(List.of(2, 4, 0, 5, 6), asked); // la 3 ya está llena
        assertFalse(inv.changed(), "simular no cambia nada");
        byte[][] simulated = inv.snapshot();
        for (int i = 0; i < before.length; i++) assertSame(before[i], simulated[i]);

        asked.clear();
        assertEquals(100, inv.insert(fake.of("A", 100), false));
        assertEquals(List.of(2, 4, 0, 5, 6), asked); // la 3 ya está llena
        assertTrue(inv.changed());
        byte[][] after = inv.snapshot();
        // A:70 ya pasa de su máximo: ni recibe ni pierde
        assertEquals(List.of("-", "B:5", "A:64", "A:70", "A:10", "A:64", "A:34", "-"), text(after));
        for (int i : new int[]{1, 3, 4}) assertSame(before[i], after[i], "ranura " + i);
        assertNotSame(before[2], after[2]);
    }

    @Test void insertInternalIgnoresTheFilter() {
        DeviceInventory inv = loaded("A:60", null);
        inv.setFilter((slot, item) -> false);
        assertEquals(0, inv.insert(fake.of("A", 10), false));
        assertFalse(inv.changed(), "no entró nada");
        assertEquals(10, inv.insertInternal(fake.of("A", 10), true));
        assertFalse(inv.changed());
        assertEquals(10, inv.insertInternal(fake.of("A", 10), false));
        assertTrue(inv.changed());
        assertEquals(List.of("A:64", "A:6"), text(inv.snapshot()));
    }

    @Test void insertingNothingAsksAndChangesNothing() {
        DeviceInventory inv = loaded("A:1", null);
        inv.setFilter((slot, item) -> fail("no hay nada que filtrar"));
        assertEquals(0, inv.insert(null, false));
        assertEquals(0, inv.insert(fake.air(), false));
        assertFalse(inv.changed());
    }

    /** Aquí un hueco es null; una pila vacía que venga de la base no se pisa. */
    @Test void aLoadedEmptyStackIsNotAHole() {
        DeviceInventory inv = loaded("AIR:0", null);
        assertEquals(64, inv.insert(fake.of("A", 70), false));
        assertEquals(List.of("AIR:0", "A:64"), text(inv.snapshot()));
    }

    @Test void insertAllIsAllOrNothing() {
        DeviceInventory inv = new DeviceInventory(3, fake);
        inv.setFilter((slot, s) -> false); // es la salida de la propia máquina: sin filtro
        List<ItemStack> tooMuch = List.of(fake.of("A", 64), fake.of("A", 64), fake.of("A", 1));
        assertFalse(inv.insertAll(tooMuch, 1, 3, false));
        for (int i = 0; i < 3; i++) assertTrue(fake.empty(inv.get(i)));
        assertFalse(inv.changed());

        List<ItemStack> fits = List.of(fake.of("A", 64), fake.of("B", 10));
        assertTrue(inv.insertAll(fits, 1, 3, true));
        assertTrue(fake.empty(inv.get(1)));
        assertFalse(inv.changed());
        assertTrue(inv.insertAll(fits, 1, 3, false));
        assertTrue(inv.changed());
        assertEquals(64, inv.get(1).getAmount());
        assertEquals(10, inv.get(2).getAmount());
        assertFalse(inv.insertAll(List.of(fake.of("B", 55)), 1, 3, false));
        assertTrue(inv.insertAll(List.of(fake.of("B", 54)), 1, 3, false));
        assertEquals(64, inv.get(2).getAmount());
    }

    @Test void insertAllStaysInItsRange() {
        DeviceInventory inv = new DeviceInventory(4, fake);
        inv.insert(fake.of("A", 5), false); // ranura 0, similar pero fuera del rango
        assertTrue(inv.insertAll(List.of(fake.of("A", 64)), 2, 3, false));
        assertEquals(5, inv.get(0).getAmount());
        assertTrue(fake.empty(inv.get(1)));
        assertEquals(64, inv.get(2).getAmount());
        assertFalse(inv.insertAll(List.of(fake.of("A", 1)), 2, 3, false));
        assertTrue(fake.empty(inv.get(3)));
    }
}
