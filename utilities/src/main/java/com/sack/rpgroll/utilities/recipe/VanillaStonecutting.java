package com.sack.rpgroll.utilities.recipe;

import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.StonecuttingRecipe;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Las recetas del cortapiedras del juego, con el mismo filtro que {@link VanillaSmelting}: de cada bloque salen varias. */
public final class VanillaStonecutting {
    private static final String STONECUTTER = "stonecutter";

    private VanillaStonecutting() {
    }

    public static List<UtilRecipe> read(Iterator<Recipe> recipes) {
        Map<String, UtilRecipe> out = new LinkedHashMap<>();
        while (recipes.hasNext()) {
            if (!(recipes.next() instanceof StonecuttingRecipe c) || !c.getKey().getNamespace().equals(NamespacedKey.MINECRAFT)
                    || !(c.getInputChoice() instanceof RecipeChoice.MaterialChoice in)) {
                continue;
            }
            ItemStack result = c.getResult();
            if (result.hasItemMeta()) continue;
            Part output = new Part(result.getType().name(), result.getAmount());
            for (Material m : in.getChoices()) {
                String id = ("cut_" + m.name() + "_" + output.key()).toLowerCase(Locale.ROOT);
                out.putIfAbsent(id, new UtilRecipe(id, STONECUTTER, 0, 0, List.of(new Part(m.name(), 1)), output, 0));
            }
        }
        return List.copyOf(out.values());
    }
}
