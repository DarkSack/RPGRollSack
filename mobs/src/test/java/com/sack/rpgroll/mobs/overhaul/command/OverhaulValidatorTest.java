package com.sack.rpgroll.mobs.overhaul.command;

import com.sack.rpgroll.mobs.overhaul.variant.VanillaEntityCatalog;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantParser;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OverhaulValidatorTest {

    private static final String BASE = """
            id: swamp_creeper
            entity: CREEPER
            family: creeper
            abilities: [poison_cloud]
            loot-table: swamp_rewards
            """;

    private static YamlConfiguration load(String yaml) {
        YamlConfiguration config = new YamlConfiguration();
        try {
            config.loadFromString(yaml);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        return config;
    }

    private static VariantDefinition variant(String yaml) {
        return new VariantParser().parse(load(yaml));
    }

    private static VanillaEntityCatalog catalog() {
        return VanillaEntityCatalog.parse(load("""
                creeper: {support: variants}
                giant: {support: excluded, reason: "No aparece solo"}
                """));
    }

    private static List<String> validate(VariantDefinition v, List<String> serverTypes) {
        return OverhaulValidator.validate(List.of(v), Set.of("poison_cloud"), Set.of("swamp_rewards"),
                Set.of("EFFECT_CLOUD", "SOUND"), Set.of("burrow"), catalog(), serverTypes);
    }

    @Test
    void cleanContentHasNoProblems() {
        assertEquals(List.of(), validate(variant(BASE), List.of("CREEPER", "GIANT")));
    }

    @Test
    void missingBehaviorReported() {
        List<String> problems = validate(variant(BASE.replace("[poison_cloud]", "[poison_cloud, ghost]")), List.of());
        assertEquals(1, problems.size());
        assertTrue(problems.get(0).contains("ghost"));
    }

    @Test
    void missingLootReported() {
        List<String> problems = validate(variant(BASE.replace("swamp_rewards", "nope_rewards")), List.of());
        assertEquals(1, problems.size());
        assertTrue(problems.get(0).contains("nope_rewards"));
    }

    @Test
    void unknownActionReported() {
        List<String> problems = validate(variant(BASE + """
                skills:
                  - id: inline
                    trigger: EXPLODE
                    actions:
                      - type: FLY_TO_MOON
                """), List.of());
        assertEquals(1, problems.size());
        assertTrue(problems.get(0).contains("FLY_TO_MOON"));
    }

    @Test
    void entityNotVariantCapableReported() {
        List<String> problems = validate(variant(BASE.replace("CREEPER", "GIANT")), List.of());
        assertEquals(1, problems.size());
        assertTrue(problems.get(0).contains("GIANT"));
    }

    @Test
    void unclassifiedServerTypeReported() {
        List<String> problems = validate(variant(BASE), List.of("CREEPER", "SNIFFLER_2"));
        assertEquals(1, problems.size());
        assertTrue(problems.get(0).contains("SNIFFLER_2"));
    }

    @Test
    void percentChanceAndUnknownTraitReported() {
        List<String> problems = validate(variant(BASE + """
                spawn:
                  replacement_chance: 15
                traits: [BURROW, FLYING_CHEESE]
                """), List.of());
        assertEquals(2, problems.size());
        assertTrue(problems.stream().anyMatch(p -> p.contains("FLYING_CHEESE")));
    }

    @Test
    void unknownReferencesReported() {
        VariantDefinition v = variant(BASE + """
                conditions: {biomes: ["minecraft:swampp", "#minecraft:is_jungle"], nearby-blocks: [LAVAA]}
                model: {fallback-particle: BLOCK}
                stats: {max_health: 30, vidaa: 3, lanzamiento_multiplier: 2, explosion_radius: 0.5}
                """);
        List<String> problems = OverhaulValidator.validateReferences(List.of(v), "#minecraft:is_jungle"::equals, "MAX_HEALTH"::equals);
        assertEquals(5, problems.size(), problems.toString());
        assertTrue(problems.stream().anyMatch(p -> p.contains("vidaa")));
        assertTrue(problems.stream().anyMatch(p -> p.contains("lanzamiento")));
        assertTrue(problems.stream().anyMatch(p -> p.contains("minecraft:swampp")));
        assertTrue(problems.stream().anyMatch(p -> p.contains("LAVAA")));
        assertTrue(problems.stream().anyMatch(p -> p.contains("BLOCK")));
    }

    /** Un efecto, bloque o etiqueta mal escrito no falla al cargar: el rasgo no haría nada sin avisar. */
    @Test
    void traitsWithUnknownNamesReported() {
        var trait = new com.sack.rpgroll.mobs.overhaul.behavior.TraitParser().parse(load("""
                id: piedra
                effects: [SPEED, VELOSIDAD]
                hide: {on-blocks: [STONE, PIEDRAA, "#minecraft:sand", "#minecraft:arena"]}
                """));
        List<String> problems = OverhaulValidator.validateTraits(List.of(trait), "SPEED"::equals,
                "#minecraft:sand"::equals);
        assertEquals(3, problems.size(), problems.toString());
        assertTrue(problems.stream().allMatch(p -> p.startsWith("rasgo piedra: ")));
    }
}
