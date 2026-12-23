package com.sack.rpgroll.seasons.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.sack.rpgroll.common.content.ContentParser;
import com.sack.rpgroll.common.content.RPGContent;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;

/** Guardar desde el Season Studio no puede perder nada del archivo ni crear otro con el mismo id. */
class EditorFilesTest {

    private static final Path SHIPPED = Path.of("src/main/resources");
    private static final String TRANSLATION = "translations.en.display-name";

    @TempDir
    Path data;

    /** Cada archivo de fábrica, guardado sin tocar nada: mismos datos, misma traducción y ni un archivo más. */
    @TestFactory
    Stream<DynamicTest> savingKeepsEveryShippedFile() {
        return Stream.of(
                saving("calendars", new CalendarParser(), d -> new CalendarDefinitionWriter(d)::save),
                saving("seasons", new SeasonParser(), d -> new SeasonDefinitionWriter(d)::save),
                saving("events", new WorldEventParser(), d -> new WorldEventDefinitionWriter(d)::save),
                saving("regions", new SeasonRegionParser(), d -> new SeasonRegionDefinitionWriter(d)::save));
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
                translated.save(folder.resolve(file.getFileName()).toFile());
            }
            for (Path file : shipped) {
                T content = parser.parse(read(file));
                writer.apply(data.toFile()).accept(content);
                YamlConfiguration after = read(folder.resolve(file.getFileName()));
                assertEquals(content, parser.parse(after), file.toString());
                assertEquals("In English", after.getString(TRANSLATION), file.toString());
            }
            assertArrayEquals(shipped.stream().map(file -> file.getFileName().toString()).toArray(),
                    Stream.of(folder.toFile().list()).sorted().toArray());
        });
    }

    /** Un cambio se guarda en el archivo del que salió, «invierno.yml», no en «winter.yml». */
    @Test
    void aFileWithAnotherNameIsNotDuplicated() throws Exception {
        Path file = Files.createDirectory(data.resolve("seasons")).resolve("invierno.yml");
        Files.copy(SHIPPED.resolve("seasons/winter.yml"), file);

        new SeasonDefinitionWriter(data.toFile()).save(new SeasonParser().parse(read(file)));

        assertArrayEquals(new String[] { "invierno.yml" }, data.resolve("seasons").toFile().list());
    }

    /** Los archivos con «_» no se cargan: uno con el mismo id es un ejemplo. */
    @Test
    void theExampleFileIsNotOverwritten() throws IOException {
        Path example = Files.createDirectory(data.resolve("calendars")).resolve("_ejemplo.yml");
        Files.writeString(example, "id: norte\ndisplay-name: Ejemplo\n");

        new CalendarDefinitionWriter(data.toFile()).save(new SeasonCalendar("norte", "Norte", "", List.of()));

        assertEquals("Ejemplo", read(example).getString("display-name"));
        assertEquals("Norte", read(data.resolve("calendars/norte.yml")).getString("display-name"));
    }

    private static YamlConfiguration read(Path file) {
        return YamlConfiguration.loadConfiguration(file.toFile());
    }
}
