package com.sack.rpgroll.mobs.overhaul.elite;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EliteParserTest {

    static EliteDefinition elite(String yaml) {
        YamlConfiguration config = new YamlConfiguration();
        try {
            config.loadFromString(yaml);
        } catch (org.bukkit.configuration.InvalidConfigurationException e) {
            throw new IllegalArgumentException(e);
        }
        return new EliteParser().parse(config);
    }

    @Test
    void readsEveryKey() {
        EliteDefinition e = elite("""
                id: vampiric
                name: "&cVampírico"
                weight: 10
                exclude-entities: [creeper]
                no-model: true
                add: {armor: 6}
                multipliers: {movement: 1.25}
                damage: 1.2
                resistances: {fire: 50}
                heals-per-second: 1.5
                abilities: [elite_vampiric]
                traits: [elite_regen]
                particle: DAMAGE_INDICATOR
                """);
        assertEquals("vampiric", e.id());
        assertEquals("&cVampírico", e.name());
        assertEquals(10, e.weight());
        assertEquals(Set.of("CREEPER"), e.excludeEntities());
        assertTrue(e.noModel());
        assertEquals(Map.of("armor", 6.0), e.add());
        assertEquals(Map.of("movement", 1.25), e.multipliers());
        assertEquals(1.2, e.damage());
        assertEquals(1.5, e.healsPerSecond());
        assertEquals("DAMAGE_INDICATOR", e.particle());
        assertEquals("elite:vampiric", e.behavior().id());
        assertEquals(List.of("elite_vampiric"), e.behavior().abilities());
        assertEquals(List.of("elite_regen"), e.behavior().traits());
        assertEquals(Map.of("fire", 50.0), e.behavior().resistances());
        assertTrue(e.behavior().warnings().isEmpty());
    }

    @Test
    void onlyTheIdIsNeeded() {
        EliteDefinition e = elite("id: plain");
        assertEquals("plain", e.name());
        assertEquals(1, e.weight());
        assertEquals(1, e.damage());
        assertEquals(0, e.healsPerSecond());
        assertThrows(IllegalArgumentException.class, () -> elite("name: x"));
    }

    @Test
    void resistanceIsCappedAt80() {
        EliteDefinition e = elite("id: x\nresistances: {fire: 95, ice: 80}");
        assertEquals(Map.of("fire", 80.0, "ice", 80.0), e.behavior().resistances());
        assertEquals(1, e.behavior().warnings().size());
    }

    @Test
    void excludesByEntityAndModel() {
        EliteDefinition e = elite("id: x\nexclude-entities: [CREEPER]\nno-model: true");
        assertFalse(e.allows("CREEPER", false));
        assertFalse(e.allows("ZOMBIE", true));
        assertTrue(e.allows("ZOMBIE", false));
        assertTrue(elite("id: y").allows("ZOMBIE", true));
    }

}
