package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.vehicles.def.Catalog;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VehicleBodyTest {
    @Test void aClickReachesTheWholeLengthAndNoFurther() {
        Path res = Path.of("src/main/resources");
        Catalog.load(res.resolve("vehicles"), res.resolve("modules")).vehicles().values().stream().filter(v -> v.legs() == 0).forEach(v -> {
            double cab = v.width() + .75, half = v.length() / 2;
            List<Double> ends = VehicleBody.ends(v.length(), v.width(), v.seatZ(), cab);
            for (double z = -half + .41; z < half - .4; z += .05) {
                double at = z;
                assertTrue(Math.abs(at - v.seatZ()) <= cab / 2 || ends.stream().anyMatch(e -> Math.abs(at - e) <= v.width() / 2 + 1e-6), v.id() + " " + at);
            }
            ends.forEach(e -> assertTrue(Math.abs(e) + v.width() / 2 <= Math.max(half, v.width()) + 1e-6, v.id() + " " + e));
        });
        assertEquals(List.of(), VehicleBody.ends(2.34, 1.44, 0, 2.19)); // en una corta basta la de la cabina
    }
}
