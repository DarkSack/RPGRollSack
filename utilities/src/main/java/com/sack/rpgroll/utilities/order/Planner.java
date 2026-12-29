package com.sack.rpgroll.utilities.order;

import com.sack.rpgroll.utilities.order.Plan.Step;
import com.sack.rpgroll.utilities.order.Plan.Verdict;
import com.sack.rpgroll.utilities.order.Way.Need;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.LongSupplier;
import java.util.function.Predicate;

/**
 * Calcula cómo se hace un pedido. Puro: vale desde cualquier hilo.
 * <p>
 * Primero, de una pasada, cuánto «cuesta» una unidad de cada cosa: lo que hay pesa según qué parte de lo que tienes es, y lo que
 * se fabrica, lo que gasta. Después baja por el árbol: lo ya hecho y, si no llega, la manera más barata. Solo si así falta algo prueba a repartir
 * entre varias maneras. Un plan no tiene vueltas en ninguna de sus partes, así que hacer cualquier paso que ya tenga sus piezas acaba siempre.
 */
public final class Planner {
    /**
     * @param held      lo que ya tiene el procesador: se usa antes que lo del almacén
     * @param can       si esa manera se puede hacer en esa red y por esa persona
     * @param preferred clave → id de la manera que va primero
     * @param banned    lo que no se saca del almacén
     */
    public record Ask(String key, long amount, Map<String, Long> stock, Map<String, Long> held, Predicate<Way> can,
                      Map<String, String> preferred, Set<String> banned) {}

    /** Lo que cuesta una unidad que no hay ni se puede hacer. */
    private static final double NEVER = 1_000_000;
    /** Vueltas del cálculo de precios; con recetas sin ganancia basta la profundidad del árbol. */
    private static final int ROUNDS = 64;

    private final Ways ways;
    private final int maxSteps;
    private final long maxNanos;
    private final LongSupplier clock;

    public Planner(Ways ways, int maxSteps, long maxNanos, LongSupplier clock) {
        this.ways = ways;
        this.maxSteps = maxSteps;
        this.maxNanos = maxNanos;
        this.clock = clock;
    }

    public Plan plan(Ask ask) { return plan(ask, clock.getAsLong()); }

    private Plan plan(Ask ask, long start) {
        if (ways.making(ask.key()).stream().noneMatch(ask.can())) return Plan.none(ask.key(), ask.amount(), Verdict.CANNOT);
        try {
            Prices prices = new Prices(ask);
            Search fast = new Search(ask, prices, start);
            fast.force(ask.key(), ask.amount(), false);
            if (fast.missing.isEmpty()) return fast.plan(Verdict.OK);
            Search careful = new Search(ask, prices, start);
            if (careful.get(ask.key(), ask.amount(), false) == ask.amount()) return careful.plan(Verdict.OK);
            if (!ask.preferred().isEmpty()) { // lo preferido puede gastar de más y no dejar para el resto
                Plan free = plan(new Ask(ask.key(), ask.amount(), ask.stock(), ask.held(), ask.can(), Map.of(), ask.banned()), start);
                if (free.verdict() == Verdict.OK) return free;
            }
            return fast.plan(Verdict.MISSING);
        } catch (TooBig | ArithmeticException e) {
            return Plan.none(ask.key(), ask.amount(), Verdict.TOO_BIG);
        }
    }

    /** El mayor pedido, hasta el de {@code ask}, al que no le falta nada; 0 si ni uno. */
    public long most(Ask ask) {
        long start = clock.getAsLong();
        long yes = 0;
        long no = ask.amount() + 1;
        while (no - yes > 1) {
            long n = yes == 0 && no > ask.amount() ? ask.amount() : (yes + no) / 2;
            Ask less = new Ask(ask.key(), n, ask.stock(), ask.held(), ask.can(), ask.preferred(), ask.banned());
            if (plan(less, start).verdict() == Verdict.OK) yes = n; else no = n;
        }
        return yes;
    }

    private static final class TooBig extends RuntimeException {
        TooBig() { super(null, null, false, false); }
    }

    /** Material y, a igualdad, pasos y energía. */
    private record Cost(double material, double steps, double energy) {
        static final Cost ABSENT = new Cost(NEVER, 0, 0);

        boolean under(Cost o) {
            int m = near(material, o.material);
            if (m != 0) return m < 0;
            int s = near(steps, o.steps);
            return s != 0 ? s < 0 : near(energy, o.energy) < 0;
        }

        static int near(double a, double b) { return Math.abs(a - b) <= 1e-9 * Math.max(1e-6, Math.max(a, b)) ? 0 : Double.compare(a, b); }
    }

    /** Lo que cuesta una unidad de cada cosa a la que se llega desde lo pedido, y si se puede tener al menos una. */
    private final class Prices {
        final Ask ask;
        final Map<String, List<Way>> making = new LinkedHashMap<>();
        final Map<String, Cost> cost = new HashMap<>();
        final Set<String> possible = new HashSet<>();

        Prices(Ask ask) {
            this.ask = ask;
            ArrayDeque<String> queue = new ArrayDeque<>(List.of(ask.key()));
            while (!queue.isEmpty()) {
                String k = queue.removeFirst();
                if (making.containsKey(k)) continue;
                List<Way> mine = ways.making(k).stream().filter(ask.can()).toList();
                making.put(k, mine);
                for (Way w : mine) for (Need n : w.needs()) queue.addAll(n.keys());
            }
            for (String k : making.keySet()) {
                long held = ask.held().getOrDefault(k, 0L);
                long stock = ask.banned().contains(k) ? 0 : ask.stock().getOrDefault(k, 0L);
                if (held > 0 || stock > 0) possible.add(k);
                cost.put(k, held > 0 ? new Cost(0, 0, 0) : stock > 0 ? new Cost(1.0 / (stock + 1.0), 0, 0) : Cost.ABSENT);
            }
            boolean changed = true;
            for (int round = 0; changed && round < ROUNDS; round++) {
                changed = false;
                for (Map.Entry<String, List<Way>> e : making.entrySet()) {
                    for (Way w : e.getValue()) {
                        Cost c = of(w, w.gives().get(e.getKey()));
                        if (c.under(cost.get(e.getKey()))) {
                            cost.put(e.getKey(), c);
                            changed = true;
                        }
                        if (!possible.contains(e.getKey()) && w.needs().stream().allMatch(n -> n.keys().stream().anyMatch(possible::contains))) {
                            possible.add(e.getKey());
                            changed = true;
                        }
                    }
                }
            }
        }

        private Cost of(Way w, int gives) {
            double m = 0;
            double s = 1;
            double e = w.energy();
            for (Need n : w.needs()) {
                Cost best = cost.get(n.keys().getFirst());
                for (String k : n.keys()) if (cost.get(k).under(best)) best = cost.get(k);
                m += best.material() * n.amount();
                s += best.steps() * n.amount();
                e += best.energy() * n.amount();
            }
            return new Cost(m / gives, s / gives, e / gives);
        }
    }

    /** Una manera con lo que gasta ya elegido. */
    private record Variant(Way way, List<String> keys) {}

    /** Un intento: lo que queda de cada cosa y lo que se lleva decidido. Todo se puede deshacer. */
    private final class Search {
        private final Ask ask;
        private final Prices prices;
        private final long start;
        private final Map<String, Long> spare = new HashMap<>();
        private final Map<String, Long> held = new HashMap<>();
        private final Map<String, Long> stock = new HashMap<>();
        private final Map<Variant, Long> times = new LinkedHashMap<>();
        /** De qué sale cada cosa en este plan, y cuántas veces se apuntó. */
        private final Map<String, Map<String, Long>> from = new HashMap<>();
        final Map<String, Long> missing = new HashMap<>();
        private final ArrayList<Runnable> undo = new ArrayList<>();
        private int steps;

        Search(Ask ask, Prices prices, long start) {
            this.ask = ask;
            this.prices = prices;
            this.start = start;
            held.putAll(ask.held());
            ask.stock().forEach((k, n) -> { if (!ask.banned().contains(k)) stock.put(k, n); });
        }

        private void step() {
            if (++steps > maxSteps || clock.getAsLong() - start > maxNanos) throw new TooBig();
        }

        private <K> void add(Map<K, Long> map, K k, long n) {
            Long was = map.get(k);
            long now = Math.addExact(was == null ? 0 : was, n);
            if (now == 0) map.remove(k); else map.put(k, now);
            undo.add(() -> { if (was == null) map.remove(k); else map.put(k, was); });
        }

        private void back(int mark) {
            while (undo.size() > mark) undo.removeLast().run();
        }

        /** De lo que ya hay: lo que sobra de otra parte, lo del procesador y lo del almacén. */
        private long take(String k, long n) {
            long left = n;
            for (Map<String, Long> pool : List.of(spare, held, stock)) {
                long out = Math.min(left, pool.getOrDefault(k, 0L));
                if (out == 0) continue;
                add(pool, k, -out);
                left -= out;
            }
            return n - left;
        }

        /** Tiene {@code n}, y lo que no pueda lo apunta en {@link #missing}. */
        void force(String k, long n, boolean pool) {
            step();
            long left = pool ? n - take(k, n) : n;
            if (left == 0) return;
            List<Variant> all = variants(k, Set.of());
            if (all.isEmpty()) {
                add(missing, k, left);
                return;
            }
            Variant v = all.getFirst();
            long t = Math.ceilDiv(left, (long) v.way().gives().get(k));
            begin(v, t);
            for (int i = 0; i < v.keys().size(); i++) force(v.keys().get(i), Math.multiplyExact(t, (long) v.way().needs().get(i).amount()), true);
            end(v, t);
            add(spare, k, -left);
        }

        /** Consigue lo que pueda, hasta {@code n}, repartiendo entre maneras: cuánto. */
        long get(String k, long n, boolean pool) {
            step();
            long got = pool ? take(k, n) : 0;
            Set<Variant> no = new HashSet<>();
            while (got < n) {
                Variant v = variants(k, no).stream().filter(x -> x.keys().stream().allMatch(prices.possible::contains)).findFirst().orElse(null);
                if (v == null) return got;
                int gives = v.way().gives().get(k);
                long done = make(v, Math.ceilDiv(n - got, (long) gives));
                if (done == 0) {
                    no.add(v);
                    continue;
                }
                long mine = Math.min(n - got, Math.multiplyExact(done, (long) gives));
                add(spare, k, -mine);
                got += mine;
            }
            return got;
        }

        /** Hace esa manera las veces que pueda, hasta {@code most}; quien llama repite mientras haga alguna. */
        private long make(Variant v, long most) {
            int mark = undo.size();
            boolean one = false;
            for (long t = most; t > 0; ) {
                begin(v, t);
                long reach = t;
                for (int i = 0; i < v.keys().size() && reach == t; i++) {
                    int each = v.way().needs().get(i).amount();
                    long want = Math.multiplyExact(t, (long) each);
                    reach = Math.min(reach, get(v.keys().get(i), want, true) / each);
                }
                if (reach == t) {
                    end(v, t);
                    return t;
                }
                back(mark);
                if (t == 1) return 0;
                if (reach == 0 && !one) { // antes de partir por mitades, si se puede hacer siquiera una
                    one = true;
                    if (!probe(v)) return 0;
                    t /= 2;
                } else {
                    t = reach > 0 ? reach : t / 2;
                }
            }
            return 0;
        }

        private boolean probe(Variant v) {
            int mark = undo.size();
            begin(v, 1);
            boolean all = true;
            for (int i = 0; i < v.keys().size() && all; i++) {
                int each = v.way().needs().get(i).amount();
                all = get(v.keys().get(i), each, true) == each;
            }
            back(mark);
            return all;
        }

        private void begin(Variant v, long t) {
            add(times, v, t);
            for (String out : v.way().gives().keySet()) {
                Map<String, Long> in = from.computeIfAbsent(out, x -> new HashMap<>());
                for (String k : v.keys()) add(in, k, 1);
            }
        }

        private void end(Variant v, long t) {
            v.way().gives().forEach((k, n) -> add(spare, k, Math.multiplyExact(t, (long) n)));
        }

        /** Las maneras de hacerlo que no cierran una vuelta, la que más conviene antes. */
        private List<Variant> variants(String k, Set<Variant> no) {
            List<Variant> out = new ArrayList<>();
            String first = ask.preferred().get(k);
            List<Way> all = new ArrayList<>(prices.making.getOrDefault(k, List.of()));
            Map<Way, Cost> cost = new HashMap<>();
            for (Way w : all) cost.put(w, prices.of(w, w.gives().get(k)));
            all.sort(Comparator.<Way, Boolean>comparing(w -> !w.id().equals(first))
                    .thenComparing((a, b) -> cost.get(a).under(cost.get(b)) ? -1 : cost.get(b).under(cost.get(a)) ? 1 : 0));
            for (Way w : all) {
                for (List<String> keys : choices(w)) {
                    Variant v = new Variant(w, keys);
                    if (!no.contains(v) && !loops(v)) out.add(v);
                }
            }
            return out;
        }

        /** Lo que puede gastar: lo más barato de cada grupo y, detrás, cambiando un grupo cada vez. */
        private List<List<String>> choices(Way w) {
            List<List<String>> sorted = new ArrayList<>();
            for (Need n : w.needs()) {
                List<String> s = new ArrayList<>(n.keys());
                if (s.size() > 1) s.sort((a, b) -> prices.cost.get(a).under(prices.cost.get(b)) ? -1 : prices.cost.get(b).under(prices.cost.get(a)) ? 1 : 0);
                sorted.add(s);
            }
            List<List<String>> out = new ArrayList<>();
            out.add(sorted.stream().map(List::getFirst).toList());
            for (int i = 0; i < sorted.size(); i++) {
                for (int o = 1; o < sorted.get(i).size(); o++) {
                    List<String> other = new ArrayList<>(out.getFirst());
                    other.set(i, sorted.get(i).get(o));
                    out.add(List.copyOf(other));
                }
            }
            return out;
        }

        private boolean loops(Variant v) {
            Set<String> outs = v.way().gives().keySet();
            Set<String> seen = new HashSet<>();
            ArrayDeque<String> queue = new ArrayDeque<>(v.keys());
            while (!queue.isEmpty()) {
                String k = queue.removeFirst();
                if (outs.contains(k)) return true;
                if (seen.add(k)) queue.addAll(from.getOrDefault(k, Map.of()).keySet());
            }
            return false;
        }

        Plan plan(Verdict verdict) {
            Map<String, Long> spends = new HashMap<>();
            ask.stock().forEach((k, n) -> {
                long out = ask.banned().contains(k) ? 0 : n - stock.getOrDefault(k, 0L);
                if (out > 0) spends.put(k, out);
            });
            long energy = 0;
            for (Map.Entry<Variant, Long> e : times.entrySet()) energy = Math.addExact(energy, Math.multiplyExact(e.getValue(), e.getKey().way().energy()));
            return new Plan(ask.key(), ask.amount(), verdict, ordered(), spends, Map.copyOf(missing), Map.copyOf(spare), energy);
        }

        /** Cada paso después de los que dan lo que gasta. */
        private List<Step> ordered() {
            Map<String, Set<Variant>> makers = new HashMap<>();
            for (Variant v : times.keySet()) for (String k : v.way().gives().keySet()) makers.computeIfAbsent(k, x -> new HashSet<>()).add(v);
            List<Step> out = new ArrayList<>();
            Set<Variant> done = new HashSet<>();
            for (Variant v : times.keySet()) visit(v, makers, done, out);
            return List.copyOf(out);
        }

        private void visit(Variant v, Map<String, Set<Variant>> makers, Set<Variant> done, List<Step> out) {
            if (!done.add(v)) return;
            for (Variant before : times.keySet()) {
                if (before != v && v.keys().stream().anyMatch(k -> makers.getOrDefault(k, Set.of()).contains(before))) visit(before, makers, done, out);
            }
            out.add(new Step(v.way().id(), times.get(v), v.keys()));
        }
    }
}
