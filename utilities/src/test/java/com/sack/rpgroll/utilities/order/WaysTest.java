package com.sack.rpgroll.utilities.order;

import com.sack.rpgroll.utilities.order.Way.Kind;
import com.sack.rpgroll.utilities.order.Way.Need;
import com.sack.rpgroll.utilities.recipe.MachineRecipes;
import com.sack.rpgroll.utilities.recipe.RecipeRegistry;
import com.sack.rpgroll.utilities.recipe.UtilRecipe;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Extra;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class WaysTest {
    private static final UtilRecipe TABLE = new UtilRecipe("processor_advanced", "station_advanced", 3, 0,
            List.of(new Part("processor", 2), new Part("alloy_ender", 1)), new Part("processor_advanced", 1), 10_000);
    private static final UtilRecipe ASSEMBLER = new UtilRecipe("assembler/processor_advanced", "assembler", 3, 0,
            List.of(new Part("processor", 3), new Part("alloy_ender", 1)), new Part("processor_advanced", 2), 30_000, 300);
    private static final UtilRecipe SQUASH = new UtilRecipe("compress_dirt", UtilRecipe.CRAFTING, 0, 3,
            Collections.nCopies(9, new Part("DIRT", 1)), new Part("dirt_x1", 1), 0);
    private static final UtilRecipe SMELT = new UtilRecipe("furnace_electric/smelt_sand", "furnace_electric", 1, 0,
            List.of(new Part("SAND", 1)), new Part("GLASS", 1), 400, 100);
    private static final UtilRecipe WET = new UtilRecipe("washer/iron", "washer", 2, 0, List.of(new Part("RAW_IRON", 1)), new Part("dust_iron", 2),
            100, 100, Map.of("water", 500L), Map.of("mud", 100L), Map.of("acid", 250L), List.of(new Extra("dust_gold", 1, 0.1)));
    private static final UtilRecipe LIQUID = new UtilRecipe("distiller/steam", "distiller", 2, 0, List.of(), Part.EMPTY,
            100, 100, Map.of("water", 500L), Map.of("steam", 100L), Map.of(), List.of());

    private static final Way CHEST = new Way("minecraft:chest", Kind.CRAFT, UtilRecipe.CRAFTING, 0, List.of(new Need(List.of("OAK_PLANKS"), 8)),
            Map.of("CHEST", 1), List.of(0, 0, 0, 0, -1, 0, 0, 0, 0), 0, 0, Set.of());

    private final Ways ways = Ways.of(new RecipeRegistry(List.of(TABLE, SQUASH, ASSEMBLER)), new MachineRecipes(List.of(TABLE, SQUASH, ASSEMBLER, SMELT, WET, LIQUID)),
            List.of(CHEST));

    @Test void theSameThingByTableAndByMachine() {
        List<Way> all = ways.making("processor_advanced");

        assertEquals(2, all.size(), "la de máquina está en los dos registros y sale una vez");
        Way table = ways.byId("processor_advanced").orElseThrow();
        assertEquals(new Way("processor_advanced", Kind.TABLE, "station_advanced", 3, List.of(new Need(List.of("processor"), 2), new Need(List.of("alloy_ender"), 1)),
                Map.of("processor_advanced", 1), List.of(), 0, 10_000, Set.of()), table);
        Way machine = ways.byId("assembler/processor_advanced").orElseThrow();
        assertEquals(Kind.MACHINE, machine.kind());
        assertEquals("assembler", machine.station());
        assertEquals(300, machine.ticks());
        assertEquals(Map.of("processor_advanced", 2), machine.gives());
    }

    /** Sin casillas: la mesa del juego no sabe hacer las nuestras sin un jugador. */
    @Test void ourOwnCraftingRecipesAddUpTheirCells() {
        Way w = ways.making("dirt_x1").getFirst();

        assertEquals(Kind.CRAFT, w.kind());
        assertEquals(List.of(new Need(List.of("DIRT"), 9)), w.needs());
        assertEquals(List.of(), w.grid());
    }

    @Test void importedAndVanillaOnesAreThere() {
        assertEquals("furnace_electric", ways.making("GLASS").getFirst().station());
        assertSame(CHEST, ways.making("CHEST").getFirst());
    }

    @Test void luckIsNotPromisedAndLiquidsAreNamed() {
        Way w = ways.making("dust_iron").getFirst();

        assertEquals(Map.of("dust_iron", 2), w.gives());
        assertEquals(Set.of("water", "acid"), w.fluids());
        assertEquals(List.of(), ways.making("dust_gold"));
    }

    @Test void aRecipeThatOnlyGivesLiquidIsNotAWay() {
        assertTrue(ways.byId("distiller/steam").isEmpty());
        assertEquals(Set.of("processor_advanced", "dirt_x1", "GLASS", "dust_iron", "CHEST"), ways.keys());
    }
}
