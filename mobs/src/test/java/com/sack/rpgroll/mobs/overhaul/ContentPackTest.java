package com.sack.rpgroll.mobs.overhaul;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Otro plugin trae sus criaturas en el jar, con las mismas carpetas que RPGRoll-Mobs. */
class ContentPackTest {

    @TempDir
    Path dir;

    private Path jar(String... entries) throws IOException {
        Path jar = dir.resolve("addon.jar");
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar))) {
            for (String entry : entries) {
                out.putNextEntry(new JarEntry(entry));
                out.write(entry.getBytes());
                out.closeEntry();
            }
        }
        return jar;
    }

    private List<String> files() throws IOException {
        Path mobs = dir.resolve("mobs");
        try (Stream<Path> walk = Files.walk(mobs)) {
            return walk.filter(Files::isRegularFile).map(p -> mobs.relativize(p).toString().replace('\\', '/'))
                    .filter(p -> !p.startsWith(".rpgroll")).sorted().toList();
        }
    }

    @Test
    void copiesOnlyContentFolders() throws IOException {
        Path jar = jar("plugin.yml", "config.yml", "com/otro/Plugin.class", "variants/zombie/zombi_lava.yml",
                "traits/quemado.yml", "models/zombi_lava.bbmodel", "lang/es.yml");

        assertEquals(3, ContentPack.copy(jar, dir.resolve("mobs")));
        assertEquals(List.of("models/zombi_lava.bbmodel", "traits/quemado.yml", "variants/zombie/zombi_lava.yml"),
                files());
    }

    @Test
    void whatTheOwnerEditedStays() throws IOException {
        Path jar = jar("variants/a.yml");
        ContentPack.copy(jar, dir.resolve("mobs"));
        Path file = dir.resolve("mobs/variants/a.yml");
        Files.writeString(file, "mío");

        ContentPack.copy(jar, dir.resolve("mobs"));
        assertEquals("mío", Files.readString(file));
    }

    @Test
    void anotherPluginCanBringElites() throws IOException {
        assertEquals(1, ContentPack.copy(jar("elites/helado.yml"), dir.resolve("mobs")));
    }
}
