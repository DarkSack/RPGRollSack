package com.sack.rpgroll.cooking.registry;

import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Recipe;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static com.sack.rpgroll.cooking.registry.Fixture.own;
import static com.sack.rpgroll.cooking.registry.Fixture.recipe;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RecipeValidatorTest {

    /** Todo lo vanilla existe; los platos finales son los que acaban en «_dish». */
    private static List<Problem> check(Recipe... recipes) {
        return RecipeValidator.check(List.of(recipes), ref -> ref.type().equals("minecraft"),
                ref -> ref.id().endsWith("_dish"));
    }

    @Test
    void unknownIngredient() {
        Problem p = check(recipe("a_dish", 1, "nothing")).getFirst();
        assertEquals(Problem.Level.ERROR, p.level());
        assertEquals("a_dish", p.where());
        assertEquals("missing", p.key());
        assertEquals(List.of("rpgcooking:nothing"), p.args());
    }

    @Test
    void cycleNamesEveryStep() {
        List<Problem> problems = check(recipe("a", 1, "c"), recipe("b", 1, "a"), recipe("c", 1, "b"));
        assertEquals(Set.of("a", "b", "c"), problems.stream().map(Problem::where).collect(Collectors.toSet()));
        assertTrue(problems.stream().allMatch(p -> p.key().equals("cycle")), problems::toString);
        for (String id : List.of("a", "b", "c")) {
            assertTrue(problems.getFirst().args().getFirst().contains(own(id).toString()));
        }
    }

    /** Aunque haya otra forma de hacerlo, una vuelta sobre sí misma no vale. */
    @Test
    void selfFeedingIsACycle() {
        assertEquals("cycle", check(recipe("starter_dish", 2, "starter_dish", "mc:wheat")).getFirst().key());
    }

    @Test
    void orphan() {
        List<Problem> problems = check(recipe("salt", 1, "mc:sand"));
        assertEquals(1, problems.size());
        assertEquals(Problem.Level.WARNING, problems.getFirst().level());
        assertEquals("orphan", problems.getFirst().key());
    }

    @Test
    void byproductsAreAvailableAndNeverOrphans() {
        Recipe flour = recipe("flour", 1, "mc:wheat");
        Recipe withBran = new Recipe(flour.id(), flour.station(), flour.parts(), 0, 0, flour.output(), 1, 20,
                flour.heat(), null, null, own("bran"), 1, null, null);
        assertTrue(check(withBran, recipe("cake_dish", 1, "flour")).isEmpty());
        assertTrue(check(withBran, recipe("cake_dish", 1, "flour", "bran")).isEmpty());
    }

    /** Picada y filete salen de la misma res en la tabla: la receta se elige en el menú. */
    @Test
    void sameInputsAllowed() {
        assertTrue(check(recipe("ground_dish", 2, "mc:beef"), recipe("fillet_dish", 2, "mc:beef")).isEmpty());
    }

    @Test
    void brokenChain() {
        List<Problem> problems = check(recipe("bread_dough", 2, "flour*4"), recipe("proofed_dough", 2, "bread_dough*2"),
                recipe("loaf_dish", 1, "proofed_dough"));
        assertEquals(List.of("bread_dough", "proofed_dough", "loaf_dish"),
                problems.stream().filter(p -> p.level() == Problem.Level.ERROR).map(Problem::where).toList());
        assertEquals(List.of("rpgcooking:bread_dough"), problems.get(1).args());
    }

    @Test
    void vesselMustExist() {
        Recipe r = recipe("jam_dish", 1, "mc:apple");
        Recipe jam = new Recipe(r.id(), r.station(), r.parts(), 0, 0, r.output(), 1, 20, r.heat(), null,
                new ItemRef("rpgcooking", "jar"), null, 0, null, null);
        assertEquals(List.of("rpgcooking:jar"), check(jam).getFirst().args());
    }
}
