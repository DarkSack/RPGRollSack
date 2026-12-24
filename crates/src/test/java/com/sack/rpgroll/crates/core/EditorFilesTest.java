package com.sack.rpgroll.crates.core;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.logging.Logger;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** Guardar desde el editor no pierde nada ni duplica archivos. */
class EditorFilesTest {

    private static final Path SHIPPED = Path.of("src/main/resources/crates");

    @TempDir
    Path data;
    private Path folder;

    @BeforeEach
    void folder() throws IOException {
        folder = Files.createDirectory(data.resolve("crates"));
    }

    @Test
    void savingKeepsEveryShippedCrate() throws Exception {
        List<Path> shipped;
        try (Stream<Path> files = Files.list(SHIPPED)) {
            shipped = files.sorted().filter(file -> !file.getFileName().toString().startsWith("_")).toList();
        }
        assertFalse(shipped.isEmpty());
        for (Path file : shipped) {
            YamlConfiguration translated = read(file);
            translated.set("translations.fr.display-name", "Caisse");
            translated.save(folder.resolve(file.getFileName()).toFile());
            Crate crate = new CrateParser().parse(read(file));

            save(crate);

            YamlConfiguration after = read(folder.resolve(file.getFileName()));
            assertEquals(crate, new CrateParser().parse(after), file.toString());
            assertEquals("Caisse", after.getString("translations.fr.display-name"), file.toString());
        }
        assertArrayEquals(shipped.stream().map(file -> file.getFileName().toString()).toArray(),
                Stream.of(folder.toFile().list()).sorted().toArray());
    }

    /** Un cambio se guarda en el archivo del que salió, no en otro con el nombre del id. */
    @Test
    void aFileWithAnotherNameIsNotDuplicated() throws Exception {
        Crate crate = new CrateParser().parse(read(SHIPPED.resolve("comun.yml")));
        Files.copy(SHIPPED.resolve("comun.yml"), folder.resolve("caja vieja.yml"));

        save(new Crate(crate.id(), "Otra", crate.guiTitle(), crate.requireKey(), crate.keyMaterial(),
                crate.keyDisplayName(), crate.keyLore(), List.of(), crate.rewards()));

        assertArrayEquals(new Object[] { "caja vieja.yml" }, folder.toFile().list());
        assertEquals("Otra", read(folder.resolve("caja vieja.yml")).getString("display-name"));
    }

    private void save(Crate crate) {
        new CrateDefinitionWriter(folder.toFile(), Logger.getAnonymousLogger()).save(crate);
    }

    private static YamlConfiguration read(Path file) {
        return YamlConfiguration.loadConfiguration(file.toFile());
    }
}
