package com.sack.rpgroll.traders.spawn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.traders.model.SpawnConditions;
import com.sack.rpgroll.traders.fakes.Spawns;
import com.sack.rpgroll.traders.model.SpawnConditions.HourRange;
import com.sack.rpgroll.traders.model.SpawnConditions.Weather;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.registry.SpawnSettings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.DayOfWeek;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

class SpawnRulesTest {

    static final SpawnContext HERE = new SpawnContext("world", "NORMAL", "minecraft:plains",
            Set.of("minecraft:village_plains"), 1000, DayOfWeek.MONDAY, Weather.CLEAR, 2, "vip"::equals,
            (faction, level) -> faction.equals("gremio") && level.equals("known"), "winter");

    @Test
    void onlyInItsSeason() {
        assertTrue(allowed("seasons: [winter, autumn]"));
        assertTrue(allowed("seasons: [Winter]"));
        assertFalse(allowed("seasons: [summer]"));
        SpawnContext withoutSeasons = new SpawnContext(HERE.world(), HERE.environment(), HERE.biome(), HERE.structures(),
                HERE.worldTick(), HERE.day(), HERE.weather(), HERE.onlinePlayers(), HERE.hasPermission(),
                HERE.factionAtLeast(), null);
        SpawnConditions winter = Spawns.trader("a", "type: WANDERING, seasons: [winter]").spawn().conditions();
        assertFalse(SpawnRules.allowed(winter, withoutSeasons));
        assertTrue(SpawnRules.allowed(Spawns.trader("a", "type: WANDERING").spawn().conditions(), withoutSeasons));
    }

    static boolean allowed(String conditions) {
        return SpawnRules.allowed(Spawns.trader("a", "type: WANDERING, " + conditions).spawn().conditions(), HERE);
    }

    @Test
    void hoursAcrossMidnight() {
        HourRange night = new HourRange(12000, 0);
        assertTrue(night.contains(13000));
        assertTrue(night.contains(23999));
        assertFalse(night.contains(1000));
        assertTrue(new HourRange(5000, 5000).contains(1));
    }

    @ParameterizedTest
    @ValueSource(strings = {"rarity: common", "worlds: [world]", "environments: [NORMAL]", "biomes: [desert, plains]",
            "structures: [village_plains]", "hours: '06:00-18:00'", "days: [MONDAY]", "weather: [CLEAR]",
            "permission: vip", "min-players: 2"})
    void metConditionsAllow(String conditions) {
        assertTrue(allowed(conditions));
    }

    @ParameterizedTest
    @ValueSource(strings = {"worlds: [other]", "environments: [NETHER]", "biomes: [desert]", "structures: [mansion]",
            "hours: '18:00-06:00'", "days: [SUNDAY]", "weather: [RAIN]", "permission: op", "min-players: 3"})
    void eachFilterBlocks(String conditions) {
        assertFalse(allowed(conditions));
    }

    @Test
    void onlyNaturalTypesWithWeightArePicked() {
        SpawnSettings s = Spawns.settings("rarities: {common: 100, never: 0}");
        List<TraderDef> none = List.of(Spawns.trader("a", "type: PERMANENT"), Spawns.trader("b", "type: TEMPORARY"),
                Spawns.trader("c", "type: EVENT, event: feria"), Spawns.trader("d", "type: WANDERING, rarity: never"),
                Spawns.trader("e", "type: WANDERING, rarity: inventada"), Spawns.trader("f", null));
        assertTrue(SpawnRules.pick(none, HERE, s, new Random(1)).isEmpty());
    }

    @Test
    void pickFollowsTheWeights() {
        SpawnSettings s = Spawns.settings("");
        List<TraderDef> two = List.of(Spawns.trader("a", "type: WANDERING, rarity: common"),
                Spawns.trader("b", "type: WANDERING, rarity: uncommon"));
        Random random = new Random(7);
        int common = 0;
        for (int i = 0; i < 10_000; i++) {
            common += SpawnRules.pick(two, HERE, s, random).orElseThrow().id().equals("a") ? 1 : 0;
        }
        assertEquals(100.0 / 140, common / 10_000.0, 0.05);
    }

    static TraderInstance at(String world, double x, long expires) {
        return new TraderInstance(UUID.randomUUID(), "a", world, x, 64, 0, 0, 0, expires);
    }

    @Test
    void limits() {
        SpawnSettings s = Spawns.settings("limits: {global: 3, per-world: 2, radius: 100, in-radius: 1}");
        assertTrue(SpawnRules.withinLimits(List.of(), s, "world", 0, 0));
        assertFalse(SpawnRules.withinLimits(List.of(at("world", 50, 9)), s, "world", 0, 0));
        assertTrue(SpawnRules.withinLimits(List.of(at("world", 50, 0)), s, "world", 0, 0), "los permanentes no cuentan");
        assertTrue(SpawnRules.withinLimits(List.of(at("world", 150, 9)), s, "world", 0, 0));
        assertTrue(SpawnRules.withinLimits(List.of(at("other", 0, 9)), s, "world", 0, 0));
        assertFalse(SpawnRules.withinLimits(List.of(at("world", 500, 9), at("world", 900, 9)), s, "world", 0, 0));
        assertFalse(SpawnRules.withinLimits(List.of(at("o", 0, 9), at("p", 0, 9), at("q", 0, 9)), s, "world", 0, 0));
    }

    @Test
    void theFactionHasToKnowThePlayer() {
        for (String level : List.of("known", "allied")) {
            SpawnConditions c = new SpawnConditions(Set.of(), Set.of(), Set.of(), Set.of(), null, null, 15, null,
                    Set.of(), Set.of(), null, 0, new SpawnConditions.FactionNeed("gremio", level), Set.of());
            assertEquals(level.equals("known"), SpawnRules.allowed(c, HERE), level);
        }
    }
}
