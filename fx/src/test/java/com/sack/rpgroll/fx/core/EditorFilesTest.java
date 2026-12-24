package com.sack.rpgroll.fx.core;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** Guardar desde el editor no puede perder nada del archivo ni crear otro con el mismo id. */
class EditorFilesTest {

    private static final Path SHIPPED = Path.of("src/main/resources/effects");

    @TempDir
    Path data;
    private Path folder;

    @BeforeEach
    void folder() throws IOException {
        folder = Files.createDirectory(data.resolve("effects"));
    }

    /** Cada efecto de fábrica, guardado sin tocar nada: mismos pasos, misma traducción y ni un archivo más. */
    @Test
    void savingKeepsEveryShippedEffect() throws Exception {
        List<Path> shipped;
        try (Stream<Path> files = Files.list(SHIPPED)) {
            shipped = files.filter(file -> !file.getFileName().toString().startsWith("_")).sorted().toList();
        }
        assertFalse(shipped.isEmpty());
        for (Path file : shipped) {
            YamlConfiguration translated = read(file);
            translated.set("translations.fr.display-name", "Tempête");
            translated.save(folder.resolve(file.getFileName()).toFile());
        }
        for (Path file : shipped) {
            EffectDefinition effect = new EffectParser().parse(read(file));
            new EffectDefinitionWriter(data.toFile()).save(effect);
            YamlConfiguration after = read(folder.resolve(file.getFileName()));
            assertEquals(effect, new EffectParser().parse(after), file.toString());
            assertEquals("Tempête", after.getString("translations.fr.display-name"), file.toString());
        }
        assertArrayEquals(shipped.stream().map(file -> file.getFileName().toString()).toArray(),
                Stream.of(folder.toFile().list()).sorted().toArray());
    }

    /** Un cambio se guarda en el archivo del que salió, «fuego.yml», no en «fire_burst.yml». */
    @Test
    void aFileWithAnotherNameIsNotDuplicated() throws IOException {
        Files.copy(SHIPPED.resolve("fire_burst.yml"), folder.resolve("fuego.yml"));
        Files.writeString(folder.resolve("_ejemplo.yml"), "id: fire_burst\ndescription: Ejemplo\n");

        new EffectDefinitionWriter(data.toFile()).save(new EffectDefinition("fire_burst", "Fuego", "Nueva", List.of()));

        assertArrayEquals(new Object[] { "_ejemplo.yml", "fuego.yml" },
                Stream.of(folder.toFile().list()).sorted().toArray());
        assertEquals("Nueva", read(folder.resolve("fuego.yml")).getString("description"));
        assertEquals("Ejemplo", read(folder.resolve("_ejemplo.yml")).getString("description"));
    }

    private static YamlConfiguration read(Path file) {
        return YamlConfiguration.loadConfiguration(file.toFile());
    }
}
