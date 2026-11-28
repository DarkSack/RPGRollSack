package com.sack.rpgroll.utilities;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PluginYmlTest {

    YamlConfiguration yml = YamlConfiguration.loadConfiguration(
            new InputStreamReader(getClass().getResourceAsStream("/plugin.yml"), StandardCharsets.UTF_8));

    @Test
    void dependsOnlyOnTheLib() {
        assertEquals(List.of("RPGRoll-Lib"), yml.getStringList("depend"));
        assertFalse(yml.getStringList("softdepend").contains("RPGRoll"));
    }

    @Test
    void apiVersionMatchesTheRestOfRPGRoll() {
        assertEquals("26.1.1", yml.getString("api-version"));
    }

    @Test
    void declaresTheMariaDbDriver() {
        assertEquals(List.of("org.mariadb.jdbc:mariadb-java-client:3.5.11"), yml.getStringList("libraries"));
    }

    @Test
    void everyPermissionOfTheSpecExists() {
        for (String p : List.of("use", "admin", "bypass", "machine.place", "machine.break", "machine.use",
                "tier.1", "tier.2", "tier.3", "tier.4", "tier.5")) {
            assertNotNull(yml.get("permissions.rpgutilities." + p), p);
        }
    }

    @Test
    void licenseYmlIsBundled() {
        assertNotNull(getClass().getResourceAsStream("/license/license.yml"));
    }
}
