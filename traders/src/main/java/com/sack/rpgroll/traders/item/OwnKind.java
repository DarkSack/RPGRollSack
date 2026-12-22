package com.sack.rpgroll.traders.item;

/** Qué hace un objeto propio. PLAIN: nada por sí mismo; sirve para pagar, pedir o premiar. */
public enum OwnKind {
    PLAIN, BAG, COUPON, COMPASS, CATALOG, BOARD, CAMP,
    /** Un puesto de jugador. */
    POST,
    /** El cofre que repone la tienda de un puesto. */
    CHEST;

    /** ¿Se pone como bloque? */
    public boolean placeable() {
        return this == BOARD || this == CAMP || this == POST || this == CHEST;
    }
}
