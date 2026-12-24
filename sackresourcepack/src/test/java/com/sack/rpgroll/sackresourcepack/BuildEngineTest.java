package com.sack.rpgroll.sackresourcepack;

import com.sack.rpgroll.sackresourcepack.build.BuildEngine;
import com.sack.rpgroll.sackresourcepack.build.BuildResult;
import com.sack.rpgroll.sackresourcepack.event.PackBuildEvent;
import com.sack.rpgroll.sackresourcepack.event.PackGeneratedEvent;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.*;

class BuildEngineTest {

    @TempDir
    Path data;

    /** Un servidor web que lee build/resourcepack.zip corre con otro usuario: con 600 respondía 403. */
    @Test
    void theZipHasTheSamePermissionsAsAnyOtherFile() throws Exception {
        assumeTrue(FileSystems.getDefault().supportedFileAttributeViews().contains("posix"));
        Path content = Files.createDirectories(data.resolve("content/valid")).getParent();
        Files.writeString(content.resolve("valid/pack.yml"), "id: valid\n");
        Plugin plugin = mock(Plugin.class);
        when(plugin.getDataFolder()).thenReturn(data.toFile());
        when(plugin.getConfig()).thenReturn(new YamlConfiguration());
        when(plugin.getLogger()).thenReturn(Logger.getLogger("BuildEngineTest"));
        PluginManager plugins = mock(PluginManager.class);
        BuildEngine engine = new BuildEngine(plugin, content.toFile(), 34);

        try (var bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::isPrimaryThread).thenReturn(true);
            bukkit.when(Bukkit::getPluginManager).thenReturn(plugins);
            assertTrue(engine.build(false).isPublishable());
        }

        Path normal = Files.writeString(data.resolve("normal.txt"), "");
        assertEquals(Files.getPosixFilePermissions(normal), Files.getPosixFilePermissions(engine.getZipFile().toPath()));
    }

    @Test
    void invalidAssetsMissingDependenciesAndCancellationPreserveTheZipAndCache() throws Exception {
        Path content = data.resolve("content");
        Path module = content.resolve("valid");
        Path texture = module.resolve("assets/valid/textures/broken.png");
        Files.createDirectories(texture.getParent());
        Files.writeString(module.resolve("pack.yml"), "id: valid\n");
        Plugin plugin = mock(Plugin.class);
        PluginManager plugins = mock(PluginManager.class);
        when(plugin.getDataFolder()).thenReturn(data.toFile());
        when(plugin.getConfig()).thenReturn(new YamlConfiguration());
        when(plugin.getLogger()).thenReturn(Logger.getLogger("BuildEngineTest"));
        BuildEngine engine = new BuildEngine(plugin, content.toFile(), 34);
        Path state = data.resolve("build/state.yml");

        try (var bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::isPrimaryThread).thenReturn(true);
            bukkit.when(Bukkit::getPluginManager).thenReturn(plugins);
            BuildResult valid = engine.build(false);
            assertTrue(valid.isPublishable());
            byte[] oldZip = Files.readAllBytes(engine.getZipFile().toPath());
            byte[] oldState = Files.readAllBytes(state);

            Files.writeString(texture, "invalid png");
            assertFailedWithoutReplacing(engine, engine.build(false), oldZip, oldState);
            Files.delete(texture);

            Path invalidModule = Files.createDirectory(content.resolve("missing-dependency"));
            Files.writeString(invalidModule.resolve("pack.yml"), "id: missing-dependency\ndepends: [missing]\n");
            assertFailedWithoutReplacing(engine, engine.build(false), oldZip, oldState);
            Files.delete(invalidModule.resolve("pack.yml"));

            doAnswer(invocation -> {
                if (invocation.getArgument(0) instanceof PackBuildEvent event) {
                    event.setCancelled(true);
                }
                return null;
            }).when(plugins).callEvent(any());
            assertFailedWithoutReplacing(engine, engine.build(true), oldZip, oldState);

            BuildResult cached = engine.build(false);
            assertTrue(cached.isPublishable());
            assertTrue(cached.fromCache());
            assertEquals(valid.sha1(), cached.sha1());
            verify(plugins, times(1)).callEvent(isA(PackGeneratedEvent.class));
        }
    }

    /** Tras reiniciar sin cambios el pack sale de la caché: el explorador tiene que saber igual de quién es cada archivo. */
    @Test
    void theOwnerOfAFileIsTheSameWhenTheBuildComesFromTheCache() throws Exception {
        Path content = data.resolve("content");
        for (String id : new String[] { "uno", "dos" }) {
            Path assets = Files.createDirectories(content.resolve(id).resolve("assets/comun/lang"));
            Files.writeString(assets.resolve("es_es.json"), "{\"" + id + "\": \"x\"}");
            Files.writeString(assets.getParent().resolve("a.txt"), id);
            Files.writeString(content.resolve(id).resolve("pack.yml"), "id: " + id + "\npriority: " + id.indexOf('o') + "\n");
        }
        Plugin plugin = mock(Plugin.class);
        when(plugin.getDataFolder()).thenReturn(data.toFile());
        when(plugin.getConfig()).thenReturn(new YamlConfiguration());
        when(plugin.getLogger()).thenReturn(Logger.getLogger("BuildEngineTest"));

        try (var bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getPluginManager).thenReturn(mock(PluginManager.class));
            BuildEngine first = new BuildEngine(plugin, content.toFile(), 34);
            assertEquals("?", first.owner("comun/a.txt"));
            String sha1 = first.build(false).sha1();
            Thread.sleep(2100); // el reloj de un ZIP va de dos en dos segundos
            BuildResult again = first.build(true);
            assertFalse(again.fromCache());
            assertEquals(sha1, again.sha1(), "el mismo contenido, el mismo pack");
            BuildEngine restarted = new BuildEngine(plugin, content.toFile(), 34);
            assertTrue(restarted.build(false).fromCache());

            for (BuildEngine engine : new BuildEngine[] { first, restarted }) {
                assertEquals("uno", engine.owner("comun/a.txt"));
                assertEquals("dos+uno", engine.owner("comun/lang/es_es.json"));
                assertEquals("?", engine.owner("comun/nada.txt"));
            }
        }
    }

    private void assertFailedWithoutReplacing(BuildEngine engine, BuildResult result, byte[] zip, byte[] state)
            throws Exception {
        assertTrue(result.hasErrors());
        assertFalse(result.isPublishable());
        assertEquals("", result.sha1());
        assertArrayEquals(zip, Files.readAllBytes(engine.getZipFile().toPath()));
        assertArrayEquals(state, Files.readAllBytes(data.resolve("build/state.yml")));
    }
}
