package com.sack.rpgroll.utilities.store;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.bukkit.Material.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Las recetas de la mesa de trabajo que van y vuelven. */
class VanillaCompactingTest {
    private static ItemStack result(Material m, int n) {
        ItemStack s = mock(ItemStack.class);
        when(s.getType()).thenReturn(m);
        when(s.getAmount()).thenReturn(n);
        return s;
    }

    private static RecipeChoice of(Material... m) {
        RecipeChoice.MaterialChoice c = mock(RecipeChoice.MaterialChoice.class);
        when(c.getChoices()).thenReturn(List.of(m));
        return c;
    }

    private static ShapedRecipe shaped(Material to, String[] shape, RecipeChoice in) {
        ShapedRecipe r = mock(ShapedRecipe.class);
        ItemStack out = result(to, 1);
        when(r.getResult()).thenReturn(out);
        when(r.getKey()).thenReturn(NamespacedKey.minecraft("x"));
        when(r.getShape()).thenReturn(shape);
        when(r.getChoiceMap()).thenReturn(Map.of('#', in));
        return r;
    }

    private static ShapelessRecipe shapeless(Material to, int n, RecipeChoice... in) {
        ShapelessRecipe r = mock(ShapelessRecipe.class);
        ItemStack out = result(to, n);
        when(r.getResult()).thenReturn(out);
        when(r.getKey()).thenReturn(NamespacedKey.minecraft("x"));
        when(r.getChoiceList()).thenReturn(List.of(in));
        return r;
    }

    private static List<String> read(Recipe... all) {
        return VanillaCompacting.read(List.of(all).iterator()).stream().map(r -> r.small() + " " + r.big() + " " + r.ratio()).toList();
    }

    private static final String[] NINE = {"###", "###", "###"};

    @Test void onlyTheOnesThatGoAndComeBack() {
        assertEquals(List.of("IRON_INGOT IRON_BLOCK 9"), read(shaped(IRON_BLOCK, NINE, of(IRON_INGOT)), shapeless(IRON_INGOT, 9, of(IRON_BLOCK)),
                shaped(QUARTZ_BLOCK, new String[]{"##", "##"}, of(QUARTZ)),                 // no vuelve
                shaped(MELON, NINE, of(MELON_SLICE)), shapeless(MELON_SLICE, 7, of(MELON)),   // vuelve con menos
                shaped(WHITE_WOOL, new String[]{"##", "##"}, of(STRING, IRON_NUGGET)), shapeless(STRING, 4, of(WHITE_WOOL))));
    }

    @Test void withoutShapeToo() {
        assertEquals(List.of("COAL COAL_BLOCK 9"), read(shapeless(COAL_BLOCK, 1, Collections.nCopies(9, of(COAL)).toArray(RecipeChoice[]::new)),
                shapeless(COAL, 9, of(COAL_BLOCK)), shapeless(STICK, 9, of(COAL), of(COAL_BLOCK))));
    }
}
