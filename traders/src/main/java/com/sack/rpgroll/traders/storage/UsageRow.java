package com.sack.rpgroll.traders.storage;

/** Usos de un intercambio en un ámbito, contados desde {@code windowStart} (milisegundos epoch). */
public record UsageRow(String scopeKey, String tradeId, int used, long windowStart) {
}
