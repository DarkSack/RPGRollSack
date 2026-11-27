package com.sack.rpgroll.structures.config;

import com.sack.rpgroll.structures.workbench.WorkbenchTier;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/** El workbench.yml de fábrica apunta a modelos que el jar trae en su resourcepack/. */
class BundledModelsTest {

    private static InputStream resource(String path) {
        return BundledModelsTest.class.getClassLoader().getResourceAsStream(path);
    }

    @Test
    void everyDefaultTierModelShipsInTheEmbeddedPack() throws Exception {
        YamlConfiguration yaml;
        try (InputStream in = resource("workbench.yml")) {
            assertNotNull(in, "falta workbench.yml");
            yaml = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        assertNotNull(resource("resourcepack/pack.yml"), "falta resourcepack/pack.yml");
        for (WorkbenchTier tier : WorkbenchTier.values()) {
            String model = yaml.getString("tiers." + tier.name().toLowerCase(java.util.Locale.ROOT) + ".model", "");
            assertFalse(model.isBlank(), tier + " sin modelo de fábrica");
            String[] id = model.split(":", 2);
            String definition = "resourcepack/assets/" + id[0] + "/items/" + id[1] + ".json";
            try (InputStream in = resource(definition)) {
                assertNotNull(in, tier + ": no está " + definition);
            }
        }
    }

    /** Con {@code menus.pack: auto} el jar trae el fondo de cada menú en cada familia y el modelo invisible. */
    @Test
    void everyMenuBackgroundShipsInTheEmbeddedPack() throws Exception {
        for (var layout : com.sack.rpgroll.structures.gui.StructuresMenus.LAYOUTS) {
            for (WorkbenchTier tier : WorkbenchTier.values()) {
                String id = com.sack.rpgroll.structures.gui.StructuresMenus.background(layout.id(), tier);
                try (InputStream in = resource("resourcepack/assets/rpgroll_structures/font/menus/" + id + ".json")) {
                    assertNotNull(in, "falta el fondo " + id);
                }
                try (InputStream in = resource("resourcepack/assets/rpgroll_structures/textures/menus/" + id + ".png")) {
                    assertNotNull(in, "falta la textura " + id);
                }
            }
        }
        try (InputStream in = resource("resourcepack/assets/rpgroll_structures/items/menus/invisible.json")) {
            assertNotNull(in, "falta items/menus/invisible.json");
        }
    }

    /** Los 3 fondos del editor de admin (familia forja, sin nivel) están en el pack con su textura. */
    @Test
    void adminBackgroundsShip() throws Exception {
        for (String id : java.util.List.of("admin_lista", "admin_editor", "admin_materiales")) {
            com.google.gson.JsonObject font;
            try (InputStream in = resource("resourcepack/assets/rpgroll_structures/font/menus/" + id + ".json")) {
                assertNotNull(in, "falta el fondo " + id);
                font = com.google.gson.JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                        .getAsJsonObject();
            }
            assertEquals("rpgroll_structures:menus/" + id + ".png",
                    font.getAsJsonArray("providers").get(0).getAsJsonObject().get("file").getAsString(), id);
            try (InputStream in = resource("resourcepack/assets/rpgroll_structures/textures/menus/" + id + ".png")) {
                assertNotNull(in, "falta la textura " + id);
            }
        }
    }

    private static void assertShips(String model, String what) throws Exception {
        String[] id = model.split(":", 2);
        try (InputStream in = resource("resourcepack/assets/" + id[0] + "/items/" + id[1] + ".json")) {
            assertNotNull(in, what + ": no está el modelo " + model);
        }
    }

    /** Cada mesa elige su modelo por el estado (custom_model_data) y cae en el modelo base si no hay ninguno. */
    @Test
    void pilotsCoverEveryState() throws Exception {
        String root = "resourcepack/assets/rpgroll_structures/";
        for (WorkbenchTier tier : WorkbenchTier.values()) {
            String name = tier.name().toLowerCase(java.util.Locale.ROOT);
            com.google.gson.JsonObject model;
            try (InputStream in = resource(root + "items/workbench/" + name + ".json")) {
                assertNotNull(in, "falta items/workbench/" + name + ".json");
                model = com.google.gson.JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                        .getAsJsonObject().getAsJsonObject("model");
            }
            assertEquals("minecraft:select", model.get("type").getAsString(), name);
            assertEquals("minecraft:custom_model_data", model.get("property").getAsString(), name);
            assertEquals(0, model.has("index") ? model.get("index").getAsInt() : 0, name);
            assertEquals("rpgroll_structures:item/workbench/" + name,
                    model.getAsJsonObject("fallback").get("model").getAsString(), name + ": fallback");
            java.util.Set<String> keys = new java.util.HashSet<>();
            for (var c : model.getAsJsonArray("cases")) {
                String when = c.getAsJsonObject().get("when").getAsString();
                keys.add(when);
                String id = c.getAsJsonObject().getAsJsonObject("model").get("model").getAsString();
                assertEquals("rpgroll_structures:item/workbench/" + name + "/" + when, id, name);
                try (InputStream in = resource(root + "models/item/workbench/" + name + "/" + when + ".json")) {
                    assertNotNull(in, "falta el modelo " + id);
                }
            }
            assertEquals(java.util.Arrays.stream(com.sack.rpgroll.structures.workbench.WorkbenchState.values())
                    .map(com.sack.rpgroll.structures.workbench.BenchPilots::key)
                    .collect(java.util.stream.Collectors.toSet()), keys, name);
            assertEquals(7, model.getAsJsonArray("cases").size(), name);
        }
    }

    /** Cada icono de fábrica (categorías y estructuras de fabrica/) tiene su modelo en el pack del jar. */
    @Test
    void everyDefaultIconShipsInTheEmbeddedPack() throws Exception {
        YamlConfiguration cats;
        try (InputStream in = resource("categories.yml")) {
            cats = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        var settings = CategorySettings.from(cats, w -> fail(w));
        assertEquals(8, settings.categories().size());
        for (var c : settings.categories()) {
            assertFalse(c.model().isBlank(), c.id() + " sin icon-model");
            assertShips(c.model(), "categoría " + c.id());
        }
        java.net.URL dir = BundledModelsTest.class.getClassLoader().getResource("fabrica/structures");
        if (dir == null) {
            return; // las estructuras de fábrica llegan en la tarea 4
        }
        java.io.File[] ymls = new java.io.File(dir.toURI()).listFiles((d, n) -> n.endsWith(".yml"));
        for (java.io.File f : ymls) {
            String model = YamlConfiguration.loadConfiguration(f).getString("icon-model", "");
            assertFalse(model.isBlank(), f.getName() + " sin icon-model");
            assertShips(model, f.getName());
        }
    }
}
