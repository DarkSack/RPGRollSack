package com.sack.rpgroll.utilities.order;

import com.sack.rpgroll.utilities.order.Plan.Step;
import com.sack.rpgroll.utilities.order.Plan.Verdict;
import com.sack.rpgroll.utilities.order.Planner.Ask;
import com.sack.rpgroll.utilities.order.Way.Kind;
import com.sack.rpgroll.utilities.order.Way.Need;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class PlannerTest {
    private static Need need(int n, String... keys) { return new Need(List.of(keys), n); }

    private static Way way(String id, String out, int amount, Need... needs) { return new Way(id, Kind.CRAFT, "x", 0, List.of(needs), Map.of(out, amount), List.of(), 0, 0, Set.of()); }

    private static Way slow(String id, String out, long energy, Need... needs) { return new Way(id, Kind.MACHINE, id, 1, List.of(needs), Map.of(out, 1), List.of(), 20, energy, Set.of()); }

    private static Planner planner(Way... ways) { return new Planner(new Ways(List.of(ways)), 200_000, Long.MAX_VALUE, () -> 0); }

    private static Ask ask(String key, long n, Map<String, Long> stock) { return new Ask(key, n, stock, Map.of(), w -> true, Map.of(), Set.of()); }

    /** Hace el plan de verdad, un paso cualquiera de los que ya tienen sus piezas cada vez. Lo que queda al final. */
    static Map<String, Long> run(Ways ways, Plan plan, Map<String, Long> held, Random random) {
        Map<String, Long> has = new HashMap<>(held);
        plan.spends().forEach((k, n) -> has.merge(k, n, Long::sum));
        long[] left = plan.steps().stream().mapToLong(Step::times).toArray();
        while (true) {
            List<Integer> ready = new ArrayList<>();
            boolean pending = false;
            for (int i = 0; i < left.length; i++) {
                if (left[i] == 0) continue;
                pending = true;
                if (can(ways, plan.steps().get(i), has)) ready.add(i);
            }
            if (!pending) return has;
            assertFalse(ready.isEmpty(), () -> "se queda esperando: " + plan + " con " + has);
            int i = ready.get(random.nextInt(ready.size()));
            Step s = plan.steps().get(i);
            Way w = ways.byId(s.way()).orElseThrow();
            for (int n = 0; n < w.needs().size(); n++) has.merge(s.keys().get(n), -(long) w.needs().get(n).amount(), Long::sum);
            w.gives().forEach((k, n) -> has.merge(k, (long) n, Long::sum));
            left[i]--;
        }
    }

    private static boolean can(Ways ways, Step s, Map<String, Long> has) {
        Map<String, Long> need = new HashMap<>();
        Way w = ways.byId(s.way()).orElseThrow();
        for (int n = 0; n < w.needs().size(); n++) need.merge(s.keys().get(n), (long) w.needs().get(n).amount(), Long::sum);
        return need.entrySet().stream().allMatch(e -> has.getOrDefault(e.getKey(), 0L) >= e.getValue());
    }

    /** El plan cuadra: se puede hacer entero, da lo pedido y lo que sobra, y no gasta nada más. */
    private static void balanced(Ways ways, Ask ask, Plan plan, Random random) {
        assertEquals(Verdict.OK, plan.verdict());
        plan.spends().forEach((k, n) -> assertTrue(n <= ask.stock().getOrDefault(k, 0L) && !ask.banned().contains(k), k));
        Map<String, Long> end = run(ways, plan, ask.held(), random);
        end.values().removeIf(n -> n == 0);
        Map<String, Long> want = new HashMap<>(plan.spare());
        want.merge(ask.key(), ask.amount(), Long::sum);
        if (ask.held().isEmpty()) assertEquals(want, end);
        else want.forEach((k, n) -> assertTrue(end.getOrDefault(k, 0L) >= n, k));
    }

    // --- Lo que elige ---

    private static final Way CHEAP = way("maquina", "plate", 2, need(1, "ingot"));
    private static final Way DEAR = way("mesa", "plate", 1, need(1, "ingot"));

    @Test void theOneThatSpendsLess() {
        Plan p = planner(DEAR, CHEAP).plan(ask("plate", 64, Map.of("ingot", 100L)));

        assertEquals(List.of(new Step("maquina", 32, List.of("ingot"))), p.steps());
        assertEquals(Map.of("ingot", 32L), p.spends());
        assertEquals(Map.of(), p.spare());
    }

    /** Un material escaso pesa más que muchos de uno que sobra. */
    @Test void scarceThingsWeighMore() {
        Planner p = planner(way("diamante", "gem", 1, need(2, "diamond")), way("cobre", "gem", 1, need(20, "copper")));

        assertEquals(Map.of("copper", 2_000L), p.plan(ask("gem", 100, Map.of("diamond", 300L, "copper", 50_000L))).spends());
        assertEquals(Map.of("diamond", 200L), p.plan(ask("gem", 100, Map.of("diamond", 300L, "copper", 2_000L))).spends());
    }

    @Test void withTheSameSpendingFewerStepsAndThenLessEnergy() {
        Way direct = way("directa", "rod", 1, need(1, "ingot"));
        Way half = way("medio", "half", 1, need(1, "ingot"));
        Way round = way("con rodeo", "rod", 1, need(1, "half"));
        assertEquals("directa", planner(round, half, direct).plan(ask("rod", 1, Map.of("ingot", 5L))).steps().getFirst().way());

        Way hungry = slow("hambrienta", "rod", 500, need(1, "ingot"));
        Way frugal = slow("frugal", "rod", 100, need(1, "ingot"));
        assertEquals("frugal", planner(hungry, frugal).plan(ask("rod", 1, Map.of("ingot", 5L))).steps().getFirst().way());
    }

    @Test void whatIsAlreadyMadeGoesFirst() {
        Way circuit = way("circuito", "circuit", 1, need(2, "wire"));
        Way board = way("placa", "board", 1, need(1, "circuit"));
        Map<String, Long> stock = Map.of("circuit", 40L, "wire", 1_000L);

        Plan p = planner(circuit, board).plan(ask("board", 64, stock));
        assertEquals(Map.of("circuit", 40L, "wire", 48L), p.spends());

        Plan none = planner(circuit, board).plan(new Ask("board", 64, stock, Map.of(), w -> true, Map.of(), Set.of("circuit")));
        assertEquals(Map.of("wire", 128L), none.spends());
    }

    @Test void thePreferredOneWinsWhileItCan() {
        Map<String, String> table = Map.of("plate", "mesa");
        assertEquals("mesa", planner(DEAR, CHEAP).plan(new Ask("plate", 10, Map.of("ingot", 100L), Map.of(), w -> true, table, Set.of())).steps().getFirst().way());

        Plan p = planner(DEAR, CHEAP).plan(new Ask("plate", 10, Map.of("ingot", 6L), Map.of(), w -> true, table, Set.of()));
        assertEquals(Verdict.OK, p.verdict(), "con la preferida no llega: la otra acaba lo que falta");
        assertEquals(Verdict.OK, planner(DEAR, CHEAP).plan(new Ask("plate", 10, Map.of("ingot", 100L), Map.of(), w -> !w.id().equals("mesa"), table, Set.of())).verdict());
    }

    @Test void whatTheProcessorHoldsIsUsedBeforeTheStore() {
        Plan p = planner(CHEAP).plan(new Ask("plate", 10, Map.of("ingot", 100L), Map.of("ingot", 3L), w -> true, Map.of(), Set.of("ingot")));
        assertEquals(Verdict.MISSING, p.verdict());
        assertEquals(Map.of("ingot", 2L), p.missing());

        assertEquals(Map.of("ingot", 2L), planner(CHEAP).plan(new Ask("plate", 10, Map.of("ingot", 100L), Map.of("ingot", 3L), w -> true, Map.of(), Set.of())).spends());
    }

    // --- Varias opciones ---

    private static final Way OAK = way("roble", "OAK_PLANKS", 4, need(1, "OAK_LOG"));
    private static final Way BIRCH = way("abedul", "BIRCH_PLANKS", 4, need(1, "BIRCH_LOG"));

    @Test void oneWoodCompletesWhatTheOtherCannot() {
        Way chest = way("cofre", "CHEST", 1, need(8, "OAK_PLANKS", "BIRCH_PLANKS"));
        Ask ask = ask("CHEST", 10, Map.of("OAK_LOG", 10L, "BIRCH_LOG", 10L));
        Plan p = planner(OAK, BIRCH, chest).plan(ask);

        assertEquals(Map.of("OAK_LOG", 10L, "BIRCH_LOG", 10L), p.spends());
        balanced(new Ways(List.of(OAK, BIRCH, chest)), ask, p, new Random(1));
        assertEquals(Verdict.MISSING, planner(OAK, BIRCH, chest).plan(ask("CHEST", 11, ask.stock())).verdict());
        // 3 de cada: seis de roble y seis de abedul no son un cofre
        assertEquals(Verdict.MISSING, planner(chest).plan(ask("CHEST", 1, Map.of("OAK_PLANKS", 6L, "BIRCH_PLANKS", 6L))).verdict());
    }

    @Test void theWoodYouHaveMostOf() {
        Way chest = way("cofre", "CHEST", 1, need(8, "OAK_PLANKS", "BIRCH_PLANKS"));
        assertEquals(Map.of("BIRCH_PLANKS", 8L), planner(chest).plan(ask("CHEST", 1, Map.of("OAK_PLANKS", 10L, "BIRCH_PLANKS", 900L))).spends());
    }

    /** Una sola unidad que ninguna de dos maneras puede acabar: el hierro sale en parte del bruto y en parte del polvo. */
    @Test void twoWaysShareOneUnit() {
        Way raw = way("fundir", "ingot", 1, need(1, "raw"));
        Way dust = way("cocer", "ingot", 1, need(1, "dust"));
        Way block = way("motor", "motor", 1, need(32, "ingot"));
        Ask ask = ask("motor", 1, Map.of("ingot", 10L, "raw", 12L, "dust", 12L));
        Plan p = planner(raw, dust, block).plan(ask);

        balanced(new Ways(List.of(raw, dust, block)), ask, p, new Random(1));
        assertEquals(Verdict.MISSING, planner(raw, dust, block).plan(ask("motor", 1, Map.of("ingot", 10L, "raw", 12L, "dust", 9L))).verdict());
    }

    /** Dos piezas que salen de lo mismo, justo: ninguna puede llevárselo todo. */
    @Test void twoPiecesFromTheSameScarceThing() {
        Way x = way("x", "x", 1, need(10, "copper"));
        Way y = way("y", "y", 1, need(10, "copper"));
        Way end = way("fin", "end", 1, need(1, "x"), need(1, "y"));

        assertEquals(Verdict.OK, planner(x, y, end).plan(ask("end", 5, Map.of("copper", 100L))).verdict());
        assertEquals(5, planner(x, y, end).most(ask("end", 10_000, Map.of("copper", 109L))));
    }

    // --- Vueltas ---

    @Test void ingotAndBlockAndNuggetDoNotChaseEachOther() {
        Way[] loop = {way("a bloque", "block", 1, need(9, "ingot")), way("de bloque", "ingot", 9, need(1, "block")),
                way("a pepita", "nugget", 9, need(1, "ingot")), way("de pepita", "ingot", 1, need(9, "nugget"))};

        assertEquals(Verdict.MISSING, planner(loop).plan(ask("ingot", 1, Map.of())).verdict());
        Ask ask = ask("ingot", 20, Map.of("block", 1L, "nugget", 99L));
        balanced(new Ways(List.of(loop)), ask, planner(loop).plan(ask), new Random(1));
    }

    /** Pedir lo que ya hay lo fabrica igual. */
    @Test void whatIsAskedForIsNotTakenFromTheStore() {
        assertEquals(Map.of("ingot", 5L), planner(CHEAP).plan(ask("plate", 10, Map.of("plate", 500L, "ingot", 5L))).spends());
        assertEquals(Verdict.MISSING, planner(CHEAP).plan(ask("plate", 10, Map.of("plate", 500L))).verdict());
    }

    // --- Sobras, faltas y topes ---

    @Test void leftoversAreUsedByAnotherBranch() {
        Way pair = way("par", "screw", 4, need(1, "rod"));
        Way gear = way("engranaje", "gear", 1, need(2, "screw"));
        Way motor = way("motor", "motor", 1, need(1, "gear"), need(1, "screw"));
        Ask ask = ask("motor", 1, Map.of("rod", 9L));
        Plan p = planner(pair, gear, motor).plan(ask);

        assertEquals(Map.of("rod", 1L), p.spends());
        assertEquals(Map.of("screw", 1L), p.spare());
        assertEquals("motor", p.steps().getLast().way(), "de las piezas al final");
        balanced(new Ways(List.of(pair, gear, motor)), ask, p, new Random(1));
    }

    @Test void itSaysWhatIsMissingAndHowMuchCanBeMade() {
        Way wire = way("cable", "wire", 2, need(1, "copper"));
        Way circuit = way("circuito", "circuit", 1, need(4, "wire"), need(3, "redstone"));
        Planner planner = planner(wire, circuit);
        Ask ask = ask("circuit", 64, Map.of("copper", 1_000L, "redstone", 180L));
        Plan p = planner.plan(ask);

        assertEquals(Verdict.MISSING, p.verdict());
        assertEquals(Map.of("redstone", 12L), p.missing());
        assertEquals(60, planner.most(ask));
        assertEquals(0, planner.most(ask("circuit", 64, Map.of("copper", 1L))));
        assertEquals(64, planner.most(ask("circuit", 64, Map.of("copper", 1_000L, "redstone", 1_000L))));
    }

    @Test void nobodyKnowsHow() {
        assertEquals(Verdict.CANNOT, planner(CHEAP).plan(ask("piston", 1, Map.of("ingot", 9L))).verdict());
        assertEquals(Verdict.CANNOT, planner(CHEAP).plan(new Ask("plate", 1, Map.of("ingot", 9L), Map.of(), w -> false, Map.of(), Set.of())).verdict());
    }

    @Test void itGivesUpInTime() {
        Ways ways = new Ways(List.of(CHEAP));
        assertEquals(Verdict.TOO_BIG, new Planner(ways, 0, Long.MAX_VALUE, () -> 0).plan(ask("plate", 1, Map.of("ingot", 9L))).verdict());
        long[] now = {0};
        assertEquals(Verdict.TOO_BIG, new Planner(ways, 1_000, 10, () -> now[0] += 6).plan(ask("plate", 1, Map.of("ingot", 9L))).verdict());
        assertEquals(Verdict.TOO_BIG, planner(way("a", "a", 1, need(1_000_000_000, "b")), way("b", "b", 1, need(1_000_000_000, "c")), way("c", "c", 1, need(1_000_000_000, "d")))
                .plan(ask("a", 10_000, Map.of("d", 5L))).verdict());
    }

    @Test void timeAndEnergy() {
        Way table = new Way("mesa", Kind.TABLE, "mesa", 1, List.of(need(1, "ingot")), Map.of("rod", 1), List.of(), 0, 1_000, Set.of());
        Way press = new Way("prensa", Kind.MACHINE, "press", 1, List.of(need(1, "rod")), Map.of("plate", 1), List.of(), 200, 500, Set.of());
        Ways ways = new Ways(List.of(table, press));
        Plan p = new Planner(ways, 1_000, Long.MAX_VALUE, () -> 0).plan(ask("plate", 64, Map.of("ingot", 64L)));

        assertEquals(64 * 1_500L, p.energy());
        assertEquals(640, p.seconds(ways, s -> 1, 10));
        assertEquals(320, p.seconds(ways, s -> 2, 10), "dos prensas, la mitad");
        assertEquals(1, new Planner(ways, 1_000, Long.MAX_VALUE, () -> 0).plan(ask("rod", 1, Map.of("ingot", 64L))).seconds(ways, s -> 1, 10));
    }

    // --- Al azar ---

    @Test void everyRandomPlanBalances() {
        int ok = 0;
        for (int seed = 0; seed < 500; seed++) {
            Random r = new Random(seed);
            int keys = 9 + r.nextInt(22);
            List<Way> all = new ArrayList<>();
            for (int i = 0, n = 5 + r.nextInt(56); i < n; i++) {
                List<Need> needs = new ArrayList<>();
                List<Integer> ids = new ArrayList<>(java.util.stream.IntStream.range(0, keys).boxed().toList());
                Collections.shuffle(ids, r);
                int out = ids.removeFirst();
                for (int k = 0, m = 1 + r.nextInt(3); k < m; k++) {
                    List<String> options = new ArrayList<>(List.of("k" + ids.removeFirst()));
                    if (r.nextInt(4) == 0) options.add("k" + ids.removeFirst());
                    needs.add(new Need(options, 1 + r.nextInt(4)));
                }
                Map<String, Integer> gives = new HashMap<>(Map.of("k" + out, 1 + r.nextInt(4)));
                if (r.nextInt(6) == 0 && !ids.isEmpty()) gives.put("k" + ids.getFirst(), 1);
                all.add(new Way("w" + i, Kind.CRAFT, "x", 0, needs, gives, List.of(), 0, 0, Set.of()));
            }
            Map<String, Long> stock = new HashMap<>();
            Map<String, Long> held = new HashMap<>();
            for (int i = 0; i < keys; i++) if (r.nextInt(2) == 0) (r.nextInt(5) == 0 ? held : stock).put("k" + i, 1L + r.nextInt(400));
            String key = all.get(r.nextInt(all.size())).gives().keySet().iterator().next();
            held.remove(key);
            Ask ask = new Ask(key, 1 + r.nextInt(40), stock, held, w -> true, Map.of(), r.nextInt(3) == 0 ? Set.of("k" + r.nextInt(keys)) : Set.of());
            Ways ways = new Ways(all);
            Planner planner = new Planner(ways, 200_000, Long.MAX_VALUE, () -> 0);
            Plan p = planner.plan(ask);
            assertNotEquals(Verdict.TOO_BIG, p.verdict(), "semilla " + seed);
            if (p.verdict() == Verdict.OK) {
                ok++;
                balanced(ways, ask, p, r);
            } else {
                assertFalse(p.missing().isEmpty(), "semilla " + seed);
                long most = planner.most(ask);
                assertTrue(most < ask.amount(), "semilla " + seed);
                if (most > 0) {
                    Ask less = new Ask(key, most, stock, held, w -> true, Map.of(), ask.banned());
                    balanced(ways, less, planner.plan(less), r);
                }
            }
        }
        assertTrue(ok > 150, "la prueba tiene que ver planes buenos: " + ok);
    }

    /** Al volver a pedir uno que ya tiene hecho todo lo pedido. */
    @Test void nothingLeftIsAnEmptyPlan() {
        Plan p = planner(way("plate", "plate", 1, need(1, "ingot"))).plan(ask("plate", 0, Map.of()));
        assertEquals(Verdict.OK, p.verdict());
        assertEquals(List.of(), p.steps());
        assertEquals(Map.of(), p.spends());
    }
}
