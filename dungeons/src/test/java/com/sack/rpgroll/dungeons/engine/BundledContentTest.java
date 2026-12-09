package com.sack.rpgroll.dungeons.engine;

import com.sack.rpgroll.dungeons.core.DungeonDefinition;
import com.sack.rpgroll.dungeons.core.DungeonLootEntry;
import com.sack.rpgroll.dungeons.core.DungeonParser;
import com.sack.rpgroll.dungeons.core.DungeonRoom;
import com.sack.rpgroll.dungeons.core.DungeonValidator;
import com.sack.rpgroll.dungeons.core.LootType;
import com.sack.rpgroll.dungeons.registry.BuiltinDungeonActions;
import com.sack.rpgroll.dungeons.natural.NaturalDefinition;
import com.sack.rpgroll.dungeons.natural.NaturalParser;
import com.sack.rpgroll.dungeons.natural.NaturalValidator;
import com.sack.rpgroll.dungeons.natural.Naturals;
import com.sack.rpgroll.dungeons.structure.StructureDefinition;
import com.sack.rpgroll.dungeons.structure.StructureParser;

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
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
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
                    fx.actions::knows, BundledContentTest::templateSize, 1024);
            assertEquals(List.of(), validator.validate(definition).stream()
                    .map(problem -> problem.key() + " " + List.of(problem.args())).toList());
        }

        for (DungeonLootEntry entry : definition.loot()) {
            if (entry.type() == LootType.COMMAND) {
                assertTrue(entry.reference().contains("{player}"), entry.reference());
            }
        }
    }

    /** Ancho, alto y largo de una plantilla de recursos, leídos de la lista {@code size} del .nbt. */
    static Optional<int[]> templateSize(DungeonDefinition definition) {
        Path file = Path.of("src/main/resources/instances/templates", definition.instance().template());
        if (!Files.isRegularFile(file)) {
            return Optional.empty();
        }
        try (var in = new java.util.zip.GZIPInputStream(Files.newInputStream(file))) {
            byte[] nbt = in.readAllBytes();
            byte[] marker = { 9, 0, 4, 's', 'i', 'z', 'e', 3, 0, 0, 0, 3 };
            for (int i = 0; i + marker.length + 12 <= nbt.length; i++) {
                if (java.util.Arrays.equals(nbt, i, i + marker.length, marker, 0, marker.length)) {
                    var size = java.nio.ByteBuffer.wrap(nbt, i + marker.length, 12);
                    return Optional.of(new int[] { size.getInt(), size.getInt(), size.getInt() });
                }
            }
            return Optional.empty();
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static DungeonDefinition bundled(String id) {
        return new DungeonParser().parse(YamlConfiguration.loadConfiguration(
                new File("src/main/resources/dungeons/" + id + ".yml")));
    }

    @Test
    void trialOfAshIsInstancedAndPlayable() {

        DungeonDefinition definition = bundled("trial_of_ash");

        assertTrue(definition.instanced());
        assertEquals(Optional.of(List.of(25, 12, 41)),
                templateSize(definition).map(size -> List.of(size[0], size[1], size[2])));
        try (EngineFixture fx = new EngineFixture()) {
            BuiltinDungeonActions.registerAll(fx.actions, mock(Plugin.class));
            DungeonValidator validator = new DungeonValidator(mob -> true, world -> true, item -> true,
                    fx.actions::knows, BundledContentTest::templateSize, 1024);
            assertEquals(List.of(), validator.validate(definition).stream().filter(p -> p.blocking())
                    .map(problem -> problem.key() + " " + List.of(problem.args())).toList());
        }
        for (DungeonRoom room : definition.rooms()) {
            assertTrue(definition.bounds().containsBlock(room.entryPoint()), room.id());
        }
        assertTrue(definition.bounds().containsBlock(definition.lobbyPoint()));
    }

    @Test
    void goblinDenStaysFixed() {
        assertFalse(bundled("goblin_den").instanced());
        assertNull(bundled("goblin_den").instance());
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

    /** La ruina natural de fábrica: la estructura, la natural que la usa y que pase su propia validación. */
    @Test
    void forgottenCryptIsComplete() {

        StructureDefinition crypt = new StructureParser()
                .parse(YamlConfiguration.loadConfiguration(new File("src/main/resources/structures/forgotten_crypt.yml")));
        assertEquals(List.of(21, 12, 21), List.of(crypt.width(), crypt.height(), crypt.depth()));
        assertFalse(crypt.palette().containsValue(null));
        long chests = crypt.layers().stream().flatMap(List::stream).flatMapToInt(String::chars)
                .mapToObj(c -> crypt.palette().get((char) c))
                .filter(state -> state != null && state.startsWith("minecraft:chest[")).count();
        assertEquals(3, chests);

        NaturalDefinition natural = new NaturalParser()
                .parse(YamlConfiguration.loadConfiguration(new File("src/main/resources/naturals/forgotten_crypt.yml")));
        NaturalDefinition expected = Naturals.crypt();
        assertEquals(crypt.id(), natural.structureId());
        assertEquals(expected.biomes(), natural.biomes());
        assertEquals(List.of(expected.spacing(), expected.separation()), List.of(natural.spacing(), natural.separation()));
        assertEquals(expected.placement(), natural.placement());
        // bury la cubre entera de tierra y la escalera acaba contra la roca; beard_thin la asienta sin taparla.
        assertEquals(NaturalDefinition.Terrain.BEARD_THIN, natural.terrain());
        assertEquals(expected.avoid(), natural.avoid());
        assertEquals(expected.guardians(), natural.guardians());
        assertEquals(expected.lootTable(), natural.lootTable());
        assertEquals(-1, natural.respawnMillis());

        NaturalValidator validator = new NaturalValidator(id -> Optional.of(crypt), s -> true, b -> true, s -> true,
                m -> true, e -> true, l -> true, d -> new int[] { d.width(), d.height(), d.depth() });
        assertEquals(List.of(), validator.validate(natural));
    }
}
