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
}
