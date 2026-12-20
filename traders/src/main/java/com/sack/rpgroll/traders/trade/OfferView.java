package com.sack.rpgroll.traders.trade;

import com.sack.rpgroll.traders.model.TradeDef;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Lo que ve un jugador de un intercambio. {@code remaining} = Integer.MAX_VALUE si no tiene límite;
 * {@code unitPrice} ya lleva el descuento de {@code special}. {@code missing}: lo que le falta; vacía si puede.
 */
public record OfferView(TradeDef trade, OfferState state, OptionalDouble unitPrice, int remaining,
                        Optional<Instant> restockAt, Optional<OfferSchedule.Special> special, List<TradeNeed> missing) {
}
