package com.sack.rpgroll.utilities.block;

/**
 * Lo propio de un bloque {@code pump}.
 *
 * @param horizontal bloques a cada lado
 * @param down       bloques hacia abajo
 * @param interval   ticks entre fuentes, como mínimo
 * @param energy     RE por fuente
 */
public record PumpSpec(int horizontal, int down, int interval, long energy) {}
