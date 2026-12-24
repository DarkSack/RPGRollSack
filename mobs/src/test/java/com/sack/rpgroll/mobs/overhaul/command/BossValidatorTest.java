package com.sack.rpgroll.mobs.overhaul.command;

import com.sack.rpgroll.mobs.overhaul.action.SpellAction.Reach;
import com.sack.rpgroll.mobs.overhaul.action.SpellAction.Spells;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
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

    /** rift: área de 3; spear: proyectil de radio 1; quake: rompe bloques. */
    private static final Spells MAGIC = new Spells() {
        @Override
        public boolean has(String id) {
            return Set.of("rift", "spear", "quake").contains(id);
        }

        @Override
        public Reach reach(String id) {
            return new Reach(id.equals("rift") ? 3 : 0, id.equals("spear") ? 1 : 0,
                    id.equals("quake") ? Set.of("BREAK_BLOCK") : Set.of());
        }

        @Override
        public void cast(String id, LivingEntity caster, Location aim, boolean fromAim, double power,
                Predicate<Player> victims, BiConsumer<Player, Double> damage) {
        }
    };

    private static List<String> problems(String boss, String... altars) {
        return problems(MAGIC, boss, altars);
    }

    private static List<String> problems(Spells magic, String boss, String... altars) {
        List<MobDefinition> mobs = List.of(new MobParser().parse(yaml(boss)));
        List<EncounterDefinition> all = java.util.Arrays.stream(altars).map(a -> new EncounterParser().parse(yaml(a)))
                .toList();
        return BossValidator.validate(mobs, all, new BossValidator.Known(Set.of("DAMAGE", "CAST_SPELL", "BURROW"),
                model -> model.equals("modelo") ? Set.of("roots") : null, "forest"::equals,
                block -> !block.equals("NOPE"), "GOLDEN_APPLE"::equals,
                Set.of("arena"), magic));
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
    void whatFliesOrComesInParts() {
        one("while: AIR", problems(BOSS + "\nflight: {height: 7}\n", ALTAR));
        assertEquals(List.of(), problems(BOSS.replace("roots: {shape", "roots: {while: ANY, shape")
                + "\nflight: {height: 7}\n", ALTAR));
        one("'body' no tiene model", problems(BOSS + "\nparts: {body: {count: 3}}\n", ALTAR));
        one("tiene 13 partes", problems(BOSS + "\nparts: {body: {model: modelo, count: 13}}\n", ALTAR));
        one("se hunde más de 5 s", problems(spell("{shape: MARKS, size: 3, range: 0-16, "
                + "start: [{type: BURROW, duration: 6s}]}"), ALTAR));
        one("no se cabe", problems(spell("{shape: SAFE, size: 1, range: 0-16, hit: [{type: DAMAGE, amount: 1}]}"),
                ALTAR));
    }

    private static String spell(String attack) {
        return BOSS.replace("    roots: {shape", "    spell: " + attack + "\n    roots: {shape");
    }

    @Test
    void spells() {
        String cast = "end: [{type: CAST_SPELL, spell: %s, from: AT}]}";
        assertEquals(List.of(), problems(spell("{shape: MARKS, size: 3, range: 0-16, " + cast.formatted("rift")), ALTAR));
        one("'nada', que no existe en RPGRoll-Magic",
                problems(spell("{shape: MARKS, size: 3, range: 0-16, " + cast.formatted("nada")), ALTAR));
        one("alcanza 3.0 y su marca 2.0",
                problems(spell("{shape: MARKS, size: 2, range: 0-16, " + cast.formatted("rift")), ALTAR));
        one("alcanza 1.0 y su marca 0.75",
                problems(spell("{shape: LINE, size: 9, width: 1.5, range: 0-16, " + cast.formatted("spear")), ALTAR));
        one("BREAK_BLOCK", problems(spell("{shape: MARKS, size: 3, range: 0-16, " + cast.formatted("quake")), ALTAR));
        one("DAMAGE en hit", problems(spell("{shape: MARKS, size: 3, range: 0-16, hit: [{type: DAMAGE, amount: 1}], "
                + cast.formatted("rift")), ALTAR));
    }

    @Test
    void theTowerDoesNotCountOnMagic() {
        String near = spell("{shape: MARKS, size: 3, range: 0-16, end: [{type: CAST_SPELL, spell: rift, from: AT}]}")
                .replace("range: 0-16, animation", "range: 0-8, animation");
        one("torre", problems(near, ALTAR));
    }

    @Test
    void withoutMagicItIsOnlyANote() {
        String boss = spell("{shape: MARKS, size: 3, range: 0-16, end: [{type: CAST_SPELL, spell: rift, from: AT}]}");
        assertEquals(List.of(), problems(Spells.NONE, boss, ALTAR));
        var mobs = List.of(new MobParser().parse(yaml(boss)));
        assertEquals(1, BossValidator.waitingForMagic(mobs, Spells.NONE));
        assertEquals(0, BossValidator.waitingForMagic(mobs, MAGIC));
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
