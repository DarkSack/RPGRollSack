package com.sack.rpgroll.vehicles;

import static org.junit.jupiter.api.Assertions.*;

import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class VehicleListenerTest {
    @Test void theBiggestLimitWinsAndAWildcardIsNotANumber() {
        assertEquals(2, VehicleListener.limit(Stream.of("rpgvehicles.use"), 2));
        assertEquals(2, VehicleListener.limit(Stream.of("rpgvehicles.limit.*"), 2)); // con esto nadie podía colocar ninguno
        assertEquals(7, VehicleListener.limit(Stream.of("rpgvehicles.limit.*", "rpgvehicles.limit.3", "rpgvehicles.limit.7"), 2));
        assertEquals(1, VehicleListener.limit(Stream.of("rpgvehicles.limit.1"), 2));
        assertEquals(2, VehicleListener.limit(Stream.of("rpgvehicles.limit.99999999999"), 2));
    }
}
