package com.sack.rpgroll.traders.stock;

import com.sack.rpgroll.traders.model.StockScope;

import java.util.UUID;

/** Ámbito de los usos: {@code player:<uuid>:<comerciante>} o {@code trader:<comerciante>}. */
public record StockKey(String value) {

    /** GLOBAL cuenta como TRADER en esta fase. */
    public static StockKey of(StockScope scope, String traderId, UUID player) {
        return scope == StockScope.PLAYER
                ? new StockKey("player:" + player + ":" + traderId)
                : new StockKey("trader:" + traderId);
    }

    /** ¿Es un ámbito de este comerciante (de cualquier jugador)? */
    boolean belongsTo(String traderId) {
        return value.equals("trader:" + traderId)
                || value.startsWith("player:") && value.endsWith(":" + traderId)
                && value.length() == "player:".length() + 36 + 1 + traderId.length();
    }
}
