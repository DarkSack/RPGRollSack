package com.sack.rpgroll.traders.model;

import java.time.Duration;

/** @param restockEvery null = no se repone solo. */
public record StockRule(StockScope scope, Duration restockEvery) {
}
