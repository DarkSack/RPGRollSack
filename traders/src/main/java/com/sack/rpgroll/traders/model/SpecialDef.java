package com.sack.rpgroll.traders.model;

import java.time.Duration;

/** Oferta: en cada tramo de {@code duration} hay {@code chance} (0 a 1) de que salga con {@code discount} (0 a 1). */
public record SpecialDef(double chance, double discount, Duration duration) {
}
