package com.sack.rpgroll.traders.model;

/**
 * UNIQUE: una vez por jugador, para siempre. UNLOCKABLE: no se ve hasta cumplir lo que pide. RANDOM todavía se comporta
 * como REPEATABLE.
 */
public enum TradeKind { REPEATABLE, UNIQUE, RANDOM, UNLOCKABLE }
