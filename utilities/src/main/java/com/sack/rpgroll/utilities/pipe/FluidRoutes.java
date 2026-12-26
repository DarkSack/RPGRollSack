package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.FluidRole;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.energy.EnergyGraph;
import com.sack.rpgroll.utilities.fluid.Experience;
import com.sack.rpgroll.utilities.fluid.TankType;
import com.sack.rpgroll.utilities.machine.Faces;
import com.sack.rpgroll.utilities.machine.ItemPusher;
import com.sack.rpgroll.utilities.machine.WorkMachine;
import com.sack.rpgroll.utilities.network.DeviceGrid;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.LongSupplier;
import java.util.function.Predicate;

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
    private final PipeStats given;
    private final PipeStats received;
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
        this.given = new PipeStats(now);
        this.received = new PipeStats(now);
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
                given.record(from, (int) in);
                received.record(to, (int) in);
            }
        }
        return max - left;
    }

    /** Si puede recibir. Dos tanques que dan a lo mismo no se pasan lo suyo ({@code givers}): iría y volvería sin parar. */
    private boolean open(Device from, Hangers.Hanging h) {
        Device to = h.device();
        return to != from && ItemPusher.ready(to) && h.admits() && mutual.test(from, to);
    }

    /** Por qué un depósito está como está en su red. */
    public enum Why {
        GIVES, READY, FULL, UNUSED, CLOSED, FIXED, NO_PERMISSION, NOTHING;

        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    public record Hanging(Device device, Why why) {}

    /** Lo que se ve de una red: sus tramos, lo que cuelga de ella y las válvulas que la separan de otras. */
    public record View(int pieces, List<Hanging> tanks, List<Device> valves) {}

    public Carry carry() { return carry; }

    public DeviceGrid grid() { return grid; }

    /** Los mB que dio y que recibió en el último minuto por estas redes. */
    public int given(Device d) { return given.lastMinute(d); }

    public int received(Device d) { return received.lastMinute(d); }

    /** Las redes que tocan esa posición, juntas; null si no hay ninguna. */
    public View view(BlockPos p) {
        Collection<EnergyGraph.Network> all = grid.graph().networksOf(p);
        if (all.isEmpty()) return null;
        int pieces = 0;
        Map<Device, Why> tanks = new LinkedHashMap<>();
        Set<Device> between = new LinkedHashSet<>();
        for (EnergyGraph.Network n : all) {
            if (nets.apart(n) != null) between.add(nets.apart(n)); else pieces += n.cables().size();
            for (EnergyGraph.Network m : nets.next(n)) if (nets.apart(m) != null) between.add(nets.apart(m));
            Map<Device, Set<String>> offers = offers(n);
            for (Hangers.Hanging h : nets.net(n).all()) tanks.merge(h.device(), why(h, offers), (a, b) -> a == Why.READY ? a : b);
        }
        return new View(pieces, tanks.entrySet().stream().map(e -> new Hanging(e.getKey(), e.getValue())).toList(), List.copyOf(between));
    }

    /** Quién da algo que llega ahora a esa red, también desde el otro lado de una válvula, y qué. */
    private Map<Device, Set<String>> offers(EnergyGraph.Network to) {
        Map<Device, Set<String>> out = new LinkedHashMap<>();
        for (EnergyGraph.Network n : around(to, v -> true)) for (Hangers.Hanging h : nets.net(n).all()) {
            if (!h.touches(Faces.Mode.OUT)) continue;
            for (int i = 0; i < h.device().fluids.size(); i++) {
                String f = h.device().fluids.role(i) == FluidRole.INPUT ? null : h.device().fluids.fluid(i);
                if (f == null || Experience.FLUID.equals(f) != (carry == Carry.EXPERIENCE)) continue;
                if (around(to, v -> valves.lets(v, f)).contains(n)) {
                    out.computeIfAbsent(h.device(), k -> new LinkedHashSet<>()).add(f);
                }
            }
        }
        return out;
    }

    /** Las redes a las que se llega desde una cruzando las válvulas que valgan, ella incluida. */
    private Set<EnergyGraph.Network> around(EnergyGraph.Network start, Predicate<Device> through) {
        Set<EnergyGraph.Network> seen = new LinkedHashSet<>(List.of(start));
        List<EnergyGraph.Network> queue = new ArrayList<>(seen);
        for (int i = 0; i < queue.size(); i++) {
            Device valve = nets.apart(queue.get(i));
            if (valve != null && !through.test(valve)) continue;
            for (EnergyGraph.Network m : nets.next(queue.get(i))) if (seen.add(m)) queue.add(m);
        }
        return seen;
    }

    private Why why(Hangers.Hanging h, Map<Device, Set<String>> offers) {
        Device d = h.device();
        boolean takes = false;
        for (int i = 0; i < d.fluids.size(); i++) takes |= d.fluids.role(i) != FluidRole.OUTPUT && d.fluids.capacity(i) > 0;
        if (!takes || !h.admits()) return h.touches(Faces.Mode.OUT) ? Why.GIVES : takes ? Why.CLOSED : Why.NOTHING;
        Set<String> fluids = new LinkedHashSet<>();
        boolean refused = false;
        for (Map.Entry<Device, Set<String>> e : offers.entrySet()) {
            if (e.getKey() == d) continue;
            if (mutual.test(e.getKey(), d)) fluids.addAll(e.getValue()); else refused = true;
        }
        if (fluids.isEmpty()) return refused ? Why.NO_PERMISSION : Why.NOTHING;
        boolean full = false;
        for (String f : fluids) {
            if (d.fluids.fill(f, 1, true) > 0 && (!(d.type instanceof WorkMachine m) || m.pipeFluid(d, f))) return Why.READY;
            for (int i = 0; i < d.fluids.size(); i++) full |= f.equals(d.fluids.fluid(i)) && d.fluids.amount(i) >= d.fluids.capacity(i);
        }
        return full ? Why.FULL : d.type instanceof TankType t && t.fixed(d) != null ? Why.FIXED : Why.UNUSED;
    }

    /** Un tanque: recibe y da lo mismo. */
    private static boolean stores(Device d) {
        for (int i = 0; i < d.fluids.size(); i++) if (d.fluids.role(i) == FluidRole.BUFFER) return true;
        return false;
    }
}
