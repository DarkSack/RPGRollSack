package com.sack.rpgroll.combat.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.sack.rpgroll.combat.model.AttackDef;
import com.sack.rpgroll.combat.model.AttackKind;
import com.sack.rpgroll.combat.model.HitShape;
import com.sack.rpgroll.combat.model.Moveset;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

class AttackSelectorTest {

    private static AttackDef attack(String id) {
        return AttackDef.builder(id, HitShape.arc(3, 90, 1.5)).build();
    }

    private static final Moveset FULL = new Moveset("sword", "Espada", false, 12,
            List.of(attack("l1"), attack("l2")), List.of(attack("d1")),
            Map.of(AttackKind.HEAVY, attack("h"), AttackKind.SPRINT, attack("s"),
                    AttackKind.JUMP, attack("j"), AttackKind.PLUNGE, attack("p")), null);
    private static final Moveset BARE = new Moveset("bare", "Sin más", false, 12,
            List.of(attack("l1")), List.of(), Map.of(), null);

    private static String pick(Moveset m, boolean sneak, boolean sprint, boolean air, double fall, boolean dual,
                               int combo) {
        return AttackSelector.select(m, new Stance(sneak, sprint, air, fall), dual, combo, 1.5).attack().id();
    }

    @Test
    void standingStillFollowsTheLightCombo() {
        assertEquals("l1", pick(FULL, false, false, false, 0, false, 0));
        assertEquals("l2", pick(FULL, false, false, false, 0, false, 1));
    }

    @Test
    void dualWieldUsesItsOwnCombo() {
        assertEquals("d1", pick(FULL, false, false, false, 0, true, 0));
        assertEquals("l1", pick(BARE, false, false, false, 0, true, 0), "sin combo doble usa el normal");
    }

    @Test
    void movementPicksTheSpecialAttack() {
        assertEquals("h", pick(FULL, true, false, false, 0, false, 0));
        assertEquals("s", pick(FULL, false, true, false, 0, false, 0));
        assertEquals("j", pick(FULL, false, true, true, 0.4, false, 0));
        assertEquals("p", pick(FULL, true, true, true, 2, false, 0));
    }

    @Test
    void counterWinsOverEverythingWhenTheFamilyHasOne() {
        Moveset withCounter = new Moveset("katana", "Katana", true, 12, List.of(attack("l1")), List.of(),
                Map.of(AttackKind.HEAVY, attack("h"), AttackKind.COUNTER, attack("c")), null);
        var choice = AttackSelector.select(withCounter, new Stance(true, false, false, 0), false, 0, 1.5, true);
        assertEquals(AttackKind.COUNTER, choice.kind());
        assertEquals("c", choice.attack().id());
        assertEquals("h", AttackSelector.select(withCounter, new Stance(true, false, false, 0), false, 0, 1.5, false)
                .attack().id(), "sin ventana, el contraataque no sale");
        assertEquals("h", AttackSelector.select(FULL, new Stance(true, false, false, 0), false, 0, 1.5, true)
                .attack().id(), "sin counter en la familia, sale el que toque");
    }

    @Test
    void missingSpecialsFallBackToLight() {
        assertEquals("l1", pick(BARE, true, false, false, 0, false, 0));
        assertEquals("l1", pick(BARE, false, false, true, 9, false, 0));
    }

    private static AttackDef locked(String id, int level) {
        return AttackDef.builder(id, HitShape.arc(3, 90, 1.5)).mastery(level).build();
    }

    @Test
    void aLockedComboStepCutsTheComboThere() {
        Moveset m = new Moveset("sword", "Espada", false, 12, List.of(attack("l1"), attack("l2"), locked("l3", 5),
                attack("l4")), List.of(), Map.of(), null);
        assertEquals(List.of("l1", "l2"), m.combo(false, 4).stream().map(AttackDef::id).toList());
        assertEquals(4, m.combo(false, 5).size());
        assertEquals(List.of("l1"), new Moveset("x", "X", false, 12, List.of(locked("l1", 9)), List.of(), Map.of(),
                null).combo(false, 1).stream().map(AttackDef::id).toList(), "el primer paso sale siempre");
    }

    @Test
    void aLockedSpecialFallsBackToTheCombo() {
        Moveset m = new Moveset("sword", "Espada", false, 12, List.of(attack("l1")), List.of(),
                Map.of(AttackKind.HEAVY, locked("h", 10)), null);
        Stance sneaking = new Stance(true, false, false, 0);
        assertEquals("l1", AttackSelector.select(m, sneaking, false, 0, 1.5, false, 9).attack().id());
        assertEquals("h", AttackSelector.select(m, sneaking, false, 0, 1.5, false, 10).attack().id());
    }
}
