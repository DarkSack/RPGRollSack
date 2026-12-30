package com.sack.rpgroll.utilities.storage;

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
class StorageYmlTest {
    private static final Path RES = Path.of("src/main/resources");
    private static final Path BASE = Path.of("../utilities/src/main/resources");
    /** id → tipo, nivel y sus números. */
    private static final Map<String, String> BLOCKS = Map.ofEntries(
            Map.entry("crafting_processor", "crafting_processor 4 {}"),
            Map.entry("disk_drive", "drive 2 {energy=8, energy-per-disk=2}"),
            Map.entry("terminal_storage", "terminal 3 {range=64}"),
            Map.entry("terminal_wireless", "wireless 3 {}"),
            Map.entry("storage_monitor", "monitor 2 {}"),
            Map.entry("range_transmitter", "range 3 {range=64}"),
            Map.entry("disk_1k", "disk 2 {bytes=1024}"),
            Map.entry("disk_4k", "disk 2 {bytes=4096}"),
            Map.entry("disk_16k", "disk 3 {bytes=16384}"),
            Map.entry("disk_64k", "disk 3 {bytes=65536}"),
            Map.entry("disk_256k", "disk 4 {bytes=262144}"),
            Map.entry("disk_1m", "disk 4 {bytes=1048576}"),
            Map.entry("disk_4m", "disk 5 {bytes=4194304}"),
            Map.entry("disk_16m", "disk 5 {bytes=16777216}"),
            Map.entry("drawer_single", "drawer 1 {bins=1, capacity=2048}"),
            Map.entry("barrel_mass", "drawer 3 {bins=1, capacity=65536}"),
            Map.entry("drawer_multi", "drawer 2 {bins=4, capacity=1024}"),
            Map.entry("drawer_compacting", "drawer 2 {bins=1, capacity=1024, compacting=1}"),
            Map.entry("drawer_controller", "drawer_controller 2 {}"),
            Map.entry("chest_iron", "chest 1 {slots=90}"),
            Map.entry("chest_gold", "chest 2 {slots=135}"),
            Map.entry("chest_diamond", "chest 3 {slots=180}"),
            Map.entry("chest_advanced", "chest 4 {slots=270}"),
            Map.entry("tank_xp", "tank 2 {}"),
            Map.entry("trash_item", "trash 1 {}"),
            Map.entry("trash_fluid", "trash 1 {rate=1000}"),
            Map.entry("trash_energy", "trash 1 {rate=10000}"));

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
            assertEquals(is, d.type() + " " + d.tier() + " " + new java.util.TreeMap<>(d.numbers()), id);
            for (String l : List.of("es", "en", "pt_BR")) assertFalse(d.names().getOrDefault(l, "").isBlank(), id + " " + l);
        });
    }

    /** Todo se hace en una mesa de su nivel, con materiales de la base y del juego. */
    @Test void everythingIsCraftedWithTheBaseAlone() {
        MaterialItems materials = new MaterialItems(null, MaterialsConfig.load(yaml(BASE.resolve("materials.yml")), m -> true, id -> false));
        List<Source> sources = new ArrayList<>(List.of(new Source("recipes.yml", yaml(BASE.resolve("recipes.yml")))));
        for (String id : ids()) sources.add(new Source(id, BlockFile.recipeSection(def(id), 1, 1)));
        RecipesConfig c = RecipesConfig.load(sources, id -> materials.has(id) || id.startsWith("disk_"), k -> true, Set.of(), t -> 1_000_000L, m -> Material.getMaterial(m.name()) != null,
                m -> Optional.empty(), Map.of(), List.of());
        assertEquals(List.of(), c.problems());
        for (String id : ids()) {
            UtilRecipe r = c.recipes().stream().filter(x -> x.id().equals(id)).findFirst().orElseThrow();
            assertEquals(Math.min(def(id).tier(), 4), r.tier(), id); // no hay mesa T5
            assertEquals(id, r.output().key());
        }
    }

    /** Una pared pide decenas. */
    @Test void aDrawerIsCheap() {
        assertEquals(2, yaml(RES.resolve("blocks/drawer_single.yml")).getInt("craft.amount"));
    }

    /** La 1.2.0 a la venta ya guarda, pero no sabe de pedidos. */
    @Test void itNeedsTheBaseThatTakesOrders() {
        assertTrue(StoragePlugin.enough(getClass().getClassLoader()));
        assertFalse(StoragePlugin.enough(ClassLoader.getPlatformClassLoader()));
    }

    @Test void pluginYmlDependsOnTheBase() throws IOException {
        YamlConfiguration y = yaml(RES.resolve("plugin.yml"));
        assertEquals("RPGRoll-Utilities-Storage", y.getString("name"));
        assertEquals(StoragePlugin.class.getName(), y.getString("main"));
        assertEquals(List.of("RPGRoll-Lib", "RPGRoll-Utilities"), y.getStringList("depend"));
        assertEquals(List.of("RPGRoll-Utilities-Transport", "SackResourcePack"), y.getStringList("softdepend"));
        assertEquals("26.1.1", y.getString("api-version"));
        String license = Files.readString(RES.resolve("license/license.yml"));
        assertTrue(license.contains("RPGRoll-Utilities-Storage.") && license.contains("key: '%%__LICENSE__%%'"));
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

    /** Un cajón lleno en la mesa se gastaría con lo que guarda. Un disco no: la mesa solo admite el que no tiene número. */
    @Test void noRecipeSpendsADevice() {
        for (String id : ids()) {
            for (String in : yaml(RES.resolve("blocks/" + id + ".yml")).getConfigurationSection("craft.ingredients").getKeys(false)) {
                assertFalse(ids().contains(in) && !def(in).type().equals("disk") || Files.exists(BASE.resolve("blocks/" + in + ".yml")), id + " " + in);
            }
        }
    }

    /** Cada disco sale de tres del anterior y guarda cuatro veces más. */
    @Test void aBiggerDiskIsAlwaysWorthIt() {
        String[] sizes = {"1k", "4k", "16k", "64k", "256k", "1m", "4m", "16m"};
        for (int i = 1; i < sizes.length; i++) {
            BlockDef d = def("disk_" + sizes[i]);
            assertEquals(4 * def("disk_" + sizes[i - 1]).numbers().get("bytes"), d.numbers().get("bytes"));
            assertEquals(3, yaml(RES.resolve("blocks/disk_" + sizes[i] + ".yml")).getInt("craft.ingredients.disk_" + sizes[i - 1]), sizes[i]);
        }
    }

    @Test void itAsksForWhatItNeedsAndNotForANumber() {
        assertTrue(StoragePlugin.drags(com.sack.rpgroll.gui.InventoryGUI.class));
        assertFalse(StoragePlugin.drags(Object.class));
    }
}
