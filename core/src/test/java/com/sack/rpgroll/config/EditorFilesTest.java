package com.sack.rpgroll.config;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.sack.rpgroll.common.content.ContentParser;
import com.sack.rpgroll.common.content.RPGContent;
import com.sack.rpgroll.gameplay.job.JobDefinitionWriter;
import com.sack.rpgroll.gameplay.job.JobParser;
import com.sack.rpgroll.gameplay.skill.SkillDefinitionWriter;
import com.sack.rpgroll.gameplay.skill.SkillParser;
import com.sack.rpgroll.gameplay.trait.TraitDefinitionWriter;
import com.sack.rpgroll.gameplay.trait.TraitParser;
import com.sack.rpgroll.playerclass.ClassDefinitionWriter;
import com.sack.rpgroll.playerclass.ClassParser;
import com.sack.rpgroll.race.RaceDefinitionWriter;
import com.sack.rpgroll.race.RaceParser;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.DynamicTest;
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

/** Guardar desde el Studio no puede perder nada del archivo ni crear otro con el mismo id. */
class EditorFilesTest {

    private static final Logger LOGGER = Logger.getAnonymousLogger();
    private static final Path SHIPPED = Path.of("src/main/resources");
    private static final String TRANSLATION = "translations.en.display-name";

    @TempDir
    Path data;

    /** Cada archivo de fábrica, guardado sin tocar nada: mismos datos, misma traducción y ni un archivo más. */
    @TestFactory
    Stream<DynamicTest> savingKeepsEveryShippedFile() {
        return Stream.of(
                saving("races", new RaceParser(null), d -> new RaceDefinitionWriter(d, LOGGER)::save),
                saving("classes", new ClassParser(null), d -> new ClassDefinitionWriter(d, LOGGER)::save),
                saving("jobs", new JobParser(null), d -> new JobDefinitionWriter(d, LOGGER)::save),
                saving("skills", new SkillParser(), d -> new SkillDefinitionWriter(d, LOGGER)::save),
                saving("traits", new TraitParser(), d -> new TraitDefinitionWriter(d, LOGGER)::save));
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
                writer.apply(data.toFile()).accept(content);
                YamlConfiguration after = read(folder.resolve("otro_" + file.getFileName()));
                assertEquals(content, parser.parse(after), file.toString());
                assertEquals("In English", after.getString(TRANSLATION), file.toString());
            }
            assertArrayEquals(shipped.stream().map(file -> "otro_" + file.getFileName()).sorted().toArray(),
                    Stream.of(folder.toFile().list()).sorted().toArray());
        });
    }

    private static YamlConfiguration read(Path file) {
        return YamlConfiguration.loadConfiguration(file.toFile());
    }
}
