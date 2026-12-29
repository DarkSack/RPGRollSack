package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.chest.ChestStore;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.machine.Filter;
import com.sack.rpgroll.utilities.pipe.PipeRoutes.Priority;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.world.Redstone;
import com.sack.rpgroll.utilities.world.WorldAccess;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Lo que hacen el extractor, el insertador y el nodo con el cofre que tienen delante. Solo hilo principal. */
public final class EndWork {
    /** Cómo le fue la última vez. */
    public enum Why {
        WORKING, EMPTY, FULL, FILTERED, NO_SIGNAL, NO_PERMISSION, NO_CHEST, LOCKED, WAITING;

        public String id() { return name().toLowerCase(Locale.ROOT); }
    }

    private static final String PRIORITY = "priority";
    private static final List<Priority> CHOICES = List.of(Priority.HIGH, Priority.NORMAL, Priority.LOW);
    private static final String BALANCED = "balanced";
    private static final int ASK_AGAIN = 1_200;
    private static final int REST = 10;
    private static final int MAX_REST = 40;
    /** Lo que sigue encendido desde lo último que movió: sin esto parpadearía con cada pausa, y cada cambio se guarda. */
    private static final int LIT = 60;

    /** Aviso de lo que sale de un cofre o entra en él. */
    @FunctionalInterface
    public interface Moved {
        void moved(Device end, int items, boolean out);
    }

    private static final class State {
        long next;
        int rest = REST;
        long ask;
        long lit;
        Why took = Why.EMPTY;
        /** Lo último que no cupo en su cofre. */
        boolean full;
    }

    private final ChestStore chests;
    private final Supplier<PipeRoutes> routes;
    private final ChestPermit permit;
    private final WorldAccess world;
    private final Supplier<RecipeItems> items;
    private final Stacks stacks;
    private final Predicate<Device> there;
    private final Moved moved;
    private final Map<Device, State> states = new WeakHashMap<>();

    /** @param there si su bloque sigue ahí: uno borrado con /fill o WorldEdit no avisa, y seguiría trabajando sin verse */
    public EndWork(ChestStore chests, Supplier<PipeRoutes> routes, ChestPermit permit, WorldAccess world,
                   Supplier<RecipeItems> items, Stacks stacks, Predicate<Device> there, Moved moved) {
        this.chests = chests;
        this.routes = routes;
        this.permit = permit;
        this.world = world;
        this.items = items;
        this.stacks = stacks;
        this.there = there;
        this.moved = moved;
    }

    // --- Lo que se elige en su menú ---

    public static Priority priority(Device d) {
        String s = d.data(PRIORITY);
        if (s == null) return Priority.NORMAL;
        for (Priority p : CHOICES) if (p.name().toLowerCase(Locale.ROOT).equals(s)) return p;
        return Priority.NORMAL;
    }

    /** Alta, normal, baja y otra vez alta. */
    public static void cyclePriority(Device d) {
        Priority next = CHOICES.get((CHOICES.indexOf(priority(d)) + 1) % CHOICES.size());
        d.data(PRIORITY, next == Priority.NORMAL ? null : next.name().toLowerCase(Locale.ROOT));
    }

    /** Si reparte al que menos tiene, en vez de por turnos. */
    public static boolean balanced(Device d) { return d.data(BALANCED) != null; }

    public static void toggleBalanced(Device d) { d.data(BALANCED, balanced(d) ? null : "1"); }

    // --- Trabajar ---

    public void tick(Device d, EndType t) {
        State st = state(d);
        long now = world.now();
        if (now >= st.ask || permit.of(d) == ChestPermit.Answer.UNKNOWN) {
            permit.ask(d);
            st.ask = now + ASK_AGAIN;
        }
        if (t.takes() && now >= st.next) work(d, t, st, now);
        DeviceState is = now < st.lit ? DeviceState.ON : DeviceState.OFF;
        if (d.state != is) d.setState(is);
    }

    private void work(Device d, EndType t, State st, long now) {
        st.took = take(d, t);
        if (st.took == Why.WORKING) st.lit = now + LIT;
        st.rest = st.took == Why.WORKING ? REST : Math.min(MAX_REST, st.rest * 2); // parado, cada vez mira menos
        st.next = st.rest == REST ? now : now + st.rest;
    }

    /** Por qué no puede tocar su cofre, o null. */
    private Why blocked(Device d) {
        if (!there.test(d)) return Why.WAITING;
        if (!Redstone.of(d).runs(world, d.pos)) return Why.NO_SIGNAL;
        switch (chests.ready(ChestPermit.chest(d))) {
            case NO_CHEST -> { return Why.NO_CHEST; }
            case LOCKED -> { return Why.LOCKED; }
            case WAITING -> { return Why.WAITING; }
            case YES -> { }
        }
        return permit.of(d) == ChestPermit.Answer.YES ? null : Why.NO_PERMISSION;
    }

    private Why take(Device d, EndType t) {
        Why no = blocked(d);
        if (no != null) return no;
        BlockPos at = ChestPermit.chest(d);
        BlockPos chest = chests.halves(at).getFirst();
        Filter.Rules filter = filter(d);
        Map<Filter.Rule, Integer> spare = new HashMap<>(); // lo que sobra de cada marca con cantidad
        boolean balanced = balanced(d);
        List<ItemStack> has = chests.contents(at);
        List<ItemStack> nowhere = new ArrayList<>(); // lo que ya se probó y no quiere nadie
        boolean any = false;
        boolean wanted = false;
        int left = t.rate();
        for (int i = 0; i < has.size() && left > 0; i++) {
            ItemStack s = has.get(i);
            if (stacks.empty(s)) continue;
            any = true;
            if (nowhere.stream().anyMatch(n -> stacks.similar(n, s))) continue;
            Filter.Rule rule = filter.of(s);
            if (!filter.passes(rule)) continue;
            int n = Math.min(left, s.getAmount());
            boolean limited = rule != null && rule.amount() > 0;
            if (limited) n = Math.min(n, spare.computeIfAbsent(rule, r -> chests.count(at, r::matches) - r.amount()));
            if (n <= 0) continue;
            wanted = true;
            int in = routes.get().send(d, stacks.withAmount(s, n), balanced, chest);
            if (in > 0) {
                chests.take(at, i, in);
                if (chests.linked(at)) has = chests.contents(at);
            }
            if (limited) spare.merge(rule, -in, Integer::sum);
            if (in < n) nowhere.add(s);
            left -= in;
        }
        if (left < t.rate()) moved.moved(d, t.rate() - left, true);
        return left < t.rate() ? Why.WORKING : !any ? Why.EMPTY : wanted ? Why.FULL : Why.FILTERED;
    }

    private Filter.Rules filter(Device d) {
        boolean advanced = ((EndType) d.type).advanced(d);
        return Filter.rules(d, advanced ? Filter.ADVANCED : Filter.BASIC, advanced, items.get(), stacks);
    }

    /** El cofre de un insertador o un nodo como destino. */
    public Target target(Device d) {
        return new Put(d);
    }

    private final class Put implements Target {
        private final Device d;
        private BlockPos at;
        private Filter.Rules filter;
        private BlockPos chest;

        Put(Device d) {
            this.d = d;
        }

        @Override public Device device() { return d; }
        @Override public Priority priority() { return EndWork.priority(d); }

        @Override public boolean open() {
            if (blocked(d) != null) return false;
            if (chest == null) {
                at = ChestPermit.chest(d);
                chest = chests.halves(at).getFirst();
            }
            return true;
        }

        @Override public BlockPos chest() { return chest; }
        @Override public int has(ItemStack s) { return chests.count(at, x -> stacks.similar(x, s)); }

        @Override public int insert(ItemStack s, boolean simulate) {
            if (filter == null) filter = filter(d);
            Filter.Rule rule = filter.of(s);
            if (!filter.passes(rule)) return 0;
            ItemStack some = s;
            if (rule != null && rule.amount() > 0) {
                int room = rule.amount() - chests.count(at, rule::matches);
                if (room <= 0) return 0;
                if (room < s.getAmount()) some = stacks.withAmount(s, room);
            }
            int in = chests.insert(at, some, simulate);
            State st = state(d);
            if (!simulate) st.full = in == 0;
            if (!simulate && in > 0) {
                st.lit = world.now() + LIT;
                moved.moved(d, in, false);
            }
            return in;
        }
    }

    /** Cómo está ahora, para los menús. */
    public Why why(Device d) {
        Why no = blocked(d);
        if (no != null) return no;
        EndType t = (EndType) d.type;
        State st = state(d);
        return t.takes() ? st.took : st.full ? Why.FULL : Why.WORKING;
    }

    private State state(Device d) {
        return states.computeIfAbsent(d, k -> new State());
    }
}
