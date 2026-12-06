package com.sack.rpgroll.utilities.recipe;

import com.sack.rpgroll.utilities.materials.CompressionRecipes;
import com.sack.rpgroll.utilities.materials.MaterialsConfig;
import com.sack.rpgroll.utilities.recipe.RecipesConfig.Problem;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class RecipeLoaderTest {
    private static final Set<String> IDS = Set.of("a", "b", "c", "d", "gear");

    @TempDir Path dir;
    private File file;
    private final List<LogRecord> log = new ArrayList<>();
    private final Logger logger = Logger.getAnonymousLogger();
    /** Valida con ids sueltos; el recipes.yml del jar se carga con todo permitido. */
    private final Function<List<RecipesConfig.Source>, RecipesConfig> parse = s -> RecipesConfig.load(s.get(0).yaml(), IDS::contains,
            IDS::contains, Set.of(), t -> 1_000_000L, m -> true);
    private final List<UtilRecipe> fixed = List.of(FirstTableRecipe.recipe());

    @BeforeEach void setUp() {
        file = dir.resolve("recipes.yml").toFile();
        logger.setUseParentHandlers(false);
        logger.addHandler(new Handler() {
            @Override public void publish(LogRecord r) { log.add(r); }
            @Override public void flush() { }
            @Override public void close() { }
        });
    }

    private RecipeLoader loader() {
        return new RecipeLoader(file, parse, fixed, logger);
    }

    private void write(String text) throws Exception {
        Files.writeString(file.toPath(), text);
    }

    private static List<String> ids(RecipeRegistry r) {
        return r.all().stream().map(UtilRecipe::id).toList();
    }

    @Test void fixedRecipesAreAlwaysPresent() throws Exception {
        MaterialsConfig m = MaterialsConfig.load(YamlConfiguration.loadConfiguration(new InputStreamReader(
                getClass().getResourceAsStream("/materials.yml"), StandardCharsets.UTF_8)), x -> true, id -> false);
        List<UtilRecipe> all = new ArrayList<>(List.of(FirstTableRecipe.recipe()));
        all.addAll(new CompressionRecipes(null, m.bases(), null).recipes());
        try (var in = getClass().getResourceAsStream("/recipes.yml")) {
            Files.copy(in, file.toPath());
        }
        RecipeLoader loader = new RecipeLoader(file, s -> RecipesConfig.load(s, id -> true, id -> true, Set.of(),
                t -> 1_000_000L, x -> true, id -> java.util.Optional.empty(), java.util.Map.of(), List.of()), all, logger);
        for (RecipesConfig.Source b : RecipesConfigTest.baseDeviceSources()) loader.add(null, b.file(), b::yaml);

        assertEquals(61, loader.current().all().size()); // antes de leer el archivo: la primera mesa y la compresión
        loader.reload();

        assertEquals(List.of(), loader.problems());
        assertEquals(107, loader.current().all().size()); // 46 del archivo + 1 + 60
        assertTrue(loader.current().byId("station_tech_basic").isPresent());
        assertTrue(loader.current().byId("compress_dirt/x2").isPresent());
    }

    @Test void reloadReplacesRecipes() throws Exception {
        write("recipes:\n  a: {tier: 1, ingredients: {IRON_INGOT: 1}}\n");
        RecipeLoader loader = loader();
        loader.reload();
        assertEquals(List.of("station_tech_basic", "a"), ids(loader.current()));

        write("recipes:\n  b: {tier: 2, ingredients: {GOLD_INGOT: 1}}\n  c: {tier: 9, ingredients: {GOLD_INGOT: 1}}\n");
        loader.reload();

        assertEquals(List.of("station_tech_basic", "b"), ids(loader.current()));
        assertEquals(List.of(new Problem("c", "tier")), loader.problems());
    }

    @Test void checkDoesNotChangeTheRegistry() throws Exception {
        write("recipes:\n  a: {tier: 1, ingredients: {IRON_INGOT: 1}}\n");
        RecipeLoader loader = loader();
        loader.reload();
        RecipeRegistry before = loader.current();
        log.clear();

        write("recipes:\n  b: {tier: 7, ingredients: {IRON_INGOT: 1}}\n");

        assertEquals(List.of(new Problem("b", "tier")), loader.check());
        assertSame(before, loader.current());
        assertEquals(List.of(), loader.problems()); // los de la última carga
        assertEquals(List.of(), log); // validar no escribe en el log
    }

    @Test void unreadableFileKeepsPreviousRecipes() throws Exception {
        write("recipes:\n  a: {tier: 1, ingredients: {IRON_INGOT: 1}}\n");
        RecipeLoader loader = loader();
        loader.reload();
        RecipeRegistry before = loader.current();
        log.clear();

        write("recipes: [sin cerrar\n  a: {");
        loader.reload();

        assertSame(before, loader.current());
        assertEquals(List.of(new Problem("recipes.yml", "yaml")), loader.problems());
        assertEquals(List.of(new Problem("recipes.yml", "yaml")), loader.check());
        assertEquals(1, log.size());
        assertEquals(Level.SEVERE, log.get(0).getLevel());
        String parserMessage = assertThrows(org.bukkit.configuration.InvalidConfigurationException.class,
                () -> new YamlConfiguration().load(file)).getMessage();
        assertTrue(log.get(0).getMessage().endsWith(parserMessage), "lleva el mensaje del lector");

        write("recipes:\n  b: {tier: 1, ingredients: {IRON_INGOT: 1}}\n");
        loader.reload();
        assertEquals(List.of("station_tech_basic", "b"), ids(loader.current())); // se recupera sola
        assertEquals(List.of(), loader.problems());
    }

    @Test void aBrokenOrMissingFileOnTheFirstLoadLeavesOnlyTheFixedRecipes() throws Exception {
        RecipeLoader missing = loader(); // el archivo no existe
        missing.reload();
        assertEquals(List.of("station_tech_basic"), ids(missing.current()));
        assertEquals(List.of(new Problem("recipes.yml", "yaml")), missing.problems());

        write("recipes: [sin cerrar\n  a: {");
        RecipeLoader broken = loader();
        broken.reload();
        assertEquals(List.of("station_tech_basic"), ids(broken.current()));
        assertEquals(List.of(new Problem("recipes.yml", "yaml")), broken.problems());
    }

    @Test void everyProblemIsWarnedOncePerLoad() throws Exception {
        write("recipes:\n  a: {tier: 5, ingredients: {IRON_INGOT: 1}}\n  b: {tier: 1, ingredients: {}}\n");
        RecipeLoader loader = loader();

        loader.reload();
        assertEquals(2, log.size());
        assertTrue(log.stream().allMatch(r -> r.getLevel() == Level.WARNING));
        assertTrue(log.get(0).getMessage().contains("'a'") && log.get(0).getMessage().contains("tier"));
        assertTrue(log.get(1).getMessage().contains("'b'") && log.get(1).getMessage().contains("ingredients"));

        loader.reload();
        assertEquals(4, log.size()); // una vez por carga
    }

    private static final List<String> THROWING = List.of("recipes:\n  a: !!int foo\n",
            "recipes:\n  a: {==: com.foo.Bar, x: 1}\n", "recipes:\n  \"\": {tier: 1}\n",
            "recipes:\n  a: {<<: hello}\n");
    private static final List<String> NO_SECTION = List.of("recipes: [a, b]\n", "recipes: hello\n", "",
            "recipes:\na: {tier: 1, ingredients: {IRON_INGOT: 1}}\n");

    /** Un archivo roto, de la forma que sea, se trata como ilegible: nada se lanza y se conserva lo anterior. */
    private void assertUnreadable(String text) throws Exception {
        write("recipes:\n  a: {tier: 1, ingredients: {IRON_INGOT: 1}}\n");
        RecipeLoader loader = loader();
        loader.reload();
        RecipeRegistry before = loader.current();
        log.clear();

        write(text);
        assertEquals(List.of(new Problem("recipes.yml", "yaml")), loader.check(), text);
        loader.reload();

        assertSame(before, loader.current(), text);
        assertEquals(List.of(new Problem("recipes.yml", "yaml")), loader.problems(), text);
        assertEquals(1, log.size(), text);
        assertEquals(Level.SEVERE, log.get(0).getLevel(), text);
    }

    @Test void yamlThatThrowsUncheckedExceptionsIsUnreadableToo() throws Exception {
        for (String text : THROWING) assertUnreadable(text);
    }

    @Test void aMissingOrWrongTypedRecipesSectionIsUnreadableToo() throws Exception {
        for (String text : NO_SECTION) assertUnreadable(text);
    }

    @Test void anExplicitEmptyRecipesSectionMeansNoTableRecipes() throws Exception {
        write("recipes:\n  a: {tier: 1, ingredients: {IRON_INGOT: 1}}\n");
        RecipeLoader loader = loader();
        loader.reload();
        log.clear();

        write("recipes: {}\n");

        assertEquals(List.of(), loader.check());
        loader.reload();
        assertEquals(List.of("station_tech_basic"), ids(loader.current()));
        assertEquals(List.of(), loader.problems());
        assertEquals(List.of(), log);
    }

    @Test void readerEntryKeepsLastGood() throws Exception {
        write("recipes: {}\n");
        RecipeLoader loader = new RecipeLoader(file, src -> RecipesConfig.load(src, IDS::contains, IDS::contains, Set.of(),
                t -> 1_000_000L, m -> true, id -> java.util.Optional.empty(), java.util.Map.of(), List.of()), fixed, logger);
        int[] calls = {0};
        loader.add(org.mockito.Mockito.mock(org.bukkit.plugin.Plugin.class), "Machines/blocks/x.yml", () -> {
            if (calls[0]++ > 0) throw new org.bukkit.configuration.InvalidConfigurationException("roto");
            YamlConfiguration y = new YamlConfiguration();
            y.loadFromString("recipes:\n  gear: {tier: 1, ingredients: {a: 1}}\n");
            return y;
        });
        loader.reload();
        assertTrue(loader.current().byId("gear").isPresent());
        loader.reload();
        assertTrue(loader.current().byId("gear").isPresent());
        assertTrue(loader.problems().contains(new Problem("Machines/blocks/x.yml", "Machines/blocks/x.yml", "yaml")));
    }
}
