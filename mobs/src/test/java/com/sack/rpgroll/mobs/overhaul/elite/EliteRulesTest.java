package com.sack.rpgroll.mobs.overhaul.elite;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EliteRulesTest {

    static EliteRules rules(String yaml) {
        YamlConfiguration config = new YamlConfiguration();
        try {
            config.loadFromString(yaml);
        } catch (org.bukkit.configuration.InvalidConfigurationException e) {
            throw new IllegalArgumentException(e);
        }
        return EliteRules.from(config);
    }

    @Test
    void readsANumberOrARange() {
        EliteRules rules = rules("""
                tiers:
                  raro: {chance: 25, count: 1}
                  galactico: {chance: 100, count: 2-3}
                forbidden:
                  - [Fiery, glacial]
                limits: {hit: 9, max-seconds: 30}
                """);
        assertEquals(new EliteRules.Tier(25, 1, 1), rules.tiers().get("raro"));
        assertEquals(new EliteRules.Tier(100, 2, 3), rules.tiers().get("galactico"));
        assertEquals(List.of(Set.of("fiery", "glacial")), rules.forbidden());
        assertEquals(new EliteRules.Limits(9, 1.6, 30, 2.0, 1.6), rules.limits());
    }

    @Test
    void aBadCountIsOne() {
        assertEquals(new EliteRules.Tier(100, 1, 1), rules("tiers: {raro: {count: muchos}}").tiers().get("raro"));
        assertEquals(new EliteRules.Tier(100, 2, 3), rules("tiers: {raro: {count: 3-2}}").tiers().get("raro"));
    }

    @Test
    void anUnknownTierHasNoElites() {
        assertNull(rules("tiers: {raro: {chance: 25, count: 1}}").tiers().get("legendario"));
    }

    @Test
    void missingFileUsesDefaults() {
        EliteRules rules = EliteRules.from(null);
        assertTrue(rules.tiers().isEmpty());
        assertTrue(rules.forbidden().isEmpty());
        assertEquals(new EliteRules.Limits(7, 1.6, 45, 2.0, 1.6), rules.limits());
    }

}
