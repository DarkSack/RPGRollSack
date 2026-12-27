package com.sack.rpgroll.vehicles.vehicle;

import java.util.Locale;

/** Qué ve de su máquina quien la conduce; los demás la ven siempre entera. Se elige en el panel y se guarda con ella. */
public enum ViewMode {
    /** Todo menos la carrocería, y en su lugar el borde bajo de la cabina. */
    CAB(true, true, true),
    /** Todo menos la carrocería. */
    CLEAR(true, true, false),
    /** Solo lo que trabaja: lo de delante y el brazo. */
    TOOL(false, true, false),
    /** Solo el borde de la cabina. */
    RIM(false, false, true),
    NONE(false, false, false),
    FULL(true, true, false);

    /** Tres bits de las opciones del vehículo. Todo a cero es {@link #CAB}. */
    private static final int SHIFT = 6, MASK = 7 << SHIFT;

    final boolean running, tool, rim;

    ViewMode(boolean running, boolean tool, boolean rim) {
        this.running = running;
        this.tool = tool;
        this.rim = rim;
    }

    static ViewMode of(int options) { return values()[Math.min((options & MASK) >> SHIFT, values().length - 1)]; }

    public int in(int options) { return options & ~MASK | ordinal() << SHIFT; }

    /** El siguiente, o el anterior con {@code by} = -1. */
    public ViewMode step(int by) { return values()[Math.floorMod(ordinal() + by, values().length)]; }

    public String key() { return name().toLowerCase(Locale.ROOT); }
}
