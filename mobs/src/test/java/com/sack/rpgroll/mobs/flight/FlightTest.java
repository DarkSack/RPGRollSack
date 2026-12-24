package com.sack.rpgroll.mobs.flight;

import com.sack.rpgroll.mobs.flight.Flight.Stage;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Cuándo sube, cuándo baja y qué lo tira. */
class FlightTest {

    private static final double FREE = 30;

    private final Flight flight = new Flight(new FlightDefinition(7, 0.5, 10_000, 14_000, 6, 4000));

    /** Lo deja en el aire a los 15 000 ms. */
    private void fly() {
        flight.next(0, FREE, 0, false);
        flight.next(14_000, FREE, 0, false);
        assertEquals(Stage.AIR, flight.next(15_000, FREE, 7, false));
    }

    @Test
    void staysOnTheGroundAtFirst() {
        assertEquals(Stage.GROUND, flight.next(0, FREE, 0, false));
        assertEquals(Stage.GROUND, flight.next(13_999, FREE, 0, false));
        assertEquals(Stage.RISING, flight.next(14_000, 8, 0, false));
    }

    @Test
    void finishesItsAttackBeforeTakingOff() {
        flight.next(0, FREE, 0, false);
        assertEquals(Stage.GROUND, flight.next(14_000, FREE, 0, true));
        assertEquals(Stage.RISING, flight.next(14_500, FREE, 0, false));
    }

    @Test
    void comesDownAfterItsTime() {
        fly();
        assertEquals(Stage.AIR, flight.next(24_999, FREE, 7, false));
        assertEquals(Stage.LANDING, flight.next(25_000, FREE, 7, false));
        assertEquals(Stage.LANDING, flight.next(25_500, FREE, 4, false));
        assertEquals(Stage.GROUND, flight.next(26_000, FREE, 0.2, false));
        assertEquals(Stage.GROUND, flight.next(39_999, FREE, 0, false));
        assertEquals(Stage.RISING, flight.next(40_000, FREE, 0, false));
    }

    @Test
    void waitsForItsAttackButNotForever() {
        fly();
        assertEquals(Stage.AIR, flight.next(25_000, FREE, 7, true));
        assertEquals(Stage.AIR, flight.next(27_999, FREE, 7, true));
        assertEquals(Stage.LANDING, flight.next(28_000, FREE, 7, true));
    }

    @Test
    void doesNotTakeOffUnderALowCeiling() {
        flight.next(0, FREE, 0, false);
        assertEquals(Stage.GROUND, flight.next(14_000, 4.9, 0, false));
        assertEquals(Stage.RISING, flight.next(14_100, 5, 0, false));
    }

    @Test
    void aCeilingBringsItDown() {
        fly();
        assertEquals(Stage.LANDING, flight.next(16_000, 2, 7, false));
    }

    /** Bajo un techo que no deja llegar a su altura, no se queda subiendo para siempre. */
    @Test
    void aLowRoomStillCountsAsFlying() {
        flight.next(0, FREE, 0, false);
        flight.next(14_000, 6, 0, false);
        assertEquals(Stage.RISING, flight.next(16_999, 3, 3, false));
        assertEquals(Stage.AIR, flight.next(17_000, 3, 3, false));
    }

    /** Si se engancha al bajar, vuelve al suelo igual. */
    @Test
    void neverStuckLanding() {
        fly();
        flight.next(25_000, FREE, 7, false);
        assertEquals(Stage.GROUND, flight.next(30_000, FREE, 7, false));
    }

    @Test
    void enoughDamageKnocksItDown() {
        fly();
        flight.hurt(3);
        assertEquals(Stage.AIR, flight.next(16_000, FREE, 7, false));
        flight.hurt(3);
        assertEquals(Stage.STUNNED, flight.stage());
        assertEquals(Stage.STUNNED, flight.next(16_100, FREE, 7, false));
        assertEquals(Stage.STUNNED, flight.next(20_099, FREE, 0, false));
        assertEquals(Stage.GROUND, flight.next(20_100, FREE, 0, false));
    }

    @Test
    void damageOnTheGroundDoesNotCount() {
        flight.next(0, FREE, 0, false);
        flight.hurt(50);
        assertEquals(Stage.GROUND, flight.stage());
        flight.next(14_000, FREE, 0, false);
        flight.next(15_000, FREE, 7, false);
        flight.hurt(5);
        assertEquals(Stage.AIR, flight.stage());
    }

    @Test
    void eachFlightStartsFromZero() {
        fly();
        flight.hurt(5);
        flight.next(25_000, FREE, 7, false);
        flight.next(26_000, FREE, 0, false);
        flight.next(40_000, FREE, 0, false);
        flight.next(41_000, FREE, 7, false);
        flight.hurt(5);
        assertEquals(Stage.AIR, flight.stage());
    }

    @Test
    void aDiveLandsAtOnce() {
        fly();
        flight.land();
        assertEquals(Stage.LANDING, flight.stage());
        assertEquals(Stage.GROUND, flight.next(15_500, FREE, 0, false));
    }

    @Test
    void landingOnTheGroundDoesNothing() {
        flight.land();
        assertEquals(Stage.GROUND, flight.stage());
    }

    /** {@code FLY}: despega ya, si hay sitio. */
    @Test
    void takesOffWhenTold() {
        Flight flight = new Flight(new FlightDefinition(7, 0.5, 10_000, 14_000, 6, 4000));
        flight.next(0, 20, 0, false);
        flight.rise();
        assertEquals(Flight.Stage.GROUND, flight.next(100, 3, 0, false), "bajo techo, no");
        assertEquals(Flight.Stage.GROUND, flight.next(200, 20, 0, true), "acaba el ataque");
        assertEquals(Flight.Stage.RISING, flight.next(300, 20, 0, false));
    }

}
