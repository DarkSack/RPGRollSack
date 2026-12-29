package com.sack.rpgroll.cooking.served;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sack.rpgroll.cooking.plan.Bundled;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Los platos servidos van en el jar (tools/cooking/platos.py), uno por comida y bebida, y caben en una mesa. */
class ServedArtTest {

    private static final Path ASSETS = Path.of("src/main/resources/resourcepack/assets/rpgroll_cooking");

    private static Set<String> ids(String folder) throws IOException {
        try (Stream<Path> files = Files.list(ASSETS.resolve(folder))) {
            return files.map(f -> f.getFileName().toString().replace(".json", "")).collect(Collectors.toCollection(TreeSet::new));
        }
    }

    private static JsonObject json(String file) throws IOException {
        return JsonParser.parseString(Files.readString(ASSETS.resolve(file))).getAsJsonObject();
    }

    private static double[] point(JsonElement box, String corner) {
        JsonArray a = box.getAsJsonObject().getAsJsonArray(corner);
        return new double[] {a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()};
    }

    @Test
    void everyDishHasAModel() throws IOException {
        Set<String> expected = new TreeSet<>(Set.of("plate", "cup", "glass", "bowl", "bottle", "tray_large"));
        Bundled.get().items().stream().filter(i -> i.kind().edible()).forEach(i -> expected.add(i.id()));
        Bundled.get().items().stream().filter(i -> i.portions() > 0).forEach(i -> List.of("_half", "_crumbs").forEach(s -> expected.add(i.id() + s)));
        assertEquals(96, expected.size());
        assertEquals(expected, ids("items/served"));
        assertEquals(expected, ids("models/served"));
        for (String id : expected) {
            assertEquals("rpgroll_cooking:served/" + id,
                    json("items/served/" + id + ".json").getAsJsonObject("model").get("model").getAsString());
            for (var texture : json("models/served/" + id + ".json").getAsJsonObject("textures").entrySet()) {
                String path = texture.getValue().getAsString().replace("rpgroll_cooking:", "");
                assertTrue(Files.exists(ASSETS.resolve("textures/" + path + ".png")), id + ": " + path);
            }
        }
    }

    @Test
    void fitsOnATable() throws IOException {
        for (String id : ids("models/served")) {
            List<JsonElement> boxes = json("models/served/" + id + ".json").getAsJsonArray("elements").asList();
            boolean feast = id.contains("_feast") || id.equals("tray_large"); // su bandeja ocupa el bloque entero
            assertTrue(boxes.size() <= (feast ? 120 : 40), id + ": " + boxes.size() + " cajas");
            for (JsonElement box : boxes) {
                double[] from = point(box, "from");
                double[] to = point(box, "to");
                for (int axis = 0; axis < 3; axis++) {
                    int low = axis == 1 || feast ? 0 : 1;
                    int high = axis == 1 ? 9 : feast ? 16 : 15;
                    assertTrue(from[axis] >= low && to[axis] <= high && from[axis] < to[axis], id + ": " + box);
                }
            }
        }
    }

    /** Puestas en fila no se clavan unas en otras; solo el tirador del refrigerador sale por delante. */
    @Test
    void stationsStayInTheirBlock() throws IOException {
        for (String id : ids("models/station")) {
            for (JsonElement box : json("models/station/" + id + ".json").getAsJsonArray("elements")) {
                double front = id.startsWith("fridge") ? -1 : 0;
                assertTrue(point(box, "from")[0] >= 0 && point(box, "to")[0] <= 16, id + ": " + box);
                assertTrue(point(box, "from")[2] >= front && point(box, "to")[2] <= 16, id + ": " + box);
            }
        }
    }

    /** Debajo hay una rejilla de cobre de verdad: lo que el modelo no tape se ve. */
    @Test
    void stationsHideTheirBlock() throws IOException {
        for (String id : ids("models/station")) {
            if (id.endsWith("_part")) {
                continue;
            }
            assertTrue(json("models/station/" + id + ".json").getAsJsonArray("elements").asList().stream()
                    .anyMatch(b -> java.util.Arrays.equals(new double[3], point(b, "from")) && java.util.Arrays.equals(new double[] {16, 16, 16}, point(b, "to"))), id);
        }
    }

    /** Cada mueble se reconoce de frente, sin mirar lo que lleva encima. */
    @Test
    void everyCabinetHasItsOwnFront() throws IOException {
        Set<String> fronts = new HashSet<>();
        for (String id : List.of("board", "mixer", "mortar", "prep", "sink")) {
            JsonObject body = json("models/station/" + id + ".json").getAsJsonArray("elements").get(0).getAsJsonObject();
            assertTrue(fronts.add(body.getAsJsonObject("faces").getAsJsonObject("north").toString()), id);
        }
    }

    @Test
    void noTwins() throws IOException {
        Set<String> seen = new HashSet<>();
        for (String id : ids("models/served")) {
            assertTrue(seen.add(json("models/served/" + id + ".json").get("elements").toString()), id);
        }
    }
}
