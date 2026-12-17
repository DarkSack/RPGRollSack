package com.sack.rpgroll.traders.model;

import java.time.Duration;

/** Ítem que invoca al comerciante y cada cuánto puede usarlo el mismo jugador. */
public record SummonDef(ItemRef item, Duration cooldown) {
}
