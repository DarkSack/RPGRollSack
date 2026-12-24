package com.sack.rpgroll.ranching.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.sack.rpgroll.common.content.ContentParser;
import com.sack.rpgroll.common.content.RPGContent;
import com.sack.rpgroll.ranching.core.breeds.BreedDefinitionWriter;
import com.sack.rpgroll.ranching.core.breeds.BreedParser;
import com.sack.rpgroll.ranching.core.genetics.GeneDefinitionWriter;
import com.sack.rpgroll.ranching.core.genetics.GeneParser;
import com.sack.rpgroll.ranching.core.health.DiseaseDefinitionWriter;
import com.sack.rpgroll.ranching.core.health.DiseaseParser;
import com.sack.rpgroll.ranching.core.health.MedicineDefinitionWriter;
import com.sack.rpgroll.ranching.core.health.MedicineParser;
import com.sack.rpgroll.ranching.core.health.VaccineDefinitionWriter;
import com.sack.rpgroll.ranching.core.health.VaccineParser;
import com.sack.rpgroll.ranching.core.nutrition.FeedDefinitionWriter;
import com.sack.rpgroll.ranching.core.nutrition.FeedParser;
import com.sack.rpgroll.ranching.core.species.SpeciesDefinitionWriter;
import com.sack.rpgroll.ranching.core.species.SpeciesParser;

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
import java.util.stream.Stream;

/** Guardar desde el Ranch Studio no puede perder nada del archivo ni crear otro con el mismo id. */
class EditorFilesTest {

    private static final Path SHIPPED = Path.of("src/main/resources");
    private static final String TRANSLATION = "translations.en.display-name";

    @TempDir
    Path data;

    /** Cada archivo de fábrica, guardado sin tocar nada: mismos datos, misma traducción y ni un archivo más. */
    @TestFactory
    Stream<DynamicTest> savingKeepsEveryShippedFile() {
        return Stream.of(
                saving("breeds", new BreedParser(), d -> new BreedDefinitionWriter(d)::save),
                saving("diseases", new DiseaseParser(), d -> new DiseaseDefinitionWriter(d)::save),
                saving("feeds", new FeedParser(), d -> new FeedDefinitionWriter(d)::save),
                saving("genes", new GeneParser(), d -> new GeneDefinitionWriter(d)::save),
                saving("medicines", new MedicineParser(), d -> new MedicineDefinitionWriter(d)::save),
                saving("species", new SpeciesParser(), d -> new SpeciesDefinitionWriter(d)::save),
                saving("vaccines", new VaccineParser(), d -> new VaccineDefinitionWriter(d)::save));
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
