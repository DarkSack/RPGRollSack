package com.sack.rpgroll.utilities.lang;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.recipe.TableType;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** YAML 1.1 lee ON/OFF/yes/no sin comillas como booleanos: esas claves tienen que ir entre comillas. */
class LangKeysTest {
    private static YamlConfiguration load(String locale) throws Exception {
        try (var in = LangKeysTest.class.getResourceAsStream("/lang/" + locale + ".yml")) {
            assertNotNull(in, locale);
            // el mismo cargador que usa LangManager
            return YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
    }

    @Test void everyDeviceStateResolvesInAllLocales() throws Exception {
        for (String locale : new String[] {"es", "en", "pt_BR"}) {
            YamlConfiguration y = load(locale);
            for (DeviceState s : DeviceState.values()) {
                String v = y.getString("state." + s.name());
                assertNotNull(v, locale + " state." + s.name());
                assertFalse(v.isBlank(), locale + " state." + s.name());
            }
            for (String k : new String[] {"menu.confirm.yes", "menu.confirm.no", "rpgu.debug.on", "rpgu.debug.off"}) {
                assertNotNull(y.getString(k), locale + " " + k);
            }
        }
    }

    /** Las claves del menú de las mesas, con sus marcadores; el color de cada ingrediente dice si alcanza. */
    @Test void tableMenuTextsExistInAllLocales() throws Exception {
        Map<String, List<String>> keys = new LinkedHashMap<>();
        keys.put("menu.table.title", List.of("{type}"));
        keys.put("menu.table.have", List.of("{item}", "{have}", "{need}"));
        keys.put("menu.table.missing", List.of("{item}", "{have}", "{need}"));
        keys.put("menu.table.cost", List.of("{energy}"));
        keys.put("menu.table.search_current", List.of("{query}"));
        for (String k : List.of("hint", "no_energy", "search", "search_hint", "prompt", "prev", "next",
                "stop.ingredients", "stop.energy", "stop.space")) {
            keys.put("menu.table." + k, List.of());
        }
        for (int tier = 1; tier <= 3; tier++) keys.put("device." + TableType.id(tier) + ".name", List.of());
        for (String locale : new String[] {"es", "en", "pt_BR"}) {
            YamlConfiguration y = load(locale);
            keys.forEach((key, placeholders) -> {
                String v = y.getString(key);
                assertNotNull(v, locale + " " + key);
                assertFalse(v.isBlank(), locale + " " + key);
                placeholders.forEach(p -> assertTrue(v.contains(p), locale + " " + key + " sin " + p));
            });
            assertTrue(y.getString("menu.table.have").startsWith("&a"), locale);
            assertTrue(y.getString("menu.table.missing").startsWith("&c"), locale);
        }
        YamlConfiguration es = load("es");
        assertEquals("Mesa tecnológica básica", es.getString("device.station_tech_basic.name"));
        assertEquals("Mesa industrial", es.getString("device.station_industrial.name"));
        assertEquals("Mesa avanzada", es.getString("device.station_advanced.name"));
        assertTrue(es.getString("menu.table.hint").endsWith("Clic: hace 1 · Mayús+clic: hasta 64"));
        assertTrue(es.getString("menu.table.no_energy").endsWith("Sin energía"));
    }

    /** El visor básico y su sección del menú principal; el aviso viejo de «visor no disponible» ya no existe. */
    @Test void recipeViewerTextsExistInAllLocales() throws Exception {
        Map<String, List<String>> keys = new LinkedHashMap<>();
        keys.put("menu.recipes.mode_make", List.of("{item}"));
        keys.put("menu.recipes.mode_uses", List.of("{item}"));
        keys.put("menu.recipes.tier", List.of("{tier}"));
        keys.put("menu.recipes.counter", List.of("{n}", "{total}"));
        for (String k : List.of("menu.recipes.title", "menu.recipes.hint", "menu.recipes.none", "menu.recipes.back", "menu.recipes.prev", "menu.recipes.next",
                "menu.main.recipes_name", "menu.main.recipes_lore")) {
            keys.put(k, List.of());
        }
        for (String locale : new String[] {"es", "en", "pt_BR"}) {
            YamlConfiguration y = load(locale);
            keys.forEach((key, placeholders) -> {
                String v = y.getString(key);
                assertNotNull(v, locale + " " + key);
                assertFalse(v.isBlank(), locale + " " + key);
                placeholders.forEach(p -> assertTrue(v.contains(p), locale + " " + key + " sin " + p));
            });
            assertNull(y.get("rpgu.recipes"), locale + " rpgu.recipes.unavailable ya no se usa");
        }
    }

    /** {@code /rpgu reload} también recarga las recetas, y su texto lo dice. */
    @Test void reloadTextNamesTheRecipes() throws Exception {
        assertTrue(load("es").getString("rpgu.reload.done").contains("recetas"));
        assertTrue(load("en").getString("rpgu.reload.done").contains("recipes"));
        assertTrue(load("pt_BR").getString("rpgu.reload.done").contains("receitas"));
    }

    /** Un texto por cada motivo de recipes.yml (más el YAML ilegible) y los del visor de recetas. */
    @Test void recipeTextsExistInAllLocales() throws Exception {
        Map<String, List<String>> keys = new LinkedHashMap<>();
        for (String reason : List.of("id", "tier", "ingredients", "output", "amount", "energy", "cycle", "machine",
                "ticks", "conflict", "gain")) {
            keys.put("rpgu.validate.recipe." + reason, List.of("{file}", "{recipe}"));
        }
        keys.put("rpgu.validate.recipe.yaml", List.of("{file}"));
        keys.put("recipe_viewer.time", List.of("{seconds}"));
        for (String k : List.of("recipe_viewer.higher_tables", "rpgu.usage_recipe")) {
            keys.put(k, List.of());
        }
        for (String locale : new String[] {"es", "en", "pt_BR"}) {
            YamlConfiguration y = load(locale);
            keys.forEach((key, placeholders) -> {
                String v = y.getString(key);
                assertNotNull(v, locale + " " + key);
                assertFalse(v.isBlank(), locale + " " + key);
                placeholders.forEach(p -> assertTrue(v.contains(p), locale + " " + key + " sin " + p));
            });
        }
    }

    /** Los menús de una máquina y de sus caras. */
    @Test void machineTextsExistInAllLocales() throws Exception {
        Map<String, List<String>> keys = new LinkedHashMap<>();
        keys.put("menu.machine.title", List.of("{type}"));
        keys.put("menu.machine.progress", List.of("{percent}"));
        keys.put("menu.machine.operations", List.of("{count}"));
        keys.put("menu.machine.power", List.of("{energy}"));
        keys.put("menu.machine.stopped", List.of("{state}"));
        keys.put("menu.faces.face", List.of("{face}", "{mode}"));
        keys.put("menu.faces.neighbour", List.of("{type}"));
        for (String k : List.of("menu.machine.faces", "menu.machine.faces_hint", "menu.faces.title", "menu.faces.nobody",
                "menu.faces.hint", "face.north", "face.south", "face.east", "face.west", "face.up", "face.down",
                "face_mode.in", "face_mode.out", "face_mode.off")) {
            keys.put(k, List.of());
        }
        for (String locale : new String[] {"es", "en", "pt_BR"}) {
            YamlConfiguration y = load(locale);
            keys.forEach((key, placeholders) -> {
                String v = y.getString(key);
                assertNotNull(v, locale + " " + key);
                assertFalse(v.isBlank(), locale + " " + key);
                placeholders.forEach(p -> assertTrue(v.contains(p), locale + " " + key + " sin " + p));
            });
        }
    }
}
