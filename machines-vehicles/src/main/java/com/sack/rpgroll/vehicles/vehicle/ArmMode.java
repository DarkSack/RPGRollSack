package com.sack.rpgroll.vehicles.vehicle;

import java.util.Locale;

/** Cómo se maneja el brazo. Se elige en el panel y se guarda con la máquina. */
public enum ArmMode {
    /** Cada pulsación, una palada. */
    BITE,
    /** Cava mientras se mantiene Espacio. */
    HOLD,
    /** Espacio cambia entre conducir y mover el brazo con las teclas; el clic muerde. */
    LEVERS,
    /** Una pulsación carga el cucharón y la siguiente lo vuelca. */
    HAUL;

    /** Dos bits de las opciones del vehículo. Todo a cero, como los que ya había, es {@link #BITE}. */
    private static final int SHIFT = 3, MASK = 3 << SHIFT;

    static ArmMode of(int options) { return values()[(options & MASK) >> SHIFT]; }

    int in(int options) { return options & ~MASK | ordinal() << SHIFT; }

    /** El siguiente, o el anterior con {@code by} = -1. */
    public ArmMode step(int by) { return values()[Math.floorMod(ordinal() + by, values().length)]; }

    public String key() { return name().toLowerCase(Locale.ROOT); }
}
