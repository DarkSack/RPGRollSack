package com.sack.rpgroll.utilities.disk;

import com.sack.rpgroll.utilities.device.DeviceRow.BinAmount;
import com.sack.rpgroll.utilities.device.FakeStacks;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DiskTest {
    private final FakeStacks stacks = new FakeStacks();

    private Disk disk(long bytes) { return new Disk(UUID.randomUUID(), "disk_1k", () -> bytes, "k", stacks, stacks::kind); }
    private ItemStack of(String k) { return stacks.of(k, 1); }

    @Test void aKilobyteHoldsExactly8128OfOneThing() {
        Disk d = disk(1_024);
        assertEquals(8_128, d.add(of("STONE"), 10_000, true));
        assertEquals(0, d.lines(), "simular no cambia nada");
        assertEquals(8_128, d.add(of("STONE"), 10_000, false));
        assertEquals(1_024, d.used());
        assertEquals(0, d.add(of("STONE"), 1, false));
        assertEquals(0, d.add(of("DIRT"), 1, false));
    }

    @Test void eachThingCostsEightBytesAndOneMorePerEight() {
        Disk d = disk(1_024);
        d.add(of("STONE"), 1, false);
        assertEquals(9, d.used());
        d.add(of("STONE"), 7, false);
        assertEquals(9, d.used());
        d.add(of("STONE"), 1, false);
        assertEquals(10, d.used());
    }

    /** Lo que queda del último byte también se usa. */
    @Test void aFullDiskStillFillsItsLastByte() {
        Disk d = disk(9);
        assertEquals(1, d.add(of("STONE"), 1, false));
        assertEquals(7, d.add(of("STONE"), 64, false));
        assertEquals(0, d.add(of("STONE"), 1, false));
        assertEquals(0, disk(8).add(of("STONE"), 1, false));
    }

    @Test void sixtyThreeDifferentThingsAtMost() {
        Disk d = disk(1_000_000);
        for (int i = 0; i < 63; i++) assertEquals(1, d.add(of("STONE#" + i), 1, false));
        assertEquals(0, d.add(of("STONE#63"), 1, false));
        assertEquals(5, d.add(of("STONE#7"), 5, false));
        assertEquals(63, d.lines());
    }

    @Test void almostTheSameIsAnotherLineAndAnEmptyLineIsFreed() {
        Disk d = disk(1_024);
        d.add(of("IRON_SWORD"), 1, false);
        d.add(of("IRON_SWORD#name"), 1, false);
        assertEquals(2, d.lines());
        int line = d.find(of("IRON_SWORD"));
        assertEquals("IRON_SWORD", stacks.kind(d.item(line)));
        assertEquals(1, d.remove(line, 64));
        assertEquals(-1, d.find(of("IRON_SWORD")));
        assertEquals(0, d.amount(line));
        assertEquals(1, d.lines());
        assertEquals(9, d.used());
        d.add(of("DIRT"), 1, false);
        assertEquals(line, d.find(of("DIRT")), "la línea libre se vuelve a usar");
    }

    @Test void aSmallerLimitLosesNothing() {
        long[] bytes = {1_024};
        Disk d = new Disk(UUID.randomUUID(), "x", () -> bytes[0], "k", stacks, stacks::kind);
        d.add(of("STONE"), 7_000, false);
        bytes[0] = 512;
        assertEquals(0, d.add(of("STONE"), 1, false));
        assertEquals(0, d.add(of("DIRT"), 1, false));
        assertEquals(7_000, d.remove(0, 9_999));
        assertEquals(1, d.add(of("DIRT"), 1, false));
    }

    @Test void somethingUnreadableIsKeptAndTakesItsPlace() {
        byte[] broken = "x".getBytes(StandardCharsets.UTF_8);
        Disk d = disk(1_024);
        d.load(new HashMap<>(Map.of(3, new BinAmount(broken, 80), 4, new BinAmount("STONE:1".getBytes(StandardCharsets.UTF_8), 8))));
        assertEquals(27, d.used());
        assertEquals(0, d.amount(3));
        assertTrue(stacks.empty(d.item(3)));
        assertEquals(0, d.remove(3, 5));
        assertEquals(2, d.lines());
        assertSame(broken, d.snapshot().get(3).item());
        assertEquals(8, d.remove(4, 8));
        assertEquals(1, d.lines(), "no está vacío: su número no se puede tirar");
    }
}
