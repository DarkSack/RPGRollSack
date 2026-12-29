package com.sack.rpgroll.vehicles;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sack.rpgroll.vehicles.def.Catalog;
import com.sack.rpgroll.vehicles.def.ModuleDef;
import com.sack.rpgroll.vehicles.def.Part;
import com.sack.rpgroll.vehicles.def.SlotType;
import com.sack.rpgroll.vehicles.def.Stats;
import com.sack.rpgroll.vehicles.vehicle.ArmMode;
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
                "menus/look_off", "menus/drill_on"));
        models.addAll(List.of("cab_rim", "menus/riders_trusted", "menus/riders_all", "menus/riders_nobody", "menus/staff", "menus/mine", "menus/fell", "menus/fell_lanes", "menus/dig", "menus/dig_lanes", "menus/dig_depth", "menus/mine_length", "menus/mine_lanes", "menus/mine_zone", "menus/help", "menus/closed", "menus/drill_off", "menus/lights_on", "menus/lights_off", "menus/lights_auto", "menus/scan", "menus/scan_none", "menus/arm_bite", "menus/arm_hold", "menus/arm_levers", "menus/arm_haul", "menus/pump_in", "menus/pump_out", "menus/previous", "menus/next", "menus/plant_0", "menus/plant_1", "menus/plant_2", "menus/plant_3", "menus/plant_4", "menus/plant_5", "menus/plant_6"));
        for (SlotType t : SlotType.values()) models.add("menus/empty_" + t.key());
        models.addAll(List.of("road_roller", "menus/mark_erase", "mark/solid", "mark/double", "mark/dash_1", "mark/dash_2", "mark/dash_3", "mark/dash_4"));
        for (var m : com.sack.rpgroll.vehicles.vehicle.Marks.Stamp.values()) models.addAll(List.of("mark/" + low(m), "menus/mark_" + low(m)));
        for (var m : com.sack.rpgroll.vehicles.vehicle.Marks.Line.values()) models.addAll(List.of("menus/line_" + low(m), "menus/line_" + low(m) + "_yellow"));
        for (var m : com.sack.rpgroll.vehicles.vehicle.Marks.Paint.values()) models.add("menus/paint_" + low(m));
        for (com.sack.rpgroll.vehicles.vehicle.ViewMode m : com.sack.rpgroll.vehicles.vehicle.ViewMode.values()) models.add("menus/view_" + m.key());
        c.vehicles().values().forEach(v -> models.add(v.item().split(":")[1]));
        c.modules().values().forEach(m -> models.add(m.item().split(":")[1]));
        c.vehicles().values().forEach(v -> v.body().forEach(p -> models.add(p.model().split(":")[1])));
        c.modules().values().forEach(m -> m.parts().forEach(p -> {
            models.add(p.model().split(":")[1]);
            if (List.of(Part.Spin.TRACK, Part.Spin.CHAIN, Part.Spin.LIGHT, Part.Spin.BRAKE).contains(p.spin())) models.add(p.model().split(":")[1] + "_on");
            if (p.spin() == Part.Spin.BRAKE) models.add(p.model().split(":")[1] + "_brake");
        }));
        for (String id : models) {
            JsonObject item = JsonParser.parseString(Files.readString(PACK.resolve("items/" + id + ".json"))).getAsJsonObject();
            JsonObject top = item.getAsJsonObject("model"); // lo que se pinta va en dos: la chapa y el resto
            for (var one : top.has("models") ? top.getAsJsonArray("models") : List.of(top)) {
                String model = ((com.google.gson.JsonElement) one).getAsJsonObject().get("model").getAsString().split(":")[1];
                JsonObject textures = JsonParser.parseString(Files.readString(PACK.resolve("models/" + model + ".json"))).getAsJsonObject().getAsJsonObject("textures");
                textures.asMap().values().forEach(t -> assertTrue(Files.exists(PACK.resolve("textures/" + t.getAsString().split(":")[1] + ".png")), id + ": " + t));
            }
        }
        for (String menu : List.of("panel", "cargo", "modules", "plant", "mine", "fell", "dig", "car", "roller")) {
            assertTrue(Files.exists(PACK.resolve("font/menus/" + menu + ".json")) && Files.exists(PACK.resolve("textures/menus/" + menu + ".png")), menu);
        }
    }

    /** Comparten el registro de ítems con Utilities: uno repetido no se podría fabricar ni dar. */
    @Test void noIdIsTakenByUtilities() {
        Set<String> ids = new TreeSet<>(catalog().vehicles().keySet());
        ids.addAll(catalog().modules().keySet());
        for (String plugin : List.of("utilities", "utilities-machines", "utilities-transport")) {
            Path r = Path.of("..", plugin, "src/main/resources");
            for (String id : ids) assertFalse(Files.exists(r.resolve("blocks/" + id + ".yml")), id + " ya es de " + plugin);
        }
        YamlConfiguration materials = YamlConfiguration.loadConfiguration(Path.of("../utilities/src/main/resources/materials.yml").toFile());
        ids.retainAll(materials.getKeys(true).stream().map(k -> k.substring(k.lastIndexOf('.') + 1)).toList());
        assertEquals(Set.of(), ids);
    }

    @Test void theThreeLanguagesHaveTheSameKeysAndTheCodeUsesOnlyThose() throws IOException {
        Set<String> es = keys("es");
        assertEquals(es, keys("en"));
        assertEquals(es, keys("pt_BR"));
        Pattern literal = Pattern.compile("(?:lang|menus\\.lang\\(\\)|texts)\\.(?:raw|component)\\(\"([a-z_.]+)\"[,)]|lang\\.send\\(\\w+, \"([a-z_.]+)\"[,)]|return \"((?:place|scan)\\.[a-z_]+)\"|status = \"([a-z_]+)\"");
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
        c.vehicles().keySet().forEach(id -> assertTrue(es.contains("device." + id + ".name") && es.contains("device." + id + ".lore"), id));
        for (SlotType t : SlotType.values()) assertTrue(es.contains("slot." + t.key()), t.key());
        for (ModuleDef.Size z : ModuleDef.Size.values()) assertTrue(es.contains("size." + z.name().toLowerCase()), z.name());
        Stats.KEYS.keySet().forEach(k -> assertTrue(es.contains("stat." + k), k));
        for (int i = 0; i < 8; i++) assertTrue(es.contains("scan.way_" + i));
        for (ArmMode m : ArmMode.values()) assertTrue(es.contains("arm." + m.key() + ".hint") && es.contains("menu.arm_" + m.key() + ".lore"), m.key());
        for (String s : List.of("dump", "pump", "hitch", "tool", "lift", "place", "pile", "level", "mix", "pour", "process", "sort")) assertTrue(es.contains("drive.hint_" + s), s);
        for (String s : List.of("levers", "loaded", "dumped", "no_room", "locked", "stuck", "aim", "processing", "no_input", "no_fluid", "no_recipes", "sorting", "sorted", "no_home")) assertTrue(es.contains("status." + s), s);
        for (String s : List.of("plant_on", "plant_off", "plant_tank", "plant_made", "plant_help")) assertTrue(es.contains("menu." + s + ".name") && es.contains("menu." + s + ".lore"), s);
        for (String s : List.of("done", "full", "no_energy", "stranded", "blocked", "protected", "lava", "moved", "working", "parked", "room")) assertTrue(es.contains("mine." + s), s);
        for (var m : com.sack.rpgroll.vehicles.vehicle.Marks.Stamp.values()) assertTrue(es.contains("roller.mark_" + low(m)), low(m));
        for (var m : com.sack.rpgroll.vehicles.vehicle.Marks.Paint.values()) assertTrue(es.contains("roller.color_" + low(m)), low(m));
        for (var m : com.sack.rpgroll.vehicles.vehicle.Marks.Line.values()) assertTrue(es.contains("menu.line_" + low(m) + ".name") && es.contains("menu.line_" + low(m) + "_yellow.lore"), low(m));
        for (String s : List.of("title", "now", "how", "dye", "floor", "nothing", "too_many", "mark_erase", "mark.name", "mark.lore", "erase.name", "erase.lore", "color.name", "color.lore")) assertTrue(es.contains("roller." + s), s);
        for (String s : List.of("painting", "no_road", "no_dye", "painted", "too_many")) assertTrue(es.contains("status." + s), s);
        assertTrue(es.contains("menu.car.title") && es.contains("drive.hint_line"));
        for (String s : List.of("trusted", "all", "nobody")) assertTrue(es.contains("menu.riders_" + s + ".name") && es.contains("menu.riders_" + s + ".lore"), s);
        for (String s : List.of("riding", "full", "hint_horn")) assertTrue(es.contains("drive." + s), s);
        for (String s : List.of("no_liquid", "returning", "unloading")) assertTrue(es.contains("status." + s), s);
        c.modules().keySet().forEach(id -> assertTrue(es.contains("device." + id + ".name") && es.contains("device." + id + ".lore"), id));
        for (String s : List.of("kind", "no_slot", "size")) assertTrue(es.contains("module." + s), s);
    }

    @Test void everythingHasARecipe() {
        Set<String> made = yaml("recipes.yml").getConfigurationSection("recipes").getKeys(false);
        Catalog c = catalog();
        Set<String> want = new TreeSet<>(c.vehicles().keySet());
        want.addAll(c.modules().keySet());
        want.addAll(List.of(DockType.ID, com.sack.rpgroll.vehicles.vehicle.Roller.ID));
        assertEquals(want, new TreeSet<>(made));
    }

    private static String low(Enum<?> e) { return e.name().toLowerCase(java.util.Locale.ROOT); }

    @Test void itNeedsABaseThatSavesForExpansions() {
        assertTrue(VehiclesPlugin.enough("1.2.0") && VehiclesPlugin.enough("2.0"));
        assertFalse(VehiclesPlugin.enough("1.1.1") || VehiclesPlugin.enough("x"));
    }
}
