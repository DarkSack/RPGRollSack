package com.sack.rpgroll.ascension.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.ascension.deferred.*;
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
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;

/** Guardar desde el juego no puede perder nada del archivo ni crear otro con el mismo id. */
class EditorFilesTest {

    private static final Path SHIPPED = Path.of("src/main/resources");

    @TempDir
    Path data;

    /** Cada archivo de fábrica, guardado sin tocar nada: mismos datos, mismas traducciones y ni un archivo más. */
    @TestFactory
    Stream<DynamicTest> savingKeepsEveryShippedFile() {
        return Stream.of(
                saving("evolutions", new RaceEvolutionParser(), d -> new RaceEvolutionDefinitionWriter(d)::save),
                saving("specializations", new ClassSpecializationParser(),
                        d -> new ClassSpecializationDefinitionWriter(d)::save),
                saving("prestige", new PrestigeParser(), d -> new PrestigeDefinitionWriter(d)::save),
                saving("affinities", new AffinityParser(), d -> new AffinityDefinitionWriter(d)::save),
                saving("job-evolutions", new JobEvolutionParser(), d -> new JobEvolutionDefinitionWriter(d)::save),
                saving("secrets", new SecretUnlockParser(), d -> new SecretUnlockDefinitionWriter(d)::save),
                saving("factions", new FactionParser(), d -> new FactionDefinitionWriter(d)::save),
                saving("achievements", new AchievementParser(), d -> new AchievementDefinitionWriter(d)::save),
                saving("titles", new TitleParser(), d -> new TitleDefinitionWriter(d)::save),
                saving("legacy", new LegacyParser(), d -> new LegacyDefinitionWriter(d)::save));
    }

    private <T extends RPGContent> DynamicTest saving(String name, ContentParser<T> parser, Function<File, Consumer<T>> writer) {
        return DynamicTest.dynamicTest(name, () -> {
            Path folder = Files.createDirectory(data.resolve(name));
            List<Path> shipped;
            try (Stream<Path> files = Files.list(SHIPPED.resolve(name))) {
                shipped = files.filter(file -> !file.getFileName().toString().startsWith("_")).sorted().toList();
            }
            assertTrue(!shipped.isEmpty());
            for (Path file : shipped) {
                Files.copy(file, folder.resolve(file.getFileName()));
            }
            for (Path file : shipped) {
                YamlConfiguration before = read(file);
                writer.apply(data.toFile()).accept(parser.parse(before));
                YamlConfiguration after = read(folder.resolve(file.getFileName()));
                assertEquals(parser.parse(before), parser.parse(after), file.toString());
                assertEquals(leaves(before, "translations.en."), leaves(after, "translations.en."), file.toString());
            }
            assertArrayEquals(shipped.stream().map(file -> file.getFileName().toString()).toArray(),
                    Stream.of(folder.toFile().list()).sorted().toArray());
        });
    }

    /** Un cambio de nombre se guarda en el archivo del que salió, «reino.yml», no en «kingdom.yml». */
    @Test
    void renamingAFactionKeepsItsRanks() throws IOException {
        Path file = Files.createDirectory(data.resolve("factions")).resolve("reino.yml");
        Files.copy(SHIPPED.resolve("factions/reino.yml"), file);
        Faction faction = new FactionParser().parse(read(file));

        new FactionDefinitionWriter(data.toFile()).save(faction.withDisplayName("&6La Corona"));

        assertArrayEquals(new String[] { "reino.yml" }, data.resolve("factions").toFile().list());
        assertEquals(faction.withDisplayName("&6La Corona"), new FactionParser().parse(read(file)));
    }

    /** Los archivos con «_» no se cargan: uno con el mismo id es un ejemplo. */
    @Test
    void theExampleFileIsNotOverwritten() throws IOException {
        Path example = Files.createDirectory(data.resolve("titles")).resolve("_ejemplo.yml");
        Files.writeString(example, "id: heroe\ndisplay-name: Ejemplo\n");

        new TitleDefinitionWriter(data.toFile()).save(new Title("heroe", "Héroe"));

        assertEquals("Ejemplo", read(example).getString("display-name"));
        assertEquals("Héroe", read(data.resolve("titles/heroe.yml")).getString("display-name"));
    }

    private static Map<String, Object> leaves(YamlConfiguration config, String prefix) {
        Map<String, Object> result = new java.util.TreeMap<>();
        config.getKeys(true).stream().filter(key -> key.startsWith(prefix) && !config.isConfigurationSection(key))
                .forEach(key -> result.put(key, config.get(key)));
        return result;
    }

    private static YamlConfiguration read(Path file) {
        return YamlConfiguration.loadConfiguration(file.toFile());
    }
}
