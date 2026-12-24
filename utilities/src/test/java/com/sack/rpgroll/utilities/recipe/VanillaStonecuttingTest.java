package com.sack.rpgroll.utilities.recipe;

import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.StonecuttingRecipe;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class VanillaStonecuttingTest {
    private static Recipe cut(String key, Material out, int amount, boolean meta, Material... in) {
        RecipeChoice.MaterialChoice choice = mock(RecipeChoice.MaterialChoice.class);
        when(choice.getChoices()).thenReturn(List.of(in));
        ItemStack result = mock(ItemStack.class);
        when(result.getType()).thenReturn(out);
        when(result.getAmount()).thenReturn(amount);
        when(result.hasItemMeta()).thenReturn(meta);
        StonecuttingRecipe r = mock(StonecuttingRecipe.class);
        when(r.getKey()).thenReturn(NamespacedKey.fromString(key));
        when(r.getInputChoice()).thenReturn(choice);
        when(r.getResult()).thenReturn(result);
        return r;
    }

    private static UtilRecipe one(String id, String in, String out, int amount) {
        return new UtilRecipe(id, "stonecutter", 0, 0, List.of(new Part(in, 1)), new Part(out, amount), 0);
    }

    /** Al revés que el horno, una misma entrada da varias cosas: entran todas. */
    @Test void everyCutOfABlockIsImported() {
        List<Recipe> all = List.of(
                cut("minecraft:stone_slab_from_stone_stonecutting", Material.STONE_SLAB, 2, false, Material.STONE),
                cut("minecraft:stone_bricks_from_stone_stonecutting", Material.STONE_BRICKS, 1, false, Material.STONE),
                cut("otro:slab", Material.STONE_SLAB, 9, false, Material.DIRT),
                cut("minecraft:con_datos", Material.STONE_SLAB, 2, true, Material.ANDESITE),
                mock(FurnaceRecipe.class));
        assertEquals(List.of(one("cut_stone_stone_slab", "STONE", "STONE_SLAB", 2),
                one("cut_stone_stone_bricks", "STONE", "STONE_BRICKS", 1)), VanillaStonecutting.read(all.iterator()));
    }
}
