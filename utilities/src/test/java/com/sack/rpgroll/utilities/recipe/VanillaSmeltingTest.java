package com.sack.rpgroll.utilities.recipe;

import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.BlastingRecipe;
import org.bukkit.inventory.CookingRecipe;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class VanillaSmeltingTest {
    private static RecipeChoice of(Material... in) {
        RecipeChoice.MaterialChoice choice = mock(RecipeChoice.MaterialChoice.class);
        when(choice.getChoices()).thenReturn(List.of(in));
        return choice;
    }

    private static Recipe recipe(Class<? extends CookingRecipe<?>> type, String key, Material out, boolean meta,
                                 RecipeChoice choice) {
        ItemStack result = mock(ItemStack.class);
        when(result.getType()).thenReturn(out);
        when(result.getAmount()).thenReturn(1);
        when(result.hasItemMeta()).thenReturn(meta);
        CookingRecipe<?> r = mock(type);
        when(r.getKey()).thenReturn(NamespacedKey.fromString(key));
        when(r.getInputChoice()).thenReturn(choice);
        when(r.getResult()).thenReturn(result);
        return r;
    }

    private static UtilRecipe one(String id, String in, String out) {
        return new UtilRecipe(id, "furnace", 0, 0, List.of(new Part(in, 1)), new Part(out, 1), 0);
    }

    @Test void smeltingImportsOnlyPlainVanilla() {
        List<Recipe> all = List.of(
                recipe(FurnaceRecipe.class, "minecraft:iron_ingot_from_smelting_raw_iron", Material.IRON_INGOT, false, of(Material.RAW_IRON)),
                recipe(FurnaceRecipe.class, "minecraft:glass", Material.GLASS, false, of(Material.SAND, Material.RED_SAND)),
                recipe(FurnaceRecipe.class, "otro:glass", Material.GLASS, false, of(Material.DIRT)),
                recipe(FurnaceRecipe.class, "minecraft:con_datos", Material.GLASS, true, of(Material.STONE)),
                recipe(FurnaceRecipe.class, "minecraft:exacta", Material.GLASS, false, mock(RecipeChoice.ExactChoice.class)),
                recipe(FurnaceRecipe.class, "minecraft:glass_otra", Material.GLASS_PANE, false, of(Material.SAND)), // ya hay una
                recipe(BlastingRecipe.class, "minecraft:alto_horno", Material.IRON_INGOT, false, of(Material.IRON_ORE)),
                mock(ShapedRecipe.class));

        assertEquals(List.of(one("smelt_raw_iron", "RAW_IRON", "IRON_INGOT"), one("smelt_sand", "SAND", "GLASS"),
                one("smelt_red_sand", "RED_SAND", "GLASS")), VanillaSmelting.read(all.iterator()));
    }
}
