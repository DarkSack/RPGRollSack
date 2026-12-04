package com.sack.rpgroll.utilities.api;

/** Para qué sirve un depósito de fluido. */
public enum FluidRole {
    /** Lo que gasta el dispositivo; se llena por las caras de Entrada y con cubos. */
    INPUT,
    /** Lo que da; se vacía por las caras de Salida y con cubos vacíos. */
    OUTPUT,
    /** Las dos cosas, como un tanque: admite por las caras de Entrada y empuja por las de Salida. */
    BUFFER
}
