package com.sack.rpgroll.utilities.multiblock;

/**
 * Lo que una máquina de varios bloques tiene de más.
 *
 * @param batch      operaciones por tanda sin mejoras
 * @param hidePieces si, montada, un modelo grande sustituye a las piezas
 */
public record Body(Pattern pattern, int batch, boolean hidePieces) {}
