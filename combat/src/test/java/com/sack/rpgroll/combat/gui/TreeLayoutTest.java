package com.sack.rpgroll.combat.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.sack.rpgroll.combat.mastery.Bonus;
import com.sack.rpgroll.combat.mastery.MasteryNode;
import com.sack.rpgroll.combat.mastery.MasteryTree;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

class TreeLayoutTest {

    private static MasteryNode node(String branch, int number, Map<Bonus, Double> bonus) {
        return new MasteryNode(branch + number, branch, 1, 1, List.of(), 0, false, bonus);
    }

    private static Stream<MasteryNode> branch(String branch, int nodes) {
        return IntStream.range(0, nodes).mapToObj(i -> node(branch, i, Map.of()));
    }

    @Test
    void fewNodesAreSpacedAndManyAreTogether() {
        TreeLayout layout = TreeLayout.of(new MasteryTree(Stream.concat(branch("a", 4), branch("b", 5)).toList()));
        assertEquals(Map.of(9, "a", 18, "b"), layout.branches());
        assertEquals(Set.of(11, 13, 15, 17, 20, 21, 22, 23, 24), layout.nodes().keySet());
    }

    /** Lo que no cabe no pisa la fila siguiente ni los botones de abajo. */
    @Test
    void whatDoesNotFitIsLeftOut() {
        TreeLayout layout = TreeLayout.of(new MasteryTree(IntStream.range(0, 6).boxed()
                .flatMap(b -> branch("rama" + b + "_", 9)).toList()));
        assertEquals(Set.of(9, 18, 27, 36), layout.branches().keySet());
        assertEquals(28, layout.nodes().size());
        assertEquals(44, layout.nodes().keySet().stream().mapToInt(Integer::intValue).max().orElseThrow());
    }

    /** Un nodo que añade el servidor usa el dibujo del bono que da. */
    @Test
    void aNodeOfTheServerBorrowsTheArtOfItsBonus() {
        assertEquals("bulwark", TreeMenu.art(node("x", 1, Map.of(Bonus.GUARD, 0.1))));
        assertEquals("edge", TreeMenu.art(node("x", 1, Map.of(Bonus.GUARD, 0.1, Bonus.DAMAGE, 0.1))));
        assertEquals("flow", TreeMenu.art(node("x", 1, Map.of())));
    }
}
