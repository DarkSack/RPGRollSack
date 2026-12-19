package com.sack.rpgroll.traders.model;

/**
 * Lo que pide un intercambio; null = no lo pide. Los niveles van por id, sin comprobar si existen.
 *
 * @param reputation        nivel con el comerciante
 * @param factionReputation nivel con su facción
 */
public record Requirement(String reputation, String factionReputation, String permission) {

    public static final Requirement NONE = new Requirement(null, null, null);
}
