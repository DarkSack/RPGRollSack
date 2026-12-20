package com.sack.rpgroll.traders.trade;

/** BROKEN = algún ítem no se puede crear (o el precio no es válido, o lo cortó la auditoría de arbitraje); se avisa una vez en consola. LOCKED = al jugador le falta algo. */
public enum OfferState { AVAILABLE, SOLD_OUT, NO_CURRENCY, LOCKED, BROKEN }
