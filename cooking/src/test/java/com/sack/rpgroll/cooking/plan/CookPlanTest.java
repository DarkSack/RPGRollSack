package com.sack.rpgroll.cooking.plan;

import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Part;
import com.sack.rpgroll.cooking.model.Recipe;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static com.sack.rpgroll.cooking.registry.Fixture.own;
import static com.sack.rpgroll.cooking.registry.Fixture.recipe;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CookPlanTest {

    private static CookPlan plan(String target, int amount, Object... have) {
        return CookPlan.of(Catalog.get(), own(target), amount, stock(have));
    }

    private static Map<ItemRef, Integer> stock(Object... have) {
        Map<ItemRef, Integer> out = new HashMap<>();
        for (int i = 0; i < have.length; i += 2) {
            out.put(own((String) have[i]), (Integer) have[i + 1]);
        }
        return out;
    }

    private static Map<String, Integer> batches(CookPlan plan) {
        return plan.steps().stream().collect(Collectors.toMap(s -> s.recipe().id(), CookPlan.Step::batches));
    }

    /** Lo que falta, por su primera opción. */
    private static Map<String, Integer> missing(CookPlan plan) {
        return plan.missing().stream().collect(Collectors.toMap(m -> m.part().options().getFirst().id(),
                CookPlan.Missing::amount));
    }

    @Test
    void theWholeCatalogLoads() {
        assertTrue(Catalog.get().problems().isEmpty(), Catalog.get().problems()::toString);
        assertEquals(174, Catalog.get().recipes().size());
    }

    @Test
    void loafFromNothing() {
        CookPlan plan = plan("loaf", 1);
        assertEquals(Map.of("flour", 3, "salt", 1, "starter", 1, "bread_dough", 1, "proofed_dough", 1, "loaf", 1),
                batches(plan));
        assertEquals(Map.of("wheat", 6, "apple", 1, "jar", 2), missing(plan));
        assertEquals("loaf", plan.steps().getLast().recipe().id());
    }

    /** Lo de cada tanda es justo lo que cuesta, y todo junto lo que se saca. */
    @Test
    void dealsWhatItTakes() {
        CookPlan plan = plan("loaf", 2, "mc:wheat", 40, "mc:apple", 2, "jar", 9);
        assertEquals(List.of(), plan.missing());
        for (CookPlan.Step step : plan.steps()) {
            assertEquals(step.batches(), step.uses().size());
            step.uses().forEach(use -> assertTrue(CookPlan.pays(step.recipe(), use), () -> step.recipe().id() + " " + use));
        }
        assertEquals(Map.of(own("mc:wheat"), 6, own("mc:apple"), 1), plan.taken().entrySet().stream().filter(e -> !e.getKey().equals(own("jar")))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)));
    }

    /** Una alternativa no le quita a otro paso lo único que le vale: comprado lo que faltaba, ya no falta nada. */
    @Test
    void whatWasMissingIsEnough() {
        for (Recipe dish : Bundled.get().recipes()) {
            Map<ItemRef, Integer> have = new HashMap<>();
            CookPlan.of(Bundled.get(), dish.output(), 1, have).missing().forEach(m -> have.merge(m.part().options().getFirst(), m.amount(), Integer::sum));
            assertEquals(List.of(), CookPlan.of(Bundled.get(), dish.output(), 1, have).missing(), dish.id());
        }
    }

    /** Cada paso va después de los que necesita, en todos los platos. */
    @Test
    void stepsAreInCookingOrder() {
        for (Recipe dish : Catalog.get().recipes()) {
            Set<ItemRef> made = new HashSet<>();
            List<CookPlan.Step> steps = CookPlan.of(Catalog.get(), dish.output(), 1, Map.of()).steps();
            Set<ItemRef> all = steps.stream().map(s -> s.recipe().output()).collect(Collectors.toSet());
            for (CookPlan.Step step : steps) {
                for (Part part : step.recipe().parts()) {
                    ItemRef in = part.options().getFirst();
                    assertTrue(!all.contains(in) || made.contains(in), () -> dish.id() + ": " + step.recipe().id());
                }
                made.add(step.recipe().output());
            }
        }
    }

    @Test
    void usesWhatYouHave() {
        CookPlan plan = plan("loaf", 1, "flour", 5, "salt", 1, "mc:apple", 1, "jar", 2);
        assertEquals(Set.of("starter", "bread_dough", "proofed_dough", "loaf"), batches(plan).keySet());
        assertTrue(plan.missing().isEmpty());
        assertEquals("starter", plan.next().orElseThrow().recipe().id());
    }

    @Test
    void sharedIntermediateIsMadeOnce() {
        CookPlan plan = plan("beef_taco", 2);
        assertEquals(1, plan.steps().stream().filter(s -> s.recipe().id().equals("salt")).count());
        assertEquals(1, batches(plan).get("salt"));
        assertEquals(17, plan.steps().size());
    }

    /** Los granos y la hoja salen de la misma mazorca: no se piden dos veces. */
    @Test
    void byproductSharesItsBatch() {
        CookPlan plan = plan("tamales", 4);
        assertEquals(2, batches(plan).get("corn_kernels"));
        assertEquals(2, missing(plan).get("corn"));
    }

    /** Dos verduras distintas valen para «dos verduras cualesquiera». */
    @Test
    void mixesAlternatives() {
        assertTrue(plan("chopped_vegetables", 3, "tomato", 1, "mc:carrot", 1).missing().isEmpty());
        assertEquals(1, missing(plan("chopped_vegetables", 3, "mc:carrot", 1)).values().iterator().next());
    }

    /** Lo que ya hay del propio plato no cuenta: se piden dos más. */
    @Test
    void alwaysCooksTheTarget() {
        assertEquals(2, batches(plan("flour", 4, "flour", 10)).get("flour"));
    }

    @Test
    void batchesWithWhatThereIs() {
        Recipe dough = Catalog.get().recipe("bread_dough").orElseThrow();
        assertEquals(2, CookPlan.batches(dough, stock("flour", 9, "salt", 5, "starter", 2), 16));
        assertEquals(1, CookPlan.batches(dough, stock("flour", 9, "salt", 5, "starter", 2), 1));
        assertEquals(0, CookPlan.batches(dough, stock("flour", 9, "salt", 5), 16));
        Recipe starter = Catalog.get().recipe("starter").orElseThrow();
        assertEquals(0, CookPlan.batches(starter, stock("flour", 1, "mc:apple", 1, "jar", 1), 16));
    }

    @Test
    void rawHasNoSteps() {
        CookPlan plan = plan("tomato", 1);
        assertTrue(plan.steps().isEmpty());
        assertEquals(Map.of("tomato", 1), missing(plan));
        assertFalse(plan.next().isPresent());
    }

    /** Lo que se retiró paga la receta de cualquier forma válida de repartirlo, y solo si es justo. */
    @Test
    void pays() {
        ItemRef a = own("a");
        ItemRef b = own("b");
        ItemRef c = own("c");
        Recipe r = recipe("x", 1, "a").withParts(List.of(new Part(List.of(a, b), 2), new Part(List.of(a, c), 2)));
        assertTrue(CookPlan.pays(r, Map.of(a, 2, b, 2)));
        assertTrue(CookPlan.pays(r, Map.of(a, 3, c, 1)));
        assertFalse(CookPlan.pays(r, Map.of(b, 3, a, 1)));
        assertFalse(CookPlan.pays(r, Map.of(a, 5)));
        assertFalse(CookPlan.pays(r, Map.of(a, 3)));
    }
}
