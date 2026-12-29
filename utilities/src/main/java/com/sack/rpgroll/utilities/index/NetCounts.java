package com.sack.rpgroll.utilities.index;

import com.sack.rpgroll.utilities.chest.ChestStore;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.machine.Samples;
import com.sack.rpgroll.utilities.pipe.NetChests;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.world.WorldAccess;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/** Cuánto hay de algo en la red de cada monitor: un recuento por red y dueño cada pocos segundos, repartido en ticks. Solo hilo principal. */
public final class NetCounts {
    /** Ticks entre dos recuentos de lo mismo. */
    private static final int EVERY = 100;
    /** Recuentos entre dos veces que se pregunta a las protecciones. */
    private static final int ASK = 12;

    /** @param alone el propio monitor si no toca ninguna red: lo suyo es solo lo que recuerda */
    private record Key(UUID owner, Set<Long> networks, UUID alone) {}

    private static final class Group {
        final Device lead;
        final Stock stock;
        Session session;
        /** Lo pedido del último recuento, por marca. */
        final Map<String, Long> totals = new HashMap<>();
        int rounds;
        boolean started;
        /** Un cofre por el que nunca se pudo preguntar. */
        boolean unknown;
        /** Si el último recuento vale. */
        boolean whole;

        Group(Device lead, Stock stock) {
            this.lead = lead;
            this.stock = stock;
        }
    }

    private final NetChests nets;
    private final ChestStore chests;
    private final BiPredicate<Device, Device> mutual;
    private final WorldAccess world;
    private final Supplier<RecipeItems> items;
    private final Stacks stacks;
    private final Function<ItemStack, ?> key;
    private final LongSupplier clock;
    private final FarChests memory;

    private final Set<Device> monitors = new LinkedHashSet<>();
    private Map<Key, Group> groups = new HashMap<>();
    private final Map<Device, Group> of = new IdentityHashMap<>();
    private final Deque<Group> turns = new ArrayDeque<>();
    /** Lo último que dijeron las protecciones de cada dueño: con él fuera no se les puede preguntar. */
    private final Map<UUID, Map<BlockPos, Boolean>> answers = new HashMap<>();
    private long now;
    private long due;

    /**
     * @param mutual si los dueños de dos piezas pueden usar cada uno la del otro
     * @param key    igual para dos pilas que se apilan
     * @param clock  en nanosegundos
     * @param memory null si no se recuerdan los lejanos
     */
    public NetCounts(NetChests nets, ChestStore chests, BiPredicate<Device, Device> mutual, WorldAccess world, Supplier<RecipeItems> items,
                     Stacks stacks, Function<ItemStack, ?> key, LongSupplier clock, FarChests memory) {
        this.nets = nets;
        this.chests = chests;
        this.mutual = mutual;
        this.world = world;
        this.items = items;
        this.stacks = stacks;
        this.key = key;
        this.clock = clock;
        this.memory = memory;
    }

    public void arrived(Device monitor) { monitors.add(monitor); }

    public void left(Device monitor) {
        monitors.remove(monitor);
        of.remove(monitor);
    }

    /** Lo que hay de esa marca ({@link Samples}); vacío si el último recuento no se pudo hacer entero. */
    public OptionalLong of(Device monitor, String sample) {
        Group g = of.get(monitor);
        if (g == null || !g.whole) return OptionalLong.empty();
        return OptionalLong.of(g.totals.computeIfAbsent(sample, s -> {
            RecipeItems i = items.get();
            return g.stock.total(x -> Samples.matches(s, x, i.keyOf(x), stacks));
        }));
    }

    /** @param nanos lo que puede gastar en esta */
    public void tick(long elapsed, long nanos) {
        now += elapsed;
        if (turns.isEmpty()) {
            if (now < due) return;
            due = now + EVERY;
            group();
            turns.addAll(groups.values());
        }
        long until = clock.getAsLong() + nanos;
        while (!turns.isEmpty()) {
            Group g = turns.peek();
            if (!g.started) {
                g.started = true;
                if (g.unknown || g.rounds++ % ASK == 0) {
                    g.unknown = false;
                    g.session.ask();
                }
            }
            long left = until - clock.getAsLong();
            if (g.session.step(Math.max(0, left))) {
                turns.remove();
                g.started = false;
                g.whole = !g.unknown && g.session.sure();
                g.totals.clear();
            }
            if (clock.getAsLong() >= until) return;
        }
    }

    /** Los de un mismo dueño en las mismas redes comparten recuento. */
    private void group() {
        Map<Key, Group> next = new HashMap<>();
        of.clear();
        for (Device d : monitors) {
            Set<Long> in = nets.networks(d);
            Key k = new Key(d.owner, in, in.isEmpty() ? d.id : null);
            Group g = next.computeIfAbsent(k, x -> {
                Group was = groups.get(x);
                // al partirse una red, un trozo se queda con su número y quien contaba puede estar en el otro
                return was != null && monitors.contains(was.lead) && nets.networks(was.lead).equals(in) ? was : start(d);
            });
            of.put(d, g);
        }
        groups = next;
    }

    private Group start(Device lead) {
        Group g = new Group(lead, new Stock(stacks, key, s -> ""));
        g.session = new Session(true, lead, g.stock, nets, chests, at -> may(g, at), stacks, clock, memory);
        return g;
    }

    private boolean may(Group g, BlockPos at) {
        Device store = nets.store(at);
        if (store != null) return mutual.test(g.lead, store);
        Map<BlockPos, Boolean> known = answers.computeIfAbsent(g.lead.owner, k -> new HashMap<>());
        if (world.online(g.lead.owner)) known.put(at, world.mayUse(g.lead.owner, at));
        Boolean may = known.get(at);
        if (may == null) g.unknown = true;
        return may != null && may;
    }
}
