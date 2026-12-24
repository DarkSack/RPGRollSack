package com.sack.rpgroll.mobs.parts;

import com.sack.rpgroll.mobs.parts.PartDefinition.Follow;

import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Dónde va cada parte, qué golpes cuentan y cuánto protege la coraza. */
class PartsLogicTest {

    private static void near(double x, double z, Vector at) {
        assertEquals(0, new Vector(x, 64, z).distance(at), 0.15, "está en " + at);
    }

    private static Trail walked(double[]... corners) {
        Trail trail = new Trail(12);
        trail.reset(new Vector(corners[0][0], 64, corners[0][1]), new Vector(1, 0, 0));
        for (int i = 1; i < corners.length; i++) {
            Vector from = new Vector(corners[i - 1][0], 64, corners[i - 1][1]);
            Vector to = new Vector(corners[i][0], 64, corners[i][1]);
            int steps = (int) Math.round(from.distance(to) / 0.4);
            for (int s = 1; s <= steps; s++) {
                assertTrue(trail.add(from.clone().add(to.clone().subtract(from).multiply(s / (double) steps))));
            }
        }
        return trail;
    }

    @Test
    void followsWhereTheHeadWent() {
        Trail trail = walked(new double[] {0, 0}, new double[] {10, 0}, new double[] {10, 5});
        near(10, 3, trail.behind(2).orElseThrow());
        near(10, 0, trail.behind(5).orElseThrow());
        near(7, 0, trail.behind(8).orElseThrow());
    }

    @Test
    void appearsStretchedBehind() {
        Trail trail = new Trail(12);
        trail.reset(new Vector(0, 64, 0), new Vector(0, 0.5, 3));
        near(0, -1.6, trail.behind(1.6).orElseThrow());
        near(0, -9.6, trail.behind(9.6).orElseThrow());
    }

    @Test
    void aTeleportCutsTheTrail() {
        Trail trail = walked(new double[] {0, 0}, new double[] {10, 0});
        assertFalse(trail.add(new Vector(60, 64, 0)));
        trail.reset(new Vector(60, 64, 0), new Vector(1, 0, 0));
        near(52, 0, trail.behind(8).orElseThrow());
    }

    /** No crece sin fin por mucho que ande. */
    @Test
    void forgetsWhatIsTooFarBehind() {
        Trail trail = walked(new double[] {0, 0}, new double[] {200, 0});
        assertTrue(trail.behind(1000).orElseThrow().getX() > 180);
    }

    private final UUID ana = UUID.randomUUID();
    private final UUID beto = UUID.randomUUID();

    @Test
    void oneSweepOneHit() {
        Hits hits = new Hits();
        assertTrue(hits.first(ana, null, 100));
        assertFalse(hits.first(ana, null, 100));
        assertFalse(hits.first(ana, null, 100));
        assertTrue(hits.first(ana, null, 101));
    }

    @Test
    void twoPlayersBothCount() {
        Hits hits = new Hits();
        assertTrue(hits.first(ana, null, 100));
        assertTrue(hits.first(beto, null, 100));
    }

    @Test
    void eachArrowCounts() {
        Hits hits = new Hits();
        UUID first = UUID.randomUUID();
        assertTrue(hits.first(ana, first, 100));
        assertTrue(hits.first(ana, UUID.randomUUID(), 100));
        assertFalse(hits.first(ana, first, 101), "la que perfora no cuenta por cada parte");
        assertTrue(hits.first(ana, null, 100), "ni quita un espadazo");
    }

    private static final PartDefinition CRYSTAL = new PartDefinition("crystal", null, 1, Follow.FIXED, 1,
            List.of(new Vector()), 1, 60, true, 40_000, 1);
    private static final PartDefinition BODY = new PartDefinition("body", null, 1, Follow.CHAIN, 1, List.of(), 1, 0,
            false, 40_000, 1);

    @Test
    void coatProtectsWhileOneStands() {
        Coat coat = new Coat(List.of(CRYSTAL, CRYSTAL, BODY));
        assertEquals(0.2, coat.factor(0));
        assertFalse(coat.hurt(0, 59, 0));
        assertTrue(coat.hurt(0, 1, 1000));
        assertFalse(coat.whole(0, 1000));
        assertEquals(0.2, coat.factor(1000));
        assertTrue(coat.hurt(1, 500, 9000));
        assertEquals(1, coat.factor(9000));
        assertFalse(coat.hurt(1, 500, 9000), "rota no se rompe otra vez");
        assertEquals(1, coat.factor(48_999), "40 s desde la última");
        assertEquals(0.2, coat.factor(49_000));
        assertFalse(coat.hurt(0, 59, 49_000), "vuelve entera");
    }

    @Test
    void aBodyNeitherBreaksNorProtects() {
        Coat coat = new Coat(List.of(BODY));
        assertEquals(1, coat.factor(0));
        assertFalse(coat.hurt(0, 10_000, 0));
        assertTrue(coat.whole(0, 0));
    }

}
