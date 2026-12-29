package com.sack.rpgroll.utilities.order;

import java.util.List;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.index.Session;
import com.sack.rpgroll.utilities.order.Planner.Ask;
import com.sack.rpgroll.utilities.recipe.UtilRecipe;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.lang.reflect.Type;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Lo que se pregunta antes de empezar un pedido: qué se puede pedir y con qué plan. También lo que cada terminal recuerda: la
 * manera preferida de hacer algo y lo que no se gasta. Solo hilo principal; el cálculo va fuera, sobre una copia.
 */
public final class Asks {
    /** @param maxSteps pasos del cálculo; {@code maxNanos}, lo que puede tardar */
    public record Limits(int maxSteps, long maxNanos) {}

    /** Las que recuerda una terminal, de cada clase. */
    private static final int MAX = 64;
    private static final String PREFER = "order_prefer";
    private static final String BAN = "order_ban";
    private static final Gson GSON = new Gson();
    private static final Type MAP = new TypeToken<LinkedHashMap<String, String>>() { }.getType();
    private static final Type SET = new TypeToken<LinkedHashSet<String>>() { }.getType();

    private final Supplier<Ways> ways;
    private final Orders orders;
    private final Function<ItemStack, String> keyOf;
    private final Supplier<Limits> limits;
    private final Executor async;
    private final Executor main;
    /** El último cálculo de cada persona: el de antes ya no le interesa. */
    private final Map<UUID, Object> last = new HashMap<>();

    /** @param keyOf la clave de un objeto normal, o null */
    public Asks(Supplier<Ways> ways, Orders orders, Function<ItemStack, String> keyOf, Supplier<Limits> limits, Executor async, Executor main) {
        this.ways = ways;
        this.orders = orders;
        this.keyOf = keyOf;
        this.limits = limits;
        this.async = async;
        this.main = main;
    }

    // --- Lo que recuerda una terminal ---

    /** Clave → id de la manera que va primero. */
    public static Map<String, String> preferred(DeviceView terminal) { return read(terminal, PREFER, MAP, Map.of()); }

    /** Lo que no se saca del almacén. */
    public static Set<String> banned(DeviceView terminal) { return read(terminal, BAN, SET, Set.of()); }

    private static <T> T read(DeviceView d, String key, Type type, T none) {
        try {
            T out = d.data(key) == null ? null : GSON.fromJson(d.data(key), type);
            return out == null ? none : out;
        } catch (RuntimeException e) { // tocado a mano
            return none;
        }
    }

    /** Falso si ya no cabe otra. @param way null la quita */
    public static boolean prefer(DeviceView terminal, String key, String way) {
        Map<String, String> all = new LinkedHashMap<>(preferred(terminal));
        if (way == null) all.remove(key);
        else if (all.size() >= MAX && !all.containsKey(key)) return false;
        else all.put(key, way);
        terminal.data(PREFER, all.isEmpty() ? null : GSON.toJson(all));
        return true;
    }

    /** Falso si ya no cabe otra. */
    public static boolean ban(DeviceView terminal, String key, boolean on) {
        Set<String> all = new LinkedHashSet<>(banned(terminal));
        if (!on) all.remove(key);
        else if (all.size() >= MAX && !all.contains(key)) return false;
        else all.add(key);
        terminal.data(BAN, all.isEmpty() ? null : GSON.toJson(all));
        return true;
    }

    public static void forget(DeviceView terminal) {
        terminal.data(PREFER, null);
        terminal.data(BAN, null);
    }

    // --- Qué se puede ---

    /** Las maneras que esa persona puede usar en esa red; vale desde cualquier hilo. */
    public Predicate<Way> can(Player p, Device terminal) {
        return can(p, orders.bestTable(terminal), Set.copyOf(orders.stations(terminal)));
    }

    private Predicate<Way> can(Player p, int tier, Set<String> stations) {
        Set<String> denied = new HashSet<>();
        for (Way w : ways.get().all()) if (ours(w) && !UtilRecipe.allowed(p, w.id())) denied.add(w.id());
        return w -> !denied.contains(w.id()) && switch (w.kind()) {
            case CRAFT -> true;
            case TABLE -> w.tier() <= tier;
            case MACHINE -> stations.contains(w.station());
        };
    }

    /** Las del juego y de otros plugins llevan su namespace. */
    private static boolean ours(Way w) { return w.id().indexOf(':') < 0; }

    /** Todo lo que se puede pedir ahí. */
    public Set<String> craftable(Player p, Device terminal) {
        Predicate<Way> can = can(p, terminal);
        Set<String> out = new HashSet<>();
        for (Way w : ways.get().all()) if (can.test(w)) out.addAll(w.gives().keySet());
        return out;
    }

    /** Lo que hay para gastar: objetos normales, sin lo que otros pedidos ya dan por suyo. */
    public Map<String, Long> stock(Device terminal, Session seen) {
        Map<String, Long> out = seen.stock().keys(keyOf);
        orders.claimed(terminal).forEach((k, n) -> out.computeIfPresent(k, (x, has) -> has > n ? has - n : null));
        return out;
    }

    // --- Calcular ---

    /** Llama a {@code then} en el hilo principal con el plan y lo que había; si esa persona pide otro cálculo antes, no llama. */
    public void plan(Player p, Device terminal, Session seen, String key, long amount, BiConsumer<Plan, Map<String, Long>> then) {
        ask(p, terminal, seen, key, amount, Map.of(), can(p, terminal), Planner::plan, then);
    }

    /** El mayor pedido, hasta {@code amount}, al que no le falta nada. */
    public void most(Player p, Device terminal, Session seen, String key, long amount, BiConsumer<Long, Map<String, Long>> then) {
        ask(p, terminal, seen, key, amount, Map.of(), can(p, terminal), Planner::most, then);
    }

    /** El plan de lo que le falta a un pedido parado, contando con lo que ya lleva y solo con lo que puede su procesador. */
    public void again(Player p, Device terminal, Session seen, Device processor, Order o, BiConsumer<Plan, Map<String, Long>> then) {
        ask(p, terminal, seen, o.key(), orders.rest(processor, o), orders.spare(processor, o), can(p, orders.table(processor), Set.copyOf(orders.kinds(processor))),
                (planner, ask) -> ask.amount() == 0 ? new Plan(ask.key(), 0, Plan.Verdict.OK, List.of(), Map.of(), Map.of(), Map.of(), 0) : planner.plan(ask), then);
    }

    private interface Work<T> { T of(Planner planner, Ask ask); }

    private <T> void ask(Player p, Device terminal, Session seen, String key, long amount, Map<String, Long> held, Predicate<Way> can, Work<T> work, BiConsumer<T, Map<String, Long>> then) {
        UUID who = p.getUniqueId();
        Object ticket = new Object();
        last.put(who, ticket);
        Map<String, Long> stock = Map.copyOf(stock(terminal, seen));
        Ask ask = new Ask(key, amount, stock, Map.copyOf(held), can, Map.copyOf(preferred(terminal)), Set.copyOf(banned(terminal)));
        Limits l = limits.get();
        Planner planner = new Planner(ways.get(), l.maxSteps(), l.maxNanos(), System::nanoTime);
        CompletableFuture.supplyAsync(() -> work.of(planner, ask), async).thenAcceptAsync(out -> {
            if (last.remove(who, ticket)) then.accept(out, stock);
        }, main);
    }
}
