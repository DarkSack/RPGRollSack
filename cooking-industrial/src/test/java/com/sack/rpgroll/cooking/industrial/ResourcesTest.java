package com.sack.rpgroll.cooking.industrial;

import com.google.gson.JsonParser;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResourcesTest {

    private static final Path MAIN = Path.of("src/main/resources");
    private static final Path ASSETS = MAIN.resolve("resourcepack/assets/rpgroll_utilities");
    private static final Set<String> IDS = MachineDef.STOCK.stream().map(MachineDef::id).collect(Collectors.toSet());

    private static YamlConfiguration yml(String file) {
        return YamlConfiguration.loadConfiguration(MAIN.resolve(file).toFile());
    }

    @Test
    void theConfigSaysTheStockNumbers() {
        assertEquals(IDS, yml("config.yml").getConfigurationSection("machines").getKeys(false));
        for (MachineDef def : MachineDef.STOCK) {
            assertEquals(def, def.with(yml("config.yml").getConfigurationSection("machines." + def.id())));
            for (String key : List.of("capacity", "transfer", "energy", "speed")) {
                assertTrue(yml("config.yml").contains("machines." + def.id() + "." + key), def.id() + " " + key);
            }
        }
    }

    @Test
    void everyMachineHasNameRecipeModelsAndMenu() throws IOException {
        assertEquals(IDS, yml("recipes.yml").getConfigurationSection("recipes").getKeys(false));
        for (String id : IDS) {
            for (String lang : List.of("es", "en", "pt_BR")) {
                assertFalse(yml("lang/" + lang + ".yml").getString("device." + id + ".name", "").isBlank(), lang + " " + id);
            }
            for (String model : List.of(id, id + "_on")) {
                assertEquals("rpgroll_utilities:item/" + model, JsonParser.parseString(Files.readString(ASSETS.resolve("items/" + model + ".json")))
                        .getAsJsonObject().getAsJsonObject("model").get("model").getAsString());
                assertTrue(Files.isRegularFile(ASSETS.resolve("models/item/" + model + ".json")), model);
                assertTrue(Files.isRegularFile(ASSETS.resolve("textures/item/" + model + ".png")), model);
            }
            assertTrue(Files.isRegularFile(ASSETS.resolve("font/menus/machine_" + id + ".json")), id);
            assertTrue(Files.isRegularFile(ASSETS.resolve("textures/menus/machine_" + id + ".png")), id);
        }
    }

    /** Comparte el namespace con los paquetes de Utilities: en la misma ruta, uno taparía al otro. */
    @Test
    void nothingIsInTheSamePathAsUtilities() throws IOException {
        try (var files = Files.walk(ASSETS)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                for (String other : List.of("utilities", "utilities-machines", "utilities-transport", "utilities-storage")) {
                    File there = new File("../" + other + "/" + MAIN + "/resourcepack/assets/rpgroll_utilities/" + ASSETS.relativize(file));
                    assertFalse(there.exists(), there.toString());
                }
            }
        }
    }

    @Test
    void thePluginNeedsBothBases() {
        YamlConfiguration plugin = yml("plugin.yml");
        assertEquals(IndustrialPlugin.class.getName(), plugin.getString("main"));
        assertEquals(List.of("RPGRoll-Lib", "RPGRoll-Cooking", "RPGRoll-Utilities"), plugin.getStringList("depend"));
        assertTrue(IndustrialPlugin.enough("1.2.1", "1.2.1") && IndustrialPlugin.enough("1.3.0-SNAPSHOT", "1.2.1") && IndustrialPlugin.enough("2", "1.2.1"));
        assertFalse(IndustrialPlugin.enough("1.2.0", "1.2.1") || IndustrialPlugin.enough("0.8.1", "0.9.0"));
    }
}
