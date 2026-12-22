package com.sack.rpgroll.mobs.encounter;

import com.sack.rpgroll.mobs.encounter.EncounterDefinition.Time;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EncounterParserTest {

    static final String MINIMAL = """
            id: guardian
            mob: forest_guardian
            altar: {center: MOSSY_COBBLESTONE, corners: oak_log}
            offering: {item: GOLDEN_APPLE}
            """;

    static EncounterDefinition parse(String yaml) {
        YamlConfiguration config = new YamlConfiguration();
        try {
            config.loadFromString(yaml);
        } catch (Exception e) {
            throw new AssertionError(e);
        }
        return new EncounterParser().parse(config);
    }

    @Test
    void readsEveryKey() {
        assertEquals(new EncounterDefinition("king", "crypt_king", "SKELETON_SKULL", "CHISELED_DEEPSLATE", "BONE_BLOCK", "GOLD_BLOCK", 4,
                Set.of("lush_caves", "forest"), -60, 0, Time.NIGHT, Set.of("cripta"), 18, 4, "FLAME", 0.5, 90_000, 7.5, true),
                parse("""
                        id: king
                        mob: crypt_king
                        icon: skeleton_skull
                        altar: {center: chiseled_deepslate, corners: BONE_BLOCK}
                        offering: {item: GOLD_BLOCK, amount: 4}
                        biomes: [LUSH_CAVES, minecraft:forest]
                        min-y: -60
                        max-y: 0
                        time: night
                        regions: [cripta]
                        arena: {radius: 18, min-open-height: 4, particle: FLAME}
                        health-per-extra-player: 0.5
                        player-cooldown: 1.5m
                        min-contribution: 7.5
                        allow-protected: true
                        """));
    }

    @Test
    void missingKeysUseDefaults() {
        assertEquals(new EncounterDefinition("guardian", "forest_guardian", "MOSSY_COBBLESTONE", "MOSSY_COBBLESTONE", "OAK_LOG",
                "GOLDEN_APPLE", 1, Set.of(), null, null, Time.ANY, Set.of(), 20, 5, "SOUL_FIRE_FLAME", 0.6, 1_800_000, 5, false),
                parse(MINIMAL));
    }

    @Test
    void needsMobAltarAndOffering() {
        for (String key : new String[] {"id", "mob", "altar", "offering"}) {
            String without = MINIMAL.lines().filter(line -> !line.startsWith(key)).reduce("", (a, b) -> a + b + "\n");
            assertTrue(assertThrows(IllegalArgumentException.class, () -> parse(without), key).getMessage()
                    .contains(key), key);
        }
    }

}
