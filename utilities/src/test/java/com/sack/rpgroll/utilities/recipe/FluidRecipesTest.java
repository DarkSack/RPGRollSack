package com.sack.rpgroll.utilities.recipe;

import com.sack.rpgroll.utilities.api.FluidRole;
import com.sack.rpgroll.utilities.api.TankSpec;
import com.sack.rpgroll.utilities.recipe.RecipesConfig.Machine;
import com.sack.rpgroll.utilities.recipe.RecipesConfig.Problem;
import com.sack.rpgroll.utilities.recipe.RecipesConfig.Source;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Extra;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Recetas de máquina con fluidos, catalizador, salidas extra y el tope de rendimiento (fase 4B-2). */
class FluidRecipesTest {
    private static final Set<String> IDS = Set.of("a", "b", "dust_iron", "dust_gold");
    private static final Set<String> FLUIDS = Set.of("water", "lava", "distilled_water", "fuel", "crude_oil");
    private static final List<TankSpec> IN_OUT = List.of(new TankSpec(FluidRole.INPUT, 8000), new TankSpec(FluidRole.INPUT, 0),
            new TankSpec(FluidRole.OUTPUT, 8000), new TankSpec(FluidRole.OUTPUT, 0));
    private static final List<TankSpec> TWO_IN = List.of(new TankSpec(FluidRole.INPUT, 8000), new TankSpec(FluidRole.INPUT, 4000),
            new TankSpec(FluidRole.OUTPUT, 0), new TankSpec(FluidRole.OUTPUT, 0));
    private static final Map<String, Machine> MACHINES = Map.of(
            "still", new Machine(2, 3, 100_000, IN_OUT),
            "press", new Machine(2, 3, 100_000, TWO_IN),
            "dry", new Machine(2, 3, 100_000));

    private static RecipesConfig parse(String text) {
        return parse(text, "");
    }

    /** {@code base}: un recipes.yml de la base, para el tope de rendimiento. */
    private static RecipesConfig parse(String text, String base) {
        try {
            YamlConfiguration y = new YamlConfiguration();
            y.load(new StringReader(text));
            YamlConfiguration b = new YamlConfiguration();
            b.load(new StringReader(base));
            return RecipesConfig.load(List.of(new Source(RecipesConfig.BASE_FILE, b), new Source("m.yml", y)),
                    IDS::contains, IDS::contains, Set.of(), t -> 100_000L, m -> true,
                    id -> Optional.ofNullable(MACHINES.get(id)), Map.of(), List.of(), FLUIDS::contains);
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    private static Map<String, String> reasons(RecipesConfig c) {
        return c.problems().stream().collect(java.util.stream.Collectors.toMap(Problem::recipe, Problem::reason));
    }

    private static UtilRecipe only(RecipesConfig c) {
        assertEquals(List.of(), c.problems());
        assertEquals(1, c.recipes().size());
        return c.recipes().get(0);
    }

    @Test void fluidRecipeParses() {
        UtilRecipe r = only(parse("""
                machines:
                  still:
                    ticks: 100
                    energy: 2000
                    recipes:
                      distill: {fluid_inputs: {water: 1000}, fluid_outputs: {distilled_water: 1000}}
                """));
        assertTrue(r.free());
        assertEquals(Part.EMPTY, r.output());
        assertEquals(List.of(), r.inputs());
        assertEquals(Map.of("water", 1000L), r.fluidInputs());
        assertEquals(Map.of("distilled_water", 1000L), r.fluidOutputs());
        assertEquals(Map.of(), r.catalyst());
        assertEquals("still/distill", r.id());
    }

    @Test void itemAndFluidRecipeParses() {
        UtilRecipe r = only(parse("""
                machines:
                  still:
                    ticks: 160
                    energy: 6400
                    recipes:
                      wash: {ingredients: {RAW_IRON: 1}, fluid_inputs: {water: 1000}, output: dust_iron, amount: 2,
                             extra: [{item: dust_iron, amount: 1, chance: 0.5}]}
                """));
        assertFalse(r.free());
        assertEquals(new Part("dust_iron", 2), r.output());
        assertEquals(List.of(new Extra("dust_iron", 1, 0.5)), r.extras());
    }

    @Test void extrasParse() {
        UtilRecipe r = only(parse("""
                machines:
                  dry:
                    ticks: 100
                    energy: 100
                    recipes:
                      x: {ingredients: {a: 1}, output: b, extra: [{item: dust_gold, chance: 0.1}, {item: GOLD_NUGGET, amount: 3, chance: 1}]}
                """));
        assertEquals(List.of(new Extra("dust_gold", 1, 0.1), new Extra("GOLD_NUGGET", 3, 1.0)), r.extras());
    }

    @Test void recipeWithUnknownFluidIsSkipped() {
        RecipesConfig c = parse("""
                machines:
                  still:
                    ticks: 100
                    energy: 100
                    recipes:
                      tar_in: {fluid_inputs: {tar: 100}, output: a}
                      tar_out: {ingredients: {a: 1}, fluid_outputs: {tar: 100}}
                      tar_cat: {catalyst: {tar: 100}, output: b}
                """);
        assertEquals(Map.of("still/tar_in", "fluid", "still/tar_out", "fluid", "still/tar_cat", "fluid"), reasons(c));
        assertTrue(c.recipes().isEmpty());
    }

    @Test void badFluidRecipesGiveTheirReason() {
        RecipesConfig c = parse("""
                machines:
                  still:
                    ticks: 100
                    energy: 100
                    recipes:
                      nothing: {output: a}
                      no_output: {ingredients: {a: 1}, amount: 2, fluid_inputs: {water: 10}, output: ""}
                      too_much: {fluid_inputs: {water: 8001}, output: a}
                      zero: {fluid_inputs: {water: 0}, output: a}
                      decimal: {fluid_inputs: {water: 1.5}, output: a}
                      two_fluids: {fluid_inputs: {water: 10, lava: 10}, output: a}
                      out_too_much: {ingredients: {b: 1}, fluid_outputs: {fuel: 9000}}
                      bad_extra_chance: {ingredients: {a: 1}, output: b, extra: [{item: dust_iron, chance: 0}]}
                      bad_extra_amount: {ingredients: {a: 1}, output: b, extra: [{item: dust_iron, amount: 65, chance: 0.5}]}
                      bad_extra_item: {ingredients: {a: 1}, output: b, extra: [{item: nope, chance: 0.5}]}
                      bad_extra_shape: {ingredients: {a: 1}, output: b, extra: {item: dust_iron}}
                  dry:
                    ticks: 100
                    energy: 100
                    recipes:
                      no_tanks: {ingredients: {a: 1}, fluid_inputs: {water: 10}, output: b}
                      no_out_tanks: {ingredients: {a: 1}, fluid_outputs: {water: 10}}
                """);
        assertEquals(Map.ofEntries(Map.entry("still/nothing", "ingredients"), Map.entry("still/no_output", "output"),
                Map.entry("still/too_much", "fluid"), Map.entry("still/zero", "fluid"), Map.entry("still/decimal", "fluid"),
                Map.entry("still/two_fluids", "fluid"), Map.entry("still/out_too_much", "fluid"),
                Map.entry("still/bad_extra_chance", "extra"), Map.entry("still/bad_extra_amount", "extra"),
                Map.entry("still/bad_extra_item", "extra"), Map.entry("still/bad_extra_shape", "extra"),
                Map.entry("dry/no_tanks", "fluid"), Map.entry("dry/no_out_tanks", "fluid")), reasons(c));
    }

    @Test void twoInputTanksTakeTwoFluids() {
        UtilRecipe r = only(parse("""
                machines:
                  press:
                    ticks: 100
                    energy: 100
                    recipes:
                      obsidian: {fluid_inputs: {lava: 1000}, catalyst: {water: 1000}, output: OBSIDIAN}
                """));
        assertEquals(Map.of("water", 1000L), r.catalyst());
        assertEquals(Map.of("lava", 1000L), r.fluidInputs());
        assertTrue(r.free());
    }

    @Test void catalystOverTheBiggestTankIsSkipped() {
        assertEquals(Map.of("press/c", "fluid"), reasons(parse("""
                machines:
                  press:
                    ticks: 100
                    energy: 100
                    recipes:
                      c: {catalyst: {water: 8001}, output: STONE}
                """)));
    }

    @Test void freeRecipesDoNotConflict() {
        RecipesConfig c = parse("""
                machines:
                  press:
                    ticks: 20
                    energy: 200
                    recipes:
                      cobblestone: {catalyst: {water: 1000, lava: 1000}, output: COBBLESTONE}
                      stone: {catalyst: {water: 1000, lava: 1000}, output: STONE}
                      basalt: {catalyst: {water: 1000, lava: 1000}, output: BASALT}
                """);
        assertEquals(List.of(), c.problems());
        assertEquals(3, c.recipes().size());
    }

    @Test void sameItemsWithDifferentFluidsDoNotConflict() {
        RecipesConfig c = parse("""
                machines:
                  press:
                    ticks: 100
                    energy: 100
                    recipes:
                      w: {ingredients: {a: 1}, fluid_inputs: {water: 10}, output: b}
                      l: {ingredients: {a: 1}, fluid_inputs: {lava: 10}, output: dust_iron}
                      w2: {ingredients: {a: 1}, fluid_inputs: {water: 20}, output: dust_gold}
                """);
        assertEquals(Map.of("press/w2", "conflict"), reasons(c));
    }

    @Test void yieldCountsTheMaximum() {
        RecipesConfig c = parse("""
                machines:
                  still:
                    ticks: 100
                    energy: 100
                    recipes:
                      over: {ingredients: {RAW_IRON: 1}, output: dust_iron, amount: 3, extra: [{item: dust_iron, amount: 2, chance: 0.5}]}
                      fine: {ingredients: {RAW_GOLD: 1}, output: dust_gold, amount: 2, extra: [{item: dust_gold, amount: 1, chance: 0.5}]}
                      ore_block: {ingredients: {RAW_COPPER_BLOCK: 1}, output: a, amount: 30}
                      ore: {ingredients: {COPPER_ORE: 1}, output: b, amount: 9}
                """);
        assertEquals(Map.of("still/over", "yield"), reasons(c));
        assertEquals(3, c.recipes().size());
    }

    @Test void yieldCapComesFromTheBaseFile() {
        String recipe = """
                machines:
                  dry:
                    ticks: 100
                    energy: 100
                    recipes:
                      x: {ingredients: {RAW_IRON: 2}, output: dust_iron, amount: 7}
                """;
        assertEquals(Map.of(), reasons(parse(recipe)));
        assertEquals(Map.of("dry/x", "yield"), reasons(parse(recipe, "max-yield-per-raw: 3")));
    }

    @Test void oldConstructorsStillWork() {
        UtilRecipe r = new UtilRecipe("m/x", "m", 1, 0, List.of(new Part("a", 1)), new Part("b", 1), 10, 20);
        assertEquals(Map.of(), r.fluidInputs());
        assertEquals(Map.of(), r.fluidOutputs());
        assertEquals(Map.of(), r.catalyst());
        assertEquals(List.of(), r.extras());
        assertFalse(r.free());
        assertEquals(List.of(), new Machine(1, 1, 10).tanks());
    }

    @Test void machineRecipesListFluidsAndFreeOnes() {
        RecipesConfig c = parse("""
                machines:
                  press:
                    ticks: 20
                    energy: 200
                    recipes:
                      cobblestone: {catalyst: {water: 1000, lava: 1000}, output: COBBLESTONE}
                      obsidian: {fluid_inputs: {lava: 1000}, catalyst: {water: 1000}, output: OBSIDIAN}
                      wet: {ingredients: {a: 1}, fluid_inputs: {water: 10}, output: b}
                """);
        MachineRecipes m = new MachineRecipes(c.recipes());
        assertEquals(List.of("press/wet"), m.of("press").stream().map(UtilRecipe::id).toList());
        assertEquals(List.of("press/cobblestone", "press/obsidian"), m.free("press").stream().map(UtilRecipe::id).toList());
        assertEquals(Set.of("water", "lava"), m.fluids("press"));
        assertTrue(m.byId("press/obsidian").isPresent());
        assertEquals(Set.of(), m.fluids("dry"));
    }

    // ---- from: las recetas de otras máquinas (4E) ----

    private static final String FROM = """
            machines:
              press:
                ticks: 40
                energy: 7
                from: [still, dry]
                recipes:
                  gold: {ingredients: {RAW_GOLD: 1}, fluid_inputs: {water: 5}, output: b}
              still:
                ticks: 100
                energy: 2000
                import: smelting
                recipes:
                  gold: {ingredients: {RAW_GOLD: 1}, fluid_inputs: {water: 5}, output: dust_gold, amount: 2, extra: [{item: a, amount: 1, chance: 0.5}]}
                  distill: {fluid_inputs: {water: 1000}, fluid_outputs: {distilled_water: 1000}}
                  big: {fluid_inputs: {water: 8000}, output: a}
              dry:
                ticks: 10
                energy: 3
                recipes: {iron: {ingredients: {IRON_INGOT: 1}, output: a}}
            """;

    private static RecipesConfig inherit(String text) {
        try {
            YamlConfiguration y = new YamlConfiguration();
            y.load(new StringReader(text));
            UtilRecipe smelt = new UtilRecipe("smelt/sand", "smelting", 1, 0, List.of(new Part("SAND", 1)), new Part("GLASS", 1), 0, 0);
            return RecipesConfig.load(List.of(new Source("m.yml", y)), IDS::contains, IDS::contains, Set.of(), t -> 100_000L, m -> true,
                    id -> Optional.ofNullable(MACHINES.get(id)), Map.of("smelting", List.of(smelt)), List.of(), FLUIDS::contains);
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    @Test void aMachineInheritsTheRecipesOfOthers() {
        RecipesConfig c = inherit(FROM);
        assertEquals(List.of(), c.problems());
        List<UtilRecipe> mine = c.recipes().stream().filter(r -> r.station().equals("press")).toList();
        // La suya primero; destilar no cabe (no tiene depósito de salida). «big» sí: 8000 es lo que cabe
        assertEquals(List.of("press/gold", "press/still_gold", "press/big", "press/iron"), mine.stream().map(UtilRecipe::id).toList());
        UtilRecipe gold = mine.get(1);
        assertEquals(new Part("dust_gold", 2), gold.output());
        assertEquals(2000, gold.energy());
        assertEquals(100, gold.ticks());
        assertEquals(Map.of("water", 5L), gold.fluidInputs());
        assertEquals(1, gold.extras().size());
        assertEquals(3, mine.get(3).energy());
        assertEquals(List.of("press/smelt_sand", "still/smelt_sand"), c.imported().stream().map(UtilRecipe::id).sorted().toList());
        MachineRecipes all = new MachineRecipes(c.recipes());
        assertEquals(mine.subList(0, 2), all.variants(gold)); // con lo mismo dentro, el reloj elige
    }

    @Test void inheritingSkipsWhatItCannotFindAndNeverChains() {
        RecipesConfig c = inherit(FROM.replace("[still, dry]", "[nada, press, dry]").replace("  dry:\n", "  dry:\n    from: [still]\n"));
        assertEquals(List.of(new Problem("m.yml", "press", "from"), new Problem("m.yml", "press", "from")), c.problems());
        assertEquals(List.of("press/gold", "press/iron"), c.recipes().stream().filter(r -> r.station().equals("press")).map(UtilRecipe::id).toList());
        assertTrue(c.recipes().stream().anyMatch(r -> r.id().equals("dry/iron")));
    }
}
