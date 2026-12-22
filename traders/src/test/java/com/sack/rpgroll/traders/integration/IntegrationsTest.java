package com.sack.rpgroll.traders.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

class IntegrationsTest {

    final List<String> warnings = new ArrayList<>();

    Integrations of(String yaml, String... installed) throws InvalidConfigurationException {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString(yaml);
        return new Integrations(config, Set.of(installed)::contains, warnings::add);
    }

    @Test
    void aBridgeTurnedOffIsOffEvenWithItsPlugin() throws Exception {
        Integrations i = of("RPGRoll-Quests: false\nOraxen: true", "RPGRoll-Quests", "Oraxen");
        assertFalse(i.on("RPGRoll-Quests"));
        assertTrue(i.on("Oraxen"));
        assertEquals(List.of(), warnings);
    }

    @Test
    void withoutThePluginItIsOff() throws Exception {
        assertFalse(of("Oraxen: true").on("Oraxen"));
    }

    @Test
    void aMissingLineCounts() throws Exception {
        assertTrue(of("", "RPGRoll-Seasons").on("RPGRoll-Seasons"));
    }

    @Test
    void aValueThatIsNotTrueOrFalseWarnsAndCounts() throws Exception {
        assertTrue(of("Nexo: quizas", "Nexo").on("Nexo"));
        assertEquals(1, warnings.size());
        assertTrue(warnings.getFirst().contains("Nexo"), warnings.getFirst());
    }

    /** Todo puente que pregunta el plugin está en el archivo, y todo lo del archivo lo pregunta alguien. */
    @Test
    void theFileListsExactlyTheBridgesThePluginAsksFor() throws IOException, InvalidConfigurationException {
        YamlConfiguration file = new YamlConfiguration();
        file.loadFromString(Files.readString(Path.of("src/main/resources/integrations.yml")));
        String code = Files.readString(Path.of("src/main/java/com/sack/rpgroll/traders/TradersPlugin.java"));
        Set<String> asked = new java.util.TreeSet<>();
        var m = java.util.regex.Pattern.compile("integrations\\.on\\(\"([^\"]+)\"\\)").matcher(code);
        while (m.find()) {
            asked.add(m.group(1));
        }
        assertEquals(asked, new java.util.TreeSet<>(file.getKeys(false)));
        file.getKeys(false).forEach(k -> assertEquals(true, file.get(k), k));
    }
}
