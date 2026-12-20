package com.sack.rpgroll.mobs.overhaul.variant;

import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** En un animal vanilla, una variante solo cambia el aspecto y el botín mientras config.yml no encienda lo demás. */
class FaunaSettingsTest {

    private static YamlConfiguration yaml(String text) throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString(text);
        return yaml;
    }

    private static VariantDefinition variant(String entity) throws Exception {
        return new VariantParser().parse(yaml("""
                id: v
                entity: %s
                stats: {health: 30, movement_multiplier: 1.2}
                resistances: {FIRE: 0.5}
                abilities: [poison_cloud]
                traits: [ambush]
                hide: {in-water: true}
                forbid: [BABY]
                loot-table: v_rewards
                model: {id: rpgroll_v}
                """.formatted(entity)));
    }

    @Test
    void faunaIsWhatIsNotAnEnemy() {
        for (String type : List.of("COW", "SQUID", "BAT", "POLAR_BEAR", "IRON_GOLEM")) {
            assertTrue(VariantDefinition.fauna(type), type);
        }
        for (String type : List.of("ZOMBIE", "HOGLIN", "PIGLIN", "SLIME", "GHAST", "SHULKER", "PHANTOM", "WARDEN",
                "NADA")) {
            assertFalse(VariantDefinition.fauna(type), type);
        }
    }

    @Test
    void everythingIsOffWithoutTheSection() throws Exception {
        assertEquals(FaunaSettings.OFF, FaunaSettings.from(null));
        assertEquals(new FaunaSettings(true, false, true, false),
                FaunaSettings.from(yaml("{replace: true, skills: true}")));
    }

    @Test
    void mechanicsAreOffByDefault() throws Exception {
        VariantDefinition cow = FaunaSettings.OFF.apply(variant("COW"));
        assertEquals(Map.of(), cow.stats());
        assertEquals(Map.of(), cow.multipliers());
        assertEquals(Map.of(), cow.resistances());
        assertEquals(List.of(), cow.abilities());
        assertEquals(List.of(), cow.traits());
        assertNull(cow.rules().hide());
        assertEquals("v_rewards", cow.lootTable());
        assertEquals("rpgroll_v", cow.model().modelEngineId());
    }

    /** Lo prohibido protege al animal (sin crías, sin jinete): no es una mecánica que encender. */
    @Test
    void forbidSurvives() throws Exception {
        assertEquals(Set.of(Forbid.BABY), FaunaSettings.OFF.apply(variant("COW")).rules().forbid());
    }

    @Test
    void eachSwitchKeepsOnlyItsPart() throws Exception {
        VariantDefinition stats = new FaunaSettings(false, true, false, false).apply(variant("COW"));
        assertEquals(Map.of("health", 30.0), stats.stats());
        assertEquals(Map.of("movement", 1.2), stats.multipliers());
        assertEquals(1, stats.resistances().size());
        assertEquals(List.of(), stats.traits());

        VariantDefinition skills = new FaunaSettings(false, false, true, false).apply(variant("COW"));
        assertEquals(Map.of(), skills.stats());
        assertEquals(List.of("poison_cloud"), skills.abilities());
        assertEquals(List.of("ambush"), skills.traits());
        assertTrue(skills.rules().hide() != null);
    }

    @Test
    void ownFoodNeedsItsSwitch() throws Exception {
        VariantDefinition cow = new VariantParser().parse(yaml("{id: v, entity: COW, food: [APPLE], inherit: false}"));
        assertEquals(Set.of(), FaunaSettings.OFF.apply(cow).rules().food());
        assertFalse(FaunaSettings.OFF.apply(cow).rules().inherit());
        assertEquals(Set.of(Material.APPLE), new FaunaSettings(false, false, false, true).apply(cow).rules().food());
    }

    @Test
    void hostilesAreNotTouched() throws Exception {
        VariantDefinition zombie = variant("ZOMBIE");
        assertSame(zombie, FaunaSettings.OFF.apply(zombie));
    }

    /** Una original no es un animal vanilla: sin sus stats y habilidades no es nada. */
    @Test
    void faunaSwitchesDoNotTouchOriginals() throws Exception {
        VariantDefinition deer = new VariantParser().parse(yaml("""
                {id: deer, entity: COW, original: true, stats: {health: 14}, traits: [flee], model: {id: rpgroll_deer}}
                """));
        assertFalse(deer.fauna());
        assertEquals(VariantGroup.ORIGINAL, deer.group());
        assertSame(deer, FaunaSettings.OFF.apply(deer));
    }
}
