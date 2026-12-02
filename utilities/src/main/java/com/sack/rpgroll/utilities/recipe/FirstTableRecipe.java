package com.sack.rpgroll.utilities.recipe;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Server;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** La receta vanilla de la primera mesa (T1), la única que se craftea a mano; las demás salen de ella. */
public final class FirstTableRecipe {
    private static final String ID = TableType.id(1);
    public static final NamespacedKey KEY = new NamespacedKey(UtilRecipe.KEY_NAMESPACE, ID);
    private static final String[] SHAPE = {"CIC", "CTC", "SSS"};
    private static final Map<Character, Material> INGREDIENTS = Map.of('C', Material.COPPER_INGOT, 'I', Material.IRON_INGOT,
            'T', Material.CRAFTING_TABLE, 'S', Material.STONE);

    private FirstTableRecipe() {
    }

    public static UtilRecipe recipe() {
        List<UtilRecipe.Part> parts = new ArrayList<>();
        for (String row : SHAPE) {
            for (char c : row.toCharArray()) parts.add(new UtilRecipe.Part(INGREDIENTS.get(c).name(), 1));
        }
        return new UtilRecipe(ID, UtilRecipe.CRAFTING, 0, 3, List.copyOf(parts), new UtilRecipe.Part(ID, 1), 0);
    }

    /** Añade la receta; si ya estaba, la quita antes. */
    public static void register(Server server, ItemStack result) {
        unregister(server);
        ShapedRecipe r = new ShapedRecipe(KEY, result).shape(SHAPE);
        INGREDIENTS.forEach((c, m) -> r.setIngredient(c, new RecipeChoice.MaterialChoice(m)));
        server.addRecipe(r);
    }

    public static void unregister(Server server) {
        server.removeRecipe(KEY);
    }
}
