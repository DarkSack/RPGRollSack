package com.sack.rpgroll.traders.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.traders.fakes.Shop;
import com.sack.rpgroll.traders.registry.ContentEditor.Folder;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

class ContentEditorTest {

    @TempDir
    Path data;
    final AtomicInteger reloads = new AtomicInteger();
    ContentEditor editor;

    @BeforeEach
    void setUp() {
        new Shop().copyTo(data);
        editor = new ContentEditor(data, reloads::incrementAndGet);
    }

    Path trader(String file) {
        return data.resolve("traders/" + file + ".yml");
    }

    Optional<String> rename(String id) {
        return editor.edit(Folder.TRADERS, id, c -> c.set("display-name", "&aOtro"));
    }

    @Test
    void onlyThatChangesAndTheCommentsStay() throws Exception {
        YamlConfiguration before = YamlConfiguration.loadConfiguration(trader("cave_goblin").toFile());
        assertEquals(Optional.empty(), rename("cave_goblin"));
        YamlConfiguration after = YamlConfiguration.loadConfiguration(trader("cave_goblin").toFile());
        assertEquals("&aOtro", after.getString("display-name"));
        before.set("display-name", "&aOtro");
        assertEquals(before.saveToString(), after.saveToString());
        assertTrue(Files.readString(trader("cave_goblin")).contains("# La misma cueva, otra ropa."));
        assertEquals(1, reloads.get());
        try (Stream<Path> files = Files.list(data.resolve("traders"))) {
            assertTrue(files.allMatch(f -> f.toString().endsWith(".yml")), "quedó un temporal");
        }
    }

    /** Con cada archivo de fábrica: guardar no se come ninguna explicación. */
    @Test
    void noBundledFileLosesAComment() throws Exception {
        for (Folder folder : Folder.values()) {
            Path dir = data.resolve(folder.name().toLowerCase(Locale.ROOT));
            List<Path> files;
            try (Stream<Path> all = Files.list(dir)) {
                files = all.filter(f -> !f.getFileName().toString().startsWith("_")).toList();
            }
            for (Path f : files) {
                List<String> before = comments(f);
                String id = YamlConfiguration.loadConfiguration(f.toFile()).getString("id");
                assertEquals(Optional.empty(), editor.edit(folder, id, c -> c.set("level", null)), id);
                assertEquals(before, comments(f), id);
            }
        }
    }

    private static List<String> comments(Path file) throws IOException {
        return Files.readAllLines(file).stream().filter(l -> l.contains("#")).map(l -> l.substring(l.indexOf('#')).strip())
                .toList();
    }

    /** El archivo puede llamarse de otra forma que su id. */
    @Test
    void itIsFoundByItsId() throws Exception {
        Files.move(trader("farmer"), trader("el del campo"));
        assertEquals(Optional.empty(), rename("farmer"));
        assertTrue(Files.readString(trader("el del campo")).contains("&aOtro"));
        assertFalse(Files.exists(trader("farmer")));
        assertEquals(Optional.of("traders/el del campo.yml"), editor.file(Folder.TRADERS, "farmer"));
        assertTrue(rename("nadie").orElseThrow().contains("nadie"));
    }

    @Test
    void whatTheParserRejectsIsNotSaved() throws Exception {
        String before = Files.readString(trader("farmer"));
        Optional<String> error = editor.edit(Folder.TRADERS, "farmer", c -> c.set("level", 0));
        assertEquals("farmer: level debe ser 1 o más", error.orElseThrow());
        assertTrue(editor.edit(Folder.TRADES, "farmer_wheat", c -> c.set("price.base", Double.NaN)).orElseThrow()
                .contains("price.base"));
        assertTrue(editor.edit(Folder.TRADERS, "farmer", c -> c.set("id", "blacksmith")).isPresent());
        assertEquals(before, Files.readString(trader("farmer")));
        assertEquals(0, reloads.get());
    }

    @Test
    void aBrokenFileIsNotOverwritten() throws Exception {
        String broken = "id: farmer\ndisplay-name: \"sin cerrar\n";
        Files.writeString(trader("farmer"), broken);
        assertTrue(rename("farmer").orElseThrow().contains("farmer.yml"));
        assertTrue(editor.createTrader("farmer").isPresent());
        assertEquals(broken, Files.readString(trader("farmer")));
        assertEquals(0, reloads.get());
        assertEquals(Optional.empty(), rename("blacksmith"), "los demás se siguen pudiendo cambiar");
    }

    @ParameterizedTest
    @ValueSource(strings = {"farmer", "apagado", "otro_nombre", "_oculto", "con espacio", "../fuera", "Mayus", "", "ñ"})
    void badOrTakenIdsAreRefused(String id) throws Exception {
        Files.writeString(trader("otro_nombre"), "id: apagado\nenabled: false\n");
        long files = count();
        assertTrue(editor.createTrader(id).isPresent(), id);
        assertEquals(files, count());
        assertEquals(0, reloads.get());
    }

    private long count() throws IOException {
        try (Stream<Path> files = Files.walk(data)) {
            return files.count();
        }
    }

    @Test
    void creatingAndTurningOff() {
        assertEquals(Optional.empty(), editor.createTrader("nuevo"));
        assertTrue(enabled("nuevo"));
        assertEquals(Optional.empty(), editor.enable("nuevo", false));
        assertFalse(enabled("nuevo"));
        assertEquals(Optional.empty(), editor.enable("nuevo", true));
        assertTrue(enabled("nuevo"));
        assertEquals(3, reloads.get());
    }

    private boolean enabled(String id) {
        return new TraderParser().parse(YamlConfiguration.loadConfiguration(trader(id).toFile())).enabled();
    }

    /** Ni crea ni toca nada fuera de su carpeta, tampoco si el archivo existe. */
    @Test
    void anIdThatIsAPathTouchesNothing() throws Exception {
        Files.writeString(data.resolve("x.yml"), "id: x\ndisplay-name: Fuera\n");
        long before = count();
        for (String id : java.util.List.of("../x", "..", "a/b", "a\\b", "C:x", "", " ", "_x", "a".repeat(200), "x.yml", "ñ")) {
            assertTrue(editor.createTrader(id).isPresent(), id);
            assertTrue(rename(id).isPresent(), id);
            assertTrue(editor.enable(id, false).isPresent(), id);
        }
        assertEquals(before, count());
        assertEquals("id: x\ndisplay-name: Fuera\n", Files.readString(data.resolve("x.yml")));
        assertEquals(0, reloads.get());
    }
}
