package com.sack.rpgroll.traders.model;

/**
 * @param currency    id de moneda de Economy; null = la moneda por defecto (o la de Vault)
 * @param market      producto del mercado de Economy que da el precio; null = {@code base}
 * @param marketUnits unidades de ese producto que vale un intercambio
 */
public record PriceDef(String currency, double base, double min, double max, String market, int marketUnits) {
}
