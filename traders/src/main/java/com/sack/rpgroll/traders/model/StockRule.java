package com.sack.rpgroll.traders.model;

/**
 * @param restock null = no se repone solo
 * @param perDay  veces al día que puede usarlo cada jugador; 0 = sin límite
 */
public record StockRule(StockScope scope, RestockRule restock, int perDay) {
}
