package com.sack.rpgroll.combat.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

class FlightTest {

    private static final Vector HOME = new Vector(0, 0, 0);

    private static Flight flight(double reach, int maxTargets) {
        return new Flight(new Vector(0, 0, 0), new Vector(2, 0, 0), 1, reach, maxTargets);
    }

    private static List<Double> xs(Flight flight, Vector owner) {
        List<Double> out = new ArrayList<>();
        while (!flight.done()) {
            flight.step(owner);
            out.add(flight.position().getX());
        }
        return out;
    }

    @Test
    void goesOutAsFarAsItsReachAndComesBack() {
        assertEquals(List.of(1.0, 2.0, 3.0, 2.0, 1.0, 0.0), xs(flight(3, 3), HOME));
    }

    @Test
    void stopsAtTheReachEvenIfTheStepIsLonger() {
        assertEquals(List.of(1.0, 2.0, 2.5, 1.5, 0.5, 0.0), xs(flight(2.5, 3), HOME));
    }

    @Test
    void turnsBackWhenItHitsAWall() {
        Flight flight = flight(10, 3);
        flight.step(HOME);
        flight.step(HOME);
        flight.turnBack();
        assertTrue(flight.returning());
        assertEquals(List.of(1.0, 0.0), xs(flight, HOME));
    }

    @Test
    void followsAnOwnerThatMoves() {
        Flight flight = flight(1, 3);
        flight.step(HOME);
        flight.step(new Vector(1, 0, 3));
        assertEquals(1, flight.position().getX(), 1e-9);
        assertEquals(1, flight.position().getZ(), 1e-9);
    }

    @Test
    void givesUpOnAnOwnerThatRunsAway() {
        Flight flight = flight(2, 3);
        int ticks = 0;
        while (!flight.done() && ticks < 1000) {
            flight.step(new Vector(-5 - ticks * 2, 0, 0));
            ticks++;
        }
        assertTrue(flight.done());
        assertTrue(ticks < 100, ticks + " ticks");
    }

    @Test
    void hitsEachTargetOncePerWayUpToTheLimit() {
        Flight flight = flight(3, 2);
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        UUID c = UUID.randomUUID();
        assertTrue(flight.claim(a));
        assertFalse(flight.claim(a));
        assertTrue(flight.claim(b));
        assertFalse(flight.claim(c));
        flight.turnBack();
        assertTrue(flight.claim(a));
    }
}
