package com.sack.rpgroll.traders.pricing;

/**
 * Lo que vale un intercambio antes de multiplicadores.
 *
 * @param anchor  el precio de siempre, sin oferta ni demanda
 * @param current el que tocaría ahora por la oferta y la demanda
 */
public record Reference(double anchor, double current) {
}
