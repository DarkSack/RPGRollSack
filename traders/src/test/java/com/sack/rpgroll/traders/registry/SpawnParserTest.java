package com.sack.rpgroll.traders.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.traders.model.SpawnConditions;
import com.sack.rpgroll.traders.model.BodyDef;
import com.sack.rpgroll.traders.model.SpawnConditions.HourRange;
import com.sack.rpgroll.traders.model.SpawnConditions.Weather;
import com.sack.rpgroll.traders.model.SpawnDef;
import com.sack.rpgroll.traders.model.SpawnType;
import com.sack.rpgroll.traders.model.TraderDef;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.DayOfWeek;
import java.time.Duration;
import java.util.Set;

class SpawnParserTest {

    static TraderDef trader(String extra) throws Exception {
        return new TraderParser().parse(TraderParserTest.yaml("id: x\ntrades: []\n" + extra));
    }

    @Test
    void parsesBodyAndSpawn() throws Exception {
        TraderDef t = trader("""
                body: mobs:Goblin_Veta
                fallback-body: villager:mason
                spawn:
                  type: UNDERGROUND
                  worlds: [world]
                  y-min: -40
                  y-max: 30
                  rarity: uncommon
                  lifetime: 20m
                """);
        assertEquals(new BodyDef(BodyDef.Kind.MOBS, "goblin_veta"), t.body());
        assertEquals(new BodyDef(BodyDef.Kind.VILLAGER, "mason"), t.fallbackBody());
        SpawnDef s = t.spawn();
        assertEquals(SpawnType.UNDERGROUND, s.type());
        assertEquals(Set.of("world"), s.conditions().worlds());
        assertEquals(-40, s.conditions().yMin());
        assertEquals(30, s.conditions().yMax());
        assertEquals("uncommon", s.rarity());
        assertEquals(Duration.ofMinutes(20), s.lifetime());
    }

    @Test
    void withoutBodyOrSpawn() throws Exception {
        TraderDef t = trader("");
        assertEquals(new BodyDef(BodyDef.Kind.VILLAGER, "none"), t.body());
        assertEquals(t.body(), t.fallbackBody());
        assertNull(t.spawn());
    }

    @Test
    void parsesEveryCondition() throws Exception {
        var c = trader("""
                spawn:
                  type: WANDERING
                  biomes: [plains, "terralith:moor"]
                  environments: [normal]
                  structures: [village_plains]
                  max-light: 7
                  hours: "18:00-06:00"
                  days: [saturday]
                  weather: [rain, THUNDER]
                  permission: vip.trader
                  min-players: 3
                  seasons: [Winter, autumn]
                """).spawn().conditions();
        assertEquals(Set.of("minecraft:plains", "terralith:moor"), c.biomes());
        assertEquals(Set.of("NORMAL"), c.environments());
        assertEquals(Set.of("minecraft:village_plains"), c.structures());
        assertEquals(7, c.maxLight());
        assertEquals(new HourRange(12000, 0), c.hours());
        assertEquals(Set.of(DayOfWeek.SATURDAY), c.days());
        assertEquals(Set.of(Weather.RAIN, Weather.THUNDER), c.weather());
        assertEquals("vip.trader", c.permission());
        assertEquals(3, c.minPlayers());
        assertEquals(Set.of("winter", "autumn"), c.seasons());
    }

    @Test
    void anEventTraderSaysItsEvent() throws Exception {
        assertEquals("feria", trader("spawn: {type: EVENT, event: Feria}\n").spawn().event());
        assertNull(trader("spawn: {type: WANDERING}\n").spawn().event());
    }

    @Test
    void summonedNeedsItsItem() throws Exception {
        var s = trader("spawn: {type: SUMMONED, summon: {item: emerald, cooldown: 1h}}\n").spawn();
        assertEquals("minecraft:emerald", s.summon().item().toString());
        assertEquals(Duration.ofHours(1), s.summon().cooldown());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "spawn: {type: NOPE}                                             | type",
            "spawn: {type: WANDERING, y-min: 10, y-max: 0}                   | y-min",
            "spawn: {type: WANDERING, max-light: 16}                         | max-light",
            "spawn: {type: WANDERING, hours: '25:00-06:00'}                  | hours",
            "spawn: {type: WANDERING, days: [NOPE]}                          | days",
            "spawn: {type: WANDERING, lifetime: 0m}                          | lifetime",
            "spawn: {type: WANDERING, environments: [MOON]}                  | environments",
            "spawn: {type: SUMMONED}                                         | summon.item",
            "spawn: {type: STRUCTURE}                                        | structures",
            "spawn: {type: BIOME}                                            | biomes",
            "spawn: {type: DIMENSION}                                        | environments",
            "spawn: {type: EVENT}                                            | event",
            "body: 'mobs:'                                                   | body",
            "body: 'nave:x'                                                  | body",
            "fallback-body: 'villager'                                       | fallback-body"})
    void rejects(String yaml, String field) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> trader(yaml + "\n"));
        assertTrue(e.getMessage().startsWith("x:") && e.getMessage().contains(field), e.getMessage());
    }

    @Test
    void naturalTypes() {
        assertTrue(SpawnType.UNDERGROUND.natural());
        assertFalse(SpawnType.TEMPORARY.natural());
        assertFalse(SpawnType.EVENT.natural());
    }

    @Test
    void factionReputationNeedsAFaction() throws Exception {
        String spawn = "spawn: {type: WANDERING, faction-reputation: Known}\n";
        assertEquals(new SpawnConditions.FactionNeed("gremio", "known"),
                trader("faction: Gremio\n" + spawn).spawn().conditions().factionNeed());
        assertEquals("gremio", trader("faction: Gremio\n").faction());
        assertNull(trader("faction: gremio\nspawn: {type: WANDERING}\n").spawn().conditions().factionNeed());
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> trader(spawn));
        assertTrue(e.getMessage().startsWith("x:") && e.getMessage().contains("faction-reputation"), e.getMessage());
    }
}
