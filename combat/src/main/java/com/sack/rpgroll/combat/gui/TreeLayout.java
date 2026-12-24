package com.sack.rpgroll.combat.gui;

import com.sack.rpgroll.combat.mastery.MasteryNode;
import com.sack.rpgroll.combat.mastery.MasteryTree;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Dónde va cada cosa del árbol: una fila por rama, con hasta siete nodos. Con cuatro o menos van uno sí y uno no, que es
 * como está dibujado el de fábrica. Lo que no quepa solo se sube con el comando.
 *
 * @param branches casilla → rama
 * @param nodes    casilla → nodo
 */
record TreeLayout(Map<Integer, String> branches, Map<Integer, MasteryNode> nodes) {

    private static final int FIRST_ROW = 9;
    private static final int ROWS = 4;
    private static final int WIDE = 4;
    private static final int MOST = 7;

    static TreeLayout of(MasteryTree tree) {

        Map<String, List<MasteryNode>> byBranch = new LinkedHashMap<>();
        tree.nodes().forEach(n -> byBranch.computeIfAbsent(n.branch(), b -> new ArrayList<>()).add(n));

        Map<Integer, String> branches = new LinkedHashMap<>();
        Map<Integer, MasteryNode> nodes = new LinkedHashMap<>();
        int row = 0;
        for (var branch : byBranch.entrySet()) {
            if (row == ROWS) {
                break;
            }
            int start = FIRST_ROW + 9 * row++;
            branches.put(start, branch.getKey());
            List<MasteryNode> own = branch.getValue();
            int step = own.size() <= WIDE ? 2 : 1;
            for (int i = 0; i < Math.min(MOST, own.size()); i++) {
                nodes.put(start + 2 + i * step, own.get(i));
            }
        }
        return new TreeLayout(branches, nodes);
    }
}
