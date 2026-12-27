package com.sack.rpgroll.utilities.transport;

import com.google.gson.JsonArray;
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
class TransportPackTest {
    private static final String NS = "rpgroll_utilities";
    private static final Path ASSETS = Path.of("src/main/resources/resourcepack/assets", NS);
    private static final List<String> MODELS = List.of("pipe_item", "transport_switch", "transport_switch_on", "extractor", "extractor_on",
            "inserter", "inserter_on", "transfer_node", "transfer_node_on", "conduit_fluid", "conduit_xp", "conduit_universal", "valve", "valve_on",
            "network_bridge", "network_bridge_on", "wireless_transmitter", "wireless_transmitter_on", "wireless_receiver", "wireless_receiver_on",
            "dimensional_connector", "dimensional_connector_on", "dimensional_connector_receive", "signal_cable", "signal_cable_on", "indexer", "indexer_on");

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

    /** Los brazos, en el orden de los flags que manda la base: N, S, E, W, UP y DOWN. */
    @Test void theArmsFollowTheFlags() throws IOException {
        for (String id : List.of("pipe_item", "transport_switch", "transport_switch_on", "conduit_fluid", "conduit_xp", "conduit_universal", "valve", "valve_on",
                "signal_cable", "signal_cable_on")) {
            String own = id.startsWith("transport_switch") ? "pipe_item" : id.startsWith("signal") ? id : id.replace("_on", "");
            JsonArray parts = read(ASSETS.resolve("items/" + id + ".json")).getAsJsonObject("model").getAsJsonArray("models");
            assertEquals(7, parts.size(), id);
            List<String> arms = List.of("n", "s", "e", "w", "up", "down");
            for (int i = 0; i < 6; i++) {
                JsonObject arm = parts.get(i + 1).getAsJsonObject();
                assertEquals(i, arm.get("index").getAsInt());
                assertEquals(NS + ":item/" + own + "/arm_" + arms.get(i), arm.getAsJsonObject("on_true").get("model").getAsString());
            }
        }
    }

    @Test void theTwoStatesLookDifferent() throws IOException {
        for (String id : List.of("transport_switch", "extractor", "inserter", "transfer_node", "valve", "network_bridge", "wireless_transmitter", "wireless_receiver",
                "dimensional_connector", "signal_cable", "indexer")) {
            assertNotEquals(-1, Files.mismatch(ASSETS.resolve("textures/item/" + id + ".png"), ASSETS.resolve("textures/item/" + id + "_on.png")), id);
        }
    }

    /** Enviando, violeta; recibiendo, verde azulado. */
    @Test void theConnectorShowsWhatItDoes() throws IOException {
        assertNotEquals(-1, Files.mismatch(ASSETS.resolve("textures/item/dimensional_connector_on.png"), ASSETS.resolve("textures/item/dimensional_connector_receive.png")));
    }

    /** Los fondos de sus menús, que son de la base. */
    @Test void everyMenuHasItsBackground() throws IOException {
        for (String id : List.of("end_extractor", "end_inserter", "end_node", "pipe_network", "valve", "crossing_link", "crossing_bridge", "receiver", "receivers", "indexer", "indexer_chests")) {
            String file = read(ASSETS.resolve("font/menus/" + id + ".json")).getAsJsonArray("providers").get(0).getAsJsonObject().get("file").getAsString();
            assertEquals(NS + ":menus/" + id + ".png", file);
            assertTrue(Files.isRegularFile(ASSETS.resolve("textures/menus/" + id + ".png")), id);
        }
    }

    @Test void nothingIsAlsoInTheOtherPacks() throws IOException {
        Path root = Path.of("src/main/resources/resourcepack/assets");
        try (Stream<Path> s = Files.walk(root)) {
            for (Path p : s.filter(Files::isRegularFile).toList()) {
                for (String other : List.of("utilities", "utilities-machines")) {
                    Path theirs = Path.of("..", other, "src/main/resources/resourcepack/assets").resolve(root.relativize(p));
                    assertFalse(Files.exists(theirs), "está también en " + theirs);
                }
            }
        }
    }
}
