package com.sack.rpgroll.cooking;

import com.sack.rpgroll.cooking.item.CraftRecipes;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.station.Kitchen;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;

import java.util.function.Supplier;

/** Las recetas de la mesa en el registro del servidor. */
record ServerRecipes(Supplier<Kitchen.Items> items) implements CraftRecipes.Table {

    @Override
    public void add(NamespacedKey key, CraftRecipes.Shape shape) {
        ShapedRecipe recipe = new ShapedRecipe(key, items.get().create(ItemRef.own(shape.item()), shape.amount()).orElseThrow());
        recipe.shape(shape.rows().toArray(String[]::new));
        shape.keys().forEach((letter, ref) -> {
            ItemStack item = items.get().create(ref, 1).orElseThrow();
            recipe.setIngredient(letter, ref.type().equals(ItemRef.VANILLA) ? new RecipeChoice.MaterialChoice(item.getType())
                    : new RecipeChoice.ExactChoice(item));
        });
        Bukkit.addRecipe(recipe);
    }

    @Override
    public void remove(NamespacedKey key) {
        Bukkit.removeRecipe(key);
    }
}
