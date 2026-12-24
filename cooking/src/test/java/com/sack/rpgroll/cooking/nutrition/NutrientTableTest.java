package com.sack.rpgroll.cooking.nutrition;

import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.plan.Bundled;
import com.sack.rpgroll.cooking.plan.Effort;
import com.sack.rpgroll.cooking.registry.ContentRegistry;
import com.sack.rpgroll.cooking.registry.Fixture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static com.sack.rpgroll.cooking.registry.Fixture.own;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NutrientTableTest {

    private final ContentRegistry content = Bundled.get();
    private final Effort effort = new Effort(content);
    private final NutrientTable table = new NutrientTable(content, effort);

    private static Nutrient top(Nutrients n) {
        return Nutrient.FOOD.stream().max((a, b) -> Double.compare(n.get(a), n.get(b))).orElseThrow();
    }

    private static double total(Nutrients n) {
        return Nutrient.FOOD.stream().mapToDouble(n::get).sum();
    }

    @Test
    void everyDishFeeds() {
        for (CookItem dish : content.items().stream().filter(i -> i.kind().edible()).toList()) {
            Nutrients n = table.of(dish.ref());
            assertTrue(total(n) > 0, dish.id());
            Arrays.stream(Nutrient.values()).forEach(x -> assertTrue(n.get(x) >= 0 && n.get(x) <= 100, dish.id() + " " + x));
        }
        assertEquals(Nutrients.ZERO, table.of(own("flour")), "una preparación no se come");
    }

    @Test
    void followsTheChain() {
        assertEquals(Nutrient.PROTEIN, top(table.of(own("grilled_steak"))));
        assertEquals(Nutrient.CARBS, top(table.of(own("toast"))));
        assertEquals(Nutrient.FRUIT, top(table.of(own("lemonade"))));
        assertEquals(30, table.of(own("lemonade")).get(Nutrient.HYDRATION));
        assertEquals(15, table.of(own("tomato_soup")).get(Nutrient.HYDRATION));
        assertEquals(0, table.of(own("toast")).get(Nutrient.HYDRATION));
        Nutrients taco = table.of(own("beef_taco"));
        assertTrue(Nutrient.FOOD.stream().filter(x -> taco.get(x) >= 1).count() >= 3, taco.toString());
    }

    /** Comer un plato da más de lo que cuesta gastarlo; la comida de Minecraft, menos. */
    @Test
    void mealPaysForItself() {
        NutritionRules rules = content.nutrition();
        for (CookItem dish : content.items().stream().filter(i -> i.kind().edible()).toList()) {
            double points = effort.hunger(dish.ref()) * (1 + Effort.SATURATION);
            assertTrue(total(table.of(dish.ref())) > points * rules.loss() * Nutrient.FOOD.size(), dish.id());
        }
        assertTrue(total(table.of(own("mc:bread"))) < (5 + 6) * rules.loss() * Nutrient.FOOD.size());
    }

    @Test
    void vanillaFood() {
        Nutrients apple = table.of(own("mc:apple"));
        assertEquals(8, apple.get(Nutrient.FRUIT), 1e-9);
        assertEquals(8, total(apple), 1e-9);
        assertEquals(Nutrients.ZERO, table.of(own("mc:stone")));
    }

    @Test
    void everyRawIngredientIsListed() {
        Set<ItemRef> raw = content.recipes().stream().flatMap(r -> r.parts().stream()).flatMap(p -> p.options().stream())
                .filter(ref -> content.producing(ref).stream().noneMatch(r -> r.output().equals(ref))).collect(Collectors.toSet());
        raw.removeAll(content.nutrition().raw().keySet());
        // Lo del compost no se come.
        raw.removeIf(ref -> content.using(ref).stream().allMatch(r -> r.id().equals("compost") || r.id().endsWith("_fertilizer")));
        assertEquals(Set.of(), raw);
    }

    @Test
    void writtenWinsAndABatchDoesNotMultiply(@TempDir Path folder) throws IOException {
        Fixture.write(folder, "nutrition.yml", """
                raw:
                  "minecraft:egg": {protein: 1}
                  "minecraft:apple": {fruit: 1}
                """);
        ContentRegistry c = Fixture.load(folder, "foods/a.yml", """
                eggs:
                  hunger: 5
                  recipe: {station: pan, ingredients: [{item: "minecraft:egg", amount: 3}, {item: "minecraft:apple"}], amount: 3, duration_ticks: 20}
                many:
                  hunger: 5
                  recipe: {station: pan, ingredients: [{item: "minecraft:egg", amount: 3}, {item: "minecraft:apple"}], amount: 1, duration_ticks: 20}
                bar:
                  nutrition: {fat: 7}
                  recipe: {station: pan, ingredients: [{item: "minecraft:egg"}], duration_ticks: 20}
                broth:
                  nutrition: {fat: 7}
                  hydration: 15
                  recipe: {station: pan, ingredients: [{item: "minecraft:egg"}, {item: "minecraft:apple"}], duration_ticks: 20}
                """);
        assertEquals(List.of(), c.problems());
        NutrientTable t = new NutrientTable(c, new Effort(c));
        assertEquals(3 * 5 * 1.6 * 0.75, t.of(own("eggs")).get(Nutrient.PROTEIN), 1e-4);
        assertEquals(t.of(own("many")), t.of(own("eggs")), "el reparto no depende de la tanda");
        assertEquals(7, t.of(own("bar")).get(Nutrient.FAT));
        assertEquals(0, t.of(own("bar")).get(Nutrient.PROTEIN));
        assertEquals(0, t.of(own("bar")).get(Nutrient.HYDRATION));
        assertEquals(7, t.of(own("broth")).get(Nutrient.FAT));
        assertEquals(15, t.of(own("broth")).get(Nutrient.HYDRATION), "lo escrito en los dos sitios vale");
    }

    /** Lo que sobra de moler harina no alimenta dos veces. */
    @Test
    void sharedStepsAreSplit() {
        double loaf = table.raw(own("loaf")).get(Nutrient.CARBS);
        assertEquals(loaf / 4, table.raw(own("bread_slice")).get(Nutrient.CARBS), 1e-9);
        assertEquals(Nutrients.ZERO, table.raw(own("bran")));
    }
}
