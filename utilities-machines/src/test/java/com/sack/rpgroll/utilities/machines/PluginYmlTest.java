package com.sack.rpgroll.utilities.machines;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PluginYmlTest {
    private final YamlConfiguration yml = YamlConfiguration.loadConfiguration(new InputStreamReader(
            MachinesPlugin.class.getResourceAsStream("/plugin.yml"), StandardCharsets.UTF_8));

    @Test void pluginYmlDependsOnTheBase() {
        assertEquals("RPGRoll-Utilities-Machines", yml.getString("name"));
        assertEquals(MachinesPlugin.class.getName(), yml.getString("main"));
        assertEquals(List.of("RPGRoll-Lib", "RPGRoll-Utilities"), yml.getStringList("depend"));
        assertEquals(List.of("SackResourcePack", "RPGRoll-Utilities-Transport"), yml.getStringList("softdepend"));
        assertEquals("26.1.1", yml.getString("api-version"));
        assertNull(yml.get("commands"));
        assertNull(yml.get("permissions"));
    }

    @Test void licenseYmlIsBundledWithItsName() throws IOException {
        String license = Files.readString(Path.of("src/main/resources/license/license.yml"));
        assertTrue(license.contains("RPGRoll-Utilities-Machines."));
        assertTrue(license.contains("key: '%%__LICENSE__%%'"));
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
