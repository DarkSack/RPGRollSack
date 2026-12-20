package com.sack.rpgroll.traders.storage;

import java.util.UUID;

/**
 * Cuántas veces volvió a sortear un jugador un tablero.
 *
 * @param day {@link java.time.LocalDate#toEpochDay()} en la zona del servidor
 */
public record RerollRow(UUID player, String board, long day, int count) {
}
