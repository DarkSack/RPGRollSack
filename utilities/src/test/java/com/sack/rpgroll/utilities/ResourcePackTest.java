package com.sack.rpgroll.utilities;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.block.BlockFile;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.energy.EnergyMeter;
import com.sack.rpgroll.utilities.energy.charge.PortableBattery;
import com.sack.rpgroll.utilities.materials.MaterialItems;
import com.sack.rpgroll.utilities.materials.MaterialsConfig;
import com.sack.rpgroll.utilities.recipe.TableType;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** El pack embebido (src/main/resources/resourcepack) tiene modelo para todo lo que el plugin pone en item_model. */
class ResourcePackTest {
    private static final String NS = "rpgroll_utilities";
    private static final Path ASSETS = Path.of("src/main/resources/resourcepack/assets", NS);

    /** Los archivos de blocks/ que trae el jar de la base. */
    static List<Path> baseFiles() {
        try (Stream<Path> files = Files.list(Path.of("src/main/resources/blocks"))) {
            return files.filter(p -> p.toString().endsWith(".yml")).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Los dispositivos de energía y las mesas de esos archivos, con el tipo que les da la base (sin tanques ni bomba). */
    static List<DeviceType> baseTypes() {
        EnergyConfig energy = EnergyConfig.load(yaml("/energy.yml"));
        List<DeviceType> out = new ArrayList<>();
        for (Path f : baseFiles()) {
            String id = f.getFileName().toString().replace(".yml", "");
            BlockFile.Result r = BlockFile.parse(id, YamlConfiguration.loadConfiguration(f.toFile()), t -> energy.tier(t).capacity());
            assertNotNull(r.def(), id + ": " + r.reason());
            DeviceType t = UtilitiesPlugin.energyType(r.def(), energy, () -> BlockLook.of(id), null, null, null, null, null);
            if (t != null) out.add(t);
        }
        return out;
    }

    /** Dispositivos con cada modelo de estado, ítems de mano, materiales y comprimidos, tal como se registran. */
    static Set<String> modelKeys() {
        Set<String> keys = new TreeSet<>();
        // DebugBufferType no entra: solo se registra si un admin activa debug.test-devices y no lleva arte.
        for (DeviceType t : baseTypes()) {
            keys.add(t.id());
            for (DeviceState s : DeviceState.values()) {
                String m = t.model(s);
                if (m != null) {
                    assertTrue(!m.contains(":") || m.startsWith(NS + ":"), t.id() + " usa un modelo de otro namespace: " + m);
                    keys.add(m.substring(m.indexOf(':') + 1));
                }
            }
        }
        keys.add(PortableBattery.ID);
        keys.add(EnergyMeter.ID);
        keys.addAll(new MaterialItems(null, MaterialsConfig.load(yaml("/materials.yml"), m -> true, id -> false)).ids());
        return keys;
    }

    /** Cada archivo de blocks/ de la base tiene su items/<id>.json, y el de encendido si su tipo se enciende. */
    @Test
    void everyStockBlockHasAModel() {
        List<DeviceType> types = baseTypes();
        assertEquals(15, types.size(), "dispositivos de energía y mesas en blocks/");
        List<String> missing = new ArrayList<>();
        for (DeviceType t : types) {
            if (!Files.isRegularFile(ASSETS.resolve("items/" + t.id() + ".json"))) missing.add(t.id());
            for (DeviceState s : DeviceState.values()) {
                String m = t.model(s);
                if (m != null && !Files.isRegularFile(ASSETS.resolve("items/" + m.substring(m.indexOf(':') + 1) + ".json"))) {
                    missing.add(t.id() + " " + s + ": " + m);
                }
            }
        }
        assertEquals(List.of(), missing);
    }

    @Test
    void everyRegisteredIdHasAModel() {
        Set<String> keys = modelKeys();
        assertTrue(keys.containsAll(List.of("gen_coal_on", "solar_panel_on", "energy_cable_t3", "compressed_sand_x5")),
                "faltan ids esperados en la lista: " + keys);
        List<String> missing = keys.stream().filter(id -> !Files.isRegularFile(ASSETS.resolve("items/" + id + ".json")))
                .toList();
        assertEquals(List.of(), missing, "ids sin items/<id>.json en el pack");
    }

    @Test
    void everyDefinitionPointsToExistingModelsAndTextures() throws IOException {
        List<String> broken = new ArrayList<>();
        try (Stream<Path> files = Files.walk(ASSETS.resolve("items"))) {
            for (Path def : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                List<String> models = new ArrayList<>();
                collectModels(read(def), models);
                assertFalse(models.isEmpty(), def + " no tiene ningún modelo");
                for (String m : models) {
                    Path model = ASSETS.resolve("models/" + path(m) + ".json");
                    if (!Files.isRegularFile(model)) {
                        broken.add(def.getFileName() + " -> " + m);
                        continue;
                    }
                    JsonObject textures = read(model).getAsJsonObject("textures");
                    for (String k : textures == null ? Set.<String>of() : textures.keySet()) {
                        String tex = textures.get(k).getAsString();
                        if (!Files.isRegularFile(ASSETS.resolve("textures/" + path(tex) + ".png"))) {
                            broken.add(m + " -> " + tex);
                        }
                    }
                }
            }
        }
        assertEquals(List.of(), broken);
    }

    /** Una tira de fotogramas sin su .mcmeta se ve como un solo dibujo aplastado, y el juego no avisa. */
    @Test
    void animatedTexturesHaveTheirMcmeta() throws IOException {
        List<Path> strips;
        try (Stream<Path> files = Files.walk(ASSETS.resolve("textures"))) {
            // Los fondos de los menús son fuentes, no animaciones: altos de por sí.
            strips = files.filter(p -> p.toString().endsWith(".png")).filter(p -> !p.startsWith(ASSETS.resolve("textures/menus")))
                    .filter(ResourcePackTest::isStrip).toList();
        }
        assertTrue(strips.contains(ASSETS.resolve("textures/item/" + TableType.id(3) + ".png")), "la mesa T3 no se anima");
        for (Path p : strips) {
            Path meta = p.resolveSibling(p.getFileName() + ".mcmeta");
            assertTrue(Files.isRegularFile(meta) && read(meta).has("animation"), p + " no tiene su .mcmeta");
        }
    }

    /** Más alta que ancha, según la cabecera del PNG: el ancho está en el byte 16 y el alto en el 20. */
    private static boolean isStrip(Path p) {
        try {
            ByteBuffer png = ByteBuffer.wrap(Files.readAllBytes(p));
            return png.getInt(20) > png.getInt(16);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Un composite por cable: el núcleo y seis brazos con el flag 0..5 de custom_model_data (orden de CableDisplays). */
    @Test
    void cablesAreCompositesWithSixArms() throws IOException {
        for (int t = 1; t <= 3; t++) {
            JsonObject root = read(ASSETS.resolve("items/energy_cable_t" + t + ".json")).getAsJsonObject("model");
            assertEquals("minecraft:composite", root.get("type").getAsString());
            List<String> arms = new ArrayList<>();
            for (JsonElement e : root.getAsJsonArray("models")) {
                JsonObject o = e.getAsJsonObject();
                if ("minecraft:condition".equals(o.get("type").getAsString())) {
                    assertEquals("minecraft:custom_model_data", o.get("property").getAsString());
                    arms.add(o.get("index").getAsInt() + "=" + o.getAsJsonObject("on_true").get("model").getAsString());
                }
            }
            String arm = NS + ":item/energy_cable_t" + t + "/arm_";
            assertEquals(List.of("0=" + arm + "n", "1=" + arm + "s", "2=" + arm + "e", "3=" + arm + "w",
                    "4=" + arm + "up", "5=" + arm + "down"), arms, "brazos del cable T" + t);
        }
    }

    /** El respaldo de un bloque sin arte propio: los dos modelos y el fondo, en el pack de la base y no en el de Machines. */
    @Test
    void genericMachineArtIsInTheBasePack() throws IOException {
        String id = "machine_generic"; // BlockRegistry.GENERIC
        for (String m : List.of(id, id + "_on")) {
            assertTrue(Files.isRegularFile(ASSETS.resolve("items/" + m + ".json")), "falta items/" + m);
            assertTrue(Files.isRegularFile(ASSETS.resolve("models/item/" + m + ".json")), "falta models/item/" + m);
            assertTrue(Files.isRegularFile(ASSETS.resolve("textures/item/" + m + ".png")), "falta textures/item/" + m);
        }
        assertNotEquals(-1, Files.mismatch(ASSETS.resolve("textures/item/" + id + ".png"),
                ASSETS.resolve("textures/item/" + id + "_on.png")), "los dos estados se ven iguales");
        Path font = ASSETS.resolve("font/menus/" + id + ".json");
        assertTrue(Files.isRegularFile(font), "falta " + font);
        String png = path(read(font).getAsJsonArray("providers").get(0).getAsJsonObject().get("file").getAsString());
        assertEquals("menus/" + id + ".png", png);
        assertTrue(Files.isRegularFile(ASSETS.resolve("textures/" + png)), "falta " + png);
        Path machines = Path.of("../utilities-machines/src/main/resources/resourcepack/assets", NS);
        for (String f : List.of("items/" + id + ".json", "items/" + id + "_on.json", "font/menus/" + id + ".json")) {
            assertFalse(Files.exists(machines.resolve(f)), "el pack de Machines taparía " + f);
        }
    }

    /** Los bloques de fluidos de la base y los respaldos del tanque y la bomba, apagados y encendidos, distintos. */
    @Test
    void fluidBlocksHaveBothModels() throws IOException {
        for (String id : List.of("tank_basic", "tank_industrial", "tank_advanced", "pump", "gen_combustion", "tank_generic",
                "pump_generic")) {
            for (String m : List.of(id, id + "_on")) {
                assertTrue(Files.isRegularFile(ASSETS.resolve("items/" + m + ".json")), "falta items/" + m);
                assertTrue(Files.isRegularFile(ASSETS.resolve("models/item/" + m + ".json")), "falta models/item/" + m);
                assertTrue(Files.isRegularFile(ASSETS.resolve("textures/item/" + m + ".png")), "falta textures/item/" + m);
            }
            assertNotEquals(-1, Files.mismatch(ASSETS.resolve("textures/item/" + id + ".png"),
                    ASSETS.resolve("textures/item/" + id + "_on.png")), id + ": los dos estados se ven iguales");
        }
    }

    /** El icono de un fluido toma su color de custom_model_data (FluidIcons); el líquido es la capa 0, la única que se tiñe. */
    @Test
    void fluidIconIsTintedFromCustomModelData() throws IOException {
        JsonObject model = read(ASSETS.resolve("items/fluid.json")).getAsJsonObject("model");
        JsonArray tints = model.getAsJsonArray("tints");
        assertEquals(1, tints.size());
        JsonObject tint = tints.get(0).getAsJsonObject();
        assertEquals("minecraft:custom_model_data", tint.get("type").getAsString());
        assertEquals(0, tint.get("index").getAsInt());
        assertTrue(tint.has("default"), "sin default, el cliente no carga el modelo");
        JsonObject layers = read(ASSETS.resolve("models/" + path(model.get("model").getAsString()) + ".json"))
                .getAsJsonObject("textures");
        assertEquals(Set.of("layer0", "layer1"), layers.keySet());
        assertFalse(read(ASSETS.resolve("items/fluid_empty.json")).getAsJsonObject("model").has("tints"));
    }

    private static void collectModels(JsonElement e, List<String> out) {
        if (e.isJsonArray()) {
            for (JsonElement c : (JsonArray) e) collectModels(c, out);
        } else if (e.isJsonObject()) {
            JsonObject o = e.getAsJsonObject();
            if (o.has("type") && "minecraft:model".equals(o.get("type").getAsString())) {
                out.add(o.get("model").getAsString());
            }
            o.entrySet().forEach(en -> collectModels(en.getValue(), out));
        }
    }

    /** {@code rpgroll_utilities:item/x} -> {@code item/x}; otro namespace no vale en este pack. */
    private static String path(String id) {
        assertTrue(id.startsWith(NS + ":"), "referencia fuera del namespace: " + id);
        return id.substring(NS.length() + 1);
    }

    private static JsonObject read(Path p) throws IOException {
        return JsonParser.parseString(Files.readString(p)).getAsJsonObject();
    }

    static YamlConfiguration yaml(String resource) {
        return YamlConfiguration.loadConfiguration(new InputStreamReader(
                ResourcePackTest.class.getResourceAsStream(resource), StandardCharsets.UTF_8));
    }
}
