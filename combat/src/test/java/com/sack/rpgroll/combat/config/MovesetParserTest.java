package com.sack.rpgroll.combat.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.combat.model.AttackDef;
import com.sack.rpgroll.combat.model.AttackKind;
import com.sack.rpgroll.combat.model.Guard;
import com.sack.rpgroll.combat.model.HitShape;
import com.sack.rpgroll.combat.model.Moveset;
import com.sack.rpgroll.combat.model.OnHit;
import com.sack.rpgroll.combat.model.Ranged;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;

class MovesetParserTest {

    private static final String SPEAR = """
            id: Spear
            display-name: "Lanza"
            two-handed: true
            combo-window: 14
            swing: { type: stab, duration: 10 }
            light:
              - id: thrust
                shape: thrust
                reach: 4.2
                radius: 0.3
                windup: 4
                recovery: 9
                stamina: 4
              - id: sweep
                shape: arc
                reach: 3.8
                angle: 140
                damage: 1.2
                hits: 2
                hit-interval: 4
                max-targets: 5
                knockback: 1.5
                on-hit:
                  - { effect: bleeding, chance: 25 }
                  - { potion: slowness, ticks: 40, amplifier: 1 }
            heavy:
              shape: thrust
              reach: 5
              charge-ticks: 20
              charge-damage: 1.8
              unstoppable: true
              backstab: 1.5
              lunge: 0.6
              launch: 0.2
              sound: entity.player.attack.strong
            """;

    private static Moveset parse(String yaml) throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString(yaml);
        return new MovesetParser().parse(config);
    }

    @Test
    void readsEveryField() throws Exception {
        Moveset spear = parse(SPEAR);
        assertEquals("spear", spear.id());
        assertEquals("Lanza", spear.displayName());
        assertTrue(spear.twoHanded());
        assertEquals(14, spear.comboWindow());
        assertEquals(new Moveset.Swing("stab", 10), spear.swing());

        AttackDef thrust = spear.light().get(0);
        assertEquals(HitShape.thrust(4.2, 0.3), thrust.shape());
        assertEquals(4, thrust.windup());
        assertEquals(9, thrust.recovery());
        assertEquals(4, thrust.stamina());

        AttackDef sweep = spear.light().get(1);
        assertEquals(HitShape.arc(3.8, 140, 1.5), sweep.shape());
        assertEquals(2, sweep.hits());
        assertEquals(4, sweep.hitInterval());
        assertEquals(5, sweep.maxTargets());
        assertEquals(List.of(new OnHit("bleeding", null, 0.25, 0, 0), new OnHit(null, "slowness", 1, 40, 1)),
                sweep.onHit());

        AttackDef heavy = spear.special().get(AttackKind.HEAVY);
        assertEquals("heavy", heavy.id());
        assertEquals(1.8, heavy.chargeAt(40));
        assertEquals(1.4, heavy.chargeAt(10), 1e-9);
        assertTrue(heavy.unstoppable());
        assertEquals("entity.player.attack.strong", heavy.sound());
    }

    @Test
    void readsTheGuardTheCounterAndGuardDamage() throws Exception {
        Moveset katana = parse("""
                id: katana
                light:
                  - { id: cut, shape: arc, reach: 3 }
                heavy: { shape: arc, reach: 3, guard-damage: 2.5 }
                counter: { shape: thrust, reach: 4, damage: 1.6 }
                guard: { reduction: 0.6, angle: 140, stamina: 0.8, parry-window: 6, raise-ticks: 1, axe-disable: 0.5 }
                """);

        assertEquals(new Guard(0.6, 140, 0.8, 6, 1, 0.5), katana.guard());
        assertEquals(1, katana.light().get(0).guardDamage());
        assertEquals(2.5, katana.special().get(AttackKind.HEAVY).guardDamage());
        assertEquals("counter", katana.special().get(AttackKind.COUNTER).id());
        assertEquals(1.6, katana.special().get(AttackKind.COUNTER).damage());
    }

    @Test
    void aFamilyWithoutGuardCannotBlock() throws Exception {
        assertNull(parse(SPEAR).guard());
        Moveset defaults = parse("id: x\nlight:\n  - { id: a, shape: arc, reach: 3 }\nguard: {}");
        assertEquals(new Guard(0.5, 180, 1, 5, 2, 1), defaults.guard());
    }

    @Test
    void rejectsAGuardOutOfRange() {
        String base = "id: x\nlight:\n  - { id: a, shape: arc, reach: 3 }\nguard: ";
        assertThrows(IllegalArgumentException.class, () -> parse(base + "{ reduction: 1.5 }"));
        assertThrows(IllegalArgumentException.class, () -> parse(base + "{ angle: 400 }"));
        assertThrows(IllegalArgumentException.class, () -> parse(base + "{ parry-window: -1 }"));
        Exception e = assertThrows(IllegalArgumentException.class, () -> parse(base + "{ stamina: -2 }"));
        assertTrue(e.getMessage().contains("x/guard"), e.getMessage());
    }

    @Test
    void readsARangedFamilyWithoutCombo() throws Exception {
        Moveset bow = parse("""
                id: long_bow
                ranged: { draw-ticks: 30, damage: 1.15, velocity: 1.2, pierce: 1, stamina: 6 }
                """);
        assertTrue(bow.light().isEmpty());
        assertEquals(new Ranged(30, 1.15, 1.2, 1, 6), bow.ranged());
        assertEquals(null, parse(SPEAR).ranged());
    }

    @Test
    void readsTheThrow() throws Exception {
        Moveset chakram = parse(SPEAR + "throw: { shape: thrust, reach: 10, radius: 0.6, damage: 0.9, max-targets: 3 }");
        AttackDef thrown = chakram.special().get(AttackKind.THROW);
        assertEquals(10, thrown.shape().reach(), 1e-9);
        assertEquals(3, thrown.maxTargets());
    }

    @Test
    void rejectsAWrongRangedSection() {
        Exception e = assertThrows(IllegalArgumentException.class, () -> parse("""
                id: x
                ranged: { draw-ticks: 0 }
                """));
        assertTrue(e.getMessage().contains("x/ranged"), e.getMessage());
    }

    @Test
    void rejectsAFamilyWithoutLightCombo() {
        assertThrows(IllegalArgumentException.class, () -> parse("id: x\nheavy: { shape: arc, reach: 3 }"));
    }

    @Test
    void saysWhichAttackIsWrong() {
        Exception unknown = assertThrows(IllegalArgumentException.class,
                () -> parse("id: x\nlight:\n  - { id: bad, shape: cube, reach: 3 }"));
        assertTrue(unknown.getMessage().contains("x/bad"), unknown.getMessage());
        Exception far = assertThrows(IllegalArgumentException.class,
                () -> parse("id: x\nlight:\n  - { id: far, shape: arc, reach: 50 }"));
        assertTrue(far.getMessage().contains("x/far"), far.getMessage());
        assertThrows(IllegalArgumentException.class,
                () -> parse("id: x\nlight:\n  - { id: fast, shape: arc, reach: 3, windup: 0 }"));
    }

    @Test
    void readsTheTechniqueAndItsNewFields() throws Exception {
        Moveset m = parse("""
                id: katana
                light:
                  - { id: cut, mastery: 3 }
                technique:
                  id: iaijutsu
                  shape: thrust
                  reach: 6
                  cooldown: 200
                  heal: 0.25
                  spell: fireball
                  mastery: 5
                """);
        AttackDef t = m.special().get(AttackKind.TECHNIQUE);
        assertEquals(200, t.cooldown());
        assertEquals(0.25, t.heal());
        assertEquals("fireball", t.spell());
        assertEquals(5, t.mastery());
        assertEquals(3, m.light().getFirst().mastery());
        // Un especial con id propio lo conserva (debug y CombatAttackEvent); sin id, el de su clave.
        assertEquals("iaijutsu", t.id());
    }

    @Test
    void rejectsAHealOutsideZeroToOne() {
        assertThrows(IllegalArgumentException.class, () -> parse("""
                id: scythe
                light: [ { id: a, heal: 1.5 } ]
                """));
    }
}
