package com.sack.rpgroll.utilities.energy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.energy.EnergyDistributor.Node;
import com.sack.rpgroll.utilities.energy.EnergyDistributor.Result;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class EnergyDistributorTest {

    private static EnergySpec spec(EnergyRole role, long cap, long in, long out, int prio) {
        return new EnergySpec(cap, in, out, role, prio);
    }

    private static Node producer(String key, long stored, long out) {
        return Node.fresh(key, stored, spec(EnergyRole.PRODUCER, 1_000_000, 0, out, 0), 1);
    }

    private static Node consumer(String key, long stored, long cap, long in, int prio) {
        return Node.fresh(key, stored, spec(EnergyRole.CONSUMER, cap, in, 0, prio), 1);
    }

    private static Node storage(String key, long stored, long cap, long io) {
        return Node.fresh(key, stored, spec(EnergyRole.STORAGE, cap, io, io, 0), 1);
    }

    @Test
    void higherPriorityIsServedFirst() {
        Node p = producer("p", 100, 100);
        Node low = consumer("low", 0, 1000, 80, 1);
        Node high = consumer("high", 0, 1000, 80, 5);
        Result r = EnergyDistributor.distribute(List.of(p), List.of(low, high), List.of(), List.of(), 1000, 1, 0, 0);
        assertEquals(80, high.stored);
        assertEquals(20, low.stored);
        assertEquals(100, r.moved());
        assertEquals(0, p.stored);
    }

    @Test
    void equalPriorityIsRoundRobinAcrossCycles() {
        Node a = consumer("a", 0, 1000, 1000, 1);
        Node b = consumer("b", 0, 1000, 1000, 1);
        Node c = consumer("c", 0, 1000, 1000, 1);
        int off = 0;
        for (int i = 0; i < 3; i++) {
            Node p = producer("p", 10, 10);
            off = EnergyDistributor.distribute(List.of(p), List.of(a, b, c), List.of(), List.of(), 1000, 1, 0, off).nextRrOffset();
        }
        assertEquals(10, a.stored);
        assertEquals(10, b.stored);
        assertEquals(10, c.stored);
    }

    @Test
    void neverCreatesEnergy() {
        Random rnd = new Random(42);
        for (int n = 0; n < 1000; n++) {
            List<Node> ps = new ArrayList<>(), cs = new ArrayList<>(), ss = new ArrayList<>();
            long elapsed = 1 + rnd.nextInt(20);
            for (int i = rnd.nextInt(4); i >= 0; i--) {
                ps.add(Node.fresh("p" + i, rnd.nextInt(500), spec(EnergyRole.PRODUCER, 500, 0, 1 + rnd.nextInt(50), 0), elapsed));
            }
            for (int i = rnd.nextInt(5); i >= 0; i--) {
                long cap = rnd.nextInt(500);
                cs.add(Node.fresh("c" + i, rnd.nextInt(600), spec(EnergyRole.CONSUMER, cap, 1 + rnd.nextInt(50), 0, rnd.nextInt(4)), elapsed));
            }
            for (int i = rnd.nextInt(3); i >= 0; i--) {
                ss.add(Node.fresh("s" + i, rnd.nextInt(500), spec(EnergyRole.STORAGE, 500, 1 + rnd.nextInt(50), 1 + rnd.nextInt(50), 0), elapsed));
            }
            java.util.Map<Node, Long> initial = new java.util.IdentityHashMap<>();
            for (List<Node> l : List.of(ps, cs, ss)) for (Node x : l) initial.put(x, x.stored);
            long before = 0;
            for (List<Node> l : List.of(ps, cs, ss)) for (Node x : l) before += x.stored;
            Result r = EnergyDistributor.distribute(ps, cs, List.of(), ss, 1 + rnd.nextInt(300), elapsed, rnd.nextInt(60), rnd.nextInt(10));
            long after = 0;
            for (List<Node> l : List.of(ps, cs, ss)) {
                for (Node x : l) {
                    assertTrue(x.stored >= 0, "stored negativo");
                    assertTrue(x.stored <= Math.max(x.spec.capacity(), initial.getOrDefault(x, 0L)), "sobre capacidad");
                    after += x.stored;
                }
            }
            assertEquals(before, after + r.lost(), "caso " + n);
        }
    }

    @Test
    void throughputCapsTheCycle() {
        Node p = producer("p", 1000, 1000);
        Node c = consumer("c", 0, 5000, 1000, 1);
        Result r = EnergyDistributor.distribute(List.of(p), List.of(c), List.of(), List.of(), 10, 3, 0, 0);
        assertEquals(30, r.moved());
        assertEquals(30, c.stored);
    }

    @Test
    void storageAbsorbsSurplusAndCoversDeficit() {
        Node p = producer("p", 50, 50);
        Node c = consumer("c", 0, 1000, 20, 1);
        Node s = storage("s", 0, 1000, 100);
        EnergyDistributor.distribute(List.of(p), List.of(c), List.of(), List.of(s), 1000, 1, 0, 0);
        assertEquals(20, c.stored);
        assertEquals(30, s.stored);

        Node c2 = consumer("c2", 0, 1000, 40, 1);
        Result r = EnergyDistributor.distribute(List.of(), List.of(c2), List.of(), List.of(s), 1000, 1, 0, 0);
        assertEquals(30, c2.stored);
        assertEquals(0, s.stored);
        assertEquals(30, r.moved());
    }

    @Test
    void lossIsTakenOnTheReceivingSide() {
        Node p = producer("p", 100, 100);
        Node c = consumer("c", 0, 1000, 1000, 1);
        Result r = EnergyDistributor.distribute(List.of(p), List.of(c), List.of(), List.of(), 1000, 1, 10, 0);
        assertEquals(100, r.moved());
        assertEquals(10, r.lost());
        assertEquals(90, c.stored);
        assertEquals(0, p.stored);
    }

    @Test
    void extremeValuesSaturate() {
        long max = Long.MAX_VALUE;
        long elapsed = 1_000_000_000L;
        Node p = Node.fresh("p", max, spec(EnergyRole.PRODUCER, max, 0, max, 0), elapsed);
        Node c = Node.fresh("c", max, spec(EnergyRole.CONSUMER, max, max, 0, 1), elapsed);
        Node c2 = Node.fresh("c2", 0, spec(EnergyRole.CONSUMER, max, max, 0, 1), elapsed);
        Result r = EnergyDistributor.distribute(List.of(p), List.of(c, c2), List.of(), List.of(), max, elapsed, 7, 0);
        assertTrue(r.moved() >= 0 && r.lost() >= 0);
        assertEquals(max, c.stored);
        assertTrue(c2.stored > 0);
        assertEquals(max, p.stored + r.moved());
        assertEquals(r.moved(), c2.stored + r.lost());
    }

    @Test
    void sharedBudgetAcrossTwoCalls() {
        Node p = Node.fresh("p", 1000, spec(EnergyRole.PRODUCER, 1000, 0, 30, 0), 1);
        Node c1 = consumer("c1", 0, 1000, 1000, 1);
        Node c2 = consumer("c2", 0, 1000, 1000, 1);
        Result a = EnergyDistributor.distribute(List.of(p), List.of(c1), List.of(), List.of(), 20, 1, 0, 0);
        Result b = EnergyDistributor.distribute(List.of(p), List.of(c2), List.of(), List.of(), 1000, 1, 0, 0);
        assertEquals(30, a.moved() + b.moved());
        assertEquals(0, p.outBudget);

        Node q = producer("q", 1000, 1000);
        Node c = Node.fresh("c", 0, spec(EnergyRole.CONSUMER, 1000, 25, 0, 1), 1);
        long m1 = EnergyDistributor.distribute(List.of(q), List.of(c), List.of(), List.of(), 15, 1, 0, 0).moved();
        long m2 = EnergyDistributor.distribute(List.of(q), List.of(c), List.of(), List.of(), 1000, 1, 0, 0).moved();
        assertEquals(25, m1 + m2);
        assertEquals(25, c.stored);
        assertEquals(0, c.inBudget);
    }

    @Test
    void fullLossDeliversNothingButConserves() {
        Node p = producer("p", 100, 100);
        Node c = consumer("c", 0, 1000, 1000, 1);
        Result r = EnergyDistributor.distribute(List.of(p), List.of(c), List.of(), List.of(), 1000, 1, 100, 0);
        assertEquals(0, r.moved());
        assertEquals(0, r.lost());
        assertEquals(100, p.stored);
        assertEquals(0, c.stored);
    }

    /** Los enlaces cobran después de las máquinas y antes de llenar baterías; las baterías también les dan. */
    @Test
    void lateOnesGoBetweenConsumersAndStorages() {
        Node p = producer("p", 100, 100);
        Node k = consumer("k", 0, 1000, 80, 0);
        Node link = consumer("link", 0, 1000, 1000, 0);
        Node s = storage("s", 0, 1000, 1000);
        Result r = EnergyDistributor.distribute(List.of(p), List.of(k), List.of(link), List.of(s), 1000, 1, 0, 0);
        assertEquals(List.of(80L, 20L, 0L), List.of(k.stored, link.stored, s.stored));
        assertEquals(100, r.moved());

        s.stored = 50;
        s.inBudget = s.outBudget = 1000;
        link.inBudget = 1000;
        Node more = producer("more", 30, 30);
        EnergyDistributor.distribute(List.of(more), List.of(), List.of(link), List.of(s), 1000, 1, 0, 0);
        assertEquals(List.of(100L, 0L), List.of(link.stored, s.stored)); // 30 del generador y 50 de la batería
    }
}
