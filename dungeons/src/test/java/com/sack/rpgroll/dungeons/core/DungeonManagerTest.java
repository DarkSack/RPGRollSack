package com.sack.rpgroll.dungeons.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.dungeons.gui.editor.DungeonEditorSession;
import com.sack.rpgroll.gui.ChatPromptManager;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;

import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.logging.Logger;

class DungeonManagerTest {

    @TempDir
    Path data;
    private final JavaPlugin plugin = mock(JavaPlugin.class);
    private DungeonManager manager;

    @BeforeEach
    void oneDungeonOnDisk() throws IOException {
        when(plugin.getDataFolder()).thenReturn(data.toFile());
        when(plugin.getLogger()).thenReturn(Logger.getAnonymousLogger());
        file("Ceniza");
        try (MockedStatic<JavaPlugin> plugins = mockStatic(JavaPlugin.class)) {
            plugins.when(() -> JavaPlugin.getProvidingPlugin(DungeonManager.class)).thenReturn(plugin);
            manager = new DungeonManager(plugin);
        }
        manager.initialize();
    }

    /** El navegador abre el editor con lo que da getAll: con la versión vieja, guardar borraba lo anterior. */
    @Test
    void whatTheEditorSavesIsSeenEverywhereAtOnce() throws IOException {
        editAndSave("Editada");

        assertEquals("Editada", manager.get("ash").orElseThrow().displayName());
        assertEquals(List.of("Editada"), names());
        assertEquals(1, manager.count());
    }

    @Test
    void reloadingReadsAFileEditedByHandAfterTheEditor() throws IOException {
        editAndSave("Editada");
        file("A mano");

        manager.reload();

        assertEquals("A mano", manager.get("ash").orElseThrow().displayName());
        assertEquals(List.of("A mano"), names());
    }

    @Test
    void aDungeonWithoutFileSurvivesTheReloadUntilItIsSaved() throws IOException {
        manager.register(dungeon("den", "Nueva"));
        manager.reload();
        assertEquals(List.of("Ceniza", "Nueva"), names());

        DungeonEditorSession session = session("den");
        session.displayName = "Guardada";
        session.save();
        manager.reload();

        assertEquals("Guardada", manager.get("den").orElseThrow().displayName());
        assertEquals(List.of("Ceniza", "Guardada"), names());
    }

    private void editAndSave(String name) throws IOException {
        DungeonEditorSession session = session("ash");
        session.displayName = name;
        session.save();
    }

    private DungeonEditorSession session(String id) {
        return new DungeonEditorSession(manager.get(id).orElseThrow(), manager, mock(ChatPromptManager.class), plugin);
    }

    private List<String> names() {
        return manager.getAll().stream().map(DungeonDefinition::displayName).toList();
    }

    private void file(String name) throws IOException {
        Path file = data.resolve("dungeons/ash.yml");
        Files.createDirectories(file.getParent());
        Files.writeString(file, "id: ash\ndisplay-name: " + name + "\n");
    }

    private static DungeonDefinition dungeon(String id, String name) {
        return new DungeonParser().parse(YamlConfiguration.loadConfiguration(
                new StringReader("id: " + id + "\ndisplay-name: " + name + "\n")));
    }
}
