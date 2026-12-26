package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.energy.EnergyGraph;
import com.sack.rpgroll.utilities.machine.ItemPusher;
import com.sack.rpgroll.utilities.machine.WorkMachine;
import com.sack.rpgroll.utilities.network.DeviceGrid;
import com.sack.rpgroll.utilities.world.Front;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.Function;

/**
 * El reparto de una pila entre los destinos de una red de tuberías, al instante: primero los de más prioridad y, dentro de
 * ella, por turnos o al que menos tiene. Solo hilo principal.
 */
public final class PipeRoutes {
    public enum Priority { HIGH, NORMAL, LOW }

    private final Hangers nets;
    private final BiPredicate<Device, Device> mutual;
    private final BiConsumer<Device, Device> moved;
    private final Function<Device, Target> ends;
    private final Stacks stacks;

    /**
     * @param mutual si el dueño de cada uno puede usar el otro
     * @param moved  recibe el origen y el destino después de cada movimiento, para guardarlos juntos
     * @param ends   el cofre de un insertador o un nodo como destino
     */
    public PipeRoutes(DeviceGrid grid, BiPredicate<Device, Device> mutual, BiConsumer<Device, Device> moved,
                      Function<Device, Target> ends, Stacks stacks) {
        this.nets = new Hangers(Carry.ITEM, grid);
        this.mutual = mutual;
        this.moved = moved;
        this.ends = ends;
        this.stacks = stacks;
    }

    /** Reparte la pila entre los destinos de las redes que toca {@code from} por esa cara; devuelve cuánto entró. */
    public int send(Device from, int face, ItemStack s) {
        return send(from, nets.networks(from, f -> f == face), s, false, null);
    }

    /**
     * Para un extremo: por todas sus caras menos el frente.
     *
     * @param balanced al que menos tiene, en vez de por turnos
     * @param chest    de dónde sale, para no devolvérselo
     */
    public int send(Device from, ItemStack s, boolean balanced, BlockPos chest) {
        int front = Front.face(from);
        return send(from, nets.networks(from, f -> f != front), s, balanced, chest);
    }

    private int send(Device from, Collection<EnergyGraph.Network> through, ItemStack s, boolean balanced, BlockPos chest) {
        int left = s.getAmount();
        for (EnergyGraph.Network n : through) {
            if (left == 0) break;
            left -= share(from, nets.net(n), stacks.withAmount(s, left), balanced, chest);
        }
        return s.getAmount() - left;
    }

    private int share(Device from, Hangers.Net net, ItemStack s, boolean balanced, BlockPos chest) {
        Target[] targets = new Target[net.all().size()];
        for (int i = 0; i < targets.length; i++) targets[i] = target(from, net.all().get(i));
        int left = s.getAmount();
        for (Priority p : Priority.values()) {
            List<Integer> turn = new ArrayList<>();
            for (int k = 1; k <= targets.length; k++) {
                int i = (net.turn()[p.ordinal()] + k) % targets.length;
                if (targets[i] != null && targets[i].priority() == p) turn.add(i);
            }
            if (balanced) {
                turn.removeIf(i -> !open(from, chest, targets[i]));
                Map<Integer, Integer> has = new HashMap<>();
                for (int i : turn) has.put(i, targets[i].has(s));
                turn.sort(Comparator.comparing(has::get));
            }
            for (int i : turn) {
                if (!balanced && !open(from, chest, targets[i])) continue; // solo el que toca: mirarlos todos cuesta
                int in = targets[i].insert(stacks.withAmount(s, left), false);
                if (in == 0) continue;
                left -= in;
                net.turn()[p.ordinal()] = i;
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
        return mutual.test(from, t.device()) && t.open() && (chest == null || !chest.equals(t.chest()));
    }

    /** Lo que ya se sabe que no puede ser destino es null. */
    private Target target(Device from, Hangers.Hanging h) {
        Device d = h.device();
        if (d == from || !ItemPusher.ready(d)) return null;
        if (d.type instanceof EndType e) return e.puts() ? ends.apply(d) : null;
        return h.admits() ? new Machine(d) : null;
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
