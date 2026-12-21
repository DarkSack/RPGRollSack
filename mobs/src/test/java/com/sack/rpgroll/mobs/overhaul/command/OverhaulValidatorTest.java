package com.sack.rpgroll.mobs.overhaul.command;

import com.sack.rpgroll.mobs.overhaul.elite.EliteRules;
import com.sack.rpgroll.mobs.overhaul.elite.EliteParser;
import com.sack.rpgroll.mobs.overhaul.elite.EliteDefinition;
import com.sack.rpgroll.mobs.overhaul.difficulty.DifficultySettings;
import com.sack.rpgroll.mobs.overhaul.behavior.BehaviorParser;
import com.sack.rpgroll.mobs.overhaul.behavior.BehaviorDefinition;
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

    @Test
    void anyBlockIsNotAnUnknownBlock() {
        var trait = new com.sack.rpgroll.mobs.overhaul.behavior.TraitParser().parse(load("""
                id: emboscada
                hide: {on-blocks: [ANY]}
                """));
        assertEquals(List.of(), OverhaulValidator.validateTraits(List.of(trait), effect -> true, tag -> false));
    }

    private static List<String> hides(String yaml) {
        return OverhaulValidator.validateHides(List.of(variant(BASE + yaml)),
                v -> v.rules().hide() == null ? null : com.sack.rpgroll.mobs.overhaul.variant.HideSettings.from(
                        v.rules().hide(), com.sack.rpgroll.mobs.overhaul.variant.HideSettings.LEGACY, v.id()),
                "#minecraft:sand"::equals, "stone"::equals);
    }

    @Test
    void aDisguiseThatWouldNotShowReported() {
        assertTrue(hides("hide: {on-blocks: [ANY], disguise: [stone, piedraa], reveal: {distance: 3}}\n").get(0)
                .contains("piedraa"));
        assertTrue(hides("hide: {on-blocks: [ANY], disguise: [stone]}\n").get(0).contains("reveal"));
        assertEquals(List.of(), hides("hide: {on-blocks: [ANY], disguise: [stone], reveal: {distance: 3}}\n"));
    }

    @Test
    void aReplaceThatWouldNeverWorkReported() {
        List<String> problems = hides("hide: {on-blocks: [ANY], replace: {blocks: [PIEDRAA], topped-by: [ARENAA]}}\n");
        assertEquals(3, problems.size(), problems.toString());
        assertTrue(problems.stream().anyMatch(p -> p.contains("PIEDRAA")));
        assertTrue(problems.stream().anyMatch(p -> p.contains("ARENAA")));
        assertTrue(problems.stream().anyMatch(p -> p.contains("'reveal'")));
    }

    @Test
    void unknownBlocksInTheVariantsOwnHideReported() {
        List<String> problems = hides("hide: {on-blocks: [STONE, PIEDRAA, \"#minecraft:sand\", \"#minecraft:arena\"]}\n");
        assertEquals(2, problems.size(), problems.toString());
        assertTrue(problems.stream().anyMatch(p -> p.contains("PIEDRAA")));
        assertTrue(problems.stream().anyMatch(p -> p.contains("#minecraft:arena")));
    }

    /** Quieta no busca objetivo, y sin reveal solo el objetivo la haría salir. */
    @Test
    void stillWithoutRevealReported() {
        assertTrue(hides("hide: {on-blocks: [ANY], still: true}\n").get(0).contains("reveal"));
        assertEquals(List.of(), hides("hide: {on-blocks: [ANY], still: true, reveal: {distance: 3}}\n"));
    }

    @Test
    void hidingThatNeedsAMissingModelReported() {
        assertTrue(hides("hide: {on-blocks: [ANY], needs-model: true}\n").get(0).contains("model.id"));
    }

    @Test
    void variantsThatDoNotHideAreFine() {
        assertEquals(List.of(), hides(""));
    }

    private static final String DEER = "id: deer\nentity: COW\noriginal: true\n";

    private static List<String> originals(String yaml, String... usedByRules) {
        return OverhaulValidator.validateOriginals(List.of(variant(yaml)), Set.of(usedByRules));
    }

    @Test
    void aCompleteOriginalIsFine() {
        assertEquals(List.of(), originals(DEER + "model: {id: rpgroll_deer}", "deer"));
        assertEquals(List.of(), originals(BASE));
    }

    @Test
    void anOriginalWithoutModelNeverAppears() {
        List<String> problems = originals(DEER, "deer");
        assertEquals(1, problems.size());
        assertTrue(problems.get(0).contains("model.id"));
    }

    @Test
    void anOriginalDoesNotReplace() {
        List<String> problems = originals(DEER + "model: {id: m}\nspawn: {replacement_chance: 0.2}", "deer");
        assertEquals(1, problems.size());
        assertTrue(problems.get(0).contains("replacement_chance"));
    }

    @Test
    void anOriginalNeedsARule() {
        List<String> problems = originals(DEER + "model: {id: m}");
        assertEquals(1, problems.size());
        assertTrue(problems.get(0).contains("spawn-rules"));
    }

    @Test
    void unknownGoalWarns() {
        List<String> problems = originals(DEER + "model: {id: m}\nremove-goals: [tempt, bailar]", "deer");
        assertEquals(1, problems.size());
        assertTrue(problems.get(0).contains("bailar"));
        assertEquals(1, originals(BASE + "remove-goals: [tempt]").size());
        assertEquals(1, originals(DEER + "model: {id: m}\nlast-goals: [random_swimming, bailar]", "deer").size());
        assertEquals(1, originals(BASE + "last-goals: [random_swimming]").size());
    }

    @Test
    void unknownSoundWarns() {
        VariantDefinition deer = variant(DEER + "sounds: {ambient: entity.goat.ambient, hurt: entity.ciervo.ay, "
                + "death: \"mi_pack:ciervo\"}");
        List<String> problems = OverhaulValidator.validateSounds(List.of(deer), "entity.goat.ambient"::equals);
        assertEquals(1, problems.size());
        assertTrue(problems.get(0).contains("entity.ciervo.ay"));
    }

    // ============ Élites y dificultad ============

    private static final java.util.Set<String> RARITIES = Set.of("comun", "raro", "legendario", "galactico");

    private static List<String> validateElites(String elite, String rules, String trigger) {
        BehaviorDefinition bite = new BehaviorParser().parse(
                load("{id: bite, skills: [{id: bite, trigger: " + trigger + "}]}"));
        return OverhaulValidator.validateElites(List.of(new EliteParser().parse(load(elite))),
                EliteRules.from(load(rules)), RARITIES, List.of(bite), Set.of("regen"), Set.of("elite_rewards"),
                attribute -> !attribute.equals("SWAGGER"));
    }

    private static void one(List<String> problems, String mentions) {
        assertEquals(1, problems.size(), problems::toString);
        assertTrue(problems.getFirst().contains(mentions), problems::toString);
    }

    @Test
    void aGoodEliteHasNoProblems() {
        assertEquals(List.of(), validateElites("""
                {id: a, add: {armor: 6}, multipliers: {movement: 1.2}, abilities: [bite], traits: [regen],
                 particle: PORTAL, exclude-entities: [CREEPER]}
                """, "tiers: {raro: {chance: 5}}", "ATTACK"));
    }

    @Test
    void eachMistakeInAnEliteIsReported() {
        one(validateElites("{id: a, abilities: [ghost]}", "", "ATTACK"), "ghost");
        one(validateElites("{id: a, traits: [flying]}", "", "ATTACK"), "flying");
        one(validateElites("{id: a, add: {swagger: 2}}", "", "ATTACK"), "swagger");
        one(validateElites("{id: a, multipliers: {swagger: 2}}", "", "ATTACK"), "swagger");
        one(validateElites("{id: a, particle: GLITTER}", "", "ATTACK"), "GLITTER");
        one(validateElites("{id: a, particle: BLOCK}", "", "ATTACK"), "BLOCK");
        one(validateElites("{id: a, exclude-entities: [CREPER]}", "", "ATTACK"), "CREPER");
        one(validateElites("{id: a, resistances: {fire: 95}}", "", "ATTACK"), "95");
    }

    /** Una élite solo golpea, recibe, muere y actúa cada pocos segundos. */
    @Test
    void aTriggerThatNeverComesIsReported() {
        one(validateElites("{id: a, abilities: [bite]}", "", "EXPLODE"), "EXPLODE");
    }

    @Test
    void eachMistakeInTheRulesIsReported() {
        one(validateElites("{id: a}", "tiers: {epico: {chance: 5}}", "ATTACK"), "epico");
        one(validateElites("{id: a}", "forbidden: [[a, b]]", "ATTACK"), "'b'");
        one(validateElites("{id: a}", "loot-table: nada", "ATTACK"), "nada");
    }

    @Test
    void oneThatNeverFitsAGalacticZombieIsReported() {
        one(validateElites("{id: wall, multipliers: {health: 8}}", "", "ATTACK"), "galáctico");
        one(validateElites("{id: wall, resistances: {entity_attack: 80}, add: {armor: 18}}", "", "ATTACK"), "galáctico");
        one(validateElites("{id: wall, heals-per-second: 12}", "", "ATTACK"), "galáctico");
    }

    @Test
    void theBundledRulesAreClean() {
        EliteRules rules = EliteRules.from(YamlConfiguration.loadConfiguration(
                new java.io.File("src/main/resources/elites/_rules.yml")));
        List<EliteDefinition> named = rules.forbidden().stream().flatMap(java.util.Set::stream).distinct()
                .map(id -> new EliteParser().parse(load("{id: " + id + "}"))).toList();
        java.util.Set<String> rarities = YamlConfiguration.loadConfiguration(
                new java.io.File("src/main/resources/config.yml")).getConfigurationSection("rarities.tiers")
                .getKeys(false);
        assertEquals(List.of(), OverhaulValidator.validateElites(named, rules, rarities, List.of(), Set.of(),
                Set.of("elite_rewards"), attribute -> true));
        assertEquals(List.of(), OverhaulValidator.validateDifficulty(DifficultySettings.from(
                YamlConfiguration.loadConfiguration(new java.io.File("src/main/resources/difficulty.yml"))), Set.of()));
    }

    @Test
    void eachMistakeInTheDifficultyIsReported() {
        one(OverhaulValidator.validateDifficulty(DifficultySettings.from(load("regions: {cripta: 1.3}")),
                Set.of("mina")), "cripta");
        one(OverhaulValidator.validateDifficulty(DifficultySettings.from(load("dimensions: {INFIERNO: 1.3}")),
                Set.of()), "INFIERNO");
        one(OverhaulValidator.validateDifficulty(DifficultySettings.from(load("{min: 3, max: 2}")), Set.of()), "min");
    }
}
