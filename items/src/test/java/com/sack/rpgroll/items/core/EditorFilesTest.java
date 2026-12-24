package com.sack.rpgroll.items.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** Guardar desde el editor no puede perder nada del archivo ni crear otro con el mismo id. */
class EditorFilesTest {

    private static final Path SHIPPED = Path.of("src/main/resources/packs");

    @TempDir
    Path packs;

    @Test
    void savingKeepsEveryShippedItem() throws IOException {
        List<Path> shipped;
        try (Stream<Path> files = Files.walk(SHIPPED)) {
            shipped = files.filter(file -> file.toString().endsWith(".yml")).toList();
        }
        assertFalse(shipped.isEmpty());
        for (Path file : shipped) {
            ItemDefinition item = parse(file);
            // En otra carpeta y con otro nombre que los que diría el ítem.
            Path loaded = Files.createDirectories(packs.resolve("otra/dentro")).resolve("x" + file.getFileName());
            YamlConfiguration translated = read(file);
            translated.set("translations.en.display-name", "In English");
            translated.save(loaded.toFile());

            File target = ItemFiles.of(packs.toFile(), item.pack(), item.id());
            assertEquals(loaded.toFile(), target, file.toString());
            new ItemDefinitionWriter().save(item, target, "es");

            assertEquals(item, parse(loaded), file.toString());
            assertEquals("In English", read(loaded).getString("translations.en.display-name"), file.toString());
        }
    }

    @Test
    void inATranslatedServerTheEditGoesToItsLanguage() throws IOException {
        Path file = Files.writeString(packs.resolve("a.yml"), """
                id: a
                material: PAPER
                display-name: Espada
                translations:
                  en:
                    display-name: Sword
                """);
        ItemDefinition edited = item("a", List.of());
        new ItemDefinitionWriter().save(edited, file.toFile(), "en");
        assertEquals("Espada", read(file).getString("display-name"));
        assertEquals("a", read(file).getString("translations.en.display-name"));
    }

    @Test
    void aNewItemGoesToItsPackAndAnUpgradeWithoutStatsIsKept() throws IOException {
        File target = ItemFiles.of(packs.toFile(), "espadas", "nueva");
        assertEquals(packs.resolve("espadas/nueva.yml").toFile(), target);
        ItemDefinition item = item("nueva", List.of(new UpgradeLevel(1, Map.of(), null, null, 0, null, 0)));
        new ItemDefinitionWriter().save(item, target, "es");
        assertEquals(item, parse(target.toPath()));
    }

    @Test
    void anIdIsAlsoAFileName() {
        assertTrue(ItemFiles.isId("espada_larga-2"));
        for (String id : List.of("", "../x", "_oculta", "a.b", "con espacio")) {
            assertFalse(ItemFiles.isId(id), id);
        }
    }

    private static ItemDefinition item(String id, List<UpgradeLevel> upgrades) {
        return new ItemDefinition(id, "espadas", Material.PAPER, id, null, null, null, null, null, false, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null, upgrades, null, 0, 0, null);
    }

    private static ItemDefinition parse(Path file) {
        return new ItemParser().parse(read(file));
    }

    private static YamlConfiguration read(Path file) {
        return YamlConfiguration.loadConfiguration(file.toFile());
    }
}
