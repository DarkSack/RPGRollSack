package com.sack.rpgroll.traders.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.traders.registry.ReputationSettings.QuestRule;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

class ReputationSettingsTest {

    static final String OK = """
            levels:
              Bad: { closed: true }
              zero: { from: -100 }
              good: { name: "&aBueno", from: 50, discount: 0.10, icon: paper }
            """;

    static ReputationSettings parse(String yaml) throws Exception {
        return ReputationSettings.parse(TraderParserTest.yaml(yaml));
    }

    @Test
    void theBundledFile() {
        ReputationSettings s = ReputationSettings.bundled();
        assertEquals(List.of("hostile", "unknown", "neutral", "known", "respected", "allied", "legendary"),
                s.levels().stream().map(ReputationSettings.Level::id).toList());
        assertEquals("hostile", s.levelAt(-101).id());
        assertEquals("unknown", s.levelAt(-100).id());
        assertEquals("unknown", s.levelAt(0).id());
        assertEquals("neutral", s.levelAt(50).id());
        assertEquals("legendary", s.levelAt(4000).id());
        assertTrue(s.levelAt(-500).closed());
        assertFalse(s.levelAt(0).closed());
        assertEquals(0.15, s.levelAt(9999).discount());
        assertEquals(0.5, s.factionShare());
        assertEquals(10, s.recoveryPerDay());
        assertEquals(40, s.dailyCap());
        assertEquals(List.of(), s.quests());
    }

    @Test
    void levelsAndComparisons() throws Exception {
        ReputationSettings s = parse(OK);
        assertEquals("good", s.next(s.levelAt(0)).orElseThrow().id());
        assertTrue(s.next(s.levelAt(50)).isEmpty());
        assertTrue(s.atLeast(50, "good"));
        assertTrue(s.atLeast(50, "zero"));
        assertFalse(s.atLeast(49, "good"));
        assertFalse(s.atLeast(10_000, "no_existe"));
        assertTrue(s.atLeast(-500, "bad"));
        assertEquals(Material.PAPER, s.levelAt(50).icon());
        assertEquals("zero", s.levelAt(0).name());
    }

    /** Con varios niveles cerrados se recupera hasta el primero abierto. */
    @Test
    void whereTheShopOpensAgain() throws Exception {
        ReputationSettings s = parse("""
                levels:
                  a: { closed: true }
                  b: { from: -200, closed: true }
                  c: { from: -100 }
                """);
        assertEquals(-100, s.opensAt());
    }

    @Test
    void questRules() throws Exception {
        ReputationSettings s = parse(OK + "sources: {quests: [{quest: 'Mineria_*', target: Gremio, points: -5}]}\n");
        assertEquals(new QuestRule("mineria_*", "gremio", -5), s.quests().getFirst());
        assertTrue(s.quests().getFirst().matches("mineria_3"));
        assertFalse(s.quests().getFirst().matches("cocina_1"));
        assertFalse(new QuestRule("a.c", "x", 1).matches("abc"));
        assertTrue(new QuestRule("*", "x", 1).matches("lo_que_sea"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "levels: {a: {}}                                                         | levels",
            "levels: {a: {}, b: {}}                                                  | levels.b.from",
            "levels: {a: {from: 3}, b: {from: -1}}                                   | levels.a.from",
            "levels: {a: {}, b: {from: -1}, c: {from: -1}}                           | levels.c.from",
            "levels: {a: {closed: true}, b: {from: 5}}                               | levels.a.closed",
            "levels: {a: {}, b: {from: -5, closed: true}, c: {from: -1}}             | levels.b.closed",
            "levels: {a: {}, b: {from: -1, discount: 1}}                             | levels.b.discount",
            "levels: {a: {}, b: {from: -1, discount: mucho}}                         | levels.b.discount",
            "levels: {a: {}, b: {from: -1, icon: NOPE}}                              | levels.b.icon",
            "range: {min: 5, max: 1}                                                 | range",
            "range: {min: 5, max: 9}                                                 | range",
            "faction-share: 1.5                                                      | faction-share",
            "recovery-per-day: -1                                                    | recovery-per-day",
            "sources: {trade: {per-trade: -1}}                                       | sources.trade.per-trade",
            "sources: {trade: {per-money: .nan}}                                     | sources.trade.per-money",
            "sources: {trade: {daily-cap: -1}}                                       | sources.trade.daily-cap",
            "sources: {daily-greeting: -1}                                           | sources.daily-greeting",
            "sources: {quests: [{quest: a, points: 1}]}                              | sources.quests[0].target",
            "sources: {quests: [{target: a, points: 1}]}                             | sources.quests[0].quest",
            "sources: {quests: [{quest: a, target: b, points: x}]}                   | sources.quests[0].points"})
    void rejects(String yaml, String path) {
        String text = yaml.startsWith("levels") ? yaml + "\n" : OK + yaml + "\n";
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> parse(text));
        assertTrue(e.getMessage().startsWith("reputation.yml: " + path + " "), e.getMessage());
    }
}
