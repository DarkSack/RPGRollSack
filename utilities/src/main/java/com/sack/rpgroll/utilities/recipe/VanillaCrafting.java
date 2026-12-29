package com.sack.rpgroll.utilities.recipe;

import com.sack.rpgroll.utilities.order.Way;
import com.sack.rpgroll.utilities.order.Way.Need;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/**
 * Las recetas de la mesa de crafteo del servidor, para los pedidos: las del juego y las de los plugins que se digan. Solo las
 * que piden materiales sueltos y dan algo sin datos: ni fuegos, ni tintes, ni mapas.
 */
public final class VanillaCrafting {
    private static final int SIDE = 3;

    private VanillaCrafting() {}

    /**
     * @param namespaces los de otros plugins que valen además del juego
     * @param keyOf      la clave de un resultado, o null si no es un objeto normal
     * @param rest       lo que queda en la mesa de un material (el cubo de la leche), o null
     */
    public static List<Way> read(Iterator<Recipe> recipes, Set<String> namespaces, Function<ItemStack, String> keyOf, UnaryOperator<Material> rest) {
        List<Way> out = new ArrayList<>();
        while (recipes.hasNext()) {
            Recipe r = recipes.next();
            NamespacedKey key;
            List<RecipeChoice> cells;
            if (r instanceof ShapedRecipe s) {
                key = s.getKey();
                cells = cells(s);
            } else if (r instanceof ShapelessRecipe s) {
                key = s.getKey();
                cells = new ArrayList<>(s.getChoiceList());
            } else {
                continue;
            }
            String from = key.getNamespace();
            if (from.equals(UtilRecipe.KEY_NAMESPACE)) continue; // las nuestras dan un relleno: van por su registro
            if (!from.equals(NamespacedKey.MINECRAFT) && !namespaces.contains(from)) continue;
            Way w = way(key.toString(), cells, r.getResult(), keyOf, rest);
            if (w != null) out.add(w);
        }
        return out;
    }

    private static List<RecipeChoice> cells(ShapedRecipe s) {
        List<RecipeChoice> out = new ArrayList<>(Collections.nCopies(SIDE * SIDE, null));
        String[] shape = s.getShape();
        for (int y = 0; y < shape.length; y++) {
            for (int x = 0; x < shape[y].length(); x++) out.set(y * SIDE + x, s.getChoiceMap().get(shape[y].charAt(x)));
        }
        return out;
    }

    private static Way way(String id, List<RecipeChoice> cells, ItemStack result, Function<ItemStack, String> keyOf, UnaryOperator<Material> rest) {
        Map<List<String>, Integer> amounts = new LinkedHashMap<>();
        List<Integer> grid = new ArrayList<>(Collections.nCopies(SIDE * SIDE, -1));
        Map<String, Integer> gives = new HashMap<>();
        for (int i = 0; i < cells.size(); i++) {
            RecipeChoice c = cells.get(i);
            if (c == null) continue;
            if (!(c instanceof RecipeChoice.MaterialChoice m) || m.getChoices().isEmpty()) return null;
            List<String> options = m.getChoices().stream().map(Material::name).toList();
            amounts.merge(options, 1, Integer::sum);
            grid.set(i, List.copyOf(amounts.keySet()).indexOf(options));
            Material left = rest.apply(m.getChoices().getFirst());
            if (left != null) gives.merge(left.name(), 1, Integer::sum);
        }
        String out = keyOf.apply(result);
        if (out == null || amounts.isEmpty()) return null;
        gives.merge(out, result.getAmount(), Integer::sum);
        List<Need> needs = new ArrayList<>();
        amounts.forEach((keys, n) -> needs.add(new Need(keys, n)));
        return new Way(id, Way.Kind.CRAFT, UtilRecipe.CRAFTING, 0, needs, gives, grid, 0, 0, Set.of());
    }
}
