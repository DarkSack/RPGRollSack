package com.sack.rpgroll.traders.storage;

/**
 * Demanda de un intercambio: {@code value} es la presión que tenía en {@code updatedAt} y {@code windowChange}, lo que
 * subió en la hora que empezó en {@code windowStart}.
 */
public record DemandRow(String trader, String trade, double value, long updatedAt, long windowStart,
                        double windowChange) {
}
