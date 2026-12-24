package com.sack.rpgroll.cooking.item;

import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.registry.ContentRegistry;
import com.sack.rpgroll.cooking.registry.GainCheck;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.Recipe;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class VanillaFoodsTest {

    private static final List<String> FOODS = List.of("bread", "cake", "cookie");
    private final Map<NamespacedKey, Recipe> live = new HashMap<>();
    private final Map<NamespacedKey, String> exchanges = new HashMap<>();
    private final Map<NamespacedKey, Recipe> originals = new HashMap<>();
    private Set<String> known = Set.of("loaf", "cake", "cookies");
    private final VanillaFoods foods = new VanillaFoods(new VanillaFoods.Table() {
        @Override
        public Recipe take(NamespacedKey key) {
            return live.remove(key);
        }

        @Override
        public void put(NamespacedKey key, Recipe recipe) {
            assertFalse(live.containsKey(key), "repetida: " + key);
            live.put(key, recipe);
        }

        @Override
        public boolean exchange(NamespacedKey key, ItemRef from, ItemRef to) {
            if (known.contains(from.id())) {
                exchanges.put(key, from + ">" + to);
            }
            return known.contains(from.id());
        }

        @Override
        public void endExchange(NamespacedKey key) {
            exchanges.remove(key);
        }
    });

    VanillaFoodsTest() {
        reload();
    }

    /** El servidor vuelve a leer las suyas y olvida las de los plugins. */
    private void reload() {
        live.clear();
        exchanges.clear();
        List.of("bread", "cake", "cookie", "pumpkin_pie").forEach(id -> live.put(NamespacedKey.minecraft(id), mock(Recipe.class)));
        originals.clear();
        originals.putAll(live);
    }

    private void assertHard() {
        assertEquals(Set.of(NamespacedKey.minecraft("pumpkin_pie")), live.keySet());
        assertEquals(Set.of("rpgcooking:loaf>minecraft:bread", "rpgcooking:cake>minecraft:cake", "rpgcooking:cookies>minecraft:cookie"),
                Set.copyOf(exchanges.values()));
        assertTrue(exchanges.keySet().stream().allMatch(k -> k.getNamespace().equals(CookingItems.NAMESPACE)), "si no, VanillaGuard las corta");
    }

    private void assertVanilla() {
        assertEquals(originals.keySet(), live.keySet());
        originals.forEach((key, recipe) -> assertSame(recipe, live.get(key)));
        assertTrue(exchanges.isEmpty());
    }

    @Test
    void hardRemovesThree() {
        foods.apply(true);
        assertHard();
        assertEquals(3, foods.keys().size());
    }

    @Test
    void backAndForth() {
        foods.apply(false);
        assertVanilla();
        foods.apply(true);
        foods.apply(true);
        assertHard();
        reload();
        foods.serverReloaded();
        foods.apply(true);
        assertHard();
        foods.apply(false);
        assertVanilla();
        foods.apply(true);
        foods.close();
        assertVanilla();
        foods.close();
        assertVanilla();
    }

    @Test
    void alreadyGone() {
        live.remove(NamespacedKey.minecraft("cookie"));
        originals.remove(NamespacedKey.minecraft("cookie"));
        foods.apply(true);
        assertHard();
        foods.close();
        assertVanilla();
    }

    /** Un paquete de datos la quitó en la recarga: la de antes ya no vale. */
    @Test
    void forgetsWhatTheServerForgot() {
        foods.apply(true);
        reload();
        live.remove(NamespacedKey.minecraft("bread"));
        originals.remove(NamespacedKey.minecraft("bread"));
        foods.serverReloaded();
        foods.apply(true);
        foods.apply(false);
        assertVanilla();
    }

    /** Sin nada que cambiar por pan, quitarlo lo haría desaparecer del servidor. */
    @Test
    void withoutASubstituteItStays() {
        known = Set.of("cake", "cookies");
        foods.apply(true);
        assertTrue(live.containsKey(NamespacedKey.minecraft("bread")));
        assertEquals(2, exchanges.size());
    }

    @Test
    void unknownValue(@TempDir Path folder) throws Exception {
        assertTrue(VanillaFoods.hard("hard"));
        assertTrue(VanillaFoods.hard("HARD"));
        assertFalse(VanillaFoods.hard("keep"));
        assertFalse(VanillaFoods.hard("fuerte"));
        for (String value : List.of("fuerte", "hard", "keep")) {
            Files.writeString(folder.resolve("config.yml"), "vanilla-foods: " + value + "\n");
            assertEquals(value.equals("fuerte") ? List.of("vanilla_foods") : List.of(),
                    ContentRegistry.load(folder, ref -> true).problems().stream().map(p -> p.key()).toList(), value);
        }
    }

    /** Ninguna vuelta con los tres cambios da más de lo que gasta, y todos cambian algo que existe. */
    @Test
    void exchangeGivesNothing() {
        List<GainCheck.Edge> edges = VanillaFoods.edges();
        assertEquals(3, edges.size());
        ContentRegistry content = ContentRegistry.load(Path.of("src/main/resources"), ref -> ref.type().equals("minecraft"), edges);
        assertEquals(List.of(), content.problems());
        for (GainCheck.Edge edge : edges) {
            assertEquals(1, edge.ratio());
            assertTrue(content.item(ItemRef.parse(edge.in())).isPresent(), edge.in());
        }
        assertEquals(FOODS, edges.stream().map(e -> ItemRef.parse(e.out()).id()).toList());
    }
}
