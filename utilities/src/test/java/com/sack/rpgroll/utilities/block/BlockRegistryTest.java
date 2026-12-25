package com.sack.rpgroll.utilities.block;

import com.sack.rpgroll.utilities.recipe.RecipesConfig.Problem;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BlockRegistryTest {
    private static final String OK = "type: machine\ntier: 2\nslots: {inputs: 3}\nticks: 100\nenergy: 2000\n";

    @TempDir Path dir;
    @TempDir Path jars;
    private final Logger log = Logger.getAnonymousLogger();
    private final BlockRegistry registry = new BlockRegistry(log, tier -> 100_000L);
    private final Plugin machines = plugin("Machines");
    private JarResources art;
    private JarResources empty;

    private static Plugin plugin(String name) {
        Plugin p = mock(Plugin.class);
        when(p.getName()).thenReturn(name);
        return p;
    }

    @BeforeEach void setUp() throws IOException {
        art = new JarResources(JarResourcesTest.jar(jars, Map.of(
                "resourcepack/assets/rpgroll_utilities/items/crusher.json", "{}",
                "resourcepack/assets/rpgroll_utilities/items/crusher_on.json", "{}",
                "resourcepack/assets/rpgroll_utilities/font/menus/machine_crusher.json", "{}")));
        empty = new JarResources(JarResourcesTest.jar(jars, Map.of("plugin.yml", "x")));
    }

    private File folder(String name) {
        return dir.resolve(name).toFile();
    }

    private void write(String plugin, String path, String text) throws IOException {
        Path p = folder(plugin).toPath().resolve(path);
        Files.createDirectories(p.getParent());
        Files.writeString(p, text, StandardCharsets.UTF_8);
    }

    private static List<String> ids(List<BlockDef> defs) {
        return defs.stream().map(BlockDef::id).toList();
    }

    private ConfigurationSection read(String id) throws Exception {
        return registry.recipes(id).read();
    }

    @Test void registerReturnsOnlyValidEnabled() throws IOException {
        write("m", "crusher.yml", OK);
        write("m", "off.yml", OK + "enabled: false\n");
        write("m", "broken.yml", "type: machine\n  tier: [\n");
        write("m", "bad.yml", "type: machine\n");
        assertEquals(List.of("crusher"), ids(registry.register(machines, folder("m"), empty, null)));
        assertEquals(Set.of(new Problem("Machines/blocks/broken.yml", "broken", "yaml"),
                new Problem("Machines/blocks/bad.yml", "bad", "tier")), Set.copyOf(registry.problems()));
    }

    @Test void brokenAtStartIsNotRegistered() throws Exception {
        write("m", "crusher.yml", "type: machine\n  tier: [\n");
        assertEquals(List.of(), registry.register(machines, folder("m"), empty, null));
        assertTrue(registry.look("crusher").isEmpty());
        assertThrows(InvalidConfigurationException.class, () -> read("crusher"));
    }

    @Test void sameIdInTwoPluginsIsDuplicate() throws IOException {
        write("a", "crusher.yml", OK);
        write("b", "crusher.yml", OK);
        write("b", "press.yml", OK);
        registry.register(machines, folder("a"), empty, null);
        assertEquals(List.of("press"), ids(registry.register(plugin("Otro"), folder("b"), empty, null)));
        assertTrue(registry.problems().contains(new Problem("Otro/blocks/crusher.yml", "crusher", "duplicate")));
    }

    @Test void lookFallsBackToGeneric() throws IOException {
        write("m", "mixer.yml", OK);
        write("m", "crusher.yml", OK);
        write("m", "own.yml", OK + "model: 'pack:own'\nmodel_on: 'pack:own_lit'\nmenu: machine_crusher\n");
        registry.register(machines, folder("m"), art, null);
        assertEquals(new BlockLook("rpgroll_utilities:machine_generic", "rpgroll_utilities:machine_generic_on",
                "machine_generic"), registry.look("mixer").orElseThrow());
        assertEquals(new BlockLook("rpgroll_utilities:crusher", "rpgroll_utilities:crusher_on", "machine_crusher"),
                registry.look("crusher").orElseThrow());
        assertEquals(new BlockLook("pack:own", "pack:own_lit", "machine_crusher"), registry.look("own").orElseThrow());
    }

    @Test void reloadAppliesNameModelAndRecipes() throws Exception {
        write("m", "crusher.yml", OK + "name: {es: Trituradora}\nrecipes:\n  a: {ingredients: {STONE: 1}, amount: 1}\n");
        registry.register(machines, folder("m"), art, null);
        var texts = registry.texts();
        texts.reload("es");
        assertEquals("Trituradora", texts.raw("device.crusher.name"));
        write("m", "crusher.yml", OK + "name: {es: Molino}\nmodel: 'pack:molino'\n"
                + "recipes:\n  a: {ingredients: {STONE: 1}, amount: 3}\n");
        BlockRegistry.Reload r = registry.reload();
        assertEquals(List.of(), r.restartPending());
        assertEquals(Set.of("crusher"), r.lookChanged());
        assertEquals("Molino", texts.raw("device.crusher.name"));
        assertEquals("pack:molino", registry.look("crusher").orElseThrow().model());
        assertEquals(3, read("crusher").getInt("machines.crusher.recipes.a.amount"));
        // Sin cambios de aspecto, no hay que redibujar nada
        assertEquals(Set.of(), registry.reload().lookChanged());
    }

    @Test void restartOnlyChangesAreReportedNotApplied() throws IOException {
        write("m", "crusher.yml", OK);
        write("m", "press.yml", OK);
        write("m", "gone.yml", OK);
        registry.register(machines, folder("m"), empty, null);
        write("m", "crusher.yml", OK.replace("tier: 2", "tier: 3"));
        write("m", "press.yml", OK + "enabled: false\n");
        write("m", "new.yml", OK);
        write("m", "sleeping.yml", OK + "enabled: false\n"); // nuevo pero apagado: no hace falta reiniciar
        Files.delete(folder("m").toPath().resolve("gone.yml"));
        assertEquals(List.of("crusher", "gone", "new", "press"), registry.reload().restartPending());
        assertTrue(registry.look("new").isEmpty());
        assertTrue(registry.look("press").isPresent());
        assertTrue(registry.look("gone").isPresent());
    }

    @Test void brokenFileOnReloadKeepsLastGood() throws Exception {
        write("m", "crusher.yml", OK + "name: {es: Trituradora}\nmodel: 'pack:a'\n");
        write("m", "press.yml", OK + "name: {es: Prensa}\n");
        registry.register(machines, folder("m"), empty, null);
        var texts = registry.texts();
        texts.reload("es");
        ConfigurationSection before = read("crusher");
        write("m", "crusher.yml", "type: machine\n  tier: [\n");
        write("m", "press.yml", OK + "name: {es: Prensa grande}\n");
        assertEquals(List.of(), registry.reload().restartPending());
        assertEquals("Trituradora", texts.raw("device.crusher.name"));
        assertEquals("pack:a", registry.look("crusher").orElseThrow().model());
        assertThrows(InvalidConfigurationException.class, () -> read("crusher")); // RecipeLoader conserva la suya
        assertEquals("Prensa grande", texts.raw("device.press.name"));
        assertTrue(registry.problems().contains(new Problem("Machines/blocks/crusher.yml", "crusher", "yaml")));
        assertNotNull(before);
        // Arreglado, vuelve a leerse
        write("m", "crusher.yml", OK + "name: {es: Trituradora 2}\n");
        registry.reload();
        assertEquals("Trituradora 2", texts.raw("device.crusher.name"));
        assertNotNull(read("crusher"));
    }

    @Test void namesFallBackPerLocale() throws IOException {
        write("m", "crusher.yml", OK + "name: {es: Trituradora}\n");
        registry.register(machines, folder("m"), empty, null);
        var texts = registry.texts();
        texts.reload("en");
        assertEquals("device.crusher.name", texts.raw("device.crusher.name"));
        assertEquals("other.key", texts.raw("other.key"));
    }

    /** /rpgu reload enseña problems() en vez de volver a leer con check(): tienen que decir lo mismo. */
    @Test void problemsAfterReloadAreWhatCheckSays() throws IOException {
        write("m", "crusher.yml", OK);
        write("m", "press.yml", OK);
        registry.register(machines, folder("m"), empty, null);
        write("m", "crusher.yml", "type: machine\n  tier: [\n");
        write("m", "press.yml", "type: machine\n");
        write("m", "sub/crusher.yml", OK);
        registry.reload();
        assertFalse(registry.problems().isEmpty());
        assertEquals(registry.check(), registry.problems());
    }

    @Test void checkDoesNotApply() throws IOException {
        write("m", "crusher.yml", OK + "name: {es: A}\n");
        registry.register(machines, folder("m"), empty, null);
        var texts = registry.texts();
        texts.reload("es");
        write("m", "crusher.yml", OK + "tier: 9\n");
        assertEquals(List.of(new Problem("Machines/blocks/crusher.yml", "crusher", "tier")), registry.check());
        assertEquals(List.of(), registry.problems());
        assertEquals("A", texts.raw("device.crusher.name"));
    }

    @Test void multipliersComeFromConfig() throws Exception {
        write("m", "crusher.yml", OK);
        var config = new org.bukkit.configuration.file.YamlConfiguration();
        config.set("energy-multiplier", 2.0);
        config.set("time-multiplier", 0);
        registry.register(machines, folder("m"), empty, config);
        assertEquals(4000, read("crusher").getInt("machines.crusher.energy"));
        assertEquals(100, read("crusher").getInt("machines.crusher.ticks")); // 0 no vale: 1.0
    }

    @Test void removeForgetsTheOwner() throws IOException {
        write("m", "crusher.yml", OK);
        registry.register(machines, folder("m"), empty, null);
        registry.remove(machines);
        assertTrue(registry.look("crusher").isEmpty());
        write("b", "crusher.yml", OK);
        assertEquals(List.of("crusher"), ids(registry.register(plugin("Otro"), folder("b"), empty, null)));
    }

    @Test void defaultsAreCopiedOnRegister() throws IOException {
        JarResources jar = new JarResources(JarResourcesTest.jar(jars, Map.of("blocks/crusher.yml", OK)));
        assertEquals(List.of("crusher"), ids(registry.register(machines, folder("m"), jar, null)));
        assertTrue(Files.exists(folder("m").toPath().resolve(".copied")));
    }

    @Test void genericLookByType() throws IOException {
        write("m", "plain.yml", OK);
        write("m", "wet.yml", OK + "fluids: [{role: input, capacity: 1000}]\n");
        write("m", "my_tank.yml", "type: tank\ntier: 1\ncapacity: 1000\n");
        write("m", "my_pump.yml", "type: pump\ntier: 2\n");
        registry.register(machines, folder("m"), empty, null);
        assertEquals(new BlockLook("rpgroll_utilities:machine_generic", "rpgroll_utilities:machine_generic_on",
                "machine_generic"), registry.look("plain").orElseThrow());
        assertEquals(new BlockLook("rpgroll_utilities:machine_generic", "rpgroll_utilities:machine_generic_on",
                "machine_generic_fluid"), registry.look("wet").orElseThrow());
        assertEquals(new BlockLook("rpgroll_utilities:tank_generic", "rpgroll_utilities:tank_generic_on", "tank_generic"),
                registry.look("my_tank").orElseThrow());
        assertEquals(new BlockLook("rpgroll_utilities:pump_generic", "rpgroll_utilities:pump_generic_on", "pump_generic"),
                registry.look("my_pump").orElseThrow());
    }

    /** Una copia sin model se ve como el bloque de serie de su tipo; el menú solo cuenta en combustión y mesas. */
    @Test void copiedCableLooksLikeItsTier() throws IOException {
        write("m", "cable_super.yml", "type: cable\ntier: 3\ntransfer: 8000\n");
        write("m", "gen_big.yml", "type: generator_fuel\ntier: 2\nre-per-tick: 40\nfuels: {COAL: 800}\n");
        write("m", "burner.yml", "type: generator_combustion\ntier: 2\nre-per-tick: 100\nmb-per-tick: 1\n");
        write("m", "big_cell.yml", "type: battery\ntier: 2\n");
        write("m", "station_industrial.yml", "type: table\ntier: 2\n");
        registry.register(machines, folder("m"), empty, null);
        assertEquals("rpgroll_utilities:energy_cable_t3", registry.look("cable_super").orElseThrow().model());
        assertEquals(new BlockLook("rpgroll_utilities:gen_coal", "rpgroll_utilities:gen_coal_on", "machine_gen_coal"),
                registry.look("gen_big").orElseThrow());
        assertEquals(new BlockLook("rpgroll_utilities:gen_combustion", "rpgroll_utilities:gen_combustion_on", "fluid_device"),
                registry.look("burner").orElseThrow());
        assertEquals("rpgroll_utilities:battery_bank", registry.look("big_cell").orElseThrow().model());
        assertEquals(new BlockLook("rpgroll_utilities:station_industrial", "rpgroll_utilities:station_industrial_on", "table"),
                registry.look("station_industrial").orElseThrow());
    }

    /** Una mesa que falta (y ya se entregó), está rota o apagada se lee del jar, con el problema required. */
    @Test void missingTableComesFromTheJar() throws Exception {
        String stock = Files.readString(Path.of("src/main/resources/blocks/station_industrial.yml")).replace("\r\n", "\n");
        assertTrue(stock.contains("enabled: true\n"));
        JarResources jar = new JarResources(JarResourcesTest.jar(jars, Map.of("blocks/station_industrial.yml", stock)));
        Problem required = new Problem("RPGRoll-Utilities/blocks/station_industrial.yml", "station_industrial", "required");
        Map<String, String> cases = new java.util.LinkedHashMap<>();
        cases.put("falta", null);
        cases.put("roto", "type: table\n  tier: [\n");
        cases.put("apagado", stock.replace("enabled: true\n", "enabled: false\n"));
        cases.put("otro tipo", Files.readString(Path.of("src/main/resources/blocks/energy_cable_t2.yml"))); // un cable válido
        for (var c : cases.entrySet()) {
            BlockRegistry r = new BlockRegistry(log, tier -> 100_000L);
            write(c.getKey(), ".copied", "station_industrial\n");
            if (c.getValue() != null) write(c.getKey(), "station_industrial.yml", c.getValue());
            List<BlockDef> defs = r.register(plugin("RPGRoll-Utilities"), folder(c.getKey()), jar, null,
                    Set.of("station_industrial"));
            assertEquals(List.of("station_industrial"), ids(defs), c.getKey());
            assertEquals(2, defs.get(0).tier(), c.getKey());
            assertTrue(r.problems().contains(required), c.getKey() + ": " + r.problems());
            assertTrue(r.check().contains(required), c.getKey());
            assertTrue(r.recipes("station_industrial").read().isConfigurationSection("recipes.station_industrial"), c.getKey());
            assertEquals(List.of(), r.reload().restartPending(), c.getKey());
            assertTrue(r.problems().contains(required), c.getKey());
        }
    }

    /**
     * Una cifra borrada de un generador de serie vale la del jar; una copia sin ella se omite (no tiene de dónde sacarla).
     * Un combustible que no existe se salta con aviso en el log.
     */
    @Test void stockGeneratorKeepsWorkingWithAMissingNumberOrFuel() throws Exception {
        String coal = Files.readString(Path.of("src/main/resources/blocks/gen_coal.yml")).replace("\r\n", "\n");
        assertTrue(coal.contains("re-per-tick: 20\n"));
        JarResources jar = new JarResources(JarResourcesTest.jar(jars, Map.of("blocks/gen_coal.yml", coal)));
        String edited = coal.replace("re-per-tick: 20\n", "").replace("COAL_BLOCK: 16000", "COAL_BLOCK: 16000\n  OLD_FUEL: 50");
        assertTrue(edited.contains("OLD_FUEL"));
        write("u", "gen_coal.yml", edited);
        write("u", "gen_coal_mk2.yml", edited);
        List<String> warnings = new ArrayList<>();
        Logger l = Logger.getAnonymousLogger();
        l.setUseParentHandlers(false);
        l.addHandler(new java.util.logging.Handler() {
            @Override public void publish(java.util.logging.LogRecord r) { warnings.add(r.getMessage()); }
            @Override public void flush() { }
            @Override public void close() { }
        });
        BlockRegistry r = new BlockRegistry(l, tier -> 100_000L);
        List<BlockDef> defs = r.register(plugin("RPGRoll-Utilities"), folder("u"), jar, null);
        assertEquals(List.of("gen_coal"), ids(defs));
        assertEquals(20L, defs.get(0).numbers().get("re-per-tick"));
        assertFalse(defs.get(0).fuels().containsKey("OLD_FUEL"));
        assertEquals(List.of(new Problem("RPGRoll-Utilities/blocks/gen_coal_mk2.yml", "gen_coal_mk2", "re-per-tick")), r.problems());
        assertTrue(warnings.contains("RPGRoll-Utilities/blocks/gen_coal.yml: el material 'OLD_FUEL' no existe en esta "
                + "versión de Minecraft; se ignora."), warnings.toString());
    }

    /** Un id que no es obligatorio y falta sigue sin registrarse: el respaldo es solo para las mesas. */
    @Test void onlyRequiredIdsComeFromTheJar() throws Exception {
        JarResources jar = new JarResources(JarResourcesTest.jar(jars, Map.of("blocks/crusher.yml", OK)));
        write("m", ".copied", "crusher\n");
        assertEquals(List.of(), registry.register(machines, folder("m"), jar, null));
        assertEquals(List.of(), registry.problems());
    }

    /** Los cuatro de la base, tal como van en el jar. */
    @Test void baseBlocksRegister() throws IOException {
        Map<String, String> files = new java.util.HashMap<>();
        for (String id : List.of("tank_basic", "tank_industrial", "tank_advanced", "pump")) {
            files.put("blocks/" + id + ".yml", Files.readString(Path.of("src/main/resources/blocks", id + ".yml")));
        }
        List<BlockDef> defs = registry.register(plugin("RPGRoll-Utilities"), folder("u"), new JarResources(JarResourcesTest.jar(jars, files)), null);
        assertEquals(List.of(), registry.problems());
        assertEquals(List.of("pump", "tank_advanced", "tank_basic", "tank_industrial"), ids(defs));
        assertEquals(List.of("pump", "tank", "tank", "tank"), defs.stream().map(BlockDef::type).toList());
        assertEquals(List.of(2, 3, 1, 2), defs.stream().map(BlockDef::tier).toList());
        assertEquals(List.of(8_000L, 256_000L, 16_000L, 64_000L), defs.stream().map(d -> d.tanks().get(0).capacity()).toList());
        defs.forEach(d -> assertEquals(Set.of("es", "en", "pt_BR"), d.names().keySet(), d.id()));
        defs.forEach(d -> assertTrue(d.yaml().isConfigurationSection("craft"), d.id()));
    }

    /** Una batería, un cable o una mesa de nivel 4 o 5 sin model se ven como los de serie de su nivel. */
    @Test void genericLookOfTiers4And5() throws IOException {
        write("m", "bat4.yml", "type: battery\ntier: 4\n");
        write("m", "bat5.yml", "type: battery\ntier: 5\n");
        write("m", "cab4.yml", "type: cable\ntier: 4\n");
        write("m", "cab5.yml", "type: cable\ntier: 5\n");
        write("m", "station_quantum.yml", "type: table\ntier: 4\n");
        registry.register(machines, folder("m"), empty, null);
        assertEquals("rpgroll_utilities:accumulator_quantum", registry.look("bat4").orElseThrow().model());
        assertEquals("rpgroll_utilities:accumulator_stabilized", registry.look("bat5").orElseThrow().model());
        assertEquals("rpgroll_utilities:energy_cable_t4", registry.look("cab4").orElseThrow().model());
        assertEquals("rpgroll_utilities:energy_cable_t5", registry.look("cab5").orElseThrow().model());
        assertEquals(new BlockLook("rpgroll_utilities:station_quantum", "rpgroll_utilities:station_quantum_on", "table"),
                registry.look("station_quantum").orElseThrow());
    }

    /**
     * La mesa cuántica es obligatoria como las otras tres. En un servidor de antes de la 4C no está en .copied: se copia
     * del jar como cualquier archivo nuevo. Si ya se entregó y falta, está rota o apagada, se usa la del jar con aviso.
     */
    @Test void missingQuantumTableComesFromTheJar() throws Exception {
        assertEquals(4, BlockFile.TABLES.get("station_quantum"));
        String stock = Files.readString(Path.of("src/main/resources/blocks/station_quantum.yml")).replace("\r\n", "\n");
        assertTrue(stock.contains("enabled: true\n"));
        JarResources jar = new JarResources(JarResourcesTest.jar(jars, Map.of("blocks/station_quantum.yml", stock)));
        Problem required = new Problem("RPGRoll-Utilities/blocks/station_quantum.yml", "station_quantum", "required");

        write("viejo", ".copied", "station_industrial\n");
        BlockRegistry old = new BlockRegistry(log, tier -> 100_000L);
        assertEquals(List.of("station_quantum"), ids(old.register(plugin("RPGRoll-Utilities"), folder("viejo"), jar, null,
                Set.of("station_quantum"))));
        assertTrue(folder("viejo").toPath().resolve("station_quantum.yml").toFile().isFile());
        assertFalse(old.problems().contains(required), old.problems().toString());

        for (String c : List.of("falta", "apagado")) {
            BlockRegistry r = new BlockRegistry(log, tier -> 100_000L);
            write(c, ".copied", "station_quantum\n");
            if (c.equals("apagado")) write(c, "station_quantum.yml", stock.replace("enabled: true\n", "enabled: false\n"));
            List<BlockDef> defs = r.register(plugin("RPGRoll-Utilities"), folder(c), jar, null, Set.of("station_quantum"));
            assertEquals(List.of("station_quantum"), ids(defs), c);
            assertEquals(4, defs.get(0).tier(), c);
            assertTrue(r.problems().contains(required), c + ": " + r.problems());
        }
    }

    /** Con el rival instalado es como enabled: false, y no pide reinicio ni es un problema. */
    @Test void disableWithTurnsItOff() throws IOException {
        write("m", "crusher.yml", OK + "disable-with: [Rival]\n");
        write("m", "other.yml", OK + "disable-with: [Ausente]\n");
        BlockRegistry r = new BlockRegistry(log, tier -> 100_000L, "Rival"::equals);
        assertEquals(List.of("other"), ids(r.register(machines, folder("m"), empty, null)));
        assertEquals(List.of(), r.problems());
        assertEquals(List.of(), r.reload().restartPending());
        write("m", "crusher.yml", OK);
        assertEquals(List.of("crusher"), r.reload().restartPending());
    }

    /** Sin arte del conjunto, whole es null: se siguen viendo las piezas y el controlador. */
    @Test void multiblockLooks() throws IOException {
        String big = "type: multiblock\ntier: 3\noperations: 2\npattern: [[\"C#\"]]\npieces: {\"#\": frame_x}\nslots: {inputs: 1}\n";
        write("m", "plain.yml", big);
        write("m", "crusher.yml", big);
        write("m", "tower.yml", big);
        write("m", "own.yml", big + "model_whole: 'pack:big'\n");
        write("m", "frame_x.yml", "type: frame\ntier: 3\n");
        write("m", "frame_y.yml", "type: frame\ntier: 4\n");
        String items = "resourcepack/assets/rpgroll_utilities/items/";
        JarResources jar = new JarResources(JarResourcesTest.jar(jars, Map.of(items + "crusher.json", "{}", items + "crusher_on.json", "{}",
                items + "tower.json", "{}", items + "tower_whole.json", "{}", items + "tower_on.json", "{}")));
        registry.register(machines, folder("m"), jar, null);
        assertEquals(new BlockLook("rpgroll_utilities:machine_generic", "rpgroll_utilities:machine_generic_on", "machine_generic"),
                registry.look("plain").orElseThrow());
        assertNull(registry.look("crusher").orElseThrow().whole());
        assertEquals(new BlockLook("rpgroll_utilities:tower", "rpgroll_utilities:tower_on", "machine_generic", "rpgroll_utilities:tower_whole"),
                registry.look("tower").orElseThrow());
        assertEquals(new BlockLook("rpgroll_utilities:machine_generic", "pack:big", "machine_generic", "pack:big"),
                registry.look("own").orElseThrow());
        assertEquals("rpgroll_utilities:frame_industrial", registry.look("frame_x").orElseThrow().model());
        assertEquals("rpgroll_utilities:frame_quantum", registry.look("frame_y").orElseThrow().model());
    }
}
