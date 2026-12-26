package com.sack.rpgroll.utilities.machine;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.machine.Filter.Part;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class FilterTest {
    private final FakeStacks stacks = new FakeStacks();
    private final RecipeItems items = new RecipeItems(id -> Optional.empty(), s -> Optional.empty(), s -> false,
            m -> stacks.of(m.name(), 1), stacks);
    private final Device d = new Device(UUID.randomUUID(), null, new BlockPos("w", 0, 0, 0), UUID.randomUUID(), "TRUSTED",
            DeviceState.OFF, new HashMap<>(), new DeviceInventory(0, stacks));

    private void mark(int i, String kind) {
        assertTrue(Filter.mark(d, i, stacks.of(kind, 1), items, stacks));
    }

    private boolean advanced(String kind) {
        return Filter.rules(d, Filter.ADVANCED, true, items, stacks).passes(stacks.of(kind, 1));
    }

    private boolean basic(String kind) {
        return Filter.of(d, Filter.BASIC, items, stacks).test(stacks.of(kind, 1));
    }

    @Test void withoutMarksEverythingPassesInBothModes() {
        assertTrue(basic("DIRT"));
        Filter.toggle(d);
        assertTrue(basic("DIRT"));
        assertTrue(advanced("DIRT"));
    }

    @Test void theOtherEighteenOnlyCountWithTheCardAndAreNotLost() {
        mark(0, "DIRT");
        mark(26, "STONE");
        assertTrue(advanced("STONE"));
        assertFalse(basic("STONE"));
        mark(1, "SAND");                              // marcar sin la tarjeta no borra las de más
        assertTrue(basic("SAND"));
        assertTrue(advanced("STONE"));
        assertTrue(Filter.mark(d, 26, stacks.air(), items, stacks));
        assertFalse(advanced("STONE"));
    }

    @Test void whatIsMarkedMatchesWholeUntilAPartIsIgnored() {
        mark(0, "IRON_SWORD");
        assertTrue(advanced("IRON_SWORD"));
        for (String other : new String[]{"IRON_SWORD#wear", "IRON_SWORD#name", "IRON_SWORD#enchantments", "GOLDEN_SWORD"}) {
            assertFalse(advanced(other), other);
        }
        Filter.toggle(d, 0, Part.WEAR);
        assertTrue(advanced("IRON_SWORD#wear"));
        assertFalse(advanced("IRON_SWORD#name,wear"));
        assertFalse(advanced("GOLDEN_SWORD#wear"));
        assertFalse(basic("IRON_SWORD#wear"));        // sin la tarjeta vuelve a ser exacta
        Filter.toggle(d, 0, Part.NAME);
        assertTrue(advanced("IRON_SWORD#name,wear"));
        assertFalse(advanced("IRON_SWORD#name,enchantments"));
        Filter.toggle(d, 0, Part.ENCHANTMENTS);
        assertTrue(advanced("IRON_SWORD#name,enchantments,wear"));
        Filter.toggle(d, 0, Part.WEAR);
        assertFalse(advanced("IRON_SWORD#wear"));
        assertTrue(advanced("IRON_SWORD#name"));
    }

    @Test void aMarkedItemWithDataAlsoIgnoresItsOwnParts() {
        mark(3, "IRON_SWORD#name,wear");
        assertFalse(advanced("IRON_SWORD"));
        Filter.toggle(d, 3, Part.WEAR);
        assertTrue(advanced("IRON_SWORD#name"));
        assertFalse(advanced("IRON_SWORD"));
        Filter.toggle(d, 3, Part.NAME);
        assertTrue(advanced("IRON_SWORD"));
        assertTrue(advanced("IRON_SWORD#wear"));
    }

    @Test void anAmountIsALimitAndPassesInBothModes() {
        mark(0, "DIRT");
        Filter.amount(d, 0, 64);
        assertTrue(advanced("DIRT"));
        Filter.toggle(d);                             // todo menos esto
        assertTrue(advanced("DIRT"));                 // pero con tope
        assertTrue(advanced("STONE"));
        assertFalse(basic("DIRT"));                   // sin la tarjeta la cantidad no cuenta
        Filter.amount(d, 0, -5);
        assertEquals(0, Filter.marks(d, 1).getFirst().amount());
        assertFalse(advanced("DIRT"));
        Filter.amount(d, 0, 1_000_000);
        assertEquals(Filter.MAX_AMOUNT, Filter.marks(d, 1).getFirst().amount());
    }

    @Test void changingAMarkForgetsItsOptionsAndAnEmptyOneHasNone() {
        mark(0, "DIRT");
        Filter.amount(d, 0, 64);
        Filter.toggle(d, 0, Part.NAME);
        mark(0, "STONE");
        assertEquals(new Filter.Mark("k:STONE", java.util.Set.of(), 0), Filter.marks(d, 1).getFirst());
        Filter.toggle(d, 5, Part.NAME);
        Filter.amount(d, 5, 3);
        assertNull(Filter.marks(d, 9).get(5));
    }

    @Test void whatSomeoneWroteByHandDoesNotBreakIt() {
        d.data("filter", "k:DIRT;zz;mucho|basura|k:STONE;n");
        assertTrue(advanced("DIRT"));
        assertTrue(advanced("STONE#name"));
        assertFalse(advanced("SAND"));
    }
}
