package com.sack.rpgroll.utilities.block;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class JarResourcesTest {
    @TempDir Path dir;

    /** Un jar con esos archivos y su texto. */
    static File jar(Path dir, Map<String, String> files) throws IOException {
        File f = dir.resolve("plugin-" + files.hashCode() + ".jar").toFile();
        try (OutputStream out = Files.newOutputStream(f.toPath()); JarOutputStream j = new JarOutputStream(out)) {
            j.putNextEntry(new JarEntry("blocks/"));
            j.closeEntry();
            for (var e : files.entrySet()) {
                j.putNextEntry(new JarEntry(e.getKey()));
                j.write(e.getValue().getBytes(StandardCharsets.UTF_8));
                j.closeEntry();
            }
        }
        return f;
    }

    @Test void jarListsOnlyUnderThePrefix() throws IOException {
        JarResources r = new JarResources(jar(dir, Map.of("blocks/z.yml", "z", "blocks/sub/a.yml", "a", "plugin.yml", "p",
                "blocksx/no.yml", "n")));
        assertEquals(List.of("blocks/sub/a.yml", "blocks/z.yml"), r.list("blocks/"));
    }

    @Test void jarHasAndOpen() throws IOException {
        JarResources r = new JarResources(jar(dir, Map.of("blocks/crusher.yml", "tier: 2")));
        assertTrue(r.has("blocks/crusher.yml"));
        assertFalse(r.has("blocks/press.yml"));
        assertFalse(r.has("blocks/")); // las carpetas no son archivos
        try (InputStream in = r.open("blocks/crusher.yml")) {
            assertEquals("tier: 2", new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    /** Cada recarga pedía el archivo de serie de cada bloque: abrir el jar una vez por archivo basta (y es el que corre). */
    @Test void openReadsEachFileFromTheJarOnlyOnce() throws IOException {
        File f = jar(dir, Map.of("blocks/crusher.yml", "tier: 2"));
        JarResources r = new JarResources(f);
        try (InputStream in = r.open("blocks/crusher.yml")) {
            in.readAllBytes();
        }
        Files.copy(jar(dir, Map.of("blocks/crusher.yml", "tier: 3")).toPath(), f.toPath(),
                java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        try (InputStream in = r.open("blocks/crusher.yml")) {
            assertEquals("tier: 2", new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }
}
