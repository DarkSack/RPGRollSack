package com.sack.rpgroll.utilities;

import com.sack.rpgroll.utilities.api.ExpansionTexts;
import com.sack.rpgroll.utilities.recipe.RecipeLoader;
import com.sack.rpgroll.utilities.recipe.RecipesConfig;
import com.sack.rpgroll.utilities.recipe.UtilRecipe;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Los textos y las recetas que una expansión añade a la base. */
class ExpansionsTest {
    @TempDir File folder;
    private final MainQueue main = new MainQueue(Logger.getAnonymousLogger());
    private final Plugin machines = mock(Plugin.class);
    private final List<String> locales = new ArrayList<>();
    private final ExpansionTexts texts = new ExpansionTexts() {
        @Override public String raw(String key, Object... placeholderPairs) {
            return key.equals("device.crusher.name") ? "Trituradora " + locales.getLast() : key;
        }
        @Override public void reload(String locale) { locales.add(locale); }
    };
    private int reloads;
    private String locale = "es";
    private RecipeLoader loader;
    private Expansions expansions;
    private UtilitiesLang lang;
    private File file;

    @BeforeEach void setUp() throws IOException {
        File base = new File(folder, "recipes.yml");
        Files.writeString(base.toPath(), "recipes: {}\n");
        file = new File(folder, "machines.yml");
        Files.writeString(file.toPath(), "recipes:\n  crusher: {}\n");
        when(machines.getName()).thenReturn("Machines");
        // Una receta por cada clave de cada archivo: aquí solo importa qué archivos se leen
        loader = new RecipeLoader(base, sources -> new RecipesConfig(sources.stream()
                .flatMap(s -> s.yaml().getConfigurationSection("recipes").getKeys(false).stream())
                .map(id -> new UtilRecipe(id, "station_tech_basic", 1, 0, List.of(new Part("STONE", 1)), new Part("DIRT", 1), 0))
                .toList(), List.of(), List.of()), List.of(), Logger.getAnonymousLogger());
        expansions = new Expansions(main, () -> loader, () -> locale, () -> {
            reloads++;
            loader.reload();
        });
        Plugin owner = mock(Plugin.class);
        when(owner.getDataFolder()).thenReturn(folder);
        when(owner.getLogger()).thenReturn(Logger.getAnonymousLogger());
        when(owner.getResource("lang/es.yml")).thenAnswer(i ->
                new ByteArrayInputStream("device:\n  gen_coal:\n    name: Carbón\n".getBytes(StandardCharsets.UTF_8)));
        lang = new UtilitiesLang(owner, expansions);
    }

    @Test void expansionNamesAreResolved() {
        assertEquals("crusher", UtilitiesItems.typeName(lang, "crusher"));
        expansions.texts(machines, texts);
        assertEquals("Trituradora es", UtilitiesItems.typeName(lang, "crusher"));
        assertEquals("Carbón", UtilitiesItems.typeName(lang, "gen_coal"));
        assertEquals("otra.clave", lang.raw("otra.clave"));
        locale = "en";
        expansions.reloadTexts();
        assertEquals("Trituradora en", UtilitiesItems.typeName(lang, "crusher"));
    }

    @Test void disablingAnExpansionDropsTextsAndRecipes() {
        expansions.texts(machines, texts);
        expansions.recipes(machines, file);
        expansions.serverLoaded();
        assertTrue(loader.current().byId("crusher").isPresent());

        expansions.remove(mock(Plugin.class)); // otro plugin cualquiera
        main.drain();
        assertEquals(1, reloads);
        assertEquals("Trituradora es", UtilitiesItems.typeName(lang, "crusher"));

        expansions.remove(machines);
        assertEquals("crusher", UtilitiesItems.typeName(lang, "crusher"));
        main.drain();
        assertEquals(2, reloads);
        assertTrue(loader.current().byId("crusher").isEmpty());
    }

    @Test void recipesRegisteredLateAreLoadedOnce() {
        expansions.recipes(machines, file);
        main.drain();
        assertEquals(0, reloads, "antes de cargar el servidor se espera a que estén todas");
        expansions.serverLoaded();
        assertEquals(1, reloads);
        expansions.recipes(machines, file);
        expansions.recipes(machines, file);
        assertEquals(1, reloads);
        main.drain();
        main.drain();
        assertEquals(2, reloads);
        expansions.recipes(machines, file); // y otra vez más tarde
        main.drain();
        assertEquals(3, reloads);
    }

    @Test void blockNamesWinOverExpansionTexts() {
        expansions.texts(machines, texts);
        expansions.blocks(new ExpansionTexts() {
            @Override public String raw(String key, Object... placeholderPairs) {
                return key.equals("device.crusher.name") && locales.getLast().equals("es") ? "Molino" : key;
            }
            @Override public void reload(String l) { locales.add(l); }
        });
        assertEquals("Molino", UtilitiesItems.typeName(lang, "crusher"));
        locale = "en";
        expansions.reloadTexts();
        assertEquals("Trituradora en", UtilitiesItems.typeName(lang, "crusher")); // sin nombre en, el del lang
    }

    /** Un lang/ editado de antes de los dispositivos en YAML trae sus nombres viejos: manda el name del archivo. */
    @Test void blockNamesWinOverBaseLang() {
        expansions.blocks(new ExpansionTexts() {
            @Override public String raw(String key, Object... placeholderPairs) {
                return key.equals("device.gen_coal.name") ? "Generador QA" : key;
            }
            @Override public void reload(String l) { }
        });
        assertEquals("Generador QA", UtilitiesItems.typeName(lang, "gen_coal"));
        assertEquals("otra.clave", lang.raw("otra.clave"));
    }

    /** Un idioma que no se admite cae a es también para los nombres de blocks/ (los 15 ya no están en lang/). */
    @Test void unsupportedLanguageFallsBackToSpanish() {
        assertEquals("en", UtilitiesLang.supported("en"));
        assertEquals("pt_BR", UtilitiesLang.supported("pt_BR"));
        assertEquals("es", UtilitiesLang.supported("en_US"));
        assertEquals("es", UtilitiesLang.supported(null));
    }

    @Test void blockRecipeEntriesLoadAfterServerLoad() {
        expansions.serverLoaded();
        int before = reloads;
        expansions.recipes(machines, "Machines/blocks/x.yml", () -> {
            var y = new org.bukkit.configuration.file.YamlConfiguration();
            y.set("recipes.crusher.tier", 1);
            y.set("recipes.crusher.ingredients.STONE", 1);
            return y;
        });
        main.drain();
        assertEquals(before + 1, reloads);
        assertTrue(loader.current().byId("crusher").isPresent());
    }
}
