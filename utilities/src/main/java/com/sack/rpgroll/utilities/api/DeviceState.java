package com.sack.rpgroll.utilities.api;

/** Estado visible de un dispositivo. */
public enum DeviceState { PENDING, OFF, ON, PROCESSING, NO_ENERGY, NO_INPUT, OUTPUT_FULL, PAUSED, ERROR, LOCKED, BROKEN,
    /** A una máquina de varios bloques le faltan piezas. */
    INCOMPLETE }
