package com.sack.rpgroll.mobs.integration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** Los modelos viven en {@code plugins/RPGRoll-Mobs/models/} y llegan solos a FreeMinecraftModels. */
class ModelFolderTest {

    @TempDir
    Path plugins;

    private Path model(String relative, String content) throws IOException {
        Path file = plugins.resolve("RPGRoll-Mobs/models").resolve(relative);
        Files.createDirectories(file.getParent());
        return Files.writeString(file, content);
    }

    private Path fmm(String name) {
        return plugins.resolve("FreeMinecraftModels/models").resolve(name);
    }

    @Test
    void everyModelInTheFolderIsCopied() throws IOException {
        Files.createDirectories(plugins.resolve("FreeMinecraftModels"));
        model("mi_zombi.bbmodel", "uno");
        model("esqueletos/mi_esqueleto.bbmodel", "dos");
        model("leeme.txt", "no es un modelo");

        assertEquals(2, ModelFolder.sync(plugins.resolve("RPGRoll-Mobs/models"), plugins));

        assertEquals("uno", Files.readString(fmm("mi_zombi.bbmodel")));
        assertEquals("dos", Files.readString(fmm("mi_esqueleto.bbmodel")));
        assertFalse(Files.exists(fmm("leeme.txt")));
    }

    @Test
    void onlyChangedModelsAreWrittenAgain() throws IOException {
        Files.createDirectories(plugins.resolve("FreeMinecraftModels"));
        Path source = model("a.bbmodel", "v1");
        Path models = plugins.resolve("RPGRoll-Mobs/models");
        ModelFolder.sync(models, plugins);

        assertEquals(0, ModelFolder.sync(models, plugins));
        Files.writeString(source, "v2");
        assertEquals(1, ModelFolder.sync(models, plugins));
        assertEquals("v2", Files.readString(fmm("a.bbmodel")));
    }

    /** Primer arranque: FMM aún no tiene carpeta, pero su jar ya está en plugins/. */
    @Test
    void theJarIsEnough() throws IOException {
        model("a.bbmodel", "v1");
        Files.writeString(plugins.resolve("FreeMinecraftModels-2.14.0.jar"), "");
        assertEquals(1, ModelFolder.sync(plugins.resolve("RPGRoll-Mobs/models"), plugins));
    }

    @Test
    void withoutFmmNothingIsCreated() throws IOException {
        model("a.bbmodel", "v1");
        assertEquals(0, ModelFolder.sync(plugins.resolve("RPGRoll-Mobs/models"), plugins));
        assertFalse(Files.exists(plugins.resolve("FreeMinecraftModels")));
    }
}
