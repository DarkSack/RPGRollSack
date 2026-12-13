package com.sack.rpgroll.traders.pricing;

import java.time.Instant;
import java.util.UUID;

/** Precio que vio el jugador, válido hasta {@code expires}. {@code times} = veces que se repite el intercambio. */
public record Quote(UUID id, UUID player, String traderId, String tradeId, int times, double unitPrice,
                    Instant expires) {
}
