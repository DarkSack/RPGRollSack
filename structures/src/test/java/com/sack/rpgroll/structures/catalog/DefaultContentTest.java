package com.sack.rpgroll.structures.catalog;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

/** Las estructuras de fábrica se copian una vez por id, sin pisar nada ni volver si el admin las borra. */
class DefaultContentTest {

    @TempDir File data;

    private static final Function<String, InputStream> RESOURCE =
            path -> path.startsWith("fabrica/") ? new ByteArrayInputStream("x".getBytes(StandardCharsets.UTF_8)) : null;

    private File yml(String id) {
        return new File(data, "structures/" + id + ".yml");
    }

    private List<String> marker() throws IOException {
        return Files.readAllLines(new File(data, "structures/" + DefaultContent.MARKER).toPath());
    }

    @Test
    void freshInstallCopiesAllAndWritesMarker() throws IOException {
        assertEquals(DefaultContent.IDS, DefaultContent.install(data, DefaultContent.IDS, RESOURCE));
        for (String id : DefaultContent.IDS) {
            assertTrue(yml(id).isFile(), id + ".yml");
            assertTrue(new File(data, "schematics/" + id + ".nbt").isFile(), id + ".nbt");
        }
        assertEquals(DefaultContent.IDS, marker());
        assertEquals(List.of("casa_madera", "granja_cultivos", "parcela", "granja_zombis", "torre_piedra"),
                DefaultContent.IDS);
    }

    @Test
    void installsOnUpgradeWithoutOverwriting() throws IOException {
        yml("casa_madera").getParentFile().mkdirs();
        Files.writeString(yml("casa_madera").toPath(), "mio");
        List<String> copied = DefaultContent.install(data, DefaultContent.IDS, RESOURCE);
        assertEquals("mio", Files.readString(yml("casa_madera").toPath()));
        assertFalse(copied.contains("casa_madera"));
        assertEquals(4, copied.size());
        assertEquals(DefaultContent.IDS, marker());
    }

    @Test
    void deletedDefaultStaysDeleted() throws IOException {
        DefaultContent.install(data, DefaultContent.IDS, RESOURCE);
        assertTrue(yml("torre_piedra").delete());
        assertEquals(List.of(), DefaultContent.install(data, DefaultContent.IDS, RESOURCE));
        assertFalse(yml("torre_piedra").exists());
    }

    @Test
    void newIdInALaterVersionIsOffered() throws IOException {
        DefaultContent.install(data, DefaultContent.IDS.subList(0, 4), RESOURCE);
        assertEquals(List.of("torre_piedra"), DefaultContent.install(data, DefaultContent.IDS, RESOURCE));
    }

    @Test
    void missingResourceIsAJarBug() {
        assertThrows(IllegalStateException.class,
                () -> DefaultContent.install(data, List.of("nada"), path -> null));
    }
}
