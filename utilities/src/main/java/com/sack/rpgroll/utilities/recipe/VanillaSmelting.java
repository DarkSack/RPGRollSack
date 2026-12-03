package com.sack.rpgroll.utilities.recipe;

import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Las recetas de horno del juego, una por material de entrada. Solo las de {@code minecraft} y solo con ítems sin datos:
 * las de otros plugins pueden pedir o dar ítems propios que un material suelto no distingue.
 */
public final class VanillaSmelting {
    private static final String FURNACE = "furnace";

    private VanillaSmelting() {
    }

    public static List<UtilRecipe> read(Iterator<Recipe> recipes) {
        Map<Material, UtilRecipe> out = new LinkedHashMap<>();
        while (recipes.hasNext()) {
            if (!(recipes.next() instanceof FurnaceRecipe f) || !f.getKey().getNamespace().equals(NamespacedKey.MINECRAFT)
                    || !(f.getInputChoice() instanceof RecipeChoice.MaterialChoice in)) {
                continue;
            }
            ItemStack result = f.getResult();
            if (result.hasItemMeta()) continue;
            Part output = new Part(result.getType().name(), result.getAmount());
            for (Material m : in.getChoices()) {
                out.putIfAbsent(m, new UtilRecipe("smelt_" + m.name().toLowerCase(Locale.ROOT), FURNACE, 0, 0,
                        List.of(new Part(m.name(), 1)), output, 0));
            }
        }
        return List.copyOf(out.values());
    }
}
