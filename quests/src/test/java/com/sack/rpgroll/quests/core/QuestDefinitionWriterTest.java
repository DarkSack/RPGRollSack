package com.sack.rpgroll.quests.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.logging.Logger;

/** El editor guarda en cada clic: ni las traducciones ni el nombre del archivo pueden cambiar por eso. */
class QuestDefinitionWriterTest {

    @TempDir
    Path data;
    private Path folder;

    @BeforeEach
    void quests() throws IOException {
        folder = Files.createDirectory(data.resolve("quests"));
    }

    @Test
    void savingKeepsTheTranslations() throws IOException {
        write("caza.yml", """
                id: caza
                display-name: Cacería
                translations:
                  en:
                    display-name: Hunt
                """);

        save("caza", "Gran cacería");

        YamlConfiguration saved = read("caza.yml");
        assertEquals("Gran cacería", saved.getString("display-name"));
        assertEquals("Hunt", saved.getString("translations.en.display-name"));
    }

    @Test
    void theEditedTextGoesToTheLanguageOfTheServer() throws IOException {
        Files.writeString(data.resolve("config.yml"), "language: en\n");
        write("caza.yml", """
                id: caza
                display-name: Cacería
                translations:
                  en:
                    display-name: Hunt
                """);

        save("caza", "Great hunt");

        YamlConfiguration saved = read("caza.yml");
        assertEquals("Cacería", saved.getString("display-name"));
        assertEquals("Great hunt", saved.getString("translations.en.display-name"));
    }

    @Test
    void savingWritesOverTheFileItCameFrom() throws IOException {
        write("01-caza.yml", "id: caza\ndisplay-name: Cacería\n");

        save("caza", "Gran cacería");

        assertArrayEquals(new String[] { "01-caza.yml" }, folder.toFile().list());
        assertEquals("Gran cacería", read("01-caza.yml").getString("display-name"));
    }

    /** Los archivos con «_» no se cargan: uno con el mismo id es un ejemplo, no la misión. */
    @Test
    void theReferenceFileIsNotOverwritten() throws IOException {
        write("_caza.yml", "id: caza\ndisplay-name: Ejemplo\n");

        save("caza", "Cacería");

        assertEquals("Ejemplo", read("_caza.yml").getString("display-name"));
        assertEquals("Cacería", read("caza.yml").getString("display-name"));
    }

    private void save(String id, String name) {
        Quest quest = new Quest(id, name, null, null, false, 0, QuestRequirements.none(),
                List.of(new QuestStage("inicio", List.of(), List.of(), null, null)), QuestRewards.none(), null);
        new QuestDefinitionWriter(folder.toFile(), Logger.getLogger("prueba")).save(quest);
    }

    private void write(String file, String yaml) throws IOException {
        Files.writeString(folder.resolve(file), yaml);
    }

    private YamlConfiguration read(String file) {
        return YamlConfiguration.loadConfiguration(new File(folder.toFile(), file));
    }
}
