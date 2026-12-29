package com.sack.rpgroll.utilities.store;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/** De las recetas de la mesa de trabajo del juego, las que van y vuelven sin perder nada: nueve lingotes y su bloque. */
public final class VanillaCompacting {
    public record Both(Material small, Material big, int ratio) {}

    private VanillaCompacting() {}

    public static List<Both> read(Iterator<Recipe> recipes) {
        List<Both> up = new ArrayList<>();
        Set<Both> down = new HashSet<>();
        while (recipes.hasNext()) {
            Recipe r = recipes.next();
            List<RecipeChoice> in = new ArrayList<>();
            NamespacedKey key;
            if (r instanceof ShapedRecipe s) {
                key = s.getKey();
                for (String row : s.getShape()) for (char c : row.toCharArray()) if (s.getChoiceMap().get(c) != null) in.add(s.getChoiceMap().get(c));
            } else if (r instanceof ShapelessRecipe s) {
                key = s.getKey();
                in.addAll(s.getChoiceList());
            } else {
                continue;
            }
            Material only = key.getNamespace().equals(NamespacedKey.MINECRAFT) ? only(in) : null;
            ItemStack out = r.getResult();
            if (only == null || out.hasItemMeta()) continue;
            if (in.size() > 1 && out.getAmount() == 1) up.add(new Both(only, out.getType(), in.size()));
            if (in.size() == 1 && out.getAmount() > 1) down.add(new Both(out.getType(), only, out.getAmount()));
        }
        return up.stream().filter(down::contains).distinct().toList();
    }

    /** El único material que piden todas las casillas, o null. */
    private static Material only(List<RecipeChoice> in) {
        Set<Material> all = new HashSet<>();
        for (RecipeChoice c : in) {
            if (!(c instanceof RecipeChoice.MaterialChoice m)) return null;
            all.addAll(m.getChoices());
        }
        return all.size() == 1 ? all.iterator().next() : null;
    }
}
