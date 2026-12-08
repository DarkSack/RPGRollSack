package com.sack.rpgroll.combat.mastery;

import java.util.List;
import java.util.Map;

/**
 * Un nodo del árbol de maestría.
 *
 * @param branch       rama (ofensiva, defensa…): {@code branchPoints} cuenta los puntos ya puestos en ella
 * @param maxRank      veces que se puede subir
 * @param cost         puntos por rango
 * @param requires     nodos que hay que tener antes, con al menos un rango
 * @param branchPoints puntos ya puestos en la rama para poder cogerlo
 * @param capstone     el remate de una rama: solo se puede tener uno
 * @param perRank      lo que da cada rango
 */
public record MasteryNode(String id, String branch, int maxRank, int cost, List<String> requires, int branchPoints,
        boolean capstone, Map<Bonus, Double> perRank) {

    public MasteryNode {
        requires = List.copyOf(requires);
        perRank = Map.copyOf(perRank);
        if (maxRank < 1 || cost < 1 || branchPoints < 0) {
            throw new IllegalArgumentException(id + ": max-rank y cost van desde 1 y branch-points no puede ser negativo");
        }
    }
}
