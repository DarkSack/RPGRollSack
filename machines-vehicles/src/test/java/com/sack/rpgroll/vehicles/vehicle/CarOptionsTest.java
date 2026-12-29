package com.sack.rpgroll.vehicles.vehicle;

import static org.junit.jupiter.api.Assertions.*;

import com.sack.rpgroll.vehicles.def.Catalog;
import java.nio.file.Path;
import java.util.UUID;
import org.bukkit.DyeColor;
import org.junit.jupiter.api.Test;

/** Acompañantes, pintura y raya comparten entero con las luces, el brazo y la vista: cambiar uno no toca los demás. */
class CarOptionsTest {
    private static Vehicle car(String id) {
        Path res = Path.of("src/main/resources");
        Catalog c = Catalog.load(res.resolve("vehicles"), res.resolve("modules"));
        return new Vehicle(UUID.randomUUID(), c.vehicles().get(id), UUID.randomUUID(), c, com.sack.rpgroll.utilities.device.Stacks.BUKKIT);
    }

    @Test void aCarStartsWholeTrustedAndInItsColour() {
        Vehicle v = car("sedan");
        assertEquals(ViewMode.FULL, v.view());
        assertEquals(Vehicle.Riders.TRUSTED, v.riders());
        assertEquals(0x2f6aa0, v.color());
        assertTrue(v.wheeled());
    }

    @Test void eachChoiceKeepsTheOthers() {
        Vehicle v = car("sedan");
        v.options |= Vehicle.LIGHTS_ON | Vehicle.LOOK;
        for (Vehicle.Riders r : Vehicle.Riders.values()) for (DyeColor d : DyeColor.values()) {
            v.riders(r);
            v.paint(d);
            assertFalse(v.paint(d)); // del mismo color no gasta
            for (int i = 0; i < 6; i++) {
                Marks.Line kind = v.line();
                Marks.Paint color = v.linePaint();
                v.nextLine(true);
                assertTrue(v.line() == kind && v.linePaint() != color);
                v.nextLine(true);
                v.nextLine(false);
                assertTrue(v.line() != kind && v.linePaint() == color);
            }
            assertEquals(r, v.riders());
            assertEquals(d.getColor().asRGB(), v.color());
            assertTrue(v.option(Vehicle.LIGHTS_ON) && v.option(Vehicle.LOOK) && v.view() == ViewMode.FULL);
        }
        assertFalse(car("bulldozer").paint(DyeColor.RED));
    }

    @Test void theRoadMakesItFasterAndCheaper() {
        Vehicle v = car("sedan");
        assertEquals(6, v.maxSpeed(), 1e-6);
        v.road = 1;
        assertEquals(14, v.maxSpeed(), 1e-6);
        v.road = .5;
        assertEquals(10, v.maxSpeed(), 1e-6);
        long before = v.driveEnergy();
        v.roadEnergy = .5;
        assertEquals(before / 2, v.driveEnergy());
        v = car("sports_car");
        v.road = 1;
        assertEquals(20, v.maxSpeed(), 1e-6); // el tope: un bloque por tick
    }
}
