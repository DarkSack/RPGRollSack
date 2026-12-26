package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.FluidRole;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.energy.EnergyGraph;
import com.sack.rpgroll.utilities.fluid.Experience;
import com.sack.rpgroll.utilities.machine.Faces;
import com.sack.rpgroll.utilities.machine.ItemPusher;
import com.sack.rpgroll.utilities.machine.WorkMachine;
import com.sack.rpgroll.utilities.network.DeviceGrid;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.LongSupplier;

/**
 * El reparto de un líquido entre los depósitos de una red de conductos, al instante: primero los que lo gastan y después los
 * que lo guardan, por turnos en cada grupo. Solo hilo principal.
 */
public final class FluidRoutes {
    /** Lo más que espera una cara a la que no se le mueve nada, en ticks. */
    private static final int MAX_WAIT = 40;

    private record Source(UUID device, int face, String fluid) {}

    private record Wait(long until, int ticks) {}

    private final Carry carry;
    private final DeviceGrid grid;
    private final Hangers nets;
    private final BiPredicate<Device, Device> mutual;
    private final BiConsumer<Device, Device> moved;
    private final LongSupplier now;
    private final Valves valves;
    /** Las caras que no encontraron sitio; un cambio en las redes las despierta. */
    private final Map<Source, Wait> waits = new HashMap<>();
    /** El último al que le tocó: de los que lo gastan y de los que lo guardan, según la red de la que sale. */
    private final Map<Long, Device[]> turns = new HashMap<>();
    private long version = -1;

    /**
     * @param carry  FLUID o EXPERIENCE: lo de la otra no pasa
     * @param mutual si el dueño de cada uno puede usar el otro
     * @param moved  recibe el origen y el destino después de cada movimiento, para guardarlos juntos
     * @param now    el tick
     */
    public FluidRoutes(Carry carry, DeviceGrid grid, BiPredicate<Device, Device> mutual, BiConsumer<Device, Device> moved,
                       LongSupplier now, Valves valves) {
        this.carry = carry;
        this.grid = grid;
        this.nets = new Hangers(carry, grid);
        this.mutual = mutual;
        this.moved = moved;
        this.now = now;
        this.valves = valves;
    }

    /** Reparte hasta {@code max} por las redes que toca esa cara y devuelve cuánto entró. No lo quita del origen. */
    public long send(Device from, int face, String fluid, long max) {
        if (max <= 0 || Experience.FLUID.equals(fluid) != (carry == Carry.EXPERIENCE)) return 0;
        if (version != grid.version()) {
            waits.clear();
            turns.clear();
            version = grid.version();
        }
        Source source = new Source(from.id, face, fluid);
        Wait wait = waits.get(source);
        if (wait != null && now.getAsLong() < wait.until()) return 0;
        long left = max;
        boolean limited = false;
        for (EnergyGraph.Network n : nets.networks(from, f -> f == face)) {
            while (left > 0) {
                Reach reach = reach(n, fluid);
                limited |= reach.limited();
                long in = share(from, n, reach, fluid, left);
                left -= in;
                if (in == 0 || reach.legs().size() == 1) break; // con válvulas, otro camino puede llevar el resto
            }
        }
        if (left < max || limited) { // a la que se le acabó el cupo le vuelve en un segundo
            waits.remove(source);
        } else {
            int ticks = wait == null ? MAX_WAIT / 2 : MAX_WAIT;
            waits.put(source, new Wait(now.getAsLong() + ticks, ticks));
        }
        return max - left;
    }

    /** Una red a la que se llega y las válvulas que hay que cruzar. */
    private record Leg(Hangers.Net net, List<Device> valves) {}

    /** @param limited si a alguna válvula se le acabó el cupo del segundo */
    private record Reach(List<Leg> legs, boolean limited) {}

    private record Stop(Hangers.Hanging hanging, List<Device> valves) {}

    /** Las redes a las que llega ese líquido desde una, por las válvulas que lo dejan pasar ahora; las de menos válvulas, antes. */
    private Reach reach(EnergyGraph.Network start, String fluid) {
        List<Leg> legs = new ArrayList<>();
        boolean limited = false;
        Set<Long> seen = new HashSet<>(Set.of(start.id()));
        List<EnergyGraph.Network> queue = new ArrayList<>(List.of(start));
        List<List<Device>> paths = new ArrayList<>(List.of(List.of()));
        for (int i = 0; i < queue.size(); i++) {
            EnergyGraph.Network n = queue.get(i);
            List<Device> path = paths.get(i);
            Device valve = nets.apart(n);
            if (valve != null) {
                if (valves.room(valve, fluid) == 0) {
                    limited |= valves.why(valve) == Valves.Why.LIMIT;
                    continue;
                }
                path = new ArrayList<>(path);
                path.add(valve);
            }
            legs.add(new Leg(nets.net(n), path));
            for (EnergyGraph.Network m : nets.next(n)) {
                if (!seen.add(m.id())) continue;
                queue.add(m);
                paths.add(path);
            }
        }
        return new Reach(legs, limited);
    }

    private long share(Device from, EnergyGraph.Network start, Reach reach, String fluid, long max) {
        List<Stop> stops = new ArrayList<>();
        Set<Device> givers = new HashSet<>();
        boolean stored = stores(from);
        for (Leg l : reach.legs()) for (Hangers.Hanging h : l.net().all()) {
            stops.add(new Stop(h, l.valves()));
            if (stored && stores(h.device()) && h.touches(Faces.Mode.OUT)) givers.add(h.device());
        }
        long left = max;
        Device[] last = turns.computeIfAbsent(start.id(), k -> new Device[2]);
        for (int group = 0; group < 2; group++) {
            int at = -1;
            for (int i = 0; i < stops.size() && at < 0; i++) if (stops.get(i).hanging().device() == last[group]) at = i;
            for (int k = 1; k <= stops.size() && left > 0; k++) {
                Stop s = stops.get((at + k) % stops.size());
                Device to = s.hanging().device();
                if (stores(to) != (group == 1) || givers.contains(to) || !open(from, s.hanging())) continue;
                if (to.type instanceof WorkMachine m && !m.pipeFluid(to, fluid)) continue;
                long most = left;
                for (Device v : s.valves()) most = Math.min(most, valves.room(v, fluid));
                long in = to.fluids.fill(fluid, most, false);
                if (in == 0) continue;
                left -= in;
                last[group] = to;
                for (Device v : s.valves()) valves.passed(v, in);
                from.markDirty();
                to.markDirty();
                moved.accept(from, to);
            }
        }
        return max - left;
    }

    /** Si puede recibir. Dos tanques que dan a lo mismo no se pasan lo suyo ({@code givers}): iría y volvería sin parar. */
    private boolean open(Device from, Hangers.Hanging h) {
        Device to = h.device();
        return to != from && ItemPusher.ready(to) && h.admits() && mutual.test(from, to);
    }

    /** Un tanque: recibe y da lo mismo. */
    private static boolean stores(Device d) {
        for (int i = 0; i < d.fluids.size(); i++) if (d.fluids.role(i) == FluidRole.BUFFER) return true;
        return false;
    }
}
