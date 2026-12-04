package com.sack.rpgroll.dungeons.engine;

import com.sack.rpgroll.dungeons.core.DungeonDefinition;
import com.sack.rpgroll.dungeons.core.DungeonLootEntry;
import com.sack.rpgroll.dungeons.core.DungeonParser;
import com.sack.rpgroll.dungeons.core.DungeonValidator;
import com.sack.rpgroll.dungeons.core.LootType;
import com.sack.rpgroll.dungeons.registry.BuiltinDungeonActions;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/** Las mazmorras que se entregan (las del jar y las de los packs) y los textos de cada idioma. */
class BundledContentTest {

    static List<Path> dungeons() throws IOException {
        try (Stream<Path> own = Files.list(Path.of("src/main/resources/dungeons"));
                Stream<Path> packs = Files.walk(Path.of("../packs"))) {
            return Stream.concat(own, packs.filter(path -> path.getParent().endsWith("RPGRoll-Dungeons/dungeons")))
                    .filter(path -> path.toString().endsWith(".yml")).toList();
        }
    }

    @ParameterizedTest
    @MethodSource("dungeons")
    void everyDungeonWeShipPassesItsOwnCheck(Path file) {

        DungeonDefinition definition = new DungeonParser().parse(YamlConfiguration.loadConfiguration(file.toFile()));

        try (EngineFixture fx = new EngineFixture()) {
            BuiltinDungeonActions.registerAll(fx.actions, mock(Plugin.class));
            DungeonValidator validator = new DungeonValidator(mob -> true, world -> true, item -> true,
                    fx.actions::knows);
            assertEquals(List.of(), validator.validate(definition).stream()
                    .map(problem -> problem.key() + " " + List.of(problem.args())).toList());
        }

        for (DungeonLootEntry entry : definition.loot()) {
            if (entry.type() == LootType.COMMAND) {
                assertTrue(entry.reference().contains("{player}"), entry.reference());
            }
        }
    }

    private static Set<String> keys(String locale) {
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(new File("src/main/resources/lang/" + locale + ".yml"));
        return yaml.getKeys(true).stream().filter(key -> !yaml.isConfigurationSection(key))
                .collect(Collectors.toCollection(TreeSet::new));
    }

    @Test
    void theThreeLanguagesHaveTheSameTexts() {
        assertEquals(keys("es"), keys("en"));
        assertEquals(keys("es"), keys("pt_BR"));
    }

    /** Las claves van escritas a mano en el código: una que falte sale en el chat tal cual. */
    @Test
    void everyTextTheCodeAsksForExists() throws IOException {

        Set<String> known = keys("es");
        Set<String> missing = new TreeSet<>();
        Pattern direct = Pattern.compile("\"((?:command|engine)[.][a-z_.]+)\"");
        Pattern problem = Pattern.compile("new Problem[(][^,]+, \"([a-z-]+)\"");

        try (Stream<Path> sources = Files.walk(Path.of("src/main/java"))) {
            for (Path source : sources.filter(path -> path.toString().endsWith(".java")).toList()) {
                String code = Files.readString(source);
                direct.matcher(code).results().map(match -> match.group(1)).forEach(missing::add);
                problem.matcher(code).results().map(match -> "validate." + match.group(1)).forEach(missing::add);
            }
        }

        assertFalse(missing.isEmpty());
        missing.removeAll(known);
        assertEquals(Set.of(), missing);
    }
}
