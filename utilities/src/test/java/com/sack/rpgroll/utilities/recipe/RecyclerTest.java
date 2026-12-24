package com.sack.rpgroll.utilities.recipe;

import com.sack.rpgroll.utilities.recipe.RecipesConfig.Machine;
import com.sack.rpgroll.utilities.recipe.RecipesConfig.Problem;
import com.sack.rpgroll.utilities.recipe.RecipesConfig.Source;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Extra;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** {@code recycle:} de una máquina: las piezas de su lista, al revés y con pérdida. */
class RecyclerTest {
    private static final Set<String> IDS = Set.of("gear", "motor", "coil", "plate", "scrap", "dust_iron", "odd");
    private static final String TABLES = """
            recipes:
              plate: {tier: 1, ingredients: {IRON_INGOT: 2}}
              gear: {tier: 1, ingredients: {plate: 4, IRON_NUGGET: 3}}
              motor: {tier: 2, ingredients: {coil: 4, gear: 2, COPPER_INGOT: 1}}
            """;

    private static RecipesConfig load(String tables, String machines) {
        YamlConfiguration y = new YamlConfiguration();
        YamlConfiguration m = new YamlConfiguration();
        try {
            y.loadFromString(tables);
            m.loadFromString("machines:\n" + machines.indent(2));
        } catch (Exception e) {
            throw new AssertionError(e);
        }
        Map<String, Machine> registered = Map.of("recycler", new Machine(3, 3, 1_000_000), "press", new Machine(2, 3, 100_000));
        return RecipesConfig.load(List.of(new Source("recipes.yml", y), new Source("m.yml", m)), IDS::contains, IDS::contains,
                Set.of(), t -> 1_000_000, i -> true, id -> Optional.ofNullable(registered.get(id)), Map.of(), List.of());
    }

    private static String recycler(String recycle) {
        return "recycler: {ticks: 100, energy: 2000, recycle: " + recycle + "}\n";
    }

    private static List<UtilRecipe> recycled(RecipesConfig c) {
        return c.recipes().stream().filter(r -> r.station().equals("recycler")).toList();
    }

    @Test void givesHalfOfEachIngredientRoundedDownPlusScrap() {
        RecipesConfig c = load(TABLES, recycler("{items: [motor, gear]}"));
        assertEquals(List.of(), c.problems());
        assertEquals(List.of(
                new UtilRecipe("recycler/recycle_motor", "recycler", 3, 0, List.of(new Part("motor", 1)), new Part("coil", 2),
                        2000, 100, Map.of(), Map.of(), Map.of(), List.of(new Extra("gear", 1, 1), new Extra("scrap", 1, 1))),
                new UtilRecipe("recycler/recycle_gear", "recycler", 3, 0, List.of(new Part("gear", 1)), new Part("plate", 2),
                        2000, 100, Map.of(), Map.of(), Map.of(), List.of(new Extra("IRON_NUGGET", 1, 1), new Extra("scrap", 1, 1)))),
                recycled(c));
    }

    /** Si una máquina hace la pieza con menos, eso es lo que cuenta: si no, fabricar y reciclar daría ganancia. */
    @Test void theCheapestRecipeOfThePieceCounts() {
        RecipesConfig c = load(TABLES, "press: {ticks: 100, energy: 100, recipes: {gear: {ingredients: {plate: 5}, amount: 2}}}\n"
                + recycler("{items: [gear, plate]}"));
        assertEquals(List.of(), c.problems());
        UtilRecipe gear = recycled(c).get(0);
        assertEquals(new Part("plate", 1), gear.output()); // la mitad de 2,5; las pepitas no hacen falta en la prensa
        assertEquals(List.of(new Extra("scrap", 1, 1)), gear.extras());
        assertEquals(new Part("IRON_INGOT", 1), recycled(c).get(1).output());
    }

    @Test void onlyScrapWhenNothingElseIsLeft() {
        RecipesConfig c = load(TABLES, recycler("{return-percent: 10, scrap: 2, items: [plate]}"));
        assertEquals(new Part("scrap", 2), recycled(c).get(0).output());
        assertEquals(List.of(), recycled(c).get(0).extras());
    }

    @Test void whatCannotBeRecycledIsSkippedWithAReason() {
        RecipesConfig c = load(TABLES, recycler("{return-percent: 10, scrap: 0, items: [plate, coil, IRON_INGOT, nope, 5]}"));
        assertEquals(List.of(), recycled(c));
        assertEquals(List.of("plate", "coil", "IRON_INGOT", "nope", "5").stream()
                .map(p -> new Problem("m.yml", "recycler/recycle_" + p, "recycle")).toList(), c.problems());
        for (String bad : List.of("5", "{}", "{items: gear}", "{return-percent: 76, items: [gear]}", "{return-percent: -1, items: [gear]}",
                "{return-percent: mucho, items: [gear]}", "{scrap: 65, items: [gear]}", "{scrap: -1, items: [gear]}")) {
            RecipesConfig b = load(TABLES, recycler(bad));
            assertEquals(List.of(new Problem("m.yml", "recycler", "recycle")), b.problems(), bad);
        }
    }

    /** Una pieza repetida, o que ya tiene receta en la máquina, se queda con la primera. */
    @Test void theFirstRecipeOfAPieceWins() {
        RecipesConfig c = load(TABLES, "recycler: {ticks: 100, energy: 2000, recycle: {items: [gear, gear, plate]}, "
                + "recipes: {own: {ingredients: {plate: 3}, output: IRON_INGOT}}}\n");
        assertEquals(List.of("recycler/own", "recycler/recycle_gear"), recycled(c).stream().map(UtilRecipe::id).toList());
        assertEquals(List.of(new Problem("m.yml", "recycler/recycle_gear", "conflict"),
                new Problem("m.yml", "recycler/recycle_plate", "conflict")), c.problems());
    }

    /** Una pieza con más clases de ingredientes que salidas tiene la máquina la atascaría para siempre. */
    @Test void tooManyKindsAreSkipped() {
        RecipesConfig c = load("recipes: {odd: {tier: 1, ingredients: {DIRT: 2, SAND: 2, STONE: 2, CLAY: 2, GLASS: 2, ICE: 2}}}",
                recycler("{items: [odd]}"));
        assertEquals(List.of(new Problem("m.yml", "recycler/recycle_odd", "recycle")), c.problems());
    }

    /** La chatarra también cuenta: si valiera más de lo que cuesta la pieza, reciclar crearía hierro. */
    @Test void scrapCannotMakeALoopWithGain() {
        String press = "press: {ticks: 100, energy: 100, recipes: {iron: {ingredients: {scrap: %d}, output: IRON_INGOT}}}\n";
        assertEquals(List.of(), load(TABLES, press.formatted(9) + recycler("{scrap: 1, items: [plate]}")).problems());
        assertEquals(List.of(new Problem("m.yml", "recycler/recycle_plate", "gain")),
                load(TABLES, press.formatted(1) + recycler("{scrap: 3, items: [plate]}")).problems());
    }
}
