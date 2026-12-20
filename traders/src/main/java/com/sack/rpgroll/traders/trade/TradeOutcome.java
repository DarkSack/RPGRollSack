package com.sack.rpgroll.traders.trade;

/** Resultado de un intercambio. MAILED = hecho, pero algo quedó en el buzón. */
public enum TradeOutcome {
    SUCCESS, MAILED, NO_STOCK, NO_SPACE, MISSING_ITEMS, INSUFFICIENT_FUNDS, ECONOMY_UNAVAILABLE, QUOTE_INVALID,
    PRICE_CHANGED, NOT_OFFERED, LOCKED, BUSY, DISABLED, STORAGE_UNAVAILABLE
}
