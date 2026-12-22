package com.sack.rpgroll.quests.region;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;

class RegionDefinitionWriterTest {

    @Test
    void savingWritesOverTheFileItCameFromAndKeepsTheTranslations(@TempDir Path data) throws IOException {
        Path folder = Files.createDirectory(data.resolve("regions"));
        Path file = folder.resolve("01-castillo.yml");
        Files.writeString(file, "id: castillo\nworld: world\ntranslations:\n  en:\n    world: world_en\n");

        new RegionDefinitionWriter(folder.toFile(), Logger.getLogger("prueba"))
                .save(new Region("castillo", "nether", 0, 0, 0, 5, 5, 5));

        assertArrayEquals(new String[] { "01-castillo.yml" }, folder.toFile().list());
        YamlConfiguration saved = YamlConfiguration.loadConfiguration(file.toFile());
        assertEquals("nether", saved.getString("world"));
        assertEquals("world_en", saved.getString("translations.en.world"));
    }
}
