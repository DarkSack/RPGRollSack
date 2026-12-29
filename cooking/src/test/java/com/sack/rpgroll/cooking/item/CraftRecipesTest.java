package com.sack.rpgroll.cooking.item;

import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.ItemKind;
import com.sack.rpgroll.cooking.model.Shape;
import com.sack.rpgroll.cooking.plan.Bundled;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CraftRecipesTest {

    private final List<NamespacedKey> live = new ArrayList<>();
    private final List<Shape> shapes = Bundled.get().crafts();
    private final CraftRecipes recipes = new CraftRecipes(new CraftRecipes.Table() {
        @Override
        public void add(NamespacedKey key, Shape shape) {
            assertTrue(!live.contains(key), () -> "repetida: " + key);
            live.add(key);
        }

        @Override
        public void remove(NamespacedKey key) {
            live.remove(key);
        }
    });

    /** Todo lo que no se cocina ni se cosecha se hace en la mesa, y cada receta es distinta. */
    @Test
    void everythingElseIsCrafted() {
        Set<String> wanted = Bundled.get().items().stream()
                .filter(i -> !Set.of(ItemKind.RAW, ItemKind.PREP, ItemKind.FOOD, ItemKind.DRINK, ItemKind.FEAST, ItemKind.SEED, ItemKind.FERTILIZER, ItemKind.PAGE).contains(i.kind()))
                .map(CookItem::id).collect(Collectors.toSet());
        assertEquals(wanted, shapes.stream().map(Shape::item).collect(Collectors.toSet()));
        Set<Object> seen = new HashSet<>();
        for (Shape shape : shapes) {
            Set<Character> used = String.join("", shape.rows()).replace(" ", "").chars().mapToObj(c -> (char) c).collect(Collectors.toSet());
            assertEquals(used, shape.keys().keySet(), shape.item());
            shape.keys().values().forEach(m -> assertNotNull(Material.getMaterial(m.id().toUpperCase(Locale.ROOT)), shape.item() + ": " + m));
            assertTrue(seen.add(shape.rows().stream().map(r -> r.chars().mapToObj(c -> String.valueOf(shape.keys().get((char) c)))
                    .toList()).toList()), shape.item() + " choca con otra");
        }
    }

    /** {@code /minecraft:reload} borra las recetas de los plugins: se ponen otra vez, sin repetir. */
    @Test
    void survivesReload() {
        recipes.register(shapes);
        assertEquals(shapes.size(), live.size());
        assertTrue(live.stream().allMatch(k -> k.getNamespace().equals(CookingItems.NAMESPACE)));
        recipes.register(shapes);
        assertEquals(shapes.size(), live.size());
        live.clear();
        recipes.register(shapes);
        assertEquals(shapes.size(), live.size());
        recipes.unregister();
        assertEquals(List.of(), live);
    }
}
