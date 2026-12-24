package com.sack.rpgroll.utilities.machine;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.TestBlocks;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class CraftWorkTest extends ItemMachineFixture {
    private static final String RING = "COBBLESTONE,COBBLESTONE,COBBLESTONE,COBBLESTONE,,COBBLESTONE,COBBLESTONE,COBBLESTONE,COBBLESTONE";
    private static final String CAKE = "MILK_BUCKET,MILK_BUCKET,MILK_BUCKET,SUGAR,EGG,SUGAR,WHEAT,WHEAT,WHEAT";

    private final Map<String, Crafting.Result> known = new HashMap<>();
    private int asked;
    private final Crafting.Cached crafting = new Crafting.Cached(grid -> {
        asked++;
        return Optional.ofNullable(known.get(String.join(",", grid.stream().map(s -> stacks.empty(s) ? "" : stacks.kind(s)).toList())));
    });
    private CraftWork work;

    @BeforeEach void setUp() {
        stacks.max = k -> k.equals("MILK_BUCKET") || k.startsWith("PAPER#upgrade_") ? 1 : k.equals("BUCKET") ? 16 : 64;
        known.put(RING, new Crafting.Result("minecraft", stacks.of("FURNACE", 1), List.of()));
        known.put(CAKE, new Crafting.Result("minecraft", stacks.of("CAKE", 1), List.of(stacks.of("BUCKET", 1), stacks.of("BUCKET", 1),
                stacks.of("BUCKET", 1))));
        known.put("DIRT,,,,,,,,", new Crafting.Result("otro", stacks.of("DIAMOND", 1), List.of()));
        place("");
    }

    private void place(String more) {
        BlockDef def = TestBlocks.def("auto_crafter", "{type: crafter, tier: 3, slots: {inputs: 6}, ticks: 40, energy: 800" + more + "}");
        work = new CraftWork(def, stacks, () -> items, crafting);
        place(def, work);
    }

    private void pattern(String grid) {
        String[] cells = grid.split(",", -1);
        for (int i = 0; i < 9; i++) assertTrue(work.mark(d, i, cells[i].isEmpty() ? stacks.air() : stacks.of(cells[i], 1)), grid);
    }

    @Test void eightStonesMakeAFurnace() {
        pattern(RING);
        assertEquals(20, put("COBBLESTONE", 20));
        type.tick(d, 39);
        assertEquals("COBBLESTONE x20", at(0));
        type.tick(d, 1);
        assertEquals("FURNACE", out(0));
        assertEquals("COBBLESTONE x12", at(0));
        assertEquals(999_200, EnergySpec.stored(d));
        type.tick(d, 100);
        assertEquals("FURNACE x2", out(0));
        assertEquals("COBBLESTONE x4", at(0));
        assertEquals(DeviceState.PROCESSING, d.state);
        type.tick(d, 10);
        assertEquals(DeviceState.NO_INPUT, d.state);
    }

    @Test void theCakeGivesItsBucketsBackOrDoesNotStart() {
        pattern(CAKE);
        for (int i = 0; i < 3; i++) assertEquals(1, put("MILK_BUCKET", 1));
        assertEquals(0, put("MILK_BUCKET", 1)); // guarda sitio para lo demás
        put("SUGAR", 2);
        put("EGG", 1);
        put("WHEAT", 3);
        fillOutput();
        d.inventory.extract(MachineType.OUTPUT, 64, false); // un hueco: la tarta cabe, los cubos no
        type.tick(d, 500);
        assertEquals(DeviceState.OUTPUT_FULL, d.state);
        assertEquals("", out(0));
        assertEquals("MILK_BUCKET", at(0));
        d.inventory.extract(MachineType.OUTPUT + 1, 64, false);
        type.tick(d, 40);
        assertEquals("CAKE", out(0));
        assertEquals("BUCKET x3", out(1));
        for (int i = 0; i < 6; i++) assertEquals("", at(i));
    }

    @Test void sevenIngredientsDoNotFit() {
        String[] seven = {"STONE", "DIRT", "SAND", "GRAVEL", "CLAY", "SUGAR", "EGG"};
        for (int i = 0; i < 6; i++) assertTrue(work.mark(d, i, stacks.of(seven[i], 1)));
        assertFalse(work.mark(d, 6, stacks.of(seven[6], 1)));
        assertNull(work.pattern(d).get(6));
        assertTrue(work.mark(d, 6, stacks.of("STONE", 1))); // repetido sí
        assertFalse(work.mark(d, 7, stacks.of("STONE#pintada", 1))); // modificado no
    }

    @Test void onlyTheNamespacesOfItsFile() {
        pattern("DIRT,,,,,,,,");
        put("DIRT", 5);
        type.tick(d, 100);
        assertEquals(DeviceState.NO_INPUT, d.state);
        assertTrue(work.result(d).isEmpty());
        place(", namespaces: [minecraft, otro]");
        pattern("DIRT,,,,,,,,");
        put("DIRT", 5);
        type.tick(d, 40);
        assertEquals("DIAMOND", out(0));
    }

    @Test void aRecipeThatDisappearsStopsItWithoutSpending() {
        pattern(RING);
        put("COBBLESTONE", 8);
        type.tick(d, 30);
        known.clear();
        type.tick(d, 5); // hasta recargar, lo de antes
        crafting.clear();
        type.tick(d, 100);
        assertEquals(DeviceState.NO_INPUT, d.state);
        assertEquals("COBBLESTONE x8", at(0));
        assertNull(d.data("job"));
    }

    @Test void theRecipeIsAskedOncePerPattern() {
        pattern(RING);
        put("COBBLESTONE", 64);
        asked = 0;
        for (int i = 0; i < 50; i++) type.tick(d, 1);
        assertEquals(1, asked);
    }

    @Test void inputsAreShared() {
        assertEquals(0, put("COBBLESTONE", 64)); // sin patrón, nada
        pattern("STONE,DIRT,SAND,GRAVEL,CLAY,SUGAR,,,");
        assertEquals(64, put("STONE", 1000));
        assertEquals(0, put("EGG", 1));
        assertEquals(64, put("SUGAR", 1000));
        pattern("STONE,STONE,,,,,,,");
        assertEquals(64 * 4, put("STONE", 1000)); // uno solo: todo lo libre
    }

    @Test void anotherPatternStartsFromZero() {
        pattern(RING);
        put("COBBLESTONE", 8);
        type.tick(d, 39);
        known.put("COBBLESTONE,,,,,,,,", new Crafting.Result("minecraft", stacks.of("STONE_BUTTON", 1), List.of()));
        pattern("COBBLESTONE,,,,,,,,");
        type.tick(d, 39);
        assertEquals("", out(0));
        type.tick(d, 1);
        assertEquals("STONE_BUTTON", out(0));
    }

    /** El servidor compara materiales: un ítem de Utilities con forma de hierro le parecería hierro. */
    @Test void anItemOfOursIsNeverItsMaterial() {
        known.put("PAPER#energy_cell,,,,,,,,", new Crafting.Result("minecraft", stacks.of("IRON_INGOT", 9), List.of()));
        pattern("PAPER#energy_cell,,,,,,,,");
        assertTrue(work.result(d).isEmpty());
        put("PAPER#energy_cell", 1);
        type.tick(d, 100);
        assertEquals("", out(0));
        assertEquals("PAPER#energy_cell", at(0));
    }

    /** Las de compresión se registran con un resultado de relleno: una piedra suelta daría nueve. */
    @Test void ourOwnTableRecipesAreNotForIt() {
        place(", namespaces: [minecraft, rpgroll-utilities]");
        known.put("COBBLESTONE,,,,,,,,", new Crafting.Result("rpgroll-utilities", stacks.of("COBBLESTONE", 9), List.of()));
        pattern("COBBLESTONE,,,,,,,,");
        assertTrue(work.result(d).isEmpty());
    }
}
