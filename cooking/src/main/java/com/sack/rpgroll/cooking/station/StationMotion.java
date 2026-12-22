package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.cooking.model.StationKind;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Cómo se mueve la pieza de cada estación mientras cocina: una postura por paso, y entre dos pasos el cliente la lleva solo.
 * El modelo de la pieza es {@code station/<id>_part}, de tools/cooking/estaciones.py.
 */
final class StationMotion {

    /** Un píxel del modelo. */
    private static final float PX = 1 / 16f;

    private StationMotion() {
    }

    static boolean moves(StationKind kind) {
        return switch (kind) {
            case MILL, MORTAR, BOARD, MIXER, PREP, PRESS, POT, FERMENTER, RACK -> true;
            default -> false;
        };
    }

    /** Un giro por paso siempre es de menos de media vuelta: el cliente va por el camino corto. */
    static Transformation pose(StationKind kind, long step, float scale) {
        return switch (kind) {
            case MILL -> turn(step * 90, 0, scale);
            case POT -> turn(step * 60, 0, scale);
            case MIXER -> turn(step * 150, 2, scale);
            case MORTAR -> shift(wave(step, 1), step % 2 * 3, wave(step + 1, 1), scale);
            case BOARD -> shift(wave(step / 2, 1.5f), step % 2 * 2.5f, 0, scale);
            case PREP -> shift(0, 0, wave(step, 4), scale);
            case PRESS -> shift(0, wave(step, 1.75f) - 1.75f, 0, scale);
            case FERMENTER -> shift(0, step % 2, 0, scale);
            case RACK -> swing(wave(step, 5), scale);
            default -> throw new IllegalArgumentException(kind.id());
        };
    }

    /** 0, a, 0, -a y vuelta a empezar. */
    private static float wave(long step, float a) {
        return switch ((int) (step % 4)) {
            case 1 -> a;
            case 3 -> -a;
            default -> 0;
        };
    }

    private static Transformation shift(float x, float y, float z, float scale) {
        return new Transformation(new Vector3f(x, y, z).mul(PX), new Quaternionf(), new Vector3f(scale), new Quaternionf());
    }

    /** @param z a cuántos píxeles del centro está el eje, hacia quien mira la estación */
    private static Transformation turn(long degrees, float z, float scale) {
        return around(new Quaternionf().rotationY((float) Math.toRadians(degrees % 360)), new Vector3f(0, 0, z), scale);
    }

    /** Cuelga del travesaño, 21 píxeles por encima del centro. */
    private static Transformation swing(float degrees, float scale) {
        return around(new Quaternionf().rotationX((float) Math.toRadians(degrees)), new Vector3f(0, 21, 0), scale);
    }

    private static Transformation around(Quaternionf turn, Vector3f axis, float scale) {
        Vector3f from = axis.mul(PX * scale);
        return new Transformation(new Vector3f(from).sub(new Vector3f(from).rotate(turn)), turn, new Vector3f(scale), new Quaternionf());
    }
}
