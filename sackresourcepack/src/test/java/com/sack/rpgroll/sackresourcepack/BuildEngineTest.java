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

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.*;

class BuildEngineTest {

    @TempDir
    Path data;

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

    private void assertFailedWithoutReplacing(BuildEngine engine, BuildResult result, byte[] zip, byte[] state)
            throws Exception {
        assertTrue(result.hasErrors());
        assertFalse(result.isPublishable());
        assertEquals("", result.sha1());
        assertArrayEquals(zip, Files.readAllBytes(engine.getZipFile().toPath()));
        assertArrayEquals(state, Files.readAllBytes(data.resolve("build/state.yml")));
    }
}
