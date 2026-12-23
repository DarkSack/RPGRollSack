package com.sack.rpgroll.effects.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Guardar desde el juego no puede perder nada del archivo ni crear otro con el mismo id. */
class EditorFilesTest {

    private static final String POISON = """
            id: poison
            display-name: "&2Veneno"
            icon: SPIDER_EYE
            color: DARK_GREEN
            category: SURVIVAL
            rarity: RARE
            description: "Quema por dentro."
            duration: 160
            priority: 3
            visible: false
            tags: [poison, debuff]
            conflicts: [blessing]
            stacking:
              mode: UPGRADE
              max-stacks: 4
              upgrade-to: hemorrhage
            conditions:
              - type: WORLD
                value: world
            components:
              - type: PERIODIC_DAMAGE
                trigger: ON_SECOND
                amount: 1
            translations:
              en:
                display-name: "&2Poison"
            """;

    @TempDir
    Path data;

    @BeforeEach
    void folder() throws IOException {
        Files.createDirectory(data.resolve("effects"));
    }

    @Test
    void savingKeepsEverythingItHad() throws Exception {
        write("poison.yml", POISON);
        EffectDefinition effect = effect("poison.yml");

        new EffectDefinitionWriter(data.toFile()).save(effect);

        assertEquals(effect, effect("poison.yml"));
        assertEquals("&2Poison", read("poison.yml").getString("translations.en.display-name"));
    }

    @Test
    void savingWritesOverTheFileItCameFrom() throws Exception {
        write("01-veneno.yml", POISON);

        new EffectDefinitionWriter(data.toFile()).save(effect("01-veneno.yml"));

        assertArrayEquals(new String[] { "01-veneno.yml" }, data.resolve("effects").toFile().list());
    }

    /** Los archivos con «_» no se cargan: uno con el mismo id es un ejemplo, no el efecto. */
    @Test
    void theExampleFileIsNotOverwritten() throws Exception {
        write("_ejemplo.yml", POISON);

        new EffectDefinitionWriter(data.toFile()).save(effect("_ejemplo.yml"));

        assertEquals("&2Poison", read("_ejemplo.yml").getString("translations.en.display-name"));
        assertEquals("poison", read("poison.yml").getString("id"));
    }

    private void write(String file, String yaml) throws IOException {
        Files.writeString(data.resolve("effects").resolve(file), yaml);
    }

    private EffectDefinition effect(String file) throws Exception {
        return new EffectParser().parse(read(file));
    }

    private YamlConfiguration read(String file) {
        return YamlConfiguration.loadConfiguration(data.resolve("effects").resolve(file).toFile());
    }
}
