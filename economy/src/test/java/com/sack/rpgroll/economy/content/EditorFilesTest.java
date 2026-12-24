package com.sack.rpgroll.economy.content;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.sack.rpgroll.common.content.ContentParser;
import com.sack.rpgroll.common.content.RPGContent;
import com.sack.rpgroll.economy.currency.CurrencyDefinitionWriter;
import com.sack.rpgroll.economy.currency.CurrencyParser;
import com.sack.rpgroll.economy.market.MarketProductDefinitionWriter;
import com.sack.rpgroll.economy.market.MarketProductParser;
import com.sack.rpgroll.economy.tax.TaxRuleDefinitionWriter;
import com.sack.rpgroll.economy.tax.TaxRuleParser;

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
import java.util.stream.Stream;

/** Guardar desde el Economy Studio no puede perder nada del archivo ni crear otro con el mismo id. */
class EditorFilesTest {

    private static final Path SHIPPED = Path.of("src/main/resources");
    private static final String TRANSLATION = "translations.en.display-name";

    @TempDir
    Path data;

    /** Cada archivo de fábrica, guardado sin tocar nada: mismos datos, misma traducción y ni un archivo más. */
    @TestFactory
    Stream<DynamicTest> savingKeepsEveryShippedFile() {
        return Stream.of(
                saving("currencies", new CurrencyParser(), d -> new CurrencyDefinitionWriter(d)::save),
                saving("market", new MarketProductParser(), d -> new MarketProductDefinitionWriter(d)::save),
                saving("tax", new TaxRuleParser(), d -> new TaxRuleDefinitionWriter(d)::save));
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
                assertEquals(read(file).get("max-balance"), number(after.get("max-balance")), file.toString());
            }
            assertArrayEquals(shipped.stream().map(file -> file.getFileName().toString()).toArray(),
                    Stream.of(folder.toFile().list()).sorted().toArray());
        });
    }

    private static Object number(Object value) {
        return value instanceof Double d && d == Math.rint(d) ? (Object) d.intValue() : value;
    }

    /** El trigo de fábrica es «wheat.yml» con el id WHEAT: borrarlo no hacía nada en Linux. */
    @Test
    void deletingRemovesTheFileItCameFrom() throws Exception {
        Path file = Files.createDirectory(data.resolve("market")).resolve("trigo.yml");
        Files.copy(SHIPPED.resolve("market/wheat.yml"), file);

        new MarketProductDefinitionWriter(data.toFile()).delete("WHEAT");

        assertFalse(Files.exists(file));
    }

    private static YamlConfiguration read(Path file) {
        return YamlConfiguration.loadConfiguration(file.toFile());
    }
}
