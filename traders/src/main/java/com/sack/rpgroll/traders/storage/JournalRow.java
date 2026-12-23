package com.sack.rpgroll.traders.storage;

import java.util.UUID;

/**
 * Una fila del diario de intercambios: una operación, de una o varias unidades.
 *
 * @param taken    ítems quitados al jugador, serializados con ItemCodec
 * @param results  ítems a entregar, serializados con ItemCodec
 * @param currency moneda del dinero (null = por defecto)
 * @param money    dinero cobrado (SELL_TO_PLAYER, positivo) o pagado (BUY_FROM_PLAYER, negativo)
 * @param times    cuántas veces el intercambio; lo quitado, lo entregado y el dinero son del total
 */
public record JournalRow(UUID tx, UUID player, String trader, String trade, JournalState state, byte[] taken,
                         byte[] results, String currency, double money, int times, long createdAt, long updatedAt) {

    /** De una sola vez. */
    public JournalRow(UUID tx, UUID player, String trader, String trade, JournalState state, byte[] taken,
                      byte[] results, String currency, double money, long createdAt, long updatedAt) {
        this(tx, player, trader, trade, state, taken, results, currency, money, 1, createdAt, updatedAt);
    }

    public JournalRow withState(JournalState newState, long at) {
        return new JournalRow(tx, player, trader, trade, newState, taken, results, currency, money, times, createdAt, at);
    }

    public JournalRow withTaken(byte[] newTaken, long at) {
        return new JournalRow(tx, player, trader, trade, state, newTaken, results, currency, money, times, createdAt, at);
    }
}
