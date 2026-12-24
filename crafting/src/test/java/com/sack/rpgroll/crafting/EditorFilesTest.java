package com.sack.rpgroll.crafting;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.sack.rpgroll.common.content.ContentParser;
import com.sack.rpgroll.common.content.RPGContent;
import com.sack.rpgroll.crafting.anvil.AnvilRecipeDefinitionWriter;
import com.sack.rpgroll.crafting.anvil.AnvilRecipeParser;
import com.sack.rpgroll.crafting.brewing.BrewRecipeDefinitionWriter;
import com.sack.rpgroll.crafting.brewing.BrewRecipeParser;
import com.sack.rpgroll.crafting.cartography.CartographyRecipeDefinitionWriter;
import com.sack.rpgroll.crafting.cartography.CartographyRecipeParser;
import com.sack.rpgroll.crafting.fuel.FuelDefinitionParser;
import com.sack.rpgroll.crafting.fuel.FuelDefinitionWriter;
import com.sack.rpgroll.crafting.grindstone.GrindstoneRecipeDefinitionWriter;
import com.sack.rpgroll.crafting.grindstone.GrindstoneRecipeParser;
import com.sack.rpgroll.crafting.loom.LoomRecipeDefinitionWriter;
import com.sack.rpgroll.crafting.loom.LoomRecipeParser;
import com.sack.rpgroll.crafting.recipe.CustomRecipeDefinitionWriter;
import com.sack.rpgroll.crafting.recipe.CustomRecipeParser;
import com.sack.rpgroll.crafting.station.CustomStationDefinitionWriter;
import com.sack.rpgroll.crafting.station.CustomStationParser;
import com.sack.rpgroll.crafting.vanilla.VanillaRecipeDefinitionWriter;
import com.sack.rpgroll.crafting.vanilla.VanillaRecipeParser;
import com.sack.rpgroll.crafting.villager.VillagerTradeDefinitionWriter;
import com.sack.rpgroll.crafting.villager.VillagerTradeParser;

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

/** Guardar desde el Crafting Studio no puede perder nada del archivo ni crear otro con el mismo id. */
class EditorFilesTest {

    private static final Path SHIPPED = Path.of("src/main/resources");
    private static final String TRANSLATION = "translations.en.display-name";

    @TempDir
    Path data;

    /** Cada archivo de fábrica, guardado sin tocar nada: mismos datos, misma traducción y ni un archivo más. */
    @TestFactory
    Stream<DynamicTest> savingKeepsEveryShippedFile() {
        return Stream.of(
                saving("anvil-recipes", new AnvilRecipeParser(), d -> new AnvilRecipeDefinitionWriter(d)::save),
                saving("brew-recipes", new BrewRecipeParser(), d -> new BrewRecipeDefinitionWriter(d)::save),
                saving("cartography-recipes", new CartographyRecipeParser(), d -> new CartographyRecipeDefinitionWriter(d)::save),
                saving("fuels", new FuelDefinitionParser(), d -> new FuelDefinitionWriter(d)::save),
                saving("grindstone-recipes", new GrindstoneRecipeParser(), d -> new GrindstoneRecipeDefinitionWriter(d)::save),
                saving("loom-recipes", new LoomRecipeParser(), d -> new LoomRecipeDefinitionWriter(d)::save),
                saving("recipes", new CustomRecipeParser(), d -> new CustomRecipeDefinitionWriter(d)::save),
                saving("stations", new CustomStationParser(), d -> new CustomStationDefinitionWriter(d)::save),
                saving("vanilla-recipes", new VanillaRecipeParser(), d -> new VanillaRecipeDefinitionWriter(d)::save),
                saving("villager-trades", new VillagerTradeParser(), d -> new VillagerTradeDefinitionWriter(d)::save));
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
