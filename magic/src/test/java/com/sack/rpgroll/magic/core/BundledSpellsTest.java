package com.sack.rpgroll.magic.core;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BundledSpellsTest {

    private static final Path RESOURCES = Path.of("src/main/resources");
    /** Los que usan los jefes de Mobs. */
    private static final Set<String> CREATURES = Set.of("ice_spear", "spectral_wave", "void_rift");

    private static List<YamlConfiguration> yamls(Path folder) throws IOException {
        try (var files = Files.list(folder)) {
            return files.filter(file -> file.toString().endsWith(".yml"))
                    .map(file -> YamlConfiguration.loadConfiguration(file.toFile())).toList();
        }
    }

    private static Set<String> ids(Path folder) throws IOException {
        return yamls(folder).stream().map(yaml -> yaml.getString("id")).collect(Collectors.toSet());
    }

    @Test
    void everyBundledSpellIsSound() throws Exception {
        Set<String> schools = ids(RESOURCES.resolve("schools"));
        Set<String> visuals = ids(Path.of("../fx/src/main/resources/effects"));
        Set<String> effects = ids(Path.of("../effects/src/main/resources/effects"));
        List<String> seen = new ArrayList<>();
        for (YamlConfiguration yaml : yamls(RESOURCES.resolve("spells"))) {
            Spell spell = new SpellParser().parse(yaml);
            seen.add(spell.id());
            assertTrue(schools.contains(spell.schoolId()), spell.id() + ": " + spell.schoolId());
            for (SpellComponent component : spell.components()) {
                for (String key : List.of("particle", "trail-particle")) {
                    if (component.params().containsKey(key)) {
                        assertEquals(Void.class, Particle.valueOf(component.param(key, "")).getDataType(), spell.id());
                    }
                }
                if (component.type() == SpellComponentType.SOUND) {
                    Sound.class.getField(component.param("sound", ""));
                }
                if (component.params().containsKey("effect-id")) {
                    Set<String> known = component.type() == SpellComponentType.VISUAL ? visuals : effects;
                    assertTrue(known.contains(component.param("effect-id", "")), spell.id() + ": " + component);
                }
            }
        }
        assertTrue(seen.containsAll(CREATURES), seen.toString());
    }

    @Test
    void noPlayerGetsTheCreatureSpellsByUpdating() throws Exception {
        for (YamlConfiguration yaml : yamls(RESOURCES.resolve("grimoires"))) {
            Grimoire grimoire = new GrimoireParser().parse(yaml);
            CREATURES.forEach(id -> assertFalse(grimoire.toString().contains(id), grimoire.id() + ": " + id));
        }
    }

}
