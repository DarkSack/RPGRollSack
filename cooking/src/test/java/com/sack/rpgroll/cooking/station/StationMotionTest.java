package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.cooking.model.StationKind;
import org.bukkit.util.Transformation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.net.URL;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StationMotionTest {

    private static final float SCALE = 1.002f;

    /** Quien se mueve tiene su pieza en el paquete, y quien no, no la lleva. */
    @ParameterizedTest
    @EnumSource(StationKind.class)
    void everyMovingStationHasItsPart(StationKind kind) {
        for (String folder : new String[]{"items", "models"}) {
            URL part = getClass().getResource("/resourcepack/assets/rpgroll_cooking/" + folder + "/station/" + kind.id() + "_part.json");
            assertEquals(StationMotion.moves(kind), part != null, folder);
        }
    }

    /** El cliente va por el camino corto: un giro de media vuelta o más se vería al revés. */
    @ParameterizedTest
    @EnumSource(value = StationKind.class)
    void stepsAreSmallAndNeverStill(StationKind kind) {
        if (!StationMotion.moves(kind)) {
            return;
        }
        for (long step = 0; step < 48; step++) {
            Transformation a = StationMotion.pose(kind, step, SCALE);
            Transformation b = StationMotion.pose(kind, step + 1, SCALE);
            assertNotEquals(a, b, "quieta en " + step);
            assertTrue(Math.abs(a.getLeftRotation().dot(b.getLeftRotation())) > 0.1, "media vuelta en " + step);
            assertTrue(a.getTranslation().distance(b.getTranslation()) < 0.6, "salto en " + step);
        }
    }

    /** La batidora no gira sobre el centro del bloque: su eje no se mueve del sitio. */
    @Test
    void theWhiskTurnsOnItsOwnAxis() {
        for (long step = 0; step < 8; step++) {
            Transformation pose = StationMotion.pose(StationKind.MIXER, step, SCALE);
            // El modelo sale girado media vuelta: su norte (z = 6 de 16) queda en +z.
            org.joml.Vector3f axis = new org.joml.Vector3f(0, 0, 2 / 16f);
            org.joml.Vector3f moved = new org.joml.Vector3f(axis).mul(SCALE).rotate(pose.getLeftRotation()).add(pose.getTranslation());
            assertEquals(0, moved.distance(new org.joml.Vector3f(axis).mul(SCALE)), 1e-4);
        }
    }
}
