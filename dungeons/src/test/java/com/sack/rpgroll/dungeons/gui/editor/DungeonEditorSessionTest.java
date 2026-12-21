package com.sack.rpgroll.dungeons.gui.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.common.yaml.YamlLoader;
import com.sack.rpgroll.dungeons.core.DungeonDefinition;
import com.sack.rpgroll.dungeons.core.DungeonManager;
import com.sack.rpgroll.dungeons.core.DungeonParser;
import com.sack.rpgroll.gui.ChatPromptManager;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

class DungeonEditorSessionTest {

    private static final String ASH = """
            id: ash
            category: trial
            display-name: Ceniza
            mode: instanced
            template: a.nbt
            time-limit: 15m
            max-instances: 3
            """;

    @TempDir
    Path data;
    private final JavaPlugin plugin = mock(JavaPlugin.class);

    @BeforeEach
    void dataFolder() {
        when(plugin.getDataFolder()).thenReturn(data.toFile());
    }

    @Test
    void anInstancedDungeonStaysInstanced() throws IOException {
        DungeonDefinition ash = write("dungeons/ash.yml", ASH);

        session(ash).save();

        assertEquals(ash.instance(), read("dungeons/ash.yml").instance());
    }

    @Test
    void savesOverTheFileItCameFrom() throws IOException {
        write("dungeons/den.yml", "id: den");
        DungeonEditorSession session = session(write("dungeons/otra/carpeta/prueba.yml", ASH));

        session.displayName = "Nueva";
        session.category = "cave";
        session.save();

        assertEquals("Nueva", read("dungeons/otra/carpeta/prueba.yml").displayName());
        assertEquals(List.of("den.yml", "prueba.yml"), files());
    }

    @Test
    void aNewDungeonGoesToTheFolderOfItsCategory() throws IOException {
        write("dungeons/_reference_full.yml", ASH);

        session(new DungeonParser().parse(yaml(ASH))).save();

        assertEquals("ash", read("dungeons/trial/ash.yml").id());
        assertEquals("Ceniza", read("dungeons/_reference_full.yml").displayName());
    }

    /** Los servidores que ya guardaron con el editor tienen dos archivos: vale el que el plugin carga. */
    @Test
    void withARepeatedIdItSavesOverTheOneThatLoads() throws IOException {
        write("dungeons/ash.yml", ASH);
        DungeonEditorSession session = session(write("dungeons/trial/ash.yml", ASH));

        session.displayName = "Nueva";
        session.save();

        assertEquals("Nueva", new YamlLoader(plugin).loadAllInFolderRecursive("dungeons").getFirst()
                .getString("display-name"));
    }

    @Test
    void keepsTheTranslationsOfTheFile() throws IOException {
        DungeonDefinition ash = write("dungeons/ash.yml", ASH + "translations:\n  en:\n    display-name: Ash\n");

        session(ash).save();

        assertEquals("Ash", yaml(Files.readString(data.resolve("dungeons/ash.yml")))
                .getString("translations.en.display-name"));
    }

    private DungeonEditorSession session(DungeonDefinition dungeon) {
        return new DungeonEditorSession(dungeon, mock(DungeonManager.class), mock(ChatPromptManager.class), plugin);
    }

    private DungeonDefinition write(String path, String content) throws IOException {
        Path file = data.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
        return read(path);
    }

    private DungeonDefinition read(String path) throws IOException {
        Path file = data.resolve(path);
        assertTrue(Files.exists(file), path);
        return new DungeonParser().parse(yaml(Files.readString(file)));
    }

    private List<String> files() throws IOException {
        try (Stream<Path> all = Files.walk(data)) {
            return all.filter(Files::isRegularFile).map(file -> file.getFileName().toString()).sorted().toList();
        }
    }

    private static YamlConfiguration yaml(String content) {
        return YamlConfiguration.loadConfiguration(new java.io.StringReader(content));
    }
}
