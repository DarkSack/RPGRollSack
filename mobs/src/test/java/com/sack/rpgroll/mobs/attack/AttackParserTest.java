package com.sack.rpgroll.mobs.attack;

import com.sack.rpgroll.mobs.core.MobAction;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AttackParserTest {

    private static AttackSet parse(String yaml) {
        YamlConfiguration config = new YamlConfiguration();
        try {
            config.loadFromString(yaml);
        } catch (Exception e) {
            throw new AssertionError(e);
        }
        return AttackParser.parse(config.getConfigurationSection("attacks"));
    }

    private static AttackDefinition only(String body) {
        return parse("attacks:\n  list:\n    a: {" + body + "}\n").list().getFirst();
    }

    @Test
    void oldAttacksAreGround() {
        assertEquals(AttackDefinition.Where.GROUND, only("size: 3").stage());
        assertEquals(AttackDefinition.Where.AIR, only("while: air").stage());
        assertEquals(AttackDefinition.Where.ANY, only("while: ANY").stage());
        assertThrows(IllegalArgumentException.class, () -> only("while: UNDERWATER"));
    }

    @Test
    void safeWarnsTwoSeconds() {
        assertEquals(40, only("shape: SAFE, warn: 1s").warnTicks());
        assertEquals(60, only("shape: SAFE, warn: 3s").warnTicks());
        assertEquals(20, only("shape: CIRCLE, warn: 1s").warnTicks());
    }

    @Test
    void theWriterKeepsWhile() {
        AttackDefinition air = only("while: AIR, shape: SAFE, warn: 3s");
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.createSection("attacks", AttackParser.toYaml(new AttackSet(1000, List.of(air)), actions -> List.of()));
        assertEquals(air, parse(yaml.saveToString()).list().getFirst());
    }

    @Test
    void readsEveryKey() {

        AttackSet set = parse("""
                attacks:
                  every: 5s
                  list:
                    root_slam:
                      weight: 12
                      cooldown: 8s
                      range: 2-7
                      shape: marks
                      at: TARGET
                      size: 5
                      width: 3
                      angle: 60
                      inner: 1.5
                      max-marks: 4
                      warn: 1.2s
                      particle: HAPPY_VILLAGER
                      sound: entity.warden.sonic_charge
                      animation: slam
                      start: [{type: SOUND, sound: A}]
                      hit:
                        - {type: DAMAGE, amount: 9}
                        - {type: PUSH, strength: 1.2}
                      end: [{type: PARTICLE, particle: CRIT}]
                """);

        assertEquals(5000, set.everyMillis());
        assertEquals(List.of(new AttackDefinition("root_slam", 12, 8000, 2, 7, AttackDefinition.Shape.MARKS, true, 5, 3,
                60, 1.5, 4, 24, "HAPPY_VILLAGER", "entity.warden.sonic_charge", "slam",
                List.of(new MobAction("SOUND", Map.of("sound", "A"))),
                List.of(new MobAction("DAMAGE", Map.of("amount", "9")), new MobAction("PUSH", Map.of("strength", "1.2"))),
                List.of(new MobAction("PARTICLE", Map.of("particle", "CRIT"))))), set.list());
    }

    @Test
    void scatterIsReadWrittenAndCapped() {
        AttackDefinition rain = only("shape: MARKS, scatter: 6");
        assertEquals(6, rain.scatter());
        assertEquals(6, ((Map<?, ?>) ((Map<?, ?>) AttackParser.toYaml(new AttackSet(1000, List.of(rain)), a -> List.of())
                .get("list")).get("a")).get("scatter"));
        assertEquals(24, only("shape: MARKS, scatter: 5000").scatter());
        assertEquals(0, only("shape: MARKS").scatter());
    }

    @Test
    void missingKeysUseDefaults() {
        assertEquals(new AttackDefinition("a", 10, 0, 0, 16, AttackDefinition.Shape.CIRCLE, false, 4, 2, 90, 2, 8, 24,
                "CRIT", null, null, List.of(), List.of(), List.of()), only("shape: CIRCLE"));
    }

    @Test
    void warnIsNeverUnder12Ticks() {
        assertEquals(12, only("shape: CIRCLE, warn: 100ms").warnTicks());
        assertEquals(12, only("shape: CIRCLE, warn: 0.6s").warnTicks());
        assertEquals(30, only("shape: CIRCLE, warn: 1.5").warnTicks());
    }

    @Test
    void rangeIsANumberOrARange() {
        assertEquals(0, only("range: 7").minRange());
        assertEquals(7, only("range: 7").maxRange());
        assertEquals(3, only("range: 3-9").minRange());
        assertEquals(9, only("range: 3-9").maxRange());
    }

    @Test
    void anUnknownShapeIsNamedInTheError() {
        String message = assertThrows(IllegalArgumentException.class, () -> only("shape: STAR")).getMessage();
        assertTrue(message.contains("'a'") && message.contains("STAR"), message);
    }

    @Test
    void withoutTheSectionThereAreNone() {
        assertTrue(parse("id: x").isEmpty());
        assertFalse(parse("attacks: {list: {a: {shape: LINE}}}").isEmpty());
    }

    @Test
    void leadIsReadWrittenAndCut() throws Exception {
        org.bukkit.configuration.file.YamlConfiguration yaml = new org.bukkit.configuration.file.YamlConfiguration();
        yaml.loadFromString("list:\n  a: {lead: 0.6}\n  b: {lead: 7}\n  c: {weight: 1}");
        AttackSet set = AttackParser.parse(yaml);
        assertEquals(List.of(0.6, 1.0, 0.0), set.list().stream().map(AttackDefinition::lead).toList());
        org.bukkit.configuration.file.YamlConfiguration again = new org.bukkit.configuration.file.YamlConfiguration();
        again.createSection("attacks", AttackParser.toYaml(set, actions -> List.of()));
        assertEquals(List.of(0.6, 1.0, 0.0), AttackParser.parse(again.getConfigurationSection("attacks")).list().stream()
                .map(AttackDefinition::lead).toList());
    }

}
