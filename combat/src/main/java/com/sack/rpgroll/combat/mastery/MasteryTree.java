package com.sack.rpgroll.combat.mastery;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** El árbol común a todas las familias. Los rangos de un jugador van aparte, por familia: nodo → rango. */
public final class MasteryTree {

    /** Por qué se puede o no subir un nodo. */
    public enum Check {
        OK, UNKNOWN, MAX_RANK, NO_POINTS, MISSING_PARENT, BRANCH_POINTS, OTHER_CAPSTONE
    }

    private final Map<String, MasteryNode> nodes = new LinkedHashMap<>();

    public MasteryTree(List<MasteryNode> nodes) {
        nodes.forEach(n -> this.nodes.put(n.id(), n));
        for (MasteryNode node : nodes) {
            for (String parent : node.requires()) {
                if (!this.nodes.containsKey(parent)) {
                    throw new IllegalArgumentException(node.id() + " pide «" + parent + "», que no existe");
                }
            }
        }
    }

    public List<MasteryNode> nodes() {
        return List.copyOf(nodes.values());
    }

    public MasteryNode get(String id) {
        return nodes.get(id);
    }

    /** @param free puntos sin gastar */
    public Check check(Map<String, Integer> ranks, String id, int free) {

        MasteryNode node = nodes.get(id);
        if (node == null) {
            return Check.UNKNOWN;
        }
        if (ranks.getOrDefault(id, 0) >= node.maxRank()) {
            return Check.MAX_RANK;
        }
        if (free < node.cost()) {
            return Check.NO_POINTS;
        }
        if (node.requires().stream().anyMatch(p -> ranks.getOrDefault(p, 0) < 1)) {
            return Check.MISSING_PARENT;
        }
        if (spentIn(ranks, node.branch()) < node.branchPoints()) {
            return Check.BRANCH_POINTS;
        }
        if (node.capstone() && ranks.entrySet().stream().anyMatch(e -> e.getValue() > 0 && !e.getKey().equals(id)
                && nodes.containsKey(e.getKey()) && nodes.get(e.getKey()).capstone())) {
            return Check.OTHER_CAPSTONE;
        }
        return Check.OK;
    }

    /** Suma de lo que dan los rangos; los nodos que ya no existen no cuentan. */
    public double bonus(Map<String, Integer> ranks, Bonus bonus) {
        double sum = 0;
        for (var e : ranks.entrySet()) {
            MasteryNode node = nodes.get(e.getKey());
            if (node != null) {
                sum += node.perRank().getOrDefault(bonus, 0.0) * Math.min(e.getValue(), node.maxRank());
            }
        }
        return sum;
    }

    /** Puntos gastados, también en nodos que ya no existen (se devuelven al reiniciar). */
    public int spent(Map<String, Integer> ranks) {
        int sum = 0;
        for (var e : ranks.entrySet()) {
            MasteryNode node = nodes.get(e.getKey());
            sum += (node == null ? 1 : node.cost()) * e.getValue();
        }
        return sum;
    }

    private int spentIn(Map<String, Integer> ranks, String branch) {
        int sum = 0;
        for (var e : ranks.entrySet()) {
            MasteryNode node = nodes.get(e.getKey());
            if (node != null && node.branch().equals(branch)) {
                sum += node.cost() * e.getValue();
            }
        }
        return sum;
    }
}
