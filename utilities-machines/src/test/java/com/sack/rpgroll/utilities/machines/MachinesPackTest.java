package com.sack.rpgroll.utilities.machines;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** El pack embebido trae los dos modelos y el fondo de cada máquina, y no pisa nada del de la base. */
class MachinesPackTest {
    private static final String NS = "rpgroll_utilities";
    private static final Path PACK = Path.of("src/main/resources/resourcepack");
    private static final Path ASSETS = PACK.resolve("assets").resolve(NS);
    private static final Path BASE = Path.of("../utilities/src/main/resources/resourcepack");

    private static Set<String> files(Path root) throws IOException {
        try (Stream<Path> s = Files.walk(root)) {
            return s.filter(Files::isRegularFile).map(p -> root.relativize(p).toString().replace('\\', '/'))
                    .collect(Collectors.toCollection(TreeSet::new));
        }
    }

    private static JsonObject read(Path p) throws IOException {
        return JsonParser.parseString(Files.readString(p)).getAsJsonObject();
    }

    /** {@code rpgroll_utilities:item/x} -> {@code item/x}; otro namespace no vale en este pack. */
    private static String path(String id) {
        assertTrue(id.startsWith(NS + ":"), "referencia fuera del namespace: " + id);
        return id.substring(NS.length() + 1);
    }

    @Test void everyMachineHasItsTwoModels() throws IOException {
        for (String m : Blocks.ids()) {
            for (String id : List.of(m, m + "_on")) {
                Path def = ASSETS.resolve("items/" + id + ".json");
                assertTrue(Files.isRegularFile(def), "falta " + def);
                JsonObject model = read(def).getAsJsonObject("model");
                assertEquals("minecraft:model", model.get("type").getAsString(), id);
                Path file = ASSETS.resolve("models/" + path(model.get("model").getAsString()) + ".json");
                assertTrue(Files.isRegularFile(file), "falta " + file);
                JsonObject textures = read(file).getAsJsonObject("textures");
                for (String key : textures.keySet()) {
                    Path png = ASSETS.resolve("textures/" + path(textures.get(key).getAsString()) + ".png");
                    assertTrue(Files.isRegularFile(png), "falta " + png);
                }
                assertEveryFaceHasATexture(id, read(file), textures.keySet());
            }
        }
    }

    private static void assertEveryFaceHasATexture(String id, JsonObject model, Set<String> textures) {
        assertFalse(model.getAsJsonArray("elements").isEmpty(), id);
        for (JsonElement e : model.getAsJsonArray("elements")) {
            JsonObject faces = e.getAsJsonObject().getAsJsonObject("faces");
            assertFalse(faces.keySet().isEmpty(), id + ": un cubo sin caras");
            for (String f : faces.keySet()) {
                String texture = faces.getAsJsonObject(f).get("texture").getAsString();
                assertTrue(textures.contains(texture.substring(1)), id + " usa " + texture);
            }
        }
    }

    /** Dos estados iguales no dirían nada a quien mira la máquina. */
    @Test void theTwoStatesLookDifferent() throws IOException {
        for (String m : Blocks.ids()) {
            assertNotEquals(-1, Files.mismatch(ASSETS.resolve("textures/item/" + m + ".png"),
                    ASSETS.resolve("textures/item/" + m + "_on.png")), m);
        }
    }

    @Test void everyMachineHasItsMenuBackground() throws IOException {
        for (String m : Blocks.ids()) {
            Path font = ASSETS.resolve("font/menus/machine_" + m + ".json");
            assertTrue(Files.isRegularFile(font), "falta " + font);
            String png = path(read(font).getAsJsonArray("providers").get(0).getAsJsonObject().get("file").getAsString());
            assertEquals("menus/machine_" + m + ".png", png);
            assertTrue(Files.isRegularFile(ASSETS.resolve("textures/" + png)), "falta " + png);
        }
    }

    /** Los fondos de los menús propios del fabricador, del clasificador y del recolector, y el respaldo del detector, los trae la base. */
    @Test void theBaseHasTheMenusTheyShare() {
        for (String id : List.of("pattern", "sorter", "filter", "detector")) {
            assertTrue(Files.isRegularFile(BASE.resolve("assets/" + NS + "/font/menus/" + id + ".json")), id);
        }
    }

    /** Una tira de fotogramas sin su .mcmeta se ve como un solo dibujo aplastado, y el juego no avisa. */
    @Test void animatedTexturesHaveTheirMcmeta() throws IOException {
        List<String> strips = new ArrayList<>();
        for (String f : files(ASSETS.resolve("textures/item"))) {
            if (!f.endsWith(".png")) {
                continue;
            }
            ByteBuffer png = ByteBuffer.wrap(Files.readAllBytes(ASSETS.resolve("textures/item/" + f)));
            Path meta = ASSETS.resolve("textures/item/" + f + ".mcmeta");
            if (png.getInt(20) > png.getInt(16)) { // más alta que ancha
                strips.add(f);
                assertTrue(Files.isRegularFile(meta) && read(meta).has("animation"), f + " no tiene su .mcmeta");
            } else {
                assertFalse(Files.exists(meta), f + " no es una tira y tiene .mcmeta");
            }
        }
        assertTrue(strips.contains("crusher_on.png"), "los rodillos de la trituradora no giran");
        assertFalse(strips.contains("crusher.png"), "parada, la trituradora no se mueve");
    }

    /** Los dos packs comparten namespace: en la misma ruta, uno taparía al otro. */
    @Test void nothingIsInTheSamePathAsTheBasePack() throws IOException {
        Set<String> both = files(PACK);
        both.retainAll(files(BASE));
        assertEquals(Set.of("pack.yml"), both); // cada pack tiene el suyo
    }

    @Test void packYmlIdentifiesThisPack() {
        YamlConfiguration y = YamlConfiguration.loadConfiguration(PACK.resolve("pack.yml").toFile());
        assertEquals("rpgroll-utilities-machines", y.getString("id"));
        assertEquals(NS, y.getString("namespace"));
        assertEquals(26, y.getInt("priority"));
    }
}
