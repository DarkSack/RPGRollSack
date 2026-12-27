package com.sack.rpgroll.utilities.transport;

import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockFile;
import com.sack.rpgroll.utilities.materials.MaterialItems;
import com.sack.rpgroll.utilities.materials.MaterialsConfig;
import com.sack.rpgroll.utilities.recipe.RecipesConfig;
import com.sack.rpgroll.utilities.recipe.RecipesConfig.Source;
import com.sack.rpgroll.utilities.recipe.UtilRecipe;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** Lo que trae el jar, leído del disco con las reglas de la base. */
class TransportYmlTest {
    private static final Path RES = Path.of("src/main/resources");
    private static final Path BASE = Path.of("../utilities/src/main/resources");
    /** id → tipo, nivel y objetos por pasada. */
    private static final Map<String, String> BLOCKS = new java.util.HashMap<>(Map.of("conduit_fluid", "conduit 2 null",
            "conduit_xp", "conduit 2 null", "conduit_universal", "conduit 3 null", "valve", "valve 2 null", "pipe_item", "pipe 1 null", "extractor", "extractor 1 16",
            "inserter", "inserter 1 null", "transfer_node", "transfer_node 2 64", "transport_switch", "switch 1 null"));

    static {
        BLOCKS.putAll(Map.of("network_bridge", "bridge 2 null", "signal_cable", "signal 2 null", "wireless_transmitter", "link 4 null",
                "wireless_receiver", "link 4 null", "dimensional_connector", "link 5 null", "indexer", "indexer 4 null"));
    }

    private static YamlConfiguration yaml(Path p) {
        File f = p.toFile();
        assertTrue(f.isFile(), p.toString());
        return YamlConfiguration.loadConfiguration(f);
    }

    static List<String> ids() {
        try (Stream<Path> s = Files.list(RES.resolve("blocks"))) {
            return s.map(p -> p.getFileName().toString().replace(".yml", "")).sorted().toList();
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    static BlockDef def(String id) {
        BlockFile.Result r = BlockFile.parse(id, yaml(RES.resolve("blocks/" + id + ".yml")), t -> 1_000_000L);
        assertNull(r.reason(), id);
        assertEquals(List.of(), r.unknownMaterials(), id);
        return r.def();
    }

    @Test void everyBlockLoads() {
        assertEquals(BLOCKS.keySet().stream().sorted().toList(), ids());
        BLOCKS.forEach((id, is) -> {
            BlockDef d = def(id);
            assertTrue(d.enabled());
            assertEquals(is, d.type() + " " + d.tier() + " " + d.numbers().get("rate"), id);
            for (String l : List.of("es", "en", "pt_BR")) assertFalse(d.names().getOrDefault(l, "").isBlank(), id + " " + l);
        });
    }

    /** Todo se hace en una mesa de su nivel, con materiales de la base y del juego. */
    @Test void everythingIsCraftedWithTheBaseAlone() {
        MaterialItems materials = new MaterialItems(null, MaterialsConfig.load(yaml(BASE.resolve("materials.yml")), m -> true, id -> false));
        List<Source> sources = new ArrayList<>(List.of(new Source("recipes.yml", yaml(BASE.resolve("recipes.yml")))));
        sources.add(new Source("transport", yaml(RES.resolve("recipes.yml"))));
        for (String id : ids()) sources.add(new Source(id, BlockFile.recipeSection(def(id), 1, 1)));
        RecipesConfig c = RecipesConfig.load(sources, materials::has, k -> true, Set.of(), t -> 1_000_000L, m -> Material.getMaterial(m.name()) != null,
                m -> Optional.empty(), Map.of(), List.of());
        assertEquals(List.of(), c.problems());
        for (String id : ids()) {
            UtilRecipe r = c.recipes().stream().filter(x -> x.id().equals(id)).findFirst().orElseThrow();
            assertEquals(Math.min(def(id).tier(), 4), r.tier(), id); // no hay mesa T5
            assertEquals(id, r.output().key());
        }
        assertTrue(c.recipes().stream().anyMatch(r -> r.id().equals("filter_advanced") && r.tier() == 2));
    }

    @Test void whatEachLinkDoes() {
        assertEquals(List.of("send world", "receive world", "both dimensional"), java.util.stream.Stream.of("wireless_transmitter", "wireless_receiver",
                "dimensional_connector").map(id -> def(id).yaml().get("role") + " " + def(id).yaml().get("reach")).toList());
        for (String id : List.of("wireless_transmitter", "wireless_receiver")) {
            assertTrue(yaml(RES.resolve("blocks/" + id + ".yml")).contains("craft.ingredients.circuit_quantum"), id);
        }
        assertTrue(yaml(RES.resolve("blocks/dimensional_connector.yml")).getInt("craft.ingredients.component_dimensional") >= 2);
        assertEquals(4, yaml(RES.resolve("blocks/signal_cable.yml")).getInt("craft.amount"));
        for (String id : ids()) {                           // ninguna gasta un dispositivo
            for (String in : yaml(RES.resolve("blocks/" + id + ".yml")).getConfigurationSection("craft.ingredients").getKeys(false)) {
                assertFalse(ids().contains(in) || Files.exists(BASE.resolve("blocks/" + in + ".yml")), id + " " + in);
            }
        }
    }

    @Test void whatEachConduitCarries() {
        assertEquals(List.of("fluid"), def("conduit_fluid").yaml().getList("carries"));
        assertEquals(List.of("experience"), def("conduit_xp").yaml().getList("carries"));
        assertEquals(List.of("item", "fluid", "experience", "energy"), def("conduit_universal").yaml().getList("carries"));
    }

    /** Cuatro universales piden todo lo de cuatro tuberías, cuatro de cada conducto y cuatro cables T3, y algo más. */
    @Test void theUniversalCostsMoreThanItsParts() {
        Map<String, Double> parts = new java.util.HashMap<>();
        for (String id : List.of("pipe_item", "conduit_fluid", "conduit_xp")) craft(yaml(RES.resolve("blocks/" + id + ".yml"))).forEach((k, n) -> parts.merge(k, n, Double::sum));
        craft(yaml(BASE.resolve("blocks/energy_cable_t3.yml"))).forEach((k, n) -> parts.merge(k, n, Double::sum));
        Map<String, Double> whole = craft(yaml(RES.resolve("blocks/conduit_universal.yml")));
        parts.forEach((k, n) -> assertTrue(whole.getOrDefault(k, 0.0) >= n, k + " " + n));
        assertNotEquals(parts, whole);
    }

    /** Lo que piden cuatro; seis cristales dan dieciséis paneles. */
    private static Map<String, Double> craft(YamlConfiguration y) {
        assertEquals(4, y.getInt("craft.amount"));
        Map<String, Double> out = new java.util.HashMap<>();
        for (String k : y.getConfigurationSection("craft.ingredients").getKeys(false)) {
            double n = y.getInt("craft.ingredients." + k);
            out.merge(k.equals("GLASS_PANE") ? "GLASS" : k, k.equals("GLASS_PANE") ? n * 6 / 16 : n, Double::sum);
        }
        return out;
    }

    @Test void itNeedsTheBaseThatMovesItems() {
        for (String ok : List.of("1.1.0", "1.1.0-SNAPSHOT", "1.10.0", "2.0.0")) assertTrue(TransportPlugin.enough(ok), ok);
        for (String no : List.of("1.0.0", "0.9.0", "1", "", "x.y")) assertFalse(TransportPlugin.enough(no), no);
        assertTrue(TransportPlugin.enough(yaml(BASE.resolve("plugin.yml")).getString("version")));
    }

    @Test void pluginYmlDependsOnTheBase() throws IOException {
        YamlConfiguration y = yaml(RES.resolve("plugin.yml"));
        assertEquals("RPGRoll-Utilities-Transport", y.getString("name"));
        assertEquals(TransportPlugin.class.getName(), y.getString("main"));
        assertEquals(List.of("RPGRoll-Lib", "RPGRoll-Utilities"), y.getStringList("depend"));
        assertEquals(List.of("SackResourcePack"), y.getStringList("softdepend"));
        assertEquals("26.1.1", y.getString("api-version"));
        String license = Files.readString(RES.resolve("license/license.yml"));
        assertTrue(license.contains("RPGRoll-Utilities-Transport.") && license.contains("key: '%%__LICENSE__%%'"));
        for (String l : List.of("es", "en", "pt_BR")) assertEquals(Set.of("device"), yaml(RES.resolve("lang/" + l + ".yml")).getKeys(false));
    }

    /** Lo que no está en la API puede cambiar sin avisar a las expansiones. */
    @Test void onlyTheApiOfTheBaseIsUsed() throws IOException {
        try (var files = Files.walk(Path.of("src/main/java"))) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                Files.readAllLines(p).stream().filter(l -> l.startsWith("import com.sack.rpgroll.utilities."))
                        .forEach(l -> assertTrue(l.startsWith("import com.sack.rpgroll.utilities.api."), p + ": " + l));
            }
        }
    }
}
