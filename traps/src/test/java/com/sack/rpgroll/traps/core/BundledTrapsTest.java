package com.sack.rpgroll.traps.core;

import com.sack.rpgroll.traps.item.ItemModels;
import com.sack.rpgroll.traps.item.TrapItemConfig;
import com.sack.rpgroll.traps.item.TrapRecipeRules;
import com.sack.rpgroll.traps.registry.BuiltinTrapActions;
import com.sack.rpgroll.traps.registry.TrapActionRegistry;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/** Las trampas que trae el plugin: cargan sin avisos y las colocables traen receta, modelo y textos. */
class BundledTrapsTest {

    private static final Path RESOURCES = Path.of("src/main/resources");
    private static final Path ITEMS = RESOURCES.resolve("resourcepack/assets/rpgroll_traps/items/trap");

    private static final Map<String, TrapDefinition> TRAPS = new LinkedHashMap<>();
    private static final List<String> WARNINGS = new ArrayList<>();

    @BeforeAll
    static void parseAll() throws Exception {
        Logger log = Logger.getLogger("RPGRoll-Traps");
        Handler handler = new Handler() {
            @Override
            public void publish(LogRecord record) {
                if (record.getLevel().intValue() >= Level.WARNING.intValue()) {
                    WARNINGS.add(record.getMessage());
                }
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        log.addHandler(handler);
        try (Stream<Path> files = Files.list(RESOURCES.resolve("traps"))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".yml"))
                    .filter(f -> !f.getFileName().toString().startsWith("_reference")).sorted().toList()) {
                TrapDefinition def = new TrapParser().parse(YamlConfiguration.loadConfiguration(file.toFile()));
                TRAPS.put(def.id(), def);
            }
        } finally {
            log.removeHandler(handler);
        }
    }

    private static List<String> placeable() {
        return TRAPS.keySet().stream()
                .filter(id -> TrapItemConfig.of(id).map(TrapItemConfig::playerPlaceable).orElse(false)).toList();
    }

    @Test
    void everyBundledTrapParsesCleanly() {
        assertTrue(WARNINGS.isEmpty(), "avisos al cargar: " + WARNINGS);

        TrapActionRegistry registry = new TrapActionRegistry(mock(Plugin.class));
        BuiltinTrapActions.registerAll(registry, mock(Plugin.class));
        for (TrapDefinition def : TRAPS.values()) {
            for (TrapAction action : def.actions()) {
                assertTrue(registry.has(action.type()), def.id() + ": acción desconocida " + action.type());
            }
        }
        // Las cinco de siempre y las ocho nuevas.
        assertEquals(13, TRAPS.size(), TRAPS.keySet().toString());
    }

    @Test
    void placeableTrapsHaveValidRecipeAndModel() {
        List<String> ids = placeable();
        assertEquals(9, ids.size(), ids.toString());

        for (String id : ids) {
            TrapItemConfig item = TrapItemConfig.of(id).orElseThrow();
            assertFalse(item.recipeShape().isEmpty(), id + ": sin receta");
            assertTrue(TrapRecipeRules.problem(item.recipeShape(), item.recipeKeys()).isEmpty(), id);
            assertEquals("rpgroll_traps:trap/" + id, String.valueOf(ItemModels.get("trap", id)), id);
            assertTrue(Files.isRegularFile(ITEMS.resolve(id + ".json")), id + ": falta items/trap/" + id + ".json");
        }
    }

    @Test
    void everyPlaceableTrapHasNameInThreeLanguages() throws IOException {
        for (String lang : List.of("es", "en", "pt_BR")) {
            YamlConfiguration yml = YamlConfiguration.loadConfiguration(
                    RESOURCES.resolve("lang/" + lang + ".yml").toFile());
            for (String id : placeable()) {
                for (String key : List.of("name", "lore")) {
                    String path = "trap." + id + "." + key;
                    assertFalse(yml.getString(path, "").isBlank(), lang + ": falta " + path);
                }
            }
        }
    }
}
