package com.sack.rpgroll.enchantments.core;

import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.EquipmentSlot;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EnchantmentParserTest {

    private final EnchantmentParser parser = new EnchantmentParser();

    private YamlConfiguration configFrom(String yaml) {
        YamlConfiguration config = new YamlConfiguration();
        try {
            config.loadFromString(yaml);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        return config;
    }

    @Test
    void parseThrowsWhenIdMissing() {
        YamlConfiguration config = configFrom("display-name: Sharpness");

        assertThrows(IllegalArgumentException.class, () -> parser.parse(config));
    }

    @Test
    void parseAppliesDefaultsWhenOptionalBlocksMissing() {
        YamlConfiguration config = configFrom("""
                id: sharpness
                effects:
                  - HEAL
                """);

        CustomEnchantment enchantment = parser.parse(config);

        assertEquals("sharpness", enchantment.displayName());
        assertEquals(Rarity.COMMON, enchantment.rarity());
        assertEquals(1, enchantment.maxLevel());
        assertTrue(enchantment.categories().isEmpty());
        assertTrue(enchantment.allowedItems().isEmpty());
        assertTrue(enchantment.conflicts().isEmpty());
        assertTrue(enchantment.triggers().isEmpty());
        assertEquals(100.0, enchantment.chance());
    }

    @Test
    void parseFallsBackToCommonRarityForInvalidValue() {
        YamlConfiguration config = configFrom("""
                id: sharpness
                rarity: not-a-rarity
                effects:
                  - HEAL
                """);

        assertEquals(Rarity.COMMON, parser.parse(config).rarity());
    }

    @Test
    void parseReadsRarityCaseInsensitively() {
        YamlConfiguration config = configFrom("""
                id: sharpness
                rarity: legendary
                effects:
                  - HEAL
                """);

        assertEquals(Rarity.LEGENDARY, parser.parse(config).rarity());
    }

    @Test
    void parseIgnoresInvalidMaterialsAndCategories() {
        YamlConfiguration config = configFrom("""
                id: sharpness
                categories:
                  - WEAPON
                  - not-a-category
                allowed-items:
                  - DIAMOND_SWORD
                  - NOT_A_MATERIAL
                effects:
                  - HEAL
                """);

        CustomEnchantment enchantment = parser.parse(config);

        assertEquals(1, enchantment.categories().size());
        assertTrue(enchantment.categories().contains(EnchantCategory.WEAPON));
        assertEquals(1, enchantment.allowedItems().size());
        assertTrue(enchantment.allowedItems().contains(Material.DIAMOND_SWORD));
    }

    @Test
    void parseUppercasesConflicts() {
        YamlConfiguration config = configFrom("""
                id: sharpness
                conflicts:
                  - smite
                effects:
                  - HEAL
                """);

        assertTrue(parser.parse(config).conflicts().contains("SMITE"));
    }

    @Test
    void parseIgnoresInvalidTriggers() {
        YamlConfiguration config = configFrom("""
                id: sharpness
                trigger:
                  - PLAYER_ATTACK
                  - not-a-trigger
                effects:
                  - HEAL
                """);

        assertEquals(1, parser.parse(config).triggers().size());
        assertTrue(parser.parse(config).triggers().contains(Trigger.PLAYER_ATTACK));
    }

    @Test
    void parseChanceAcceptsPercentSuffix() {
        YamlConfiguration config = configFrom("""
                id: sharpness
                chance: 25%
                effects:
                  - HEAL
                """);

        assertEquals(25.0, parser.parse(config).chance());
    }

    @Test
    void parseChanceAcceptsPlainNumber() {
        YamlConfiguration config = configFrom("""
                id: sharpness
                chance: 40
                effects:
                  - HEAL
                """);

        assertEquals(40.0, parser.parse(config).chance());
    }

    @Test
    void parseChanceFallsBackTo100OnInvalidValue() {
        YamlConfiguration config = configFrom("""
                id: sharpness
                chance: not-a-number
                effects:
                  - HEAL
                """);

        assertEquals(100.0, parser.parse(config).chance());
    }

    @Test
    void parseLevelsCollectsNumericDataPerLevelAndSkipsInvalidKeys() {
        YamlConfiguration config = configFrom("""
                id: sharpness
                max-level: 3
                levels:
                  '1':
                    damage: 2
                  '2':
                    damage: 4.5
                  not-a-number:
                    damage: 99
                effects:
                  - HEAL
                """);

        CustomEnchantment enchantment = parser.parse(config);

        assertEquals(2.0, enchantment.levelData(1).get("damage"));
        assertEquals(4.5, enchantment.levelData(2).get("damage"));
        assertTrue(enchantment.levelData(99).isEmpty());
    }

    @Test
    void parseSimpleStringEffectsResolveByEffectTypeName() {
        YamlConfiguration config = configFrom("""
                id: sharpness
                effects:
                  - DAMAGE
                  - not-a-real-effect
                """);

        CustomEnchantment enchantment = parser.parse(config);

        assertEquals(1, enchantment.effects().size());
        assertEquals(EnchantEffectType.DAMAGE, enchantment.effects().get(0).type());
    }

    @Test
    void parseDetailedEffectsReadTypeAndParams() {
        YamlConfiguration config = configFrom("""
                id: sharpness
                effects:
                  - type: DAMAGE
                    amount: 5
                """);

        CustomEnchantment enchantment = parser.parse(config);

        EnchantEffect effect = enchantment.effects().get(0);
        assertEquals(EnchantEffectType.DAMAGE, effect.type());
        assertEquals("5", effect.param("amount", "0"));
    }

    @Test
    void parseDetailedEffectSkippedWhenTypeMissingOrInvalid() {
        YamlConfiguration config = configFrom("""
                id: sharpness
                effects:
                  - amount: 5
                  - type: not-a-type
                    amount: 5
                  - DAMAGE
                """);

        CustomEnchantment enchantment = parser.parse(config);

        assertEquals(1, enchantment.effects().size());
    }

    @Test
    void parseThrowsWhenNoEffectsResolve() {
        YamlConfiguration config = configFrom("""
                id: sharpness
                effects:
                  - not-a-real-effect
                """);

        assertThrows(IllegalArgumentException.class, () -> parser.parse(config));
    }

    @Test
    void parsesFormulasCooldownSlotsAndExtraAbilities() {
        CustomEnchantment enchantment = parser.parse(configFrom("""
                id: mixed
                max-level: 3
                chance: "10 + {level} * 5"
                cooldown: 4
                description: "Una línea"
                slots: [OFF_HAND]
                trigger: [PLAYER_ATTACK]
                effects:
                  - type: HEAL
                    conditions: ["level > 1", "time == NIGHT"]
                abilities:
                  - trigger: [ENTITY_KILL]
                    chance: 50%
                    effects: [LIGHTNING]
                """));

        assertEquals("10 + {level} * 5", enchantment.extras().chance());
        assertEquals(List.of("Una línea"), enchantment.extras().description());
        assertEquals(Set.of(EquipmentSlot.OFF_HAND), enchantment.extras().slots());
        assertEquals(2, enchantment.allAbilities().size());
        assertEquals("4", enchantment.allAbilities().get(0).cooldown());
        assertEquals("50", enchantment.allAbilities().get(1).chance());
        assertEquals("level > 1 && time == NIGHT", enchantment.effects().get(0).param("conditions", ""));
    }

    @Test
    void reportsWhatItIgnores() {
        List<String> problems = EnchantmentParser.problems(configFrom("""
                id: bad
                categories: [WEAPON, SWROD]
                trigger: [PLAYER_ATACK]
                effects:
                  - type: HEEL
                abilities:
                  - effects: [HEAL]
                """));

        assertEquals(4, problems.size(), problems.toString());
    }

    @Test
    void savingAndReadingKeepsEverything(@TempDir File folder) {
        CustomEnchantment original = parser.parse(YamlConfiguration.loadConfiguration(
                new File("src/main/resources/enchantments/_reference_full.yml")));

        new EnchantmentDefinitionWriter(folder, Logger.getAnonymousLogger()).save(original);

        assertEquals(original, parser.parse(
                YamlConfiguration.loadConfiguration(new File(folder, original.id() + ".yml"))));
    }

    @Test
    void levelsWithoutDataUseThePreviousOne() {
        CustomEnchantment enchantment = parser.parse(configFrom("""
                id: raised
                max-level: 5
                levels:
                  1: {amount: 1}
                  3: {amount: 3}
                effects: [HEAL]
                """));

        assertEquals(1.0, enchantment.dataFor(2).get("amount"));
        assertEquals(3.0, enchantment.dataFor(5).get("amount"));
    }
}
