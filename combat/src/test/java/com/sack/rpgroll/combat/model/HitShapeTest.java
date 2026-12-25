package com.sack.rpgroll.combat.model;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

class HitShapeTest {

    private static final Vector FEET = new Vector(0, 0, 0);
    private static final Vector EYE = new Vector(0, 1.62, 0);
    private static final Vector FORWARD = new Vector(0, 0, 1);

    /** Una entidad del tamaño de un jugador con los pies en (x, y, z). */
    private static BoundingBox body(double x, double y, double z) {
        return new BoundingBox(x - 0.3, y, z - 0.3, x + 0.3, y + 1.8, z + 0.3);
    }

    private static boolean hits(HitShape shape, Vector direction, BoundingBox target) {
        return shape.hits(EYE, FEET, direction, target, 0);
    }

    @Test
    void arcReachesFrontButNotBeyondReach() {
        HitShape arc = HitShape.arc(3, 90, 1.5);
        assertTrue(hits(arc, FORWARD, body(0, 0, 3.2)), "el borde cercano está a 2,9");
        assertFalse(hits(arc, FORWARD, body(0, 0, 3.4)), "el borde cercano está a 3,1");
    }

    @Test
    void arcIsLimitedByItsAngle() {
        BoundingBox side = body(2, 0, 0);
        assertFalse(hits(HitShape.arc(3, 90, 1.5), FORWARD, side));
        assertTrue(hits(HitShape.arc(3, 200, 1.5), FORWARD, side));
    }

    @Test
    void fullCircleHitsBehind() {
        BoundingBox behind = body(0, 0, -2);
        assertFalse(hits(HitShape.arc(3, 180, 1.5), FORWARD, behind));
        assertTrue(hits(HitShape.arc(3, 360, 1.5), FORWARD, behind));
    }

    @Test
    void arcDoesNotReachTargetsFarAboveOrBelow() {
        HitShape arc = HitShape.arc(3, 90, 1.5);
        assertFalse(hits(arc, FORWARD, body(0, 4, 2)));
        assertFalse(hits(arc, FORWARD, body(0, -4, 2)));
    }

    @Test
    void arcFollowsThePitch() {
        Vector down = new Vector(0, -1, 1).normalize();
        assertTrue(hits(HitShape.arc(3, 90, 1.5), down, body(0, -1.5, 1.5)));
    }

    @Test
    void arcLookingStraightDownStillHitsWhatIsAtTheFeet() {
        assertTrue(hits(HitShape.arc(3, 90, 1.5), new Vector(0, -1, 0), body(0.5, 0, 0.5)));
    }

    /** Los cristales del Gólem cristalino, vistos desde sus pies: a más de 50 grados. */
    @Test
    void arcAlwaysHitsWhatIsUnderTheCrosshairWithinReach() {
        HitShape arc = HitShape.arc(3, 90, 1.5);
        BoundingBox crystal = new BoundingBox(-0.3, 3.3, 0.5, 0.3, 5.2, 1.1);
        assertTrue(hits(arc, new Vector(0, 2, 0.8).normalize(), crystal), "encima y en la mira");
        assertFalse(hits(arc, FORWARD, crystal), "encima, mirando al frente");
        assertFalse(hits(arc, new Vector(0, 2, 0.8).normalize(), crystal.clone().shift(0, 2, 0)), "en la mira y lejos");
    }

    @Test
    void arcHitsTargetOverlappingTheAttacker() {
        assertTrue(hits(HitShape.arc(3, 60, 1.5), FORWARD, body(0, 0, 0)));
    }

    @Test
    void thrustIsLongAndNarrow() {
        HitShape thrust = HitShape.thrust(4.5, 0.2);
        assertTrue(hits(thrust, FORWARD, body(0, 0, 4.6)));
        assertFalse(hits(thrust, FORWARD, body(0, 0, 5.1)));
        assertFalse(hits(thrust, FORWARD, body(1, 0, 3)));
    }

    @Test
    void slamHitsAroundThePointInFront() {
        HitShape slam = HitShape.slam(2, 1.5);
        assertTrue(hits(slam, FORWARD, body(1, 0, 2)));
        assertFalse(hits(slam, FORWARD, body(0, 0, -1)));
        assertFalse(hits(slam, FORWARD, body(0, 3, 2)));
    }

    @Test
    void marginWidensTheShape() {
        HitShape arc = HitShape.arc(3, 90, 1.5);
        BoundingBox almost = body(0, 0, 3.4);
        assertFalse(arc.hits(EYE, FEET, FORWARD, almost, 0));
        assertTrue(arc.hits(EYE, FEET, FORWARD, almost, 0.2));
    }

    @Test
    void scalingChangesTheReach() {
        assertTrue(hits(HitShape.thrust(3, 0.2).scaled(1.5), FORWARD, body(0, 0, 4.5)));
    }
}
