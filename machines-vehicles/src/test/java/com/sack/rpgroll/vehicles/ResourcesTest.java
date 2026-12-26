package com.sack.rpgroll.vehicles;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sack.rpgroll.vehicles.def.Catalog;
import com.sack.rpgroll.vehicles.def.Part;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** Lo que el código pide está en el jar: modelos, fondos, textos y recetas. */
class ResourcesTest {
    private static final Path RES = Path.of("src/main/resources"), PACK = RES.resolve("resourcepack/assets/rpgroll_vehicles");

    private static Catalog catalog() {
        return Catalog.load(RES.resolve("vehicles"), RES.resolve("modules"));
    }

    private static YamlConfiguration yaml(String file) {
        return YamlConfiguration.loadConfiguration(RES.resolve(file).toFile());
    }

    private static Set<String> keys(String locale) {
        YamlConfiguration y = yaml("lang/" + locale + ".yml");
        Set<String> out = new TreeSet<>(y.getKeys(true));
        out.removeIf(y::isConfigurationSection);
        return out;
    }

    @Test void everyModelHasItsFiles() throws IOException {
        Catalog c = catalog();
        Set<String> models = new TreeSet<>(Set.of(DockType.ID, DockType.ID + "_on", "menus/invisible", "menus/energy", "menus/cargo", "menus/modules", "menus/look_on",
                "menus/look_off", "menus/drill_on", "menus/drill_off"));
        models.addAll(List.of("menus/help", "menus/closed", "menus/empty_front", "menus/empty_motion", "menus/empty_boost", "menus/empty_storage"));
        models.addAll(c.vehicles().keySet());
        models.addAll(c.modules().keySet());
        c.vehicles().values().forEach(v -> v.body().forEach(p -> models.add(p.model().split(":")[1])));
        c.modules().values().forEach(m -> m.parts().forEach(p -> {
            models.add(p.model().split(":")[1]);
            if (p.spin() == Part.Spin.TRACK) models.add(p.model().split(":")[1] + "_on");
        }));
        for (String id : models) {
            JsonObject item = JsonParser.parseString(Files.readString(PACK.resolve("items/" + id + ".json"))).getAsJsonObject();
            String model = item.getAsJsonObject("model").get("model").getAsString().split(":")[1];
            JsonObject textures = JsonParser.parseString(Files.readString(PACK.resolve("models/" + model + ".json"))).getAsJsonObject().getAsJsonObject("textures");
            textures.asMap().values().forEach(t -> assertTrue(Files.exists(PACK.resolve("textures/" + t.getAsString().split(":")[1] + ".png")), id + ": " + t));
        }
        for (String menu : List.of("panel", "cargo", "modules")) {
            assertTrue(Files.exists(PACK.resolve("font/menus/" + menu + ".json")) && Files.exists(PACK.resolve("textures/menus/" + menu + ".png")), menu);
        }
    }

    @Test void theThreeLanguagesHaveTheSameKeysAndTheCodeUsesOnlyThose() throws IOException {
        Set<String> es = keys("es");
        assertEquals(es, keys("en"));
        assertEquals(es, keys("pt_BR"));
        Pattern literal = Pattern.compile("(?:lang|menus\\.lang\\(\\)|texts)\\.(?:raw|component)\\(\"([a-z_.]+)\"[,)]|lang\\.send\\(\\w+, \"([a-z_.]+)\"[,)]|return \"(place\\.[a-z_]+)\"|status = \"([a-z_]+)\"");
        Pattern icon = Pattern.compile("icon\\(Material\\.\\w+, \"\\w+\", \"([a-z_]+)\"");
        try (var files = Files.walk(Path.of("src/main/java"))) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                String code = Files.readString(f);
                for (Matcher m = literal.matcher(code); m.find(); ) {
                    String key = m.group(1) != null ? m.group(1) : m.group(2) != null ? m.group(2) : m.group(3) != null ? m.group(3) : "status." + m.group(4);
                    assertTrue(es.contains(key), f.getFileName() + ": " + key);
                }
                for (Matcher m = icon.matcher(code); m.find(); ) {
                    assertTrue(es.contains("menu." + m.group(1) + ".name") && es.contains("menu." + m.group(1) + ".lore"), f.getFileName() + ": " + m.group(1));
                }
            }
        }
        Catalog c = catalog();
        c.vehicles().keySet().forEach(id -> assertTrue(es.contains("device." + id + ".name"), id));
        c.modules().keySet().forEach(id -> assertTrue(es.contains("device." + id + ".name") && es.contains("device." + id + ".lore"), id));
        for (String s : List.of("slot", "no_slot", "size")) assertTrue(es.contains("module." + s), s);
    }

    @Test void everythingHasARecipe() {
        Set<String> made = yaml("recipes.yml").getConfigurationSection("recipes").getKeys(false);
        Catalog c = catalog();
        Set<String> want = new TreeSet<>(c.vehicles().keySet());
        want.addAll(c.modules().keySet());
        want.add(DockType.ID);
        assertEquals(want, new TreeSet<>(made));
    }

    @Test void itNeedsABaseThatSavesForExpansions() {
        assertTrue(VehiclesPlugin.enough("1.1.0") && VehiclesPlugin.enough("2.0"));
        assertFalse(VehiclesPlugin.enough("1.0.9") || VehiclesPlugin.enough("x"));
    }
}
