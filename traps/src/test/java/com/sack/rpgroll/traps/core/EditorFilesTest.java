package com.sack.rpgroll.traps.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.sack.rpgroll.common.content.ContentParser;
import com.sack.rpgroll.common.content.RPGContent;
import com.sack.rpgroll.traps.turret.TurretDefinitionWriter;
import com.sack.rpgroll.traps.turret.TurretParser;

import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.logging.Logger;
import java.util.stream.Stream;

/** Guardar desde un editor no puede perder nada del archivo ni crear otro con el mismo id. */
class EditorFilesTest {

    private static final Path SHIPPED = Path.of("src/main/resources");
    private static final String TRANSLATION = "translations.en.display-name";
    private static final Logger LOG = Logger.getLogger("test");

    @TempDir
    Path data;

    /** Cada archivo de fábrica, guardado sin tocar nada: mismos datos, misma traducción y ni un archivo más. */
    @TestFactory
    Stream<DynamicTest> savingKeepsEveryShippedFile() {
        return Stream.of(
                saving("traps", new TrapParser(), folder -> new TrapDefinitionWriter(folder, LOG)::save),
                saving("turrets", new TurretParser(), folder -> new TurretDefinitionWriter(folder, LOG)::save));
    }

    private <T extends RPGContent> DynamicTest saving(String name, ContentParser<T> parser,
            Function<File, Consumer<T>> writer) {
        return DynamicTest.dynamicTest(name, () -> {
            Path folder = Files.createDirectory(data.resolve(name));
            List<Path> shipped;
            try (Stream<Path> files = Files.list(SHIPPED.resolve(name))) {
                shipped = files.filter(file -> !file.getFileName().toString().startsWith("_")).sorted().toList();
            }
            assertFalse(shipped.isEmpty());
            for (Path file : shipped) {
                YamlConfiguration translated = read(file);
                translated.set(TRANSLATION, "In English");
                translated.save(folder.resolve("otro_" + file.getFileName()).toFile());
            }
            for (Path file : shipped) {
                T content = parser.parse(read(file));
                writer.apply(folder.toFile()).accept(content);
                YamlConfiguration after = read(folder.resolve("otro_" + file.getFileName()));
                assertEquals(content, parser.parse(after), file.toString());
                assertEquals("In English", after.getString(TRANSLATION), file.toString());
            }
            assertArrayEquals(shipped.stream().map(file -> "otro_" + file.getFileName()).toArray(),
                    Stream.of(folder.toFile().list()).sorted().toArray());
        });
    }

    /** Se guarda en cada clic: el modo sin material, o «irrompible» sin bloque, tienen que seguir ahí al siguiente. */
    @Test
    void halfConfiguredSectionsAreKept() throws Exception {
        TrapDefinition half = new TrapDefinition("x", "x", "", Material.STONE, TrapTrigger.PRESSURE, null, 1, null, null,
                0, -1, null, new TrapBlockConfig(null, false, "llave", 3, true, false),
                new TrapDisguiseConfig(TrapDisguiseConfig.DisguiseMode.BLOCK_SWAP, null, Material.STONE));
        new TrapDefinitionWriter(data.toFile(), LOG).save(half);
        assertEquals(half, new TrapParser().parse(read(data.resolve("x.yml"))));
    }

    private static YamlConfiguration read(Path file) {
        return YamlConfiguration.loadConfiguration(file.toFile());
    }
}
