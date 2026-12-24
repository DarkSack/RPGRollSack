package com.sack.rpgroll.ascension.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.ascension.core.AscensionRequirements;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** Lo que se escribe por chat en los editores. */
class PromptFormatsTest {

    @Test
    void listsIgnoreSpacesAndGaps() {
        assertEquals(List.of("vuelo", "visión nocturna"), ListPrompt.parse(" vuelo, visión nocturna ,,"));
        assertEquals(List.of(), ListPrompt.parse(""));
    }

    @Test
    void mapsKeepTheirPairs() {
        assertEquals(Map.of("health", 4.0, "speed", 10.0), NumberMapPrompt.parse("health=4, speed=10"));
        assertEquals(Map.of(), NumberMapPrompt.parse(""));
    }

    /** «health 4» se tomaba por un mapa vacío y borraba los valores que había. */
    @Test
    void aPairWithoutEqualsIsAnError() {
        assertThrows(NumberFormatException.class, () -> NumberMapPrompt.parse("health 4"));
        assertThrows(NumberFormatException.class, () -> RequirementsPrompt.parse("20;0;-;;reino 50"));
    }

    @Test
    void requirementsComeBackAsTheyWereWritten() {
        AscensionRequirements requirements = new AscensionRequirements(20, 1, "valiente", List.of("a", "b"),
                Map.of("reino", 50));

        assertEquals(requirements, RequirementsPrompt.parse(RequirementsPrompt.format(requirements)));
        assertEquals(List.of("a", "b"), RequirementsPrompt.parse("20;0;-;a, b;").completedQuests());
    }

    @Test
    void theNameInAMenuTitleHasNoColors() {
        assertEquals("Asesino", Nombres.plano("&8Asesino", "asesino"));
        assertEquals("asesino", Nombres.plano(" ", "asesino"));
    }

    /** «Evolución de oficio: Maestro Alquimista» se salía del marco: en la placa caben unas 31 letras. */
    @ParameterizedTest
    @CsvSource({ "race_evolution,evolutions", "class_specialization,specializations", "prestige,prestige",
            "affinity,affinities", "job_evolution,job-evolutions", "secret_unlock,secrets", "faction,factions",
            "achievement,achievements", "title,titles", "legacy,legacy" })
    void theShippedNamesFitInTheEditorTitle(String menu, String folder) throws IOException {
        Path resources = Path.of("src/main/resources");
        try (Stream<Path> files = Files.list(resources.resolve(folder))) {
            for (Path file : files.filter(file -> !file.getFileName().toString().startsWith("_")).toList()) {
                YamlConfiguration content = YamlConfiguration.loadConfiguration(file.toFile());
                String name = Nombres.plano(content.getString("display-name", content.getString("name")),
                        content.getString("id", ""));
                for (String lang : List.of("es", "en", "pt_BR")) {
                    String title = YamlConfiguration.loadConfiguration(resources.resolve("lang/" + lang + ".yml").toFile())
                            .getString("gui." + menu + ".editor_title");
                    String shown = Nombres.plano(title.replace("{id}", name), "");
                    assertTrue(shown.length() <= 31, lang + ": " + shown);
                }
            }
        }
    }
}
