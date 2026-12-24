package com.sack.rpgroll.utilities.recipe;

import com.sack.rpgroll.utilities.recipe.RecipesConfig.Machine;
import com.sack.rpgroll.utilities.recipe.RecipesConfig.Problem;
import com.sack.rpgroll.utilities.recipe.RecipesConfig.Source;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MachineRecipesTest {
    private static final Set<String> IDS = Set.of("a", "b", "c", "dust_iron", "gear");
    private static final Map<String, Machine> MACHINES = Map.of("mill", new Machine(2, 3, 100_000),
            "single", new Machine(1, 1, 10_000), "endless", new Machine(1, 1, Long.MAX_VALUE));
    /** Como las de horno: una entrada y una salida vanilla. */
    private static final List<UtilRecipe> SMELTING = List.of(
            new UtilRecipe("smelt_raw_iron", "furnace", 0, 0, List.of(new Part("RAW_IRON", 1)), new Part("IRON_INGOT", 1), 0),
            new UtilRecipe("smelt_sand", "furnace", 0, 0, List.of(new Part("SAND", 1)), new Part("GLASS", 1), 0));

    @TempDir Path dir;
    private final List<LogRecord> log = new ArrayList<>();
    private final Logger logger = Logger.getAnonymousLogger();
    private final Plugin expansion = mock(Plugin.class);

    @BeforeEach void setUp() {
        when(expansion.getName()).thenReturn("Machines");
        logger.setUseParentHandlers(false);
        logger.addHandler(new Handler() {
            @Override public void publish(LogRecord r) { log.add(r); }
            @Override public void flush() { }
            @Override public void close() { }
        });
    }

    private static Source source(String file, String text) {
        try {
            YamlConfiguration y = new YamlConfiguration();
            y.load(new StringReader(text));
            return new Source(file, y);
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    private static RecipesConfig parse(List<Source> sources) {
        return RecipesConfig.load(sources, IDS::contains, IDS::contains, Set.of("station_tech_basic"), t -> 100_000L,
                m -> true, id -> Optional.ofNullable(MACHINES.get(id)), Map.of("smelting", SMELTING), List.of());
    }

    private static List<String> ids(List<UtilRecipe> r) {
        return r.stream().map(UtilRecipe::id).toList();
    }

    @Test void tableRecipesKeepTheirBehaviour() throws Exception {
        List<UtilRecipe> all = new ArrayList<>(RecipesConfigTest.bundledWithDevices().recipes());
        assertEquals(52, all.size());
        assertTrue(all.stream().allMatch(r -> r.ticks() == 0));
        all.add(new UtilRecipe("mill/a", "mill", 2, 0, List.of(new Part("COAL", 1)), new Part("a", 1), 100, 50));
        RecipeRegistry reg = new RecipeRegistry(all);
        assertEquals(47, reg.forTable(3).size()); // una mesa no hace recetas de máquina
        assertTrue(reg.byId("mill/a").isPresent());
    }

    @Test void badMachineRecipesAreSkippedWithAReason() {
        RecipesConfig c = parse(List.of(source("m.yml", """
                machines:
                  nope: {ticks: 100, energy: 100, recipes: {x: {ingredients: {COAL: 1}, output: a}}}
                  single:
                    ticks: 100
                    energy: 100
                    recipes:
                      two_keys: {ingredients: {COAL: 1, SAND: 1}, output: a}
                      energy_over: {ingredients: {COAL: 1}, output: a, energy: 10001, ticks: 72000}
                  mill:
                    ticks: 100
                    energy: 2000
                    recipes:
                      Bad-Id: {ingredients: {COAL: 1}, output: a}
                      no_ingredients: {output: a}
                      ing_zero: {ingredients: {COAL: 0}, output: a}
                      not_a_section: 5
                      out_unknown: {ingredients: {COAL: 1}, output: nothing}
                      out_material: {ingredients: {COAL: 1}, output: NOPE_ITEM}
                      out_missing: {ingredients: {COAL: 1}}
                      amount_65: {ingredients: {COAL: 1}, output: a, amount: 65}
                      ticks_4: {ingredients: {COAL: 1}, output: a, ticks: 4}
                      ticks_text: {ingredients: {COAL: 1}, output: a, ticks: "9"}
                      ticks_big: {ingredients: {COAL: 1}, output: a, ticks: 72001}
                      energy_negative: {ingredients: {COAL: 1}, output: a, energy: -1}
                      energy_per_tick: {ingredients: {COAL: 1}, output: a, ticks: 5, energy: 25001}
                      first: {ingredients: {IRON_INGOT: 1}, output: a}
                      same_keys: {ingredients: {IRON_INGOT: 9}, output: b}
                      good: {ingredients: {COAL: 2, GOLD_INGOT: 1}, output: GLASS, amount: 3, ticks: 5, energy: 25000}
                """)));
        assertEquals(List.of("mill/first", "mill/good"), ids(c.recipes()));
        assertEquals(List.of(new Problem("m.yml", "nope", "machine"),
                new Problem("m.yml", "single/two_keys", "ingredients"), new Problem("m.yml", "single/energy_over", "energy"),
                new Problem("m.yml", "mill/Bad-Id", "id"), new Problem("m.yml", "mill/no_ingredients", "ingredients"),
                new Problem("m.yml", "mill/ing_zero", "ingredients"), new Problem("m.yml", "mill/not_a_section", "ingredients"),
                new Problem("m.yml", "mill/out_unknown", "output"), new Problem("m.yml", "mill/out_material", "output"),
                new Problem("m.yml", "mill/out_missing", "output"), new Problem("m.yml", "mill/amount_65", "amount"),
                new Problem("m.yml", "mill/ticks_4", "ticks"), new Problem("m.yml", "mill/ticks_text", "ticks"),
                new Problem("m.yml", "mill/ticks_big", "ticks"), new Problem("m.yml", "mill/energy_negative", "energy"),
                new Problem("m.yml", "mill/energy_per_tick", "energy"), new Problem("m.yml", "mill/same_keys", "conflict")),
                c.problems());
        assertEquals(new UtilRecipe("mill/good", "mill", 2, 0, List.of(new Part("COAL", 2), new Part("GOLD_INGOT", 1)),
                new Part("GLASS", 3), 25_000, 5), c.recipes().get(1));
    }

    /** Un búfer «infinito» en energy.yml no puede dejar a sus máquinas sin recetas. */
    @Test void aHugeBufferDoesNotOverflow() {
        RecipesConfig c = parse(List.of(source("m.yml", """
                machines:
                  endless:
                    ticks: 100
                    energy: 2000
                    recipes:
                      one: {ingredients: {COAL: 1}, output: a}
                      big: {ingredients: {GOLD_INGOT: 1}, output: b, energy: 9000000000000000000}
                """)));
        assertEquals(List.of("endless/one", "endless/big"), ids(c.recipes()));
        assertEquals(List.of(), c.problems());
    }

    @Test void anUnknownImportSkipsTheWholeMachine() {
        RecipesConfig c = parse(List.of(source("m.yml", """
                machines:
                  mill: {ticks: 100, energy: 1, import: brewing, recipes: {x: {ingredients: {COAL: 1}, output: a}}}
                """)));
        assertEquals(List.of(), c.recipes());
        assertEquals(List.of(new Problem("m.yml", "mill", "machine")), c.problems());
    }

    @Test void machineDefaultsAndTheMissingOnes() {
        RecipesConfig c = parse(List.of(source("m.yml", """
                machines:
                  mill: {recipes: {x: {ingredients: {COAL: 1}, output: a}, y: {ingredients: {SAND: 1}, output: a, ticks: 5}}}
                """)));
        assertEquals(List.of(new Problem("m.yml", "mill/x", "ticks"), new Problem("m.yml", "mill/y", "energy")), c.problems());
    }

    /** Sin tiempo o energía de la máquina no hay con qué hacer las importadas: un aviso, no uno por receta. */
    @Test void importsNeedTheMachineDefaults() {
        RecipesConfig c = parse(List.of(source("m.yml", "machines: {mill: {energy: 1, import: smelting}}")));
        assertEquals(List.of(), c.imported());
        assertEquals(List.of(new Problem("m.yml", "mill", "ticks")), c.problems());
    }

    @Test void sameIdInTwoFilesIsReportedWithItsFile() {
        RecipesConfig c = parse(List.of(
                source("recipes.yml", "recipes: {a: {tier: 1, ingredients: {COAL: 1}}}"),
                source("one.yml", "machines: {mill: {ticks: 9, energy: 1, recipes: {x: {ingredients: {COAL: 1}, output: a}}}}"),
                source("two.yml", """
                        recipes: {a: {tier: 2, ingredients: {SAND: 1}}}
                        machines: {mill: {ticks: 9, energy: 1, recipes: {x: {ingredients: {SAND: 1}, output: a}}}}
                        """)));
        assertEquals(List.of("a", "mill/x"), ids(c.recipes()));
        assertEquals(List.of(new Problem("two.yml", "a", "duplicate"), new Problem("two.yml", "mill/x", "duplicate")), c.problems());
    }

    /** La misma receta en un archivo leído después (un craft igual al de recipes.yml) no avisa: no hay nada que decidir. */
    @Test void sameRecipeInTwoFilesIsSilent() {
        String table = "recipes: {a: {tier: 1, ingredients: {COAL: 1, SAND: 2}}}\n";
        String mill = "machines: {mill: {ticks: 9, energy: 1, recipes: {x: {ingredients: {COAL: 1}, output: a}}}}\n";
        RecipesConfig c = parse(List.of(source("recipes.yml", table + mill), source("two.yml", table + mill),
                source("three.yml", "recipes: {a: {tier: 1, ingredients: {COAL: 1, SAND: 3}}}\n")));
        assertEquals(List.of("a", "mill/x"), ids(c.recipes()));
        assertEquals(List.of(new Problem("three.yml", "a", "duplicate")), c.problems());
    }

    /** Un id repetido y además roto también es «duplicate»: lo que hay que arreglar es que está en dos sitios. */
    @Test void brokenRepeatedRecipeIsADuplicate() {
        RecipesConfig c = parse(List.of(source("recipes.yml", "recipes: {a: {tier: 1, ingredients: {COAL: 1}}}"),
                source("two.yml", "recipes: {a: {tier: 9, ingredients: {COAL: 1}}}")));
        assertEquals(List.of(new Problem("two.yml", "a", "duplicate")), c.problems());
    }

    @Test void expansionTableRecipesUseTheDefaultsOfTheBase() {
        RecipesConfig c = parse(List.of(source("recipes.yml", "energy: {2: 777}\nrecipes: {}"),
                source("one.yml", "energy: {2: 5}\nrecipes: {a: {tier: 2, ingredients: {COAL: 1}}}")));
        assertEquals(777, c.recipes().get(0).energy());
    }

    @Test void gainingLoopIsSkipped() {
        String loop = """
                machines:
                  mill:
                    ticks: 100
                    energy: 1
                    recipes:
                      grind: {ingredients: {IRON_INGOT: 1}, output: dust_iron, amount: %d}
                      back: {ingredients: {dust_iron: 1}, output: IRON_INGOT}
                """;
        assertEquals(List.of(), parse(List.of(source("m.yml", loop.formatted(1)))).problems());
        RecipesConfig c = parse(List.of(source("m.yml", loop.formatted(2))));
        assertEquals(List.of("mill/grind"), ids(c.recipes()));
        assertEquals(List.of(new Problem("m.yml", "mill/back", "gain")), c.problems());
    }

    /** El horno vanilla hace las importadas aunque ninguna máquina las pida. */
    @Test void gainThroughAnImportedRecipeIsSeen() {
        RecipesConfig c = parse(List.of(source("m.yml",
                "machines: {mill: {ticks: 9, energy: 1, recipes: {x: {ingredients: {GLASS: 1}, output: SAND, amount: 2}}}}")));
        assertEquals(List.of(new Problem("m.yml", "mill/x", "gain")), c.problems());
    }

    @Test void ownRecipeBeatsTheImportedOne() {
        RecipesConfig c = parse(List.of(source("m.yml", """
                machines:
                  mill: {ticks: 40, energy: 200, import: smelting, recipes: {sand: {ingredients: {SAND: 4}, output: a}}}
                """)));
        assertEquals(List.of(), c.problems());
        assertEquals(List.of("mill/sand"), ids(c.recipes()));
        assertEquals(List.of(new UtilRecipe("mill/smelt_raw_iron", "mill", 2, 0, List.of(new Part("RAW_IRON", 1)),
                new Part("IRON_INGOT", 1), 200, 40)), c.imported());
    }

    /** El cortapiedras da varias cosas del mismo bloque: entran todas, menos si una receta propia gasta ese bloque. */
    @Test void anImportMayGiveSeveralThingsFromTheSameInput() {
        List<UtilRecipe> cuts = List.of(cut("SAND", "a"), cut("SAND", "b"), cut("COAL", "a"), cut("COAL", "b"));
        RecipesConfig c = RecipesConfig.load(List.of(source("m.yml", """
                machines:
                  mill: {ticks: 40, energy: 2, import: stonecutting, recipes: {own: {ingredients: {COAL: 2}, output: gear}}}
                """)), IDS::contains, IDS::contains, Set.of(), t -> 0, m -> true, id -> Optional.ofNullable(MACHINES.get(id)),
                Map.of("stonecutting", cuts), List.of());
        assertEquals(List.of(), c.problems());
        assertEquals(List.of("mill/cut_sand_a", "mill/cut_sand_b"), ids(c.imported()));
        MachineRecipes m = new MachineRecipes(c.imported());
        assertEquals(c.imported(), m.variants(c.imported().get(1)));
    }

    private static UtilRecipe cut(String in, String out) {
        return new UtilRecipe("cut_" + in.toLowerCase() + "_" + out, "stonecutter", 0, 0, List.of(new Part(in, 1)), new Part(out, 1), 0);
    }

    /** Una rejilla de 9 iguales pasa a ser 9 de una sola entrada. */
    @Test void importedGridsAreAddedUp() {
        UtilRecipe grid = new UtilRecipe("compress_dirt/x2", UtilRecipe.CRAFTING, 0, 3,
                Collections.nCopies(9, new Part("a", 1)), new Part("b", 1), 0);
        RecipesConfig c = RecipesConfig.load(
                List.of(source("m.yml", "machines: {single: {ticks: 40, energy: 2, import: compression}}")),
                IDS::contains, IDS::contains, Set.of(), t -> 0, m -> true, id -> Optional.ofNullable(MACHINES.get(id)),
                Map.of("compression", List.of(grid)), List.of(grid));
        assertEquals(List.of(), c.problems());
        assertEquals(List.of(new UtilRecipe("single/compress_dirt_x2", "single", 1, 0, List.of(new Part("a", 9)),
                new Part("b", 1), 2, 40)), c.imported());
    }

    @Test void moreIngredientsGoFirst() {
        MachineRecipes m = new MachineRecipes(List.of(
                new UtilRecipe("mill/a", "mill", 2, 0, List.of(new Part("A", 1)), new Part("a", 1), 1, 10),
                new UtilRecipe("mill/c", "mill", 2, 0, List.of(new Part("C", 1)), new Part("a", 1), 1, 10),
                new UtilRecipe("other/z", "other", 2, 0, List.of(new Part("Z", 1)), new Part("a", 1), 1, 10),
                new UtilRecipe("mill/ab", "mill", 2, 0, List.of(new Part("A", 1), new Part("B", 1)), new Part("a", 1), 1, 10),
                new UtilRecipe("table", "mill", 2, 0, List.of(new Part("T", 1)), new Part("a", 1), 1)));
        assertEquals(List.of("mill/ab", "mill/a", "mill/c"), ids(m.of("mill")));
        assertEquals(Set.of("A", "B", "C"), m.ingredients("mill"));
        assertEquals(List.of(), m.of("nope"));
        assertEquals(Set.of(), m.ingredients("nope"));
        assertTrue(m.byId("other/z").isPresent());
        assertTrue(m.byId("table").isEmpty());
    }

    // ---- varios archivos ----

    private RecipeLoader loader(File base, File extra) {
        RecipeLoader l = new RecipeLoader(base, MachineRecipesTest::parse, List.of(FirstTableRecipe.recipe()), logger);
        l.add(expansion, extra);
        return l;
    }

    private File file(String name, String text) throws Exception {
        Path p = dir.resolve(name);
        Files.writeString(p, text);
        return p.toFile();
    }

    private static final String MILL = "machines: {mill: {ticks: 9, energy: 1, import: smelting, recipes: "
            + "{%s: {ingredients: {COAL: 1}, output: a}}}}";

    @Test void importsAreNotPublished() throws Exception {
        RecipeLoader l = loader(file("recipes.yml", "recipes: {}"), file("machines.yml", MILL.formatted("x")));
        l.reload();
        assertEquals(List.of("station_tech_basic", "mill/x"), ids(l.current().all()));
        assertEquals(List.of("mill/x", "mill/smelt_raw_iron", "mill/smelt_sand"), ids(l.machines().of("mill")));
    }

    @Test void brokenExpansionFileKeepsItsLastGoodVersion() throws Exception {
        File base = file("recipes.yml", "recipes: {a: {tier: 1, ingredients: {COAL: 1}}}");
        File extra = file("machines.yml", MILL.formatted("x"));
        RecipeLoader l = loader(base, extra);
        l.reload();
        log.clear();

        file("machines.yml", "machines: [sin cerrar");
        file("recipes.yml", "recipes: {b: {tier: 1, ingredients: {COAL: 1}}, c: {tier: 9}}");
        l.reload();

        assertEquals(List.of("station_tech_basic", "b", "mill/x"), ids(l.current().all()));
        assertEquals(3, l.machines().of("mill").size());
        Set<Problem> expected = Set.of(new Problem("Machines/machines.yml", "Machines/machines.yml", "yaml"),
                new Problem("c", "tier"));
        assertEquals(expected, Set.copyOf(l.problems()));
        assertEquals(expected, Set.copyOf(l.check()));
        assertEquals(2, log.size());

        file("machines.yml", MILL.formatted("y")); // se arregla solo
        l.reload();
        assertEquals(List.of("station_tech_basic", "b", "mill/y"), ids(l.current().all()));
    }

    @Test void anExpansionFileThatNeverLoadedDoesNotTouchTheBase() throws Exception {
        File base = file("recipes.yml", "recipes: {a: {tier: 1, ingredients: {COAL: 1}}}");
        for (String bad : List.of("machines: [x]", "recipes: hello", "other: {}", "")) {
            RecipeLoader l = loader(base, file("machines.yml", bad));
            l.reload();
            assertEquals(List.of("station_tech_basic", "a"), ids(l.current().all()), bad);
            assertEquals(List.of(new Problem("Machines/machines.yml", "Machines/machines.yml", "yaml")), l.problems(), bad);
        }
    }

    /** Al revés: con la base rota, lo de la expansión sí se carga. */
    @Test void aBrokenBaseDoesNotStopTheExpansion() throws Exception {
        RecipeLoader l = loader(file("recipes.yml", "recipes: hello"), file("machines.yml", MILL.formatted("x")));
        l.reload();
        assertEquals(List.of("station_tech_basic", "mill/x"), ids(l.current().all()));
    }

    @Test void removingTheOwnerDropsItsFilesOnTheNextLoad() throws Exception {
        RecipeLoader l = loader(file("recipes.yml", "recipes: {a: {tier: 1, ingredients: {COAL: 1}}}"),
                file("machines.yml", MILL.formatted("x")));
        l.reload();
        l.remove(expansion);
        assertEquals(3, l.machines().of("mill").size()); // quitar no recarga
        l.reload();
        assertEquals(List.of("station_tech_basic", "a"), ids(l.current().all()));
        assertEquals(List.of(), l.machines().of("mill"));
    }

    /** Cada poción cuesta tantas veces ticks y energy como pasos, y lleva su agua; sin depósito donde ponerla, no entra. */
    @Test void importedBrewingCountsItsSteps() {
        List<UtilRecipe> brews = Brewing.read(List.of("long_swiftness"), t -> fail(t));
        Map<String, Machine> brewers = Map.of("brewery", new Machine(3, 6, 1_000_000, List.of(new com.sack.rpgroll.utilities.api.TankSpec(
                com.sack.rpgroll.utilities.api.FluidRole.INPUT, 8000))), "dry", new Machine(3, 6, 1_000_000), "drop", new Machine(3, 6,
                1_000_000, List.of(new com.sack.rpgroll.utilities.api.TankSpec(com.sack.rpgroll.utilities.api.FluidRole.INPUT, 999))));
        for (String id : brewers.keySet()) {
            RecipesConfig c = RecipesConfig.load(List.of(source("m.yml", "machines: {" + id + ": {ticks: 400, energy: 4000, import: brewing}}")),
                    IDS::contains, IDS::contains, Set.of(), t -> 0, m -> true, i -> Optional.ofNullable(brewers.get(i)),
                    Map.of("brewing", brews), List.of(), "water"::equals);
            assertEquals(List.of(), c.problems());
            if (!id.equals("brewery")) {
                assertEquals(List.of(id + "/lingering_long_swiftness"), ids(c.imported()));
                continue;
            }
            assertEquals(List.of("brewery/potion_long_swiftness", "brewery/splash_long_swiftness", "brewery/lingering_long_swiftness"),
                    ids(c.imported()));
            assertEquals(List.of(1200, 1600, 400), c.imported().stream().map(UtilRecipe::ticks).toList());
            assertEquals(List.of(12_000L, 16_000L, 4_000L), c.imported().stream().map(UtilRecipe::energy).toList());
            assertEquals(Map.of("water", 1000L), c.imported().getFirst().fluidInputs());
        }
    }
}
