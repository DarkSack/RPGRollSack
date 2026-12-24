package com.sack.rpgroll.utilities.machine;

/** Una máquina que no hace recetas: dos entradas y ninguna salida. */
public final class BareMachine implements WorkMachine {
    @Override public String id() { return "bare"; }
    @Override public int tier() { return 1; }
    @Override public int inputSlots() { return 2; }
    @Override public int outputSlots() { return 0; }
    @Override public String menu() { return "machine_generic"; }
}
