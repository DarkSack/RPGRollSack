package com.sack.rpgroll.combat.defense;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.combat.defense.Defender.Side;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

class DefenderTest {

    private static final double EPS = 1e-9;
    private final Defender defender = new Defender();

    /** Pulsa y suelta {@code side} en {@code tick}; devuelve lo que detectó al pulsar. */
    private Side tap(Side side, long tick) {
        Side out = defender.input(side == Side.LEFT, side == Side.RIGHT, side == Side.BACK, tick, 6);
        defender.input(false, false, false, tick + 1, 6);
        return out;
    }

    @Test
    void doubleTapInsideTheWindowDodges() {
        assertNull(tap(Side.LEFT, 100));
        assertEquals(Side.LEFT, tap(Side.LEFT, 105));
        assertNull(tap(Side.LEFT, 107), "el tercer toque empieza otro doble toque");
    }

    @Test
    void slowTapsOrDifferentKeysDoNot() {
        assertNull(tap(Side.RIGHT, 0));
        assertNull(tap(Side.RIGHT, 7));
        assertNull(tap(Side.LEFT, 8));
        assertNull(tap(Side.BACK, 10));
        assertEquals(Side.BACK, tap(Side.BACK, 12));
    }

    @Test
    void holdingTheKeyIsNotATap() {
        defender.input(true, false, false, 0, 6);
        defender.input(true, false, false, 2, 6);
        assertNull(defender.input(true, false, true, 3, 6), "otra tecla cambia el estado, la izquierda sigue");
        assertNull(defender.input(true, false, false, 4, 6));
    }

    @Test
    void dodgeHasACooldownAndInvulnerability() {
        assertTrue(defender.ready(100));
        assertTrue(defender.dodge(100, 16, 6));
        assertFalse(defender.ready(115));
        assertTrue(defender.invulnerable(100));
        assertTrue(defender.invulnerable(105));
        assertFalse(defender.invulnerable(106));
        assertFalse(defender.dodge(115, 16, 6));
        assertTrue(defender.dodge(116, 16, 6));
    }

    @Test
    void onlyTheFirstHitDodgedCountsAsPerfect() {
        defender.dodge(0, 16, 6);
        assertTrue(defender.perfect());
        assertFalse(defender.perfect());
        defender.dodge(20, 16, 6);
        assertTrue(defender.perfect());
    }

    @Test
    void raisingTheGuardAgainTooSoonLosesTheParry() {
        defender.raise(100);
        assertTrue(defender.parryAllowed(10), "la primera vez");
        defender.raise(105);
        assertFalse(defender.parryAllowed(10));
        defender.raise(115);
        assertTrue(defender.parryAllowed(10));
        defender.raise(115);
        assertTrue(defender.parryAllowed(10), "dos avisos del mismo clic (una mano y la otra) cuentan uno");
    }

    @Test
    void sidesAreRelativeToWhereThePlayerLooks() {
        // Yaw 0 mira al sur (+Z): la derecha es el oeste (-X).
        assertVector(new Vector(-1, 0, 0), Side.RIGHT.direction(0));
        assertVector(new Vector(1, 0, 0), Side.LEFT.direction(0));
        assertVector(new Vector(0, 0, -1), Side.BACK.direction(0));
        // Yaw 90 mira al oeste (-X): la derecha es el norte (-Z).
        assertVector(new Vector(0, 0, -1), Side.RIGHT.direction(90));
        assertVector(new Vector(1, 0, 0), Side.BACK.direction(90));
    }

    private static void assertVector(Vector expected, Vector actual) {
        assertEquals(expected.getX(), actual.getX(), EPS);
        assertEquals(expected.getY(), actual.getY(), EPS);
        assertEquals(expected.getZ(), actual.getZ(), EPS);
    }
}
