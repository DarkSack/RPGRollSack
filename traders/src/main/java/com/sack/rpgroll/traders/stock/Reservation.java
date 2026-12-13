package com.sack.rpgroll.traders.stock;

import java.time.Instant;
import java.util.UUID;

/** Unidades apartadas mientras el jugador tiene abierta la confirmación. */
public record Reservation(StockKey key, String tradeId, UUID player, int times, Instant expires) {
}
