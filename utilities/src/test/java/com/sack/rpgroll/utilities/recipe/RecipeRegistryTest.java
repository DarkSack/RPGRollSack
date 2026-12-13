package com.sack.rpgroll.utilities.recipe;

import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import org.bukkit.permissions.Permissible;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RecipeRegistryTest {
    private static UtilRecipe r(String id, int tier, Part out, Part... in) {
        return new UtilRecipe(id, "station_x", tier, 0, List.of(in), out, 0);
    }

    private static final RecipeRegistry REG = new RecipeRegistry(List.of(
            r("gear", 1, new Part("gear", 1), new Part("plate_metal", 1), new Part("screw", 2)),
            r("motor", 2, new Part("motor", 1), new Part("gear", 2), new Part("coil", 4)),
            r("gear_alt", 3, new Part("gear", 2), new Part("gear", 1), new Part("rod", 1)),
            r("dust_diamond", 2, new Part("dust_diamond", 1), new Part("DIAMOND", 1)),
            r("station_industrial", 1, new Part("station_industrial", 1), new Part("gear", 4), Part.EMPTY)));

    @Test
    void tablesIncludeLowerTiersInFileOrder() {
        assertEquals(List.of("gear", "station_industrial"), ids(REG.forTable(1)));
        assertEquals(List.of("gear", "motor", "dust_diamond", "station_industrial"), ids(REG.forTable(2)));
        assertEquals(5, REG.forTable(3).size());
        assertEquals(List.of(), REG.forTable(0));
    }

    @Test
    void bundledTablesIncludeLowerTiers() throws Exception {
        RecipeRegistry bundled = new RecipeRegistry(RecipesConfigTest.bundledWithDevices().recipes());
        assertEquals(22, bundled.forTable(1).size());
        assertEquals(39, bundled.forTable(2).size());
        assertEquals(47, bundled.forTable(3).size());
        assertEquals(47, bundled.forTable(4).size()); // la mesa cuántica: aún sin recetas propias (4C-2)
    }

    @Test
    void bundledMakingAndUsing() throws Exception {
        RecipeRegistry bundled = new RecipeRegistry(RecipesConfigTest.bundledWithDevices().recipes());
        assertEquals(List.of("gear"), ids(bundled.making("gear")));
        assertTrue(ids(bundled.using("gear")).containsAll(List.of("motor", "station_industrial")));
        assertEquals(List.of("dust_diamond"), ids(bundled.using("DIAMOND")));
    }

    @Test
    void makingAndUsingKeepOrderWithSeveralRecipesPerOutput() {
        assertEquals(List.of("gear", "gear_alt"), ids(REG.making("gear")));
        assertEquals(List.of("motor", "gear_alt", "station_industrial"), ids(REG.using("gear")));
        assertEquals(List.of("dust_diamond"), ids(REG.using("DIAMOND")));
        assertEquals(List.of(), REG.using(""), "el hueco vacío no cuenta");
        assertTrue(REG.byId("motor").isPresent());
        assertTrue(REG.byId("nope").isEmpty());
    }

    @Test
    void searchIgnoresCaseAndAccents() {
        assertTrue(RecipeRegistry.matches("batería PORTATIL", "Batería portátil", "battery_portable"));
        assertTrue(RecipeRegistry.matches("gear", "Engranaje", "gear"));
        assertFalse(RecipeRegistry.matches("gear motor", "Engranaje", "gear"));
        assertTrue(RecipeRegistry.matches("  ", "Engranaje", "gear"));
        assertTrue(RecipeRegistry.matches("", "Engranaje", "gear"));
    }

    @Test
    void permissionIgnoresTheLevelSuffix() {
        UtilRecipe level = r("compress_dirt/x3", 0, new Part("dirt", 1));
        assertEquals("rpgutilities.recipe.compress_dirt", level.permission());
        assertEquals("rpgutilities.recipe.motor", REG.byId("motor").orElseThrow().permission());

        Permissible unset = mock(Permissible.class);
        assertTrue(level.allowed(unset));
        Permissible denied = mock(Permissible.class);
        when(denied.isPermissionSet(level.permission())).thenReturn(true);
        assertFalse(level.allowed(denied));
        when(denied.hasPermission(level.permission())).thenReturn(true);
        assertTrue(level.allowed(denied));
    }

    private static List<String> ids(List<UtilRecipe> l) {
        return l.stream().map(UtilRecipe::id).toList();
    }

    /** Un fluido se busca con su clave {@code fluid:<id>}, también como catalizador; una salida extra, con la suya. */
    @Test
    void fluidsAndExtrasAreFound() {
        UtilRecipe wash = new UtilRecipe("w/a", "w", 3, 0, List.of(new Part("RAW_IRON", 1)), new Part("dust_iron", 2), 1, 20,
                java.util.Map.of("water", 1000L), java.util.Map.of(), java.util.Map.of(),
                List.of(new UtilRecipe.Extra("dust_gold", 1, 0.1)));
        UtilRecipe stone = new UtilRecipe("e/stone", "e", 2, 0, List.of(), new Part("STONE", 1), 1, 20,
                java.util.Map.of(), java.util.Map.of(), java.util.Map.of("water", 1000L), List.of());
        UtilRecipe melt = new UtilRecipe("l/ice", "l", 3, 0, List.of(new Part("ICE", 1)), Part.EMPTY, 1, 20,
                java.util.Map.of(), java.util.Map.of("water", 1000L), java.util.Map.of(), List.of());
        RecipeRegistry reg = new RecipeRegistry(List.of(wash, stone, melt));
        assertEquals(List.of(wash, stone), reg.using("fluid:water"));
        assertEquals(List.of(melt), reg.making("fluid:water"));
        assertEquals(List.of(wash), reg.making("dust_gold"));
        assertEquals(List.of(), reg.making(""));
    }
}
