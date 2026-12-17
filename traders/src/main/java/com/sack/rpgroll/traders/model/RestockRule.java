package com.sack.rpgroll.traders.model;

import java.time.Duration;
import java.time.LocalTime;

/**
 * Cuándo vuelve el stock: cada {@code every}, a la hora {@code at}, o en un rato al azar entre {@code min} y
 * {@code max}. Solo una de las tres.
 *
 * @param amount unidades que vuelven cada vez; 0 = todas
 */
public record RestockRule(Duration every, LocalTime at, Duration min, Duration max, int amount) {
}
