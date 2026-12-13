package com.sack.rpgroll.traders.storage;

import java.util.UUID;

/**
 * Una fila del diario de intercambios.
 *
 * @param taken    ítems quitados al jugador, serializados con ItemCodec
 * @param results  ítems a entregar, serializados con ItemCodec
 * @param currency moneda del dinero (null = por defecto)
 * @param money    dinero cobrado (SELL_TO_PLAYER, positivo) o pagado (BUY_FROM_PLAYER, negativo)
 */
public record JournalRow(UUID tx, UUID player, String trader, String trade, JournalState state, byte[] taken,
                         byte[] results, String currency, double money, long createdAt, long updatedAt) {

    public JournalRow withState(JournalState newState, long at) {
        return new JournalRow(tx, player, trader, trade, newState, taken, results, currency, money, createdAt, at);
    }

    public JournalRow withTaken(byte[] newTaken, long at) {
        return new JournalRow(tx, player, trader, trade, state, newTaken, results, currency, money, createdAt, at);
    }
}
