package com.sack.rpgroll.utilities.energy;

import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.device.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EnergyGraphTest {

    private static BlockPos p(int x, int y, int z) {
        return new BlockPos("w", x, y, z);
    }

    private static void line(EnergyGraph g, int y, int from, int to) {
        for (int x = from; x <= to; x++) g.add(p(x, y, 0), EnergyRole.CABLE, 100);
    }

    @Test
    void addingACableJoinsNeighbourNetworks() {
        EnergyGraph g = new EnergyGraph();
        g.add(p(0, 0, 0), EnergyRole.CABLE, 100);
        g.add(p(2, 0, 0), EnergyRole.CABLE, 100);
        assertEquals(2, g.networks().size());
        g.add(p(1, 0, 0), EnergyRole.CABLE, 100);
        assertEquals(1, g.networks().size());
        assertEquals(3, g.networkOf(p(0, 0, 0)).orElseThrow().cables().size());
    }

    @Test
    void removingTheMiddleOf200CablesSplitsInTwo() {
        EnergyGraph g = new EnergyGraph();
        line(g, 0, 1, 200);
        assertEquals(1, g.networks().size());
        g.remove(p(100, 0, 0));
        assertEquals(2, g.networks().size());
        var sizes = g.networks().stream().map(n -> n.cables().size()).sorted().toList();
        assertEquals(java.util.List.of(99, 100), sizes);
    }

    @Test
    void removeOnlyVisitsTheAffectedComponent() {
        EnergyGraph g = new EnergyGraph();
        line(g, 0, 1, 200);
        line(g, 10, 1, 1000);
        var untouched = g.networkOf(p(1, 10, 0)).orElseThrow();
        g.remove(p(100, 0, 0));
        assertTrue(g.lastRemoveVisits <= 199, "visitó " + g.lastRemoveVisits);
        assertSame(untouched, g.networkOf(p(500, 10, 0)).orElseThrow());
        assertEquals(1000, untouched.cables().size());
    }

    @Test
    void devicesTouchingOnlyEachOtherFormNoNetwork() {
        EnergyGraph g = new EnergyGraph();
        g.add(p(0, 0, 0), EnergyRole.PRODUCER, 0);
        g.add(p(1, 0, 0), EnergyRole.CONSUMER, 0);
        assertTrue(g.networks().isEmpty());
        assertTrue(g.networkOf(p(0, 0, 0)).isEmpty());
        assertTrue(g.networksOf(p(5, 5, 5)).isEmpty());
    }

    @Test
    void throughputIsTheSlowestCable() {
        EnergyGraph g = new EnergyGraph();
        g.add(p(0, 0, 0), EnergyRole.CABLE, 500);
        g.add(p(1, 0, 0), EnergyRole.CABLE, 100);
        g.add(p(2, 0, 0), EnergyRole.CABLE, 2000);
        assertEquals(100, g.networkOf(p(0, 0, 0)).orElseThrow().throughput());
        g.remove(p(1, 0, 0));
        assertEquals(500, g.networkOf(p(0, 0, 0)).orElseThrow().throughput());
    }

    @Test
    void deviceBelongsToEveryAdjacentNetworkAndFollowsCableRemoval() {
        EnergyGraph g = new EnergyGraph();
        g.add(p(0, 0, 0), EnergyRole.CABLE, 100);
        g.add(p(2, 0, 0), EnergyRole.CABLE, 100);
        g.add(p(1, 0, 0), EnergyRole.CONSUMER, 0);
        assertEquals(2, g.networksOf(p(1, 0, 0)).size());
        g.add(p(1, 1, 0), EnergyRole.PRODUCER, 0);
        g.remove(p(0, 0, 0));
        assertEquals(1, g.networksOf(p(1, 0, 0)).size());
        assertEquals(1, g.networks().size());
        // re-add con otro rol reemplaza
        g.add(p(1, 0, 0), EnergyRole.STORAGE, 0);
        var n = g.networkOf(p(2, 0, 0)).orElseThrow();
        assertTrue(n.consumers().isEmpty());
        assertTrue(n.storages().contains(p(1, 0, 0)));
    }

    @Test
    void sameCoordsInOtherWorldAreNotNeighbours() {
        EnergyGraph g = new EnergyGraph();
        g.add(new BlockPos("a", 0, 0, 0), EnergyRole.CABLE, 1);
        g.add(new BlockPos("b", 1, 0, 0), EnergyRole.CABLE, 1);
        assertEquals(2, g.networks().size());
    }

    @Test
    void removingALeafCableVisitsNothing() {
        EnergyGraph g = new EnergyGraph();
        line(g, 0, 1, 50);
        var net = g.networkOf(p(1, 0, 0)).orElseThrow();
        g.remove(p(50, 0, 0));
        assertEquals(0, g.lastRemoveVisits);
        assertSame(net, g.networkOf(p(1, 0, 0)).orElseThrow());
        assertEquals(49, net.cables().size());
    }

    @Test
    void splitKeepsIdOnLargestPart() {
        EnergyGraph g = new EnergyGraph();
        line(g, 0, 1, 30);
        g.add(p(5, 1, 0), EnergyRole.CONSUMER, 0);
        var net = g.networkOf(p(1, 0, 0)).orElseThrow();
        long id = net.id();
        g.remove(p(10, 0, 0)); // 9 y 20
        assertEquals(2, g.networks().size());
        assertSame(net, g.networkOf(p(20, 0, 0)).orElseThrow());
        assertEquals(id, net.id());
        assertEquals(20, net.cables().size());
        assertTrue(net.consumers().isEmpty());
        var small = g.networkOf(p(1, 0, 0)).orElseThrow();
        assertNotSame(net, small);
        assertTrue(small.consumers().contains(p(5, 1, 0)));
    }
}
