package com.sack.rpgroll.traders.model;

import java.util.Set;

/**
 * Lo que pide un intercambio; null = no lo pide. Los niveles van por id, sin comprobar si existen.
 *
 * @param reputation        nivel con el comerciante
 * @param factionReputation nivel con su facción
 * @param item              lo que hay que llevar encima; no se gasta
 * @param seasons           ids de RPGRoll-Seasons, en minúsculas, y vale cualquiera; vacío = todo el año. Sin Seasons no se
 *                          cumple
 */
public record Requirement(String reputation, String factionReputation, String permission, ItemRef item,
                          Set<String> seasons) {

    public static final Requirement NONE = new Requirement(null, null, null, null);

    public Requirement {
        seasons = Set.copyOf(seasons);
    }

    /** En cualquier estación. */
    public Requirement(String reputation, String factionReputation, String permission, ItemRef item) {
        this(reputation, factionReputation, permission, item, Set.of());
    }
}
