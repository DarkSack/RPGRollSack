package com.sack.rpgroll.traders.storage;

import java.util.UUID;

/**
 * El trato de un jugador con un comerciante o una facción. Los días son {@link java.time.LocalDate#toEpochDay()} en la
 * zona del servidor.
 *
 * @param target     {@code trader:<id>} o {@code faction:<id>}
 * @param updatedAt  cuándo se apuntó {@code points}, en milisegundos: desde ahí cuenta la recuperación
 * @param dayGain    lo ganado comerciando en {@code day}
 * @param greetedDay el último día que contó la visita
 */
public record ReputationRow(UUID player, String target, double points, long updatedAt, long day, double dayGain,
                            long greetedDay) {
}
