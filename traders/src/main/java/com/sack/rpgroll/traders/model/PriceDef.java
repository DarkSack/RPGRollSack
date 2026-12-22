package com.sack.rpgroll.traders.model;

import java.util.Map;

/**
 * @param currency    id de moneda de Economy; null = la moneda por defecto (o la de Vault)
 * @param market      producto del mercado de Economy que da el precio; null = {@code base}
 * @param marketUnits unidades de ese producto que vale un intercambio
 * @param seasons     por cuánto se multiplica en cada estación; la que falta no lo cambia
 * @param events      por cuánto se multiplica mientras dura cada evento del mundo
 */
public record PriceDef(String currency, double base, double min, double max, String market, int marketUnits,
                       Map<String, Double> seasons, Map<String, Double> events) {

    public PriceDef {
        seasons = Map.copyOf(seasons);
        events = Map.copyOf(events);
    }

    /** Uno que no cambia con la estación ni con los eventos. */
    public PriceDef(String currency, double base, double min, double max, String market, int marketUnits) {
        this(currency, base, min, max, market, marketUnits, Map.of(), Map.of());
    }
}
