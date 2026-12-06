package com.sack.rpgroll.combat.damage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class DamagePipelineTest {

    private static final DamageRules RULES = new DamageRules(true, 0.5, 0.6, 0.2, 0.4, 1.0, 0.8, 0);
    private static final double EPS = 1e-9;

    private static HitInput hit(double attack) {
        return new HitInput(attack, 1, 1, 1, false, false, 0, false);
    }

    @Test
    void plainHitIsVanillaTimesAttack() {
        assertEquals(12, DamagePipeline.damage(10, false, hit(1.2), RULES), EPS);
    }

    @Test
    void vanillaCriticalIsRemovedOnlyWhenConfigured() {
        assertEquals(10, DamagePipeline.damage(15, true, hit(1), RULES), EPS);
        DamageRules keep = new DamageRules(false, 0.5, 0.6, 0.2, 0.4, 1.0, 0.8, 0);
        assertEquals(15, DamagePipeline.damage(15, true, hit(1), keep), EPS);
    }

    @Test
    void everyFactorMultiplies() {
        HitInput all = new HitInput(2, 1.1, 1.5, 1.4, true, true, 0, true);
        assertEquals(2 * 1.1 * 1.5 * 1.4 * 0.5 * 0.6 * 0.8, DamagePipeline.scale(all, RULES), EPS);
    }

    @Test
    void secondaryTargetsFallOffDownToTheFloor() {
        assertEquals(0.8, DamagePipeline.scale(new HitInput(1, 1, 1, 1, false, false, 1, false), RULES), EPS);
        assertEquals(0.4, DamagePipeline.scale(new HitInput(1, 1, 1, 1, false, false, 9, false), RULES), EPS);
    }

    @Test
    void counterMultipliesToo() {
        HitInput counter = new HitInput(1.2, 1, 1, 1, false, false, 0, false, 1.5);
        assertEquals(1.8, DamagePipeline.scale(counter, RULES), EPS);
        assertEquals(1, hit(1).counter(), "sin contraataque vale 1");
    }

    @Test
    void capLimitsTheHitWhenSet() {
        DamageRules capped = new DamageRules(true, 0.5, 0.6, 0.2, 0.4, 1.0, 0.8, 25);
        assertEquals(25, DamagePipeline.damage(100, false, hit(2), capped), EPS);
    }

    @Test
    void neverNegative() {
        assertEquals(0, DamagePipeline.damage(-3, false, hit(1), RULES), EPS);
    }
}
