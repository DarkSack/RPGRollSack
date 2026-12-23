package com.sack.rpgroll.traders.trade;

/**
 * Algo que le falta a un jugador para un intercambio.
 *
 * @param detail el id del nivel, el permiso o el ítem; con SEASON, las que valen separadas por comas; con CLOSED, vacío
 */
public record TradeNeed(Kind kind, String detail) {

    /** CLOSED: el comerciante o su facción no quieren tratos con él. */
    public enum Kind { REPUTATION, FACTION_REPUTATION, PERMISSION, ITEM, SEASON, CLOSED }
}
