package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.store.TrashType;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.machine.ItemPusher;
import com.sack.rpgroll.utilities.machine.Turn;
import com.sack.rpgroll.utilities.machine.WorkMachine;
import com.sack.rpgroll.utilities.network.DeviceGrid;
import com.sack.rpgroll.utilities.store.ControllerType;
import com.sack.rpgroll.utilities.store.StoreType;
import com.sack.rpgroll.utilities.world.Front;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.Function;

/**
 * El reparto de una pila entre los destinos de una red de tuberías, al instante: primero los de más prioridad y, dentro de
 * ella, por turnos o al que menos tiene. Solo hilo principal.
 */
public final class PipeRoutes {
    /** LAST no se elige: es para lo que se tira, cuando ya no cabe en ningún otro sitio. */
    public enum Priority { HIGH, NORMAL, LOW, LAST }

    private final Hangers nets;
    private final BiPredicate<Device, Device> mutual;
    private final BiConsumer<Device, Device> moved;
    private final Function<Device, Target> ends;
    private final Stacks stacks;
    private final Crossings crossings;
    private final DeviceGrid grid;
    /** El último al que le tocó en cada prioridad, según la red por la que sale. */
    private final Map<Long, Device[]> turns = new HashMap<>();
    private long version = -1;

    /**
     * @param mutual si el dueño de cada uno puede usar el otro
     * @param moved  recibe el origen y el destino después de cada movimiento, para guardarlos juntos
     * @param ends   el cofre de un insertador o un nodo como destino
     */
    public PipeRoutes(DeviceGrid grid, BiPredicate<Device, Device> mutual, BiConsumer<Device, Device> moved,
                      Function<Device, Target> ends, Stacks stacks, Crossings crossings) {
        this.nets = new Hangers(Carry.ITEM, grid, crossings.links());
        this.mutual = mutual;
        this.moved = moved;
        this.ends = ends;
        this.stacks = stacks;
        this.crossings = crossings;
        this.grid = grid;
    }

    /** Reparte la pila entre los destinos de las redes que toca {@code from} por esa cara; devuelve cuánto entró. */
    public int send(Device from, int face, ItemStack s) {
        return send(from, nets.starts(from, f -> f == face), s, false, null);
    }

    /**
     * Para un extremo: por todas sus caras menos el frente.
     *
     * @param balanced al que menos tiene, en vez de por turnos
     * @param chest    de dónde sale, para no devolvérselo
     */
    public int send(Device from, ItemStack s, boolean balanced, BlockPos chest) {
        int front = Front.face(from);
        return send(from, nets.starts(from, f -> f != front), s, balanced, chest);
    }

    private int send(Device from, List<Hangers.Start> through, ItemStack s, boolean balanced, BlockPos chest) {
        int left = s.getAmount();
        if (version != grid.version()) {
            turns.keySet().removeIf(id -> !grid.graph().exists(id)); // vaciarlos daría siempre al primero: los chunks entran y salen a cada rato
            version = grid.version();
        }
        for (Hangers.Start start : through) {
            if (left == 0) break;
            List<Hangers.Leg> legs = nets.reach(start, v -> true, step -> crossings.lets(step.by(), step.to(), s)); // las válvulas no son de objetos
            left -= share(from, turns.computeIfAbsent(start.network().id(), k -> new Device[Priority.values().length]), legs,
                    stacks.withAmount(s, left), balanced, chest);
        }
        return s.getAmount() - left;
    }

    private int share(Device from, Device[] last, List<Hangers.Leg> legs, ItemStack s, boolean balanced, BlockPos chest) {
        List<Device> all = new ArrayList<>();
        List<Hangers.Leg> where = new ArrayList<>();
        List<Target> found = new ArrayList<>();
        // Un cajón puede tocar la red y además estar en la pared de un controlador que la toca: cuenta una vez
        Set<Device> stored = new HashSet<>(pieces(from, chest == null ? null : grid.at(chest)));
        for (Hangers.Leg l : legs) for (Hangers.Hanging h : l.all()) {
            boolean wall = h.device().type instanceof ControllerType;
            for (Device d : wall ? pieces(from, h.device()) : List.of(h.device())) {
                if (d.type instanceof StoreType && !stored.add(d)) continue;
                all.add(d);
                where.add(l);
                found.add(wall ? target(from, d, true) : target(from, d, h.admits()));
            }
        }
        for (int i = 0, n = found.size(); i < n; i++) {
            if (!(found.get(i) instanceof Stored t) || t.type().discard(t.device(), s) == 0) continue;
            all.add(t.device());
            where.add(where.get(i));
            found.add(new Rest(t.device(), t.type()));
        }
        Target[] targets = found.toArray(Target[]::new);
        int left = s.getAmount();
        for (Priority p : Priority.values()) {
            List<Integer> turn = new ArrayList<>();
            int at = -1;
            for (int i = 0; i < targets.length && at < 0; i++) if (last[p.ordinal()] != null && all.get(i) == last[p.ordinal()]) at = i;
            for (int k = 1; k <= targets.length; k++) {
                int i = (at + k) % targets.length;
                if (targets[i] != null && targets[i].priority() == p) turn.add(i);
            }
            if (balanced) {
                turn.removeIf(i -> !open(from, chest, targets[i]));
                Map<Integer, Integer> has = new HashMap<>();
                for (int i : turn) has.put(i, targets[i].has(s));
                turn.sort(Comparator.comparing(has::get));
            }
            if (!balanced) turn.sort(Comparator.comparing(i -> !targets[i].holds(s)));
            for (int i : turn) {
                if (!balanced && !open(from, chest, targets[i])) continue; // solo el que toca: mirarlos todos cuesta
                int in = targets[i].insert(stacks.withAmount(s, left), false);
                if (in == 0) continue;
                left -= in;
                last[p.ordinal()] = targets[i].device();
                for (Hangers.Step step : where.get(i).steps()) crossings.passed(step.by(), step.to(), Carry.ITEM, in);
                saved(from, chest, targets[i]);
                if (left == 0) return s.getAmount();
            }
        }
        return s.getAmount() - left;
    }

    /** Lo que cambió va en el mismo guardado; los cofres llevan su propia cuenta, que entra en todos. */
    private void saved(Device from, BlockPos chest, Target to) {
        Device a = chest == null ? from : null;
        Device b = to.chest() == null ? to.device() : null;
        if (a != null) a.markDirty();
        if (b != null) b.markDirty();
        if (a != null || b != null) moved.accept(a == null ? b : a, b == null ? a : b);
    }

    private boolean open(Device from, BlockPos chest, Target t) {
        return mutual.test(from, t.device()) && t.open() && (chest == null || !chest.equals(t.chest()) && !chest.equals(t.device().pos));
    }

    /** Los cajones de un controlador; ninguno si no lo es o no lo puede usar. */
    private List<Device> pieces(Device from, Device d) {
        return d != null && d.type instanceof ControllerType c && ItemPusher.ready(d) && mutual.test(from, d) ? c.pieces(d) : List.of();
    }

    /** Lo que ya se sabe que no puede ser destino es null. */
    private Target target(Device from, Device d, boolean admits) {
        if (d == from || Pipes.looks(d) || !ItemPusher.ready(d)) return null;
        if (d.type instanceof EndType e) return e.puts() ? ends.apply(d) : null;
        if (d.type instanceof StoreType t) return new Stored(d, t);
        if (d.type instanceof TrashType t) return t.of() == TrashType.Of.ITEM ? new Bin(d, t) : null;
        return admits && Turn.open(d) ? new Machine(d) : null;
    }

    /** Una pieza que guarda. */
    private record Stored(Device device, StoreType type) implements Target {
        @Override public Priority priority() { return type.priority(device); }
        @Override public BlockPos chest() { return null; }
        @Override public int insert(ItemStack s, boolean simulate) { return type.insert(device, s, simulate); }
        @Override public boolean holds(ItemStack s) { return type.holds(device, s); }

        @Override public int has(ItemStack s) { return (int) Math.min(type.count(device, s), Integer.MAX_VALUE); }
    }

    /** Una papelera: lo marcado que no cupo en ningún otro sitio. */
    private record Bin(Device device, TrashType type) implements Target {
        @Override public Priority priority() { return Priority.LAST; }
        @Override public BlockPos chest() { return null; }
        @Override public int insert(ItemStack s, boolean simulate) { return simulate ? type.marked(device, s) ? s.getAmount() : 0 : type.burn(device, s); }
        @Override public int has(ItemStack s) { return 0; }
    }

    /** Lo que tira una pieza que guarda. */
    private record Rest(Device device, StoreType type) implements Target {
        @Override public Priority priority() { return Priority.LAST; }
        @Override public BlockPos chest() { return null; }
        @Override public int insert(ItemStack s, boolean simulate) { return type.discard(device, s); }
        @Override public int has(ItemStack s) { return 0; }
    }

    /** Un dispositivo con inventario. */
    private record Machine(Device device) implements Target {
        @Override public Priority priority() { return Priority.NORMAL; }
        @Override public BlockPos chest() { return null; }

        @Override public int insert(ItemStack s, boolean simulate) {
            return device.inventory.insert(s, simulate, device.type instanceof WorkMachine m ? m.pipeSlots(device, s) : i -> true);
        }

        @Override public int has(ItemStack s) {
            int inputs = device.type instanceof WorkMachine m ? m.inputSlots() : device.inventory.size();
            return device.inventory.count(s, inputs);
        }
    }
}
