package com.sack.rpgroll.traders.pricing;

/**
 * Lo que vale un intercambio antes de multiplicadores.
 *
 * @param anchor  el precio de siempre, sin oferta ni demanda
 * @param current el que tocaría ahora por la oferta y la demanda
 * @param market  viene del mercado de Economy, que ya cuenta la región y la estación
 */
public record Reference(double anchor, double current, boolean market) {

    public Reference(double anchor, double current) {
        this(anchor, current, false);
    }
}
