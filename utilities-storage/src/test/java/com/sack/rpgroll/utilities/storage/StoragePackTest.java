package com.sack.rpgroll.utilities.storage;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** El pack embebido trae los modelos de cada pieza y no pisa nada del de la base ni del de Machines. */
class StoragePackTest {
    private static final String NS = "rpgroll_utilities";
    private static final Path ASSETS = Path.of("src/main/resources/resourcepack/assets", NS);
    private static final List<String> MODELS = List.of("chest_iron", "chest_gold", "chest_diamond", "chest_advanced", "drawer_single", "drawer_multi", "drawer_compacting",
            "barrel_mass", "drawer_controller", "tank_xp", "tank_xp_on", "trash_item", "trash_item_on", "trash_fluid", "trash_fluid_on", "trash_energy", "trash_energy_on",
            "disk_1k", "disk_4k", "disk_16k", "disk_64k", "disk_256k", "disk_1m", "disk_4m", "disk_16m", "disk_drive", "disk_drive_on", "terminal_storage", "terminal_storage_on",
            "terminal_wireless", "range_transmitter", "storage_monitor", "storage_monitor_on",
            "crafting_processor", "crafting_processor_on", "crafting_processor_stop");

    private static JsonObject read(Path p) throws IOException {
        assertTrue(Files.isRegularFile(p), "falta " + p);
        return JsonParser.parseString(Files.readString(p)).getAsJsonObject();
    }

    /** Todos los modelos que nombra una definición, a cualquier profundidad. */
    private static void models(JsonElement e, Set<String> out) {
        if (e.isJsonArray()) e.getAsJsonArray().forEach(x -> models(x, out));
        if (!e.isJsonObject()) return;
        JsonObject o = e.getAsJsonObject();
        if (o.has("type") && o.get("type").getAsString().equals("minecraft:model")) out.add(o.get("model").getAsString());
        else o.entrySet().forEach(x -> models(x.getValue(), out));
    }

    /** Ninguno sin su modelo, ni un modelo de más. */
    @Test void everyBlockHasItsModel() {
        assertEquals(StorageYmlTest.ids(), MODELS.stream().filter(m -> !m.endsWith("_on") && !m.endsWith("_stop")).sorted().toList());
    }

    @Test void everyPieceHasItsModelsWhole() throws IOException {
        for (String id : MODELS) {
            Set<String> used = new HashSet<>();
            models(read(ASSETS.resolve("items/" + id + ".json")), used);
            assertFalse(used.isEmpty(), id);
            for (String m : used) {
                assertTrue(m.startsWith(NS + ":"), m);
                JsonObject model = read(ASSETS.resolve("models/" + m.substring(NS.length() + 1) + ".json"));
                JsonObject textures = model.getAsJsonObject("textures");
                for (String key : textures.keySet()) {
                    Path png = ASSETS.resolve("textures/" + textures.get(key).getAsString().substring(NS.length() + 1) + ".png");
                    assertTrue(Files.isRegularFile(png), "falta " + png);
                }
                for (JsonElement el : model.getAsJsonArray("elements")) {
                    JsonObject faces = el.getAsJsonObject().getAsJsonObject("faces");
                    for (String f : faces.keySet()) {
                        assertTrue(textures.has(faces.getAsJsonObject(f).get("texture").getAsString().substring(1)), m);
                    }
                }
            }
        }
    }

    @Test void theTwoStatesLookDifferent() throws IOException {
        for (String id : List.of("tank_xp", "trash_item", "trash_fluid", "trash_energy", "disk_drive", "terminal_storage", "storage_monitor", "crafting_processor")) {
            assertNotEquals(-1, Files.mismatch(ASSETS.resolve("textures/item/" + id + ".png"), ASSETS.resolve("textures/item/" + id + "_on.png")), id);
        }
    }

    /** Los fondos de sus menús, que son de la base. */
    @Test void everyMenuHasItsBackground() throws IOException {
        for (String id : List.of("chest", "drawer", "drawer_controller", "trash_item", "trash", "machine_tank_xp", "drive", "terminal", "people", "monitor", "craftables", "plan", "ways", "orders", "processor")) {
            String file = read(ASSETS.resolve("font/menus/" + id + ".json")).getAsJsonArray("providers").get(0).getAsJsonObject().get("file").getAsString();
            assertEquals(NS + ":menus/" + id + ".png", file);
            assertTrue(Files.isRegularFile(ASSETS.resolve("textures/menus/" + id + ".png")), id);
        }
    }

    @Test void nothingIsAlsoInTheOtherPacks() throws IOException {
        Path root = Path.of("src/main/resources/resourcepack/assets");
        try (Stream<Path> s = Files.walk(root)) {
            for (Path p : s.filter(Files::isRegularFile).toList()) {
                for (String other : List.of("utilities", "utilities-machines", "utilities-transport")) {
                    Path theirs = Path.of("..", other, "src/main/resources/resourcepack/assets").resolve(root.relativize(p));
                    assertFalse(Files.exists(theirs), "está también en " + theirs);
                }
            }
        }
    }
}
