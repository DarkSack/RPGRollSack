package com.sack.rpgroll.mobs.overhaul.command;

import com.sack.rpgroll.mobs.core.MobDefinition;
import com.sack.rpgroll.mobs.core.MobParser;
import com.sack.rpgroll.mobs.encounter.EncounterDefinition;
import com.sack.rpgroll.mobs.encounter.EncounterParser;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BossValidatorTest {

    private static final String BOSS = """
            id: boss
            base-entity-type: HUSK
            model: {model-engine-id: modelo}
            attacks:
              list:
                roots: {shape: MARKS, range: 0-16, animation: roots, hit: [{type: DAMAGE, amount: 4}]}
            phases:
              - {id: two, health-threshold-percent: 50, attacks: {every: 2s, roots: 3}}
            """;
    private static final String ALTAR = """
            id: altar
            mob: boss
            altar: {center: STONE, corners: OAK_LOG}
            offering: {item: GOLDEN_APPLE}
            biomes: [FOREST]
            regions: [arena]
            """;

    private static YamlConfiguration yaml(String text) {
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.loadFromString(text);
        } catch (Exception e) {
            throw new AssertionError(e);
        }
        return yaml;
    }

    private static List<String> problems(String boss, String... altars) {
        List<MobDefinition> mobs = List.of(new MobParser().parse(yaml(boss)));
        List<EncounterDefinition> all = java.util.Arrays.stream(altars).map(a -> new EncounterParser().parse(yaml(a)))
                .toList();
        return BossValidator.validate(mobs, all, new BossValidator.Known(Set.of("DAMAGE"),
                model -> model.equals("modelo") ? Set.of("roots") : null, "forest"::equals,
                block -> !block.equals("NOPE"), "GOLDEN_APPLE"::equals,
                Set.of("arena")));
    }

    private static void one(String expected, List<String> problems) {
        assertEquals(1, problems.size(), problems.toString());
        assertTrue(problems.getFirst().contains(expected), problems.getFirst());
    }

    @Test
    void aGoodBossHasNoProblems() {
        assertEquals(List.of(), problems(BOSS, ALTAR));
    }

    @Test
    void attacks() {
        one("no hace nada", problems(BOSS.replace("hit: [{type: DAMAGE, amount: 4}]", "hit: []"), ALTAR));
        one("acción desconocida VOLAR", problems(BOSS.replace("DAMAGE", "VOLAR"), ALTAR));
        one("no se verá", problems(BOSS.replace("animation: roots", "animation: roots, particle: DUST"), ALTAR));
        one("animación 'baile'", problems(BOSS.replace("animation: roots", "animation: baile"), ALTAR));
        one("'thorns', que no existe", problems(BOSS.replace("roots: 3", "thorns: 3"), ALTAR));
        one("torre", problems(BOSS.replace("0-16", "0-8"), ALTAR));
    }

    @Test
    void altars() {
        one("mob 'nadie'", problems(BOSS, ALTAR.replace("mob: boss", "mob: nadie")));
        one("bloque 'NOPE'", problems(BOSS, ALTAR.replace("STONE", "NOPE")));
        one("bioma 'luna'", problems(BOSS, ALTAR.replace("[FOREST]", "[FOREST, LUNA]")));
        one("región 'x'", problems(BOSS, ALTAR.replace("[arena]", "[x]")));
        one("ofrenda 'NADA'", problems(BOSS, ALTAR.replace("GOLDEN_APPLE", "NADA")));
        one("misma forma que 'altar2'", problems(BOSS, ALTAR, ALTAR.replace("id: altar", "id: altar2")));
        assertEquals(List.of(), problems(BOSS.replace("0-16", "0-8")));
    }

}
