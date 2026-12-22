package com.sack.rpgroll.traders.storage;

/**
 * Lo que movió un intercambio en una moneda.
 *
 * @param deals   veces que se hizo: comprar 64 cuenta 64
 * @param charged lo que pagaron los jugadores: dinero que sale de la economía
 * @param paid    lo que cobraron: dinero que entra
 */
public record TradeTotal(String trader, String trade, String currency, int deals, double charged, double paid) {
}
