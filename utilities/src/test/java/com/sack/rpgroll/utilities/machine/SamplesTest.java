package com.sack.rpgroll.utilities.machine;

import com.sack.rpgroll.utilities.block.TestBlocks;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SamplesTest extends ItemMachineFixture {
    @BeforeEach void setUp() {
        place(TestBlocks.def("s", "{type: repairer, tier: 2, slots: {inputs: 2}, ticks: 5, energy: 0}"), null);
    }

    private boolean matches(String sample, ItemStack s) { return Samples.matches(sample, s, items.keyOf(s), stacks); }

    @Test void keepsHolesAndOrder() {
        assertEquals(Arrays.asList(null, null, null), Samples.read(d, "x", 3));
        List<String> marks = Arrays.asList(null, "k:STONE", null, "b:QUI=");
        assertTrue(Samples.write(d, "x", marks));
        assertEquals(marks, Samples.read(d, "x", 4));
        assertTrue(Samples.write(d, "x", Arrays.asList(null, null)));
        assertNull(d.data("x"));
        d.data("x", "k:STONE|basura|k:DIRT"); // tocado a mano
        assertEquals(Arrays.asList("k:STONE", null, "k:DIRT", null), Samples.read(d, "x", 4));
    }

    @Test void neverGrowsPastItsLimit() {
        assertTrue(Samples.write(d, "x", List.of("b:" + "A".repeat(Samples.MAX_CHARS - 2))));
        String before = d.data("x");
        assertFalse(Samples.write(d, "x", List.of("b:" + "A".repeat(Samples.MAX_CHARS - 1))));
        assertEquals(before, d.data("x"));
    }

    @Test void aModifiedItemIsOnlyItself() {
        String plain = Samples.of(stacks.of("IRON_SWORD", 1), items, stacks);
        String named = Samples.of(stacks.of("IRON_SWORD#Excalibur", 1), items, stacks);
        assertEquals("k:IRON_SWORD", plain);
        assertTrue(named.startsWith("b:"));
        assertEquals("k:dust_iron", Samples.of(stacks.of("PAPER#dust_iron", 5), items, stacks));
        assertTrue(matches(plain, stacks.of("IRON_SWORD", 1)));
        assertFalse(matches(plain, stacks.of("IRON_SWORD#Excalibur", 1)));
        assertTrue(matches(named, stacks.of("IRON_SWORD#Excalibur", 1)));
        assertFalse(matches(named, stacks.of("IRON_SWORD#Otra", 1)));
        assertFalse(matches(named, stacks.of("IRON_SWORD", 1)));
        assertFalse(matches(null, stacks.of("IRON_SWORD", 1)));
        assertFalse(matches("k:SWORD", stacks.of("IRON_SWORD", 1)));
        assertEquals("IRON_SWORD#Excalibur", stacks.kind(Samples.icon(named, items, stacks)));
    }

    /** La cantidad no cuenta: marcar con 64 es lo mismo que marcar con 1. */
    @Test void theAmountDoesNotCount() {
        assertEquals(Samples.of(stacks.of("STONE#x", 1), items, stacks), Samples.of(stacks.of("STONE#x", 64), items, stacks));
        assertEquals(1, Samples.icon(Samples.of(stacks.of("STONE#x", 64), items, stacks), items, stacks).getAmount());
    }

    @Test void unreadableBytesAreAHole() {
        assertEquals(0, Samples.icon("b:***", items, stacks).getAmount());
        assertFalse(matches("b:***", stacks.of("STONE#x", 1)));
        assertEquals(0, Samples.icon(null, items, stacks).getAmount());
    }
}
