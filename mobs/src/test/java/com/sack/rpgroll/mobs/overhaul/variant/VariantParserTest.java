package com.sack.rpgroll.mobs.overhaul.variant;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VariantParserTest {

    private static final String SWAMP = """
            id: swamp_creeper
            entity: CREEPER
            family: creeper
            display-name: "&2Creeper del lodazal"
            conditions:
              biomes: ["minecraft:swamp", "minecraft:mangrove_swamp"]
            spawn:
              replacement_chance: 0.15
              reasons: [NATURAL]
            stats:
              health: 24
              movement_multiplier: 1.05
            abilities: [poison_cloud]
            loot-table: swamp_creeper_rewards
            model:
              id: rpgroll_swamp_creeper
              fallback-particle: SPORE_BLOSSOM_AIR
            bestiary:
              rarity: uncommon
            """;

    private final VariantParser parser = new VariantParser();

    private static YamlConfiguration load(String yaml) {
        YamlConfiguration config = new YamlConfiguration();
        try {
            config.loadFromString(yaml);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        return config;
    }

    @Test
    void parsesSwampCreeperExample() {
        VariantDefinition v = parser.parse(load(SWAMP));

        assertEquals("swamp_creeper", v.id());
        assertEquals("CREEPER", v.entityType());
        assertEquals("creeper", v.family());
        assertTrue(v.conditions().biomes().contains("minecraft:swamp"));
        assertEquals(0.15, v.spawn().replacementChance(), 1e-9);
        assertEquals(Set.of("NATURAL"), v.spawn().reasons());
        assertEquals(24.0, v.stats().get("health"), 1e-9);
        assertEquals(1.05, v.multipliers().get("movement"), 1e-9);
        assertEquals(List.of("poison_cloud"), v.abilities());
        assertEquals("swamp_creeper_rewards", v.lootTable());
        assertEquals("rpgroll_swamp_creeper", v.model().modelEngineId());
        assertEquals("SPORE_BLOSSOM_AIR", v.fallbackParticle());
        assertEquals("uncommon", v.bestiaryRarity());
        assertTrue(v.warnings().isEmpty());
    }

    @Test
    void missingEntityThrows() {
        assertThrows(IllegalArgumentException.class, () -> parser.parse(load("id: x")));
    }

    @Test
    void missingIdThrows() {
        assertThrows(IllegalArgumentException.class, () -> parser.parse(load("entity: CREEPER")));
    }

    @Test
    void percentChanceIsClampedAndWarned() {
        VariantDefinition v = parser.parse(load("""
                id: x
                entity: CREEPER
                spawn:
                  replacement_chance: 15
                """));

        assertEquals(1.0, v.spawn().replacementChance(), 1e-9);
        assertTrue(v.warnings().stream().anyMatch(w -> w.contains("replacement_chance")));
    }

    @Test
    void defaultReasons() {
        VariantDefinition v = parser.parse(load("id: x\nentity: creeper"));

        assertEquals(Set.of("NATURAL", "CHUNK_GEN", "PATROL", "RAID", "REINFORCEMENTS"), v.spawn().reasons());
        assertEquals("CREEPER", v.entityType());
    }

    private VariantDefinition rolling(String entity, String roll) {
        return parser.parse(load("id: x\nentity: " + entity + "\nspawn: {replacement_chance: 0.1" + roll + "}"));
    }

    @Test
    void rollDefaultsToHerdForAnimals() {
        assertTrue(rolling("COW", "").spawn().herd());
        assertFalse(rolling("CREEPER", "").spawn().herd());
        assertFalse(rolling("COW", ", roll: each").spawn().herd());
        assertTrue(rolling("CREEPER", ", roll: HERD").spawn().herd());
    }

    @Test
    void unknownRollWarns() {
        VariantDefinition v = rolling("COW", ", roll: manada");
        assertTrue(v.spawn().herd());
        assertTrue(v.warnings().stream().anyMatch(w -> w.contains("roll")), v.warnings().toString());
    }

    /** Los hoglins con variante de la 1.4.0 siguen teniendo crías vanilla. */
    @Test
    void onlyAnimalsInheritByDefault() {
        assertTrue(parser.parse(load("id: x\nentity: COW")).rules().inherit());
        assertFalse(parser.parse(load("id: x\nentity: COW\ninherit: false")).rules().inherit());
        assertFalse(parser.parse(load("id: x\nentity: HOGLIN")).rules().inherit());
        assertTrue(parser.parse(load("id: x\nentity: HOGLIN\ninherit: true")).rules().inherit());
    }

    @Test
    void theModelSaysItsBabyScaleAndItsWool() {
        VariantRules plain = parser.parse(load("id: x\nentity: SHEEP")).rules();
        assertEquals(0.5, plain.babyScale());
        assertEquals(Set.of(), plain.woolBones());

        VariantDefinition v = parser.parse(load(
                "id: x\nentity: SHEEP\nmodel: {baby-scale: 0.7, wool-bones: [wool, wool_neck]}"));
        assertEquals(0.7, v.rules().babyScale());
        assertEquals(Set.of("wool", "wool_neck"), v.rules().woolBones());
        assertEquals(v.rules().woolBones(), FaunaSettings.OFF.apply(v).rules().woolBones());
        assertEquals(0.7, FaunaSettings.OFF.apply(v).rules().babyScale());

        VariantDefinition wrong = parser.parse(load("id: x\nentity: SHEEP\nmodel: {baby-scale: 0}"));
        assertEquals(0.5, wrong.rules().babyScale());
        assertEquals(1, wrong.warnings().size());
    }

    @Test
    void foodIsAListOfItems() {
        VariantDefinition v = parser.parse(load("id: x\nentity: COW\nfood: [sweet_berries, TRIGO]"));
        assertEquals(Set.of(org.bukkit.Material.SWEET_BERRIES), v.rules().food());
        assertTrue(v.warnings().stream().anyMatch(w -> w.contains("TRIGO")), v.warnings().toString());
    }

    @Test
    void hourRangeParsed() {
        VariantDefinition v = parser.parse(load("""
                id: x
                entity: CREEPER
                conditions:
                  hour: "19-6"
                """));

        assertEquals(19, v.conditions().hourMin());
        assertEquals(6, v.conditions().hourMax());
    }

    /** Sin min-y/max-y la altura no filtra, tampoco en mundos más altos que el vanilla. */
    @Test
    void noHeightMeansAnyHeight() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("id", "v");
        yaml.set("entity", "CREEPER");
        yaml.set("conditions.worlds", java.util.List.of("alto"));
        VariantConditions c = new VariantParser().parse(yaml).conditions();
        assertTrue(c.minY() <= -512 && c.maxY() >= 1024, c.minY() + ".." + c.maxY());
        assertTrue(VariantConditions.none().minY() <= -512 && VariantConditions.none().maxY() >= 1024);
    }

    private VariantDefinition deer(String more) {
        return parser.parse(load("{id: deer, entity: COW, original: true, model: {id: rpgroll_deer}" + more + "}"));
    }

    @Test
    void anOriginalIsNotFauna() {
        assertTrue(deer("").original());
        assertFalse(deer("").fauna());
        assertEquals(VariantGroup.ORIGINAL, deer("").group());
        assertEquals(VariantGroup.FAUNA, parser.parse(load("{id: v, entity: COW}")).group());
        assertEquals(VariantGroup.HOSTILE, parser.parse(load(SWAMP)).group());
    }

    /** Un ciervo no suelta cuero de vaca además de lo suyo. */
    @Test
    void originalLootReplacesByDefault() {
        assertTrue(deer("").replaceVanillaLoot());
        assertFalse(deer(", replace-vanilla-loot: false").replaceVanillaLoot());
        assertFalse(parser.parse(load(SWAMP)).replaceVanillaLoot());
    }

    /** Ni una vaca sale ciervo ni un zombi que se ahoga sale cocodrilo. */
    @Test
    void originalsNeverReplace() {
        VariantDefinition swamp = parser.parse(load(SWAMP));
        assertEquals(java.util.Map.of("CREEPER", List.of(swamp)), VariantManager.index(List.of(swamp, deer(""))));
    }

    /** Con la de su base gastaría el tope por especie de las vacas, y ellas el suyo. */
    @Test
    void anOriginalIsItsOwnFamily() {
        assertEquals("deer", deer("").family());
        assertEquals("cervid", deer(", family: cervid").family());
        assertEquals("cow", parser.parse(load("{id: v, entity: COW}")).family());
    }
}
