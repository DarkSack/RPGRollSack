package com.sack.rpgroll.utilities.api;

/**
 * Un depósito de fluido de un tipo de dispositivo.
 *
 * @param capacity en mB, de 0 a 10 000 000; 0 = escondido: no se ve ni se usa, pero lo que tenga se conserva
 */
public record TankSpec(FluidRole role, long capacity) {
    public static final long MAX = 10_000_000L;

    public TankSpec {
        if (role == null) throw new IllegalArgumentException("depósito sin papel");
        if (capacity < 0 || capacity > MAX) throw new IllegalArgumentException("capacidad no válida: " + capacity);
    }
}
