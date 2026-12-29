package com.sack.rpgroll.utilities.order;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.chest.ChestStore;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.index.FarChests.Far;
import com.sack.rpgroll.utilities.index.FarFetch;
import com.sack.rpgroll.utilities.index.FarTaker;
import com.sack.rpgroll.utilities.index.NetMoves;
import com.sack.rpgroll.utilities.index.Session;
import com.sack.rpgroll.utilities.index.Stock;
import com.sack.rpgroll.utilities.index.TerminalAccess;
import com.sack.rpgroll.utilities.index.Withdraw;
import com.sack.rpgroll.utilities.machine.Crafting;
import com.sack.rpgroll.utilities.machine.MachineType;
import com.sack.rpgroll.utilities.order.Order.State;
import com.sack.rpgroll.utilities.order.Order.Why;
import com.sack.rpgroll.utilities.order.Plan.Step;
import com.sack.rpgroll.utilities.order.Way.Kind;
import com.sack.rpgroll.utilities.pipe.NetChests;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import com.sack.rpgroll.utilities.store.PlayerSaves;
import com.sack.rpgroll.utilities.store.Pockets;
import com.sack.rpgroll.utilities.world.WorldAccess;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Los pedidos: empezarlos, reunir sus materiales, hacer lo que es de mesa y guardar el resultado. Cada procesador cargado llama a
 * {@link #tick} con el suyo. Solo hilo principal.
 */
public final class Orders {
    /** NO_PROCESSOR: ninguno libre que pueda. TOO_LONG: no cabe en un procesador. */
    public enum Did { OK, OFF, NO_PERMISSION, NO_PROCESSOR, TOO_LONG }

    /** DONE y CANCELLED, con lo pedido; SHORT, con lo que faltó al reunir. */
    public enum Event { DONE, CANCELLED, SHORT }

    /** Lo que se le dice a quien pidió. */
    public record Note(UUID who, Event event, String key, long amount) {}

    /** {@code perSecond}: fabricaciones de un procesador; {@code energy}: lo que gasta cada una del juego. */
    public record Rules(boolean enabled, int perSecond, long energy) {}

    /**
     * @param keyOf   la clave de un objeto normal, o el id de una pieza; null si no es ninguno
     * @param same    igual para dos pilas que se apilan
     * @param far     null si no se recuerdan los lejanos
     * @param mutual  si los dueños de dos piezas se tienen confianza
     * @param players los conectados
     * @param pocket  quien pidió, si ahora puede recibirlo en su inventario; si no, null
     * @param touched recibe el procesador, y la máquina, después de cada cambio: hay que guardarlo con el otro lado
     * @param byId    los cargados
     * @param live    si los dispositivos de ese chunk ya están
     * @param clock   la hora, en milisegundos
     * @param on      si aún hay procesadores en este servidor: sin Storage, todo se para
     */
    public record Tools(Supplier<Rules> rules, Supplier<Ways> ways, Supplier<RecipeItems> items, Function<ItemStack, String> keyOf,
                        Function<ItemStack, ?> same, Crafting.Cached crafting, Stacks stacks,
                        NetChests nets, ChestStore chests, Supplier<FarFetch> far, TerminalAccess rights, WorldAccess world,
                        BiPredicate<Device, Device> mutual, Function<BlockPos, Optional<Device>> at, Function<UUID, Player> players,
                        BiFunction<UUID, Device, Player> pocket, PlayerSaves saves, Consumer<Device> touched, AuditLog audit, Consumer<Note> notes,
                        Function<UUID, Optional<Device>> byId, Predicate<BlockPos> live, LongSupplier clock, BooleanSupplier on) {}

    static final String KEY = "order";
    /** Las pilas que mueve en una vuelta, al reunir y al guardar. */
    private static final int STACKS = 32;
    /** Lo que puede tardar en mirar dónde guardar, en cada vuelta. */
    private static final long LOOK_NANOS = 1_000_000;
    /** Ticks entre dos intentos de guardar lo que no cupo. */
    private static final long RETRY = 1_200;
    /** Con menos compartimentos libres que estos no se empieza: hacen falta para lo que sobra y lo de la suerte. */
    private static final int SPARE_KINDS = 40;

    /** De dónde sale cada cosa de un pedido que aún reúne; no se guarda: tras un corte, se devuelve lo reunido. */
    private static final class Source {
        final ItemStack what;
        final Deque<BlockPos> near;
        final List<Far> far;
        boolean fetching;

        Source(ItemStack what, List<BlockPos> near, List<Far> far) {
            this.what = what;
            this.near = new ArrayDeque<>(near);
            this.far = new ArrayList<>(far);
        }
    }

    private record Gathering(Device processor, Device terminal, Map<String, Source> from) {}

    private final Tools t;
    private final NetMoves moves;
    private final Floor floor;
    private final Map<Device, Order> known = new WeakHashMap<>();
    private final Map<UUID, Gathering> gathering = new HashMap<>();
    /** Lo que hay en la red de uno que está guardando. */
    private final Map<Device, Session> storing = new WeakHashMap<>();
    /** Los que se cancelarán cuando cargue su procesador, y quién lo pidió. Hasta el próximo reinicio. */
    private final Map<UUID, String> dropped = new HashMap<>();

    public Orders(Tools t) {
        this.t = t;
        this.moves = new NetMoves(t.nets(), t.chests(), t.stacks());
        this.floor = new Floor(t, this::of);
    }

    // --- Saber ---

    /** El de ese procesador. */
    public Optional<Order> of(Device d) {
        Order o = known.get(d);
        if (o != null) return Optional.of(o);
        String raw = d.data(KEY);
        if (raw == null && type(d).empty(d)) return Optional.empty();
        o = raw == null ? null : Order.read(raw);
        if (o == null) {
            o = Order.leftover(d.owner);
            t.audit().record("-", "order.lost", d.id.toString(), "no se entiende: se devuelve lo que llevaba");
        }
        known.put(d, o);
        return Optional.of(o);
    }

    private static ProcessorType type(Device d) { return (ProcessorType) d.type; }

    /** Los procesadores de esa red que su dueño puede usar. */
    public List<Device> processors(Device terminal) {
        return List.copyOf(t.nets().around(terminal, d -> d.type instanceof ProcessorType && t.mutual().test(terminal, d)));
    }

    public boolean free(Device processor) { return of(processor).isEmpty(); }

    /** El nivel de la mejor mesa entre los procesadores libres; si no hay ninguno libre, entre todos. */
    public int bestTable(Device terminal) {
        return able(terminal).stream().mapToInt(this::table).max().orElse(0);
    }

    /** El nivel de su mesa; 0 si no tiene. */
    int table(Device processor) { return type(processor).tableTier(processor); }

    /** Los libres o, si no hay ninguno, todos. */
    private List<Device> able(Device terminal) {
        List<Device> all = processors(terminal);
        List<Device> free = all.stream().filter(this::free).toList();
        return free.isEmpty() ? all : free;
    }

    /** Las clases de máquina que trabajarían para un pedido en esa red. */
    public Set<String> stations(Device terminal) {
        Set<String> out = new HashSet<>();
        for (Device d : able(terminal)) out.addAll(kinds(d));
        return out;
    }

    /** Las clases de máquina que trabajarían para ese procesador. */
    Set<String> kinds(Device processor) {
        Set<String> out = new HashSet<>();
        for (Device m : floor.machines(processor)) out.add(m.type.id());
        return out;
    }

    /** Cuántas operaciones a la vez hacen entre todas las de esa clase. */
    public double speed(Device terminal, String station) {
        Set<Device> all = new HashSet<>();
        for (Device d : able(terminal)) all.addAll(floor.machines(d));
        return all.stream().filter(m -> m.type.id().equals(station)).mapToDouble(m -> ((MachineType) m.type).pace(m)).sum();
    }

    /** Lo que gasta el procesador en cada fabricación del juego. */
    public long craftEnergy() { return t.rules().get().energy(); }

    /** Lo que otros pedidos de esa red ya dan por suyo y aún no han sacado. */
    public Map<String, Long> claimed(Device terminal) {
        Map<String, Long> out = new HashMap<>();
        for (Device d : processors(terminal)) of(d).ifPresent(o -> o.want().forEach((k, n) -> out.merge(k, n, Long::sum)));
        return out;
    }

    // --- Empezar y cancelar ---

    /**
     * Empieza ese plan en el primer procesador libre que pueda. Quien llama acaba de calcularlo con lo de ahora.
     *
     * @param seen   lo que esa persona ve en esa terminal
     * @param pocket si lo quiere en su inventario
     */
    public Did start(Player p, Device terminal, Session seen, Plan plan, boolean pocket) {
        if (!on()) return Did.OFF;
        if (t.at().apply(terminal.pos).orElse(null) != terminal || !t.rights().may(p, terminal, TerminalAccess.Right.ORDER)) return Did.NO_PERMISSION;
        if (plan.verdict() != Plan.Verdict.OK) return Did.TOO_LONG;
        Device to = processors(terminal).stream().filter(d -> free(d) && can(d, plan)).findFirst().orElse(null);
        if (to == null) return Did.NO_PROCESSOR;
        Order o = Order.of(p.getUniqueId(), plan, pocket && t.rights().may(p, terminal, TerminalAccess.Right.TAKE), System.currentTimeMillis());
        if (!fits(to, plan, o)) return Did.TOO_LONG;
        gathering.put(o.id(), new Gathering(to, terminal, sources(p, terminal, seen, plan)));
        known.put(to, o);
        save(to, o);
        t.audit().record(p.getName(), "order.start", to.id.toString(), o.amount() + " " + o.key() + ": " + plan.spends());
        return Did.OK;
    }

    private boolean on() { return t.on().getAsBoolean() && t.rules().get().enabled(); }

    /** Si ese pedido, recién hecho, cabe en ese procesador con lo que ya lleva. */
    private boolean fits(Device d, Plan plan, Order fresh) {
        return plan.steps().size() + plan.spends().size() <= type(d).free(d) - SPARE_KINDS && fresh.write().length() <= Order.LONGEST;
    }

    /** De dónde saldrá lo que gasta. */
    private Map<String, Source> sources(Player p, Device terminal, Session seen, Plan plan) {
        Map<String, Source> from = new HashMap<>();
        seen.ask(); // a las protecciones se les pregunta ahora, con quien pide delante
        for (String k : plan.spends().keySet()) {
            ItemStack what = t.items().get().icon(new Part(k, 1));
            List<BlockPos> near = seen.stock().holding(what).stream().filter(c -> !seen.stock().far(c)
                    && t.chests().halves(c).stream().allMatch(half -> t.rights().reaches(p, terminal, half))).toList();
            from.put(k, new Source(what, near, seen.far(what)));
        }
        return from;
    }

    /** Si a su pedido le falta algo que ya no va a llegar: una parte perdida o una receta que cambió. */
    public boolean stuck(Device d) {
        return of(d).filter(o -> o.state() == State.WORKING && (o.why() == Why.LOST || o.why() == Why.RECIPE)).isPresent();
    }

    /** Lo que ese procesador ya tiene para acabar su pedido, sin lo pedido que ya está hecho. */
    Map<String, Long> spare(Device d, Order o) {
        Map<String, Long> out = new HashMap<>(type(d).held(d));
        out.remove(o.key());
        return out;
    }

    /** Lo pedido que aún no está hecho. */
    public long rest(Device d, Order o) {
        long made = 0;
        for (int i = 0; i < ProcessorType.KINDS; i++) if (d.bins.amount(i) > 0 && asked(o, d.bins.item(i))) made += d.bins.amount(i);
        return Math.max(0, o.amount() - made);
    }

    /**
     * Vuelve a pedir lo que le falta a uno parado: el mismo pedido, con ese plan para el resto.
     *
     * @param plan de {@link Asks#again}, recién calculado
     */
    public Did again(Player p, Device terminal, Session seen, Device d, Plan plan) {
        if (!on()) return Did.OFF;
        Order o = of(d).orElse(null);
        if (o == null || !stuck(d) || !o.requester().equals(p.getUniqueId()) || t.at().apply(terminal.pos).orElse(null) != terminal
                || !t.rights().may(p, terminal, TerminalAccess.Right.ORDER)) return Did.NO_PERMISSION;
        if (plan.verdict() != Plan.Verdict.OK) return Did.TOO_LONG;
        if (!processors(terminal).contains(d) || !can(d, plan)) return Did.NO_PROCESSOR;
        if (!fits(d, plan, Order.of(o.requester(), plan, o.pocket(), o.at()))) return Did.TOO_LONG;
        if (floor.recall(d, o)) save(d, o);
        if (!o.outs().isEmpty()) return Did.NO_PROCESSOR; // una suya acaba de dejar de estar cargada
        gathering.put(o.id(), new Gathering(d, terminal, sources(p, terminal, seen, plan)));
        o.renew(plan);
        save(d, o);
        t.audit().record(p.getName(), "order.again", d.id.toString(), plan.amount() + " " + o.key() + ": " + plan.spends());
        return Did.OK;
    }

    /** Lo cancela en cuanto cargue su procesador. */
    public void drop(UUID order, String actor) { dropped.put(order, actor); }

    /** Si puede con todo lo que es de mesa y llega a las máquinas que hacen falta. */
    private boolean can(Device d, Plan plan) {
        int tier = 0;
        Set<String> stations = new HashSet<>();
        for (Step s : plan.steps()) {
            Way w = t.ways().get().byId(s.way()).orElse(null);
            if (w == null) continue;
            if (w.kind() == Kind.TABLE) tier = Math.max(tier, w.tier());
            if (w.kind() == Kind.MACHINE) stations.add(w.station());
        }
        return type(d).tableTier(d) >= tier && (stations.isEmpty() || kinds(d).containsAll(stations));
    }

    /** Lo deja y devuelve lo que lleva. */
    public void cancel(Device d, String actor) {
        Order o = of(d).orElse(null);
        if (o == null || o.cancelled()) return;
        t.audit().record(actor, "order.cancel", d.id.toString(), o.amount() + " " + o.key());
        stop(d, o);
    }

    private void stop(Device d, Order o) {
        gathering.remove(o.id());
        o.cancel();
        floor.recall(d, o);
        save(d, o);
    }

    /** «Soltar» en una máquina: lo de dentro vuelve a su procesador, que busca otra. Falso si ahora no cabe. */
    public boolean release(Device machine, String actor) {
        Device p = floor.boss(machine).orElse(null);
        if (!floor.release(machine)) return false;
        if (p != null) save(p, of(p).orElseThrow());
        t.audit().record(actor, "order.machine_released", machine.id.toString(), p == null ? "sin su procesador" : p.id.toString());
        return true;
    }

    /** El pedido para el que trabaja esa máquina, si su procesador está cargado. */
    public Optional<Order> workingFor(Device machine) { return floor.boss(machine).flatMap(this::of); }

    public void arrived(Device d) { floor.arrived(d); }

    public void left(Device d) { floor.left(d); }

    public void placed(Device d) { floor.placed(d); }

    /** De vez en cuando: suelta las máquinas que esperan a un pedido que ya no existe. */
    public void sweep() { floor.sweep(); }

    private void save(Device d, Order o) {
        d.data(KEY, o.write());
        t.touched().accept(d);
    }

    // --- Su mesa ---

    /** Pone una de esas en el procesador; falso si no es una mesa, si ya tiene o si está con un pedido. */
    public boolean putTable(Player p, Device d, int slot) {
        ItemStack s = p.getInventory().getItem(slot);
        if (!free(d) || type(d).table(s) == 0 || !t.stacks().empty(d.inventory.get(ProcessorType.TABLE))) return false;
        ItemStack one = t.stacks().withAmount(s, 1);
        p.getInventory().setItem(slot, s.getAmount() == 1 ? null : t.stacks().withAmount(s, s.getAmount() - 1));
        d.inventory.set(ProcessorType.TABLE, one);
        t.saves().moved(p, d, one, 1);
        t.touched().accept(d);
        return true;
    }

    /** Se la da; falso si no tiene, si no le cabe o si está con un pedido. */
    public boolean takeTable(Player p, Device d) {
        ItemStack s = d.inventory.get(ProcessorType.TABLE);
        if (!free(d) || t.stacks().empty(s) || Pockets.room(p, s, t.stacks()) < 1) return false;
        d.inventory.set(ProcessorType.TABLE, t.stacks().air());
        Pockets.give(p, s, 1, t.stacks());
        t.saves().moved(p, d, s, -1);
        t.touched().accept(d);
        return true;
    }

    // --- Cada vuelta ---

    public void tick(Device d, long elapsed) {
        Order o = of(d).orElse(null);
        if (o == null) {
            look(d, DeviceState.OFF);
            return;
        }
        if (!t.on().getAsBoolean()) return;
        String by = dropped.remove(o.id());
        if (by != null) cancel(d, by);
        switch (o.state()) {
            case GATHERING -> gather(d, o);
            case WORKING -> work(d, o, elapsed);
            case DELIVERING -> deliver(d, o, elapsed);
        }
        if (known.get(d) == o) look(d, switch (o.why()) {
            case NONE -> DeviceState.PROCESSING;
            case ENERGY -> DeviceState.NO_ENERGY;
            case SPACE -> DeviceState.OUTPUT_FULL;
            default -> DeviceState.NO_INPUT;
        });
        else look(d, DeviceState.OFF);
    }

    private static void look(Device d, DeviceState s) {
        if (d.state() != s) d.setState(s);
    }

    // --- Reunir ---

    private void gather(Device d, Order o) {
        Gathering g = gathering.get(o.id());
        if (g == null || g.processor() != d) { // un corte, o el procesador se quitó y se puso: no se sabe de dónde salía
            stop(d, o);
            return;
        }
        int budget = STACKS;
        boolean moved = false;
        for (Map.Entry<String, Long> e : o.want().entrySet()) {
            Source s = g.from().get(e.getKey());
            long left = e.getValue();
            int max = t.stacks().maxStack(s.what);
            while (budget > 0 && left > 0 && !s.near.isEmpty()) {
                int ask = (int) Math.min(left, (long) budget * max);
                Withdraw.Result r = moves.take(d, List.of(s.near.getFirst()), s.what, ask, half -> reaches(o, g, half), (c, n) -> { });
                if (r.why() == Withdraw.Why.WAITING) break;
                if (r.moved() < ask) s.near.removeFirst();
                if (r.moved() == 0) continue;
                got(d, o, e.getKey(), s.what, r.moved());
                left -= r.moved();
                budget -= Math.ceilDiv(r.moved(), max);
                moved = true;
            }
            if (left == 0 || !s.near.isEmpty() || s.fetching) continue;
            if (s.far.isEmpty() || t.far().get() == null) {
                t.notes().accept(new Note(o.requester(), Event.SHORT, e.getKey(), left));
                t.audit().record("-", "order.short", d.id.toString(), "faltaron " + left + " " + e.getKey());
                if (moved) t.chests().endTick();
                stop(d, o);
                return;
            }
            fetch(d, o, g, e.getKey(), s, left);
        }
        if (moved) t.chests().endTick();
        if (o.want().isEmpty()) {
            gathering.remove(o.id());
            o.state(State.WORKING);
            save(d, o);
        } else if (moved) {
            save(d, o);
        }
    }

    private void got(Device d, Order o, String key, ItemStack what, int n) {
        if (!type(d).give(d, what, n)) throw new IllegalStateException("Sin compartimentos para " + key); // start ya contó cuántos hacían falta
        o.got(key, n);
    }

    /** Con quien pidió delante, lo que diga la terminal; si se fue, vale lo que se le dejó al empezar. */
    private boolean reaches(Order o, Gathering g, BlockPos half) {
        Player p = t.players().apply(o.requester());
        return p == null || t.rights().reaches(p, g.terminal(), half);
    }

    private void fetch(Device d, Order o, Gathering g, String key, Source s, long left) {
        s.fetching = true;
        t.far().get().fetch(new FarTaker() {
            @Override public Object who() { return d; }
            @Override public boolean valid() { return gathering.get(o.id()) == g && t.at().apply(d.pos).orElse(null) == d; }
            @Override public int room(ItemStack what) { return Integer.MAX_VALUE; }
            @Override public Withdraw.Result take(BlockPos chest, ItemStack what, int n) {
                // Con quien pidió fuera no se le puede preguntar a las protecciones por uno que acaba de cargar
                Withdraw.Result r = moves.take(d, List.of(chest), what, n, half -> t.players().apply(o.requester()) == null
                        ? piece(d, half) : reaches(o, g, half), (c, k) -> { });
                if (r.moved() > 0) {
                    got(d, o, key, what, r.moved());
                    t.chests().endTick();
                    save(d, o);
                }
                return r;
            }
            @Override public boolean saved() { return !d.unsaved(); }
        }, d, List.copyOf(s.far), s.what, (int) Math.min(left, Integer.MAX_VALUE - 1), r -> {
            s.fetching = false;
            if (r.why() != FarFetch.Why.BUSY) s.far.clear(); // si aún falta, la próxima vuelta lo dirá
        });
    }

    /** Si es una pieza de alguien de confianza. */
    private boolean piece(Device d, BlockPos at) { return t.at().apply(at).filter(x -> t.mutual().test(d, x)).isPresent(); }

    // --- Trabajar ---

    private void work(Device d, Order o, long elapsed) {
        Rules rules = t.rules().get();
        o.credit = Math.min(rules.perSecond(), o.credit + elapsed * rules.perSecond() / 20.0);
        Floor.Shift shift = floor.shift(d, o);
        boolean open = false;
        boolean ready = false;
        boolean gone = false;
        boolean progress = false;
        Why why = Why.NONE;
        for (int i = 0; i < o.steps().size(); i++) {
            long left = o.left(i);
            if (left <= 0) continue;
            open = true;
            Step s = o.steps().get(i);
            Way w = t.ways().get().byId(s.way()).filter(x -> fits(s, x)).orElse(null);
            if (w == null || w.kind() == Kind.TABLE && w.tier() > type(d).tableTier(d)) {
                gone = true;
                continue;
            }
            Map<String, Long> needs = needs(s, w);
            if (w.kind() == Kind.MACHINE) {
                ready |= shift.step(i, w, needs);
                continue;
            }
            long can = left;
            for (Map.Entry<String, Long> n : needs.entrySet()) can = Math.min(can, type(d).held(d, n.getKey()) / n.getValue());
            if (can == 0) continue;
            ready = true;
            long energy = w.grid().isEmpty() ? w.energy() : rules.energy();
            long pays = energy == 0 ? can : EnergySpec.stored(d) / energy;
            if (pays == 0) {
                why = Why.ENERGY;
                continue;
            }
            long n = Math.min(Math.min(can, pays), (long) o.credit);
            if (n == 0) continue;
            Why no = make(d, o, w, s, needs, n);
            if (no != Why.NONE) {
                why = no;
                continue;
            }
            EnergySpec.setStored(d, EnergySpec.stored(d) - n * energy);
            o.credit -= n;
            o.made(i, n);
            progress = true;
        }
        shift.close();
        if (!open) {
            o.state(State.DELIVERING);
            save(d, o);
            return;
        }
        o.spot = null;
        if (progress || shift.moving()) {
            o.why = Why.NONE;
        } else if (why != Why.NONE) {
            o.why = why;
        } else if (shift.why() != Why.NONE) {
            o.why = shift.why();
            o.spot = shift.spot();
        } else {
            o.why = gone ? Why.RECIPE : ready ? Why.NONE : Why.LOST;
        }
        if (progress || shift.changed()) save(d, o);
    }

    /** Si ese paso sigue siendo de esa receta. */
    private static boolean fits(Step s, Way w) {
        if (s.keys().size() != w.needs().size()) return false;
        for (int i = 0; i < s.keys().size(); i++) if (!w.needs().get(i).keys().contains(s.keys().get(i))) return false;
        return true;
    }

    /** Lo que gasta cada vez. */
    static Map<String, Long> needs(Step s, Way w) {
        Map<String, Long> out = new LinkedHashMap<>();
        for (int i = 0; i < s.keys().size(); i++) out.merge(s.keys().get(i), (long) w.needs().get(i).amount(), Long::sum);
        return out;
    }

    /** Lo hace {@code n} veces, o nada. */
    private Why make(Device d, Order o, Way w, Step s, Map<String, Long> needs, long n) {
        Map<ItemStack, Long> out = w.grid().isEmpty() ? made(w, n) : crafted(w, s, n);
        if (out.isEmpty()) return Why.RECIPE;
        if (type(d).free(d) < out.size()) { // de una en una, como las baterías: se va guardando lo hecho
            store(d, o, o.key());
            return Why.SPACE;
        }
        needs.forEach((k, each) -> type(d).spend(d, k, each * n));
        out.forEach((item, k) -> type(d).give(d, item, k));
        return Why.NONE;
    }

    private Map<ItemStack, Long> made(Way w, long n) {
        Map<ItemStack, Long> out = new LinkedHashMap<>();
        w.gives().forEach((k, each) -> {
            for (ItemStack s : t.items().get().outputs(new Part(k, Math.toIntExact(each * n)))) out.merge(s, (long) s.getAmount(), Long::sum);
        });
        return out;
    }

    /** Lo que da de verdad la mesa del juego; vacío si no es lo que decía el plan. */
    private Map<ItemStack, Long> crafted(Way w, Step s, long n) {
        List<String> pattern = new ArrayList<>(List.of(KEY));
        for (int cell : w.grid()) pattern.add(cell < 0 ? "" : s.keys().get(cell));
        Crafting.Result r = t.crafting().craft(pattern, () -> pattern.stream().skip(1)
                .map(k -> k.isEmpty() ? t.stacks().air() : t.items().get().icon(new Part(k, 1))).toList()).orElse(null);
        if (r == null) return Map.of();
        Map<ItemStack, Long> out = new LinkedHashMap<>();
        Map<String, Integer> gives = new HashMap<>();
        List<ItemStack> all = new ArrayList<>(List.of(r.output()));
        all.addAll(r.rest());
        for (ItemStack x : all) {
            out.put(x, x.getAmount() * n);
            gives.merge(String.valueOf(t.keyOf().apply(x)), x.getAmount(), Integer::sum);
        }
        return gives.equals(w.gives()) ? out : Map.of();
    }

    // --- Guardar ---

    private void deliver(Device d, Order o, long elapsed) {
        if (!o.outs().isEmpty() && floor.recall(d, o)) { // las que estaban sin cargar al cancelar
            o.wait = 0;
            save(d, o);
        }
        if (o.wait > 0 && (o.wait -= elapsed) > 0) return;
        if (!type(d).empty(d)) {
            boolean moved = pocket(d, o);
            Boolean stored = type(d).empty(d) ? Boolean.TRUE : store(d, o, null);
            if (stored == null) return; // aún mira dónde
            if (!moved && !stored) {
                o.why = Why.SPACE;
                o.wait = RETRY;
                storing.remove(d);
                return;
            }
        }
        o.why = Why.NONE;
        if (!type(d).empty(d)) return;
        if (!o.outs().isEmpty()) {
            o.why = Why.UNLOADED;
            o.spot = new Order.Spot("", "", o.outs().values().iterator().next().at());
            return;
        }
        storing.remove(d);
        known.remove(d);
        d.data(KEY, null);
        t.touched().accept(d);
        t.audit().record("-", o.cancelled() ? "order.returned" : "order.done", d.id.toString(), o.amount() + " " + o.key());
        if (!o.key().isEmpty()) t.notes().accept(new Note(o.requester(), o.cancelled() ? Event.CANCELLED : Event.DONE, o.key(), o.amount()));
    }

    /** Si es lo pedido. */
    private boolean asked(Order o, ItemStack s) { return o.key().equals(t.keyOf().apply(s)); }

    /** A su inventario, si lo quiso ahí y puede recibirlo ahora: solo lo pedido. */
    private boolean pocket(Device d, Order o) {
        Player p = o.pocket() && !o.cancelled() ? t.pocket().apply(o.requester(), d) : null;
        return p != null && hand(p, d, s -> asked(o, s));
    }

    /** Lo que se quedó dentro al guardar, a quien lo saca de su menú; falso si no se llevó nada. */
    public boolean takeOut(Player p, Device d) {
        Order o = of(d).orElse(null);
        if (o == null || o.state() != State.DELIVERING || !hand(p, d, s -> true)) return false;
        t.audit().record(p.getName(), "order.taken", d.id.toString(), o.amount() + " " + o.key());
        o.wait = 0; // si ya no queda nada, acaba en la próxima vuelta
        return true;
    }

    private boolean hand(Player p, Device d, Predicate<ItemStack> which) {
        boolean moved = false;
        for (int i = 0; i < ProcessorType.KINDS; i++) {
            long has = d.bins.amount(i);
            if (has == 0 || !which.test(d.bins.item(i))) continue;
            ItemStack one = d.bins.item(i);
            int n = (int) Math.min(has, Pockets.room(p, one, t.stacks()));
            if (n == 0) continue;
            type(d).take(d, i, n);
            Pockets.give(p, one, n, t.stacks());
            t.saves().moved(p, d, one, -n);
            moved = true;
        }
        if (moved) t.touched().accept(d);
        return moved;
    }

    /** Al almacén; null si todavía mira dónde, y si no, si algo entró. @param only una clave, o null para todo */
    private Boolean store(Device d, Order o, String only) {
        Predicate<BlockPos> may = half -> mayStore(d, o, half);
        Session s = storing.computeIfAbsent(d, x -> new Session(false, d, new Stock(t.stacks(), t.same(), i -> ""), t.nets(), t.chests(),
                may, t.stacks(), System::nanoTime, null));
        if (!s.complete() && !s.step(LOOK_NANOS)) return null;
        NetMoves.Putting put = moves.putting(d, may, s.stock()::holding);
        int budget = STACKS;
        boolean moved = false;
        Set<Integer> full = new HashSet<>();
        for (int i = 0; i < ProcessorType.KINDS; i++) {
            if (d.bins.amount(i) == 0 || only != null && !asked(o, d.bins.item(i))) continue;
            ItemStack one = d.bins.item(i);
            int max = t.stacks().maxStack(one);
            while (budget > 0 && d.bins.amount(i) > 0 && !full.contains(i)) {
                int n = (int) Math.min(d.bins.amount(i), max);
                int in = put.put(t.stacks().withAmount(one, n));
                budget--;
                if (in < n) full.add(i);
                if (in == 0) continue;
                type(d).take(d, i, in);
                moved = true;
            }
        }
        if (moved) {
            t.chests().endTick();
            t.touched().accept(d);
            s.reread(put.touched());
        }
        return moved;
    }

    /** Como un insertador, con los permisos de su dueño; de los cofres del juego solo se puede preguntar con él, o con quien pidió, conectado. */
    private boolean mayStore(Device d, Order o, BlockPos half) {
        if (t.at().apply(half).isPresent()) return piece(d, half);
        return t.world().mayUse(t.world().online(d.owner) ? d.owner : o.requester(), half);
    }
}
