package com.sack.rpgroll.cooking;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PluginFileTest {

    private final YamlConfiguration plugin =
            YamlConfiguration.loadConfiguration(new File("src/main/resources/plugin.yml"));

    @Test
    void dependsOnlyOnLib() {
        assertEquals(List.of("RPGRoll-Lib"), plugin.getStringList("depend"));
    }

    @Test
    void versionMatchesTheBuild() throws Exception {
        assertEquals("0.3.0", plugin.getString("version"));
        assertTrue(Files.readString(Path.of("build.gradle.kts")).contains("version = \"0.3.0\""));
    }
}
