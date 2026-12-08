package com.sack.rpgroll.combat.mastery;

import java.util.LinkedHashMap;
import java.util.Map;

/** Lo que un jugador lleva en una familia: experiencia total, rangos del árbol y cuándo lo reinició por última vez. */
public final class MasteryProfile {

    private double xp;
    private final Map<String, Integer> ranks = new LinkedHashMap<>();
    private long resetAt;

    public double xp() {
        return xp;
    }

    public void xp(double value) {
        xp = Math.max(0, value);
    }

    /** Rangos del árbol, nodo → rango. Se cambian con {@link #rank(String, int)}. */
    public Map<String, Integer> ranks() {
        return Map.copyOf(ranks);
    }

    public void rank(String node, int rank) {
        if (rank <= 0) {
            ranks.remove(node);
        } else {
            ranks.put(node, rank);
        }
    }

    public void clearRanks() {
        ranks.clear();
    }

    public long resetAt() {
        return resetAt;
    }

    public void resetAt(long millis) {
        resetAt = millis;
    }

    public boolean isEmpty() {
        return xp == 0 && ranks.isEmpty() && resetAt == 0;
    }
}
