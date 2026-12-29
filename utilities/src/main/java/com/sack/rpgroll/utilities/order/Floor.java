package com.sack.rpgroll.utilities.order;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.machine.ItemPusher;
import com.sack.rpgroll.utilities.machine.MachineType;
import com.sack.rpgroll.utilities.machine.Turn;
import com.sack.rpgroll.utilities.machine.Turn.Held;
import com.sack.rpgroll.utilities.machine.Turn.Mode;
import com.sack.rpgroll.utilities.machine.Turn.Phase;
import com.sack.rpgroll.utilities.order.Order.Out;
import com.sack.rpgroll.utilities.order.Order.Spot;
import com.sack.rpgroll.utilities.order.Order.Why;
import com.sack.rpgroll.utilities.recipe.UtilRecipe;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Function;

/**
 * Las máquinas que trabajan para los pedidos: les pide el turno, les da lo que gastan, recoge lo que hacen y las suelta. Cada paso
 * entre un procesador y una máquina cambia los dos a la vez, y así se guardan. Solo hilo principal.
 */
public final class Floor {
    /** Tandas que se le dan por delante: cuantas menos, más vuelve al cancelar. */
    private static final int AHEAD = 2;
    /** Lo que se espera a una que no acaba lo suyo ni trabaja, y a volver a pedírselo; y lo que dura «Soltar». */
    public static final long PATIENCE = 60_000;
    public static final long AWAY = 300_000;
    /** Lo que una vacía espera a que le llegue más trabajo antes de volver a lo suyo. */
    private static final long IDLE = 10_000;
    /** shortcut: las que trabajan a la vez para un pedido, por lo que ocupa guardarlas; subir si alguien monta más de una clase. */
    private static final int MOST = 64;
    /** Ticks que vale la lista de máquinas de una red que no cambia: un enlace puede apagarse sin avisar. */
    private static final int KEEP = 100;

    private record Seen(long version, long until, List<Device> machines) {}

    private final Orders.Tools t;
    private final Function<Device, Optional<Order>> orderOf;
    private final Map<Device, Seen> seen = new WeakHashMap<>();
    /** Las cargadas que tienen reserva. */
    private final Set<Device> reserved = new HashSet<>();

    Floor(Orders.Tools t, Function<Device, Optional<Order>> orderOf) {
        this.t = t;
        this.orderOf = orderOf;
    }

    private static MachineType type(Device m) { return (MachineType) m.type; }
    private static ProcessorType processor(Device p) { return (ProcessorType) p.type; }

    // --- Saber ---

    /** Las que pueden trabajar para ese procesador, ocupadas o no. */
    List<Device> machines(Device p) {
        long now = t.world().now();
        Seen s = seen.get(p);
        if (s == null || s.version() != t.nets().version() || now >= s.until() || now < s.until() - KEEP) {
            s = new Seen(t.nets().version(), now + KEEP, List.copyOf(t.nets().around(p, d -> d.type instanceof MachineType)));
            seen.put(p, s);
        }
        return s.machines().stream().filter(d -> ItemPusher.ready(d) && t.at().apply(d.pos).orElse(null) == d && Turn.mode(d) != Mode.NO
                && t.mutual().test(p, d)).toList();
    }

    // --- Trabajar ---

    /** Una vuelta de un pedido. */
    final class Shift {
        private final Device p;
        private final Order o;
        private final long now = t.clock().getAsLong();
        private final Map<UUID, Device> mine = new java.util.LinkedHashMap<>();
        private List<Device> all;
        /** Si alguna trabaja o acaba de recibir algo. */
        private boolean moving;
        private boolean changed;
        private Why why = Why.NONE;
        private Spot spot;

        private Shift(Device p, Order o) {
            this.p = p;
            this.o = o;
            for (Map.Entry<UUID, Out> e : o.outs().entrySet()) {
                Device m = mine(p, o, e.getKey(), e.getValue().at());
                if (m != null) {
                    mine.put(e.getKey(), m);
                    visit(m);
                } else if (gone(o, e.getValue().at())) { // se rompió, o la soltaron: lo que tuviera dentro ya no vuelve
                    o.back(e.getKey());
                    changed = true;
                } else {
                    note(Why.UNLOADED, new Spot("", "", e.getValue().at()));
                }
            }
        }

        boolean moving() { return moving; }
        boolean changed() { return changed; }
        Why why() { return why; }
        Spot spot() { return spot; }

        /** Lo que más importa contar: lo que no se arregla esperando. */
        private void note(Why w, Spot s) {
            if (why != Why.NONE && rank(why) <= rank(w)) return;
            why = w;
            spot = s;
        }

        private static int rank(Why w) { return List.of(Why.SPACE, Why.LIQUID, Why.ENERGY, Why.UNLOADED, Why.MACHINE).indexOf(w); }

        private void visit(Device m) {
            Held h = Turn.of(m).orElseThrow();
            if (h.phase() == Phase.ASKED) {
                if (type(m).vacant(m)) {
                    hold(m, "", 0);
                } else if (o.still(m.id, m.state() == DeviceState.PROCESSING, now) > PATIENCE) {
                    o.refuse(m.id, now + PATIENCE);
                    free(p, o, m);
                    mine.remove(m.id);
                    changed = true;
                } else {
                    note(Why.MACHINE, new Spot("busy", m.type.id(), m.pos));
                }
                return;
            }
            boolean full = !type(m).stuff(m, MachineType.OUTPUT).isEmpty();
            if (!collect(p, o, m)) note(Why.SPACE, null);
            else if (full || h.made() > 0) changed = true; // la cuenta del pedido va en el mismo guardado que lo recogido
            h = Turn.of(m).orElseThrow();
            UtilRecipe r = type(m).recipe(h.recipe()).orElse(null);
            if (h.todo() > 0 && (r == null || !type(m).stocked(m, r)) || h.todo() == 0 && !type(m).stuff(m, MachineType.INPUT).isEmpty()) {
                if (undo(p, o, m)) changed = true; else note(Why.SPACE, null); // la receta cambió: lo que no puede gastar, vuelve
                return;
            }
            if (h.todo() == 0) return;
            String dry = type(m).dry(m, r);
            switch (m.state()) {
                case NO_ENERGY -> note(Why.ENERGY, new Spot("machine", m.type.id(), m.pos));
                case OUTPUT_FULL -> {
                    if (full) moving = true; else note(Why.SPACE, new Spot("machine", m.type.id(), m.pos)); // si era por ítems, ya tiene sitio
                }
                case INCOMPLETE -> note(Why.MACHINE, new Spot("incomplete", m.type.id(), m.pos));
                case PROCESSING -> moving = true;
                default -> {
                    if (dry == null) moving = true; else note(Why.LIQUID, new Spot("", dry, m.pos));
                }
            }
        }

        private void hold(Device m, String recipe, long n) {
            Held h = Turn.of(m).orElse(null);
            Held base = h != null ? h : new Held(p.id, o.id(), Phase.HELD, "", 0, 0, now);
            save(m, base.give(recipe, n, now));
            changed = true;
        }

        /** Da ese paso a las que pueden, si hay con qué; falso si no lo hay. */
        boolean step(int i, Way w, Map<String, Long> needs) {
            long left = o.left(i) - o.busy(i);
            for (Map.Entry<String, Long> n : needs.entrySet()) left = Math.min(left, processor(p).held(p, n.getKey()) / n.getValue());
            if (left <= 0) return false;
            if (all == null) all = machines(p);
            Spot no = null;
            boolean any = false;
            for (Device m : ordered(i, w)) {
                if (left == 0) break;
                UtilRecipe r = type(m).recipe(w.id()).orElse(null);
                if (r == null) return true;
                Held h = Turn.of(m).orElse(null);
                if (h == null && o.outs().size() >= MOST || (h == null || h.todo() == 0) && !type(m).ready(m, r)) continue;
                long got = give(m, i, r, needs, Math.min(left, (long) AHEAD * type(m).cycle(m) - (h == null ? 0 : h.todo())));
                if (got == 0 && (h == null || h.todo() == 0)) no = first(no, "input", m);
                any |= got > 0 || h != null && h.todo() > 0;
                left -= got;
            }
            any |= left == 0;
            for (Device m : all) {
                if (left <= 0) break;
                if (!m.type.id().equals(w.station()) || mine.containsKey(m.id) && Turn.held(m) != null) continue;
                String busy = mine.containsKey(m.id) ? "" : reason(m);
                if (busy.isEmpty() && type(m).vacant(m)) busy = "tank"; // si valiera, ya estaría trabajando
                if (!busy.isEmpty()) {
                    no = first(no, busy, m);
                    continue;
                }
                if (!mine.containsKey(m.id)) ask(m, i);
                any = true;
                left -= (long) AHEAD * type(m).cycle(m);
            }
            if (!any) note(Why.MACHINE, no == null ? new Spot("none", w.station(), null) : no);
            return true;
        }

        private static Spot first(Spot no, String why, Device m) { return no != null ? no : new Spot(why, m.type.id(), m.pos); }

        /** Las suyas que ya hacen eso o están libres y, detrás, las que no son de nadie y están vacías. */
        private List<Device> ordered(int i, Way w) {
            List<Device> out = new ArrayList<>();
            for (Device m : all) {
                Held h = mine.containsKey(m.id) ? Turn.held(m) : null;
                if (h == null || !m.type.id().equals(w.station()) || h.made() > 0) continue;
                if (h.todo() == 0 ? type(m).vacant(m) : o.outs().get(m.id).step() == i) out.add(m);
            }
            for (Device m : all) {
                if (m.type.id().equals(w.station()) && Turn.open(m) && !o.barred(m.id, now) && type(m).vacant(m)) out.add(m);
            }
            return out;
        }

        /** Por qué no se le puede pedir el turno; vacío si se puede. */
        private String reason(Device m) {
            if (!Turn.open(m)) return "order";
            if (o.barred(m.id, now)) return "released";
            if (Turn.mode(m) == Mode.FREE_ONLY) return "busy";
            if (o.outs().size() >= MOST) return "many";
            if (!o.refused(m.id, now)) return "";
            return switch (m.state()) {
                case NO_INPUT -> "input";
                case OUTPUT_FULL -> "output";
                case NO_ENERGY -> "energy";
                default -> "busy";
            };
        }

        private void ask(Device m, int i) {
            o.out(m.id, new Out(m.pos, i, 0));
            save(m, new Held(p.id, o.id(), Phase.ASKED, "", 0, 0, now));
            mine.put(m.id, m);
            changed = true;
        }

        /** Le da para hacerla hasta {@code n} veces; cuántas le cupieron. */
        private long give(Device m, int i, UtilRecipe r, Map<String, Long> needs, long n) {
            long fits = Math.max(0, n);
            while (fits > 0 && !type(m).load(m, pick(needs, fits, true), true)) fits /= 2;
            if (fits == 0) return 0;
            type(m).load(m, pick(needs, fits, false), false);
            hold(m, r.id(), fits);
            o.out(m.id, new Out(m.pos, i, Turn.held(m).todo()));
            mine.put(m.id, m);
            moving = true;
            return fits;
        }

        private List<ItemStack> pick(Map<String, Long> needs, long times, boolean simulate) {
            List<ItemStack> out = new ArrayList<>();
            needs.forEach((k, each) -> out.addAll(processor(p).pull(p, k, each * times, simulate)));
            return out;
        }

        /** Suelta las que ya no tienen qué hacer, y las que llevan un rato vacías. */
        void close() {
            for (Device m : mine.values()) {
                Held h = Turn.held(m);
                if (h == null || h.todo() > 0 || h.made() > 0 || !type(m).vacant(m)) continue;
                if (o.wanted(m.type.id(), t.ways().get()) && now - h.since() <= IDLE) continue;
                free(p, o, m);
                changed = true;
            }
        }
    }

    Shift shift(Device p, Order o) { return new Shift(p, o); }

    /** Esa máquina, si está cargada y trabaja para ese pedido. */
    private Device mine(Device p, Order o, UUID id, BlockPos at) {
        Device m = t.at().apply(at).filter(d -> d.id.equals(id) && !d.busy && d.state() != DeviceState.PENDING && d.type instanceof MachineType).orElse(null);
        return m != null && Turn.of(m).filter(h -> h.order().equals(o.id()) && h.processor().equals(p.id)).isPresent() ? m : null;
    }

    /** Si ahí ya no está: su chunk está cargado, no se está rompiendo y no es que falte su expansión. A uno cancelado eso no lo para. */
    private boolean gone(Order o, BlockPos at) {
        return t.live().test(at) && t.at().apply(at).filter(d -> d.busy || d.state() == DeviceState.PENDING).isEmpty()
                && (o.cancelled() || !t.dormant().test(at));
    }

    private void save(Device m, Held h) {
        Turn.set(m, h);
        if (h == null) reserved.remove(m); else reserved.add(m);
        t.touched().accept(m);
    }

    private void free(Device p, Order o, Device m) {
        o.back(m.id);
        save(m, null);
        t.touched().accept(p);
    }

    /** Lo hecho, al procesador; falso, y nada cambia, si no le cabe. */
    private boolean collect(Device p, Order o, Device m) {
        Held h = Turn.held(m);
        Map<Integer, ItemStack> made = type(m).stuff(m, MachineType.OUTPUT);
        if (made.isEmpty() && h.made() == 0) return true;
        if (!move(p, m, made)) return false;
        Out out = o.outs().get(m.id);
        o.made(out.step(), Math.min(h.made(), o.left(out.step())));
        o.out(m.id, new Out(out.at(), out.step(), h.todo()));
        save(m, new Held(h.processor(), h.order(), h.phase(), h.recipe(), h.todo(), 0, t.clock().getAsLong()));
        return true;
    }

    private boolean move(Device p, Device m, Map<Integer, ItemStack> what) {
        if (processor(p).free(p) < what.size()) return false; // aunque alguna se apile con lo que ya lleva
        what.forEach((slot, s) -> {
            m.inventory.extract(slot, s.getAmount(), false);
            processor(p).give(p, s, s.getAmount());
        });
        if (!what.isEmpty()) t.touched().accept(p);
        return true;
    }

    /** Lo que aún no gastó, de vuelta; falso, y nada cambia, si no cabe. */
    private boolean undo(Device p, Order o, Device m) {
        if (!move(p, m, type(m).stuff(m, MachineType.INPUT))) return false;
        Held h = Turn.held(m);
        MachineType.drop(m);
        o.out(m.id, new Out(m.pos, o.outs().get(m.id).step(), h.made()));
        save(m, new Held(h.processor(), h.order(), h.phase(), h.recipe(), 0, h.made(), t.clock().getAsLong()));
        return true;
    }

    // --- Soltar ---

    /** Recoge lo que tengan y las suelta; las que no están cargadas se quedan apuntadas. Verdadero si algo cambió. */
    boolean recall(Device p, Order o) {
        boolean changed = false;
        for (Map.Entry<UUID, Out> e : o.outs().entrySet()) {
            Device m = mine(p, o, e.getKey(), e.getValue().at());
            if (m != null ? let(p, o, m) : gone(o, e.getValue().at())) {
                o.back(e.getKey());
                changed = true;
            }
        }
        return changed;
    }

    private boolean let(Device p, Order o, Device m) {
        if (Turn.held(m) != null && !(collect(p, o, m) && undo(p, o, m))) return false;
        free(p, o, m);
        return true;
    }

    /** El procesador para el que está reservada, si está cargado y su pedido sigue contando con ella. */
    Optional<Device> boss(Device m) {
        Held h = Turn.of(m).orElse(null);
        return h == null ? Optional.empty() : t.byId().apply(h.processor()).filter(p -> p.type instanceof ProcessorType
                && orderOf.apply(p).filter(o -> o.id().equals(h.order()) && o.outs().containsKey(m.id)).isPresent());
    }

    /** «Soltar»: lo de dentro vuelve a su procesador o, si no está cargado, se queda en ella. Falso si no cabe. */
    boolean release(Device m) {
        Device p = boss(m).orElse(null);
        if (p == null) {
            MachineType.drop(m);
            save(m, null);
            return true;
        }
        Order o = orderOf.apply(p).orElseThrow();
        if (!let(p, o, m)) return false;
        o.bar(m.id, t.clock().getAsLong() + AWAY);
        return true;
    }

    // --- Las que se quedaron sin pedido ---

    void arrived(Device m) { if (m.type instanceof MachineType && !Turn.open(m)) reserved.add(m); }

    void left(Device m) { reserved.remove(m); }

    /** Recién puesta: si se rompió trabajando para un pedido, ya no. */
    void placed(Device m) { if (m.type instanceof MachineType && !Turn.open(m)) save(m, null); }

    /** Suelta las que esperan a un pedido que ya no existe. */
    void sweep() {
        if (!t.on().getAsBoolean()) { // sin Storage nadie vendrá por lo de dentro: es suyo
            for (Device m : List.copyOf(reserved)) {
                if (m.busy) continue;
                MachineType.drop(m);
                save(m, null);
            }
            return;
        }
        long now = t.clock().getAsLong();
        for (Device m : List.copyOf(reserved)) {
            Held h = Turn.of(m).orElse(null);
            if (h == null) {
                reserved.remove(m);
                continue;
            }
            if (m.busy || boss(m).isPresent()) continue;
            boolean here = t.byId().apply(h.processor()).isPresent();
            long alone = now - h.since();
            if (here || h.phase() == Phase.ASKED && alone > PATIENCE || type(m).vacant(m) && alone > AWAY) save(m, null);
        }
    }
}
