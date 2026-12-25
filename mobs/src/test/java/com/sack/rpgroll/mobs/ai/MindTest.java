package com.sack.rpgroll.mobs.ai;

import com.sack.rpgroll.mobs.ai.Mind.Heading;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/** El rumbo de quien ha visto. Los grados son los de {@link Vec#angleTo}: 0 es +x y 90 es +z. */
class MindTest {

    private static final UUID ANA = new UUID(0, 1);

    private final Mind mind = new Mind(new Vec(0, 64, 0));

    private Heading seen(double x, double z, long when) {
        mind.saw(ANA, new Vec(x, 64, z), when);
        return mind.heading(ANA);
    }

    @Test
    void headingOfWhoRuns() {
        seen(0, 0, 1000);
        Heading east = seen(2, 0, 1500);
        assertEquals(0, east.degrees(), 0.01);
        assertEquals(4, east.speed(), 0.01);
        assertEquals(90, seen(2, 9, 2600).degrees(), 0.01, "lo de hace más de segundo y medio no cuenta");
    }

    @Test
    void standingStillHasNone() {
        seen(0, 0, 1000);
        assertNull(seen(0.2, 0, 1500));
    }

    @Test
    void whoStopsHasNone() {
        seen(0, 0, 1000);
        seen(2, 0, 1500);
        seen(2, 0, 2000);
        seen(2, 0, 2500);
        assertNull(seen(2, 0, 3100));
    }

    @Test
    void oneLookIsNotEnough() {
        assertNull(mind.heading(ANA));
        assertNull(seen(5, 5, 1000));
    }

    @Test
    void sameMomentTwice() {
        seen(0, 0, 1000);
        assertNull(seen(3, 0, 1000));
        assertEquals(4, seen(5, 0, 1500).speed(), 0.01, "vale la última de ese momento");
    }

    @Test
    void s40_aTeleportForgetsIt() {
        seen(0, 0, 1000);
        seen(2, 0, 1500);
        assertNull(seen(18, 0, 2000));
        assertNotNull(seen(20, 0, 2500));
    }

    @Test
    void slowServerHasNone() {
        seen(0, 0, 1000);
        assertNull(seen(8, 0, 3000));
    }

    @Test
    void itStaysAfterLosingSight() {
        seen(0, 0, 1000);
        seen(2, 0, 1500);
        mind.heard(ANA, new Vec(9, 64, 9), 60_000);
        assertEquals(0, mind.heading(ANA).degrees(), 0.01);
    }

    @Test
    void forgottenWithThePlayer() {
        seen(0, 0, 1000);
        seen(2, 0, 1500);
        mind.forget(ANA);
        assertNull(mind.heading(ANA));
        seen(0, 0, 2000);
        seen(2, 0, 2500);
        mind.forgetAll();
        assertNull(mind.heading(ANA));
    }

}
