package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.store.TrashType;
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
import com.sack.rpgroll.utilities.world.Front;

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

/**
 * El reparto de un líquido entre los depósitos de una red de conductos, al instante: primero los que lo gastan, después los
 * que lo guardan y al final las papeleras, por turnos en cada grupo. Lo que ya guarda un tanque no va a una papelera. Solo hilo principal.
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
    private final Crossings crossings;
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
                       LongSupplier now, Valves valves, Crossings crossings) {
        this.carry = carry;
        this.grid = grid;
        this.nets = new Hangers(carry, grid, crossings.links());
        this.mutual = mutual;
        this.moved = moved;
        this.now = now;
        this.valves = valves;
        this.crossings = crossings;
        this.given = new PipeStats(now);
        this.received = new PipeStats(now);
    }

    /** Reparte hasta {@code max} por las redes que toca esa cara y devuelve cuánto entró. No lo quita del origen. */
    public long send(Device from, int face, String fluid, long max) {
        if (max <= 0 || Experience.FLUID.equals(fluid) != (carry == Carry.EXPERIENCE)) return 0;
        if (version != grid.version()) {
            waits.clear();
            turns.keySet().removeIf(id -> !grid.graph().exists(id)); // vaciarlos daría siempre al primero: los chunks entran y salen a cada rato
            version = grid.version();
        }
        Source source = new Source(from.id, face, fluid);
        Wait wait = waits.get(source);
        if (wait != null && now.getAsLong() < wait.until()) return 0;
        long left = max;
        boolean limited = false;
        for (Hangers.Start n : nets.starts(from, f -> f == face)) {
            while (left > 0) {
                Reach reach = reach(n, fluid);
                limited |= reach.limited();
                long in = share(from, n, reach, fluid, left);
                left -= in;
                if (in == 0 || reach.legs().size() <= 1) break; // con válvulas, otro camino puede llevar el resto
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

    /** @param limited si a alguna válvula se le acabó el cupo del segundo */
    private record Reach(List<Hangers.Leg> legs, boolean limited) {}

    private record Stop(Hangers.Hanging hanging, Hangers.Leg leg) {}

    /** Las redes a las que llega ese líquido por las válvulas, los puentes y los enlaces que lo dejan pasar ahora. */
    private Reach reach(Hangers.Start start, String fluid) {
        boolean[] limited = {false};
        List<Hangers.Leg> legs = nets.reach(start, v -> {
            if (valves.room(v, fluid) > 0) return true;
            limited[0] |= valves.why(v) == Valves.Why.LIMIT;
            return false;
        }, s -> crossings.lets(s.by(), s.to(), carry));
        return new Reach(legs, limited[0]);
    }

    /** Si lo que hay en esa red puede volver a alguna de las que toca el origen, aunque ahora no quede cupo. */
    private boolean returns(EnergyGraph.Network n, Device from, String fluid) {
        for (EnergyGraph.Network mine : nets.networks(from, f -> true)) {
            if (nets.sources(mine, v -> valves.lets(v, fluid), s -> crossings.lets(s.by(), s.to(), carry)).contains(n)) return true;
        }
        return false;
    }

    private long share(Device from, Hangers.Start start, Reach reach, String fluid, long max) {
        List<Stop> stops = new ArrayList<>();
        Set<Device> givers = new HashSet<>();
        boolean stored = stores(from);
        for (Hangers.Leg l : reach.legs()) {
            boolean back = stored && (l.steps().isEmpty() || returns(l.network(), from, fluid));
            for (Hangers.Hanging h : l.all()) {
                stops.add(new Stop(h, l));
                if (back && stores(h.device()) && h.touches(Faces.Mode.OUT)) givers.add(h.device());
            }
        }
        long left = max;
        Device[] last = turns.computeIfAbsent(start.network().id(), k -> new Device[3]);
        for (int group = 0; group < (stored ? 2 : 3); group++) {
            int at = -1;
            for (int i = 0; i < stops.size() && at < 0; i++) if (stops.get(i).hanging().device() == last[group]) at = i;
            for (int k = 1; k <= stops.size() && left > 0; k++) {
                Stop s = stops.get((at + k) % stops.size());
                Device to = s.hanging().device();
                if (group(to) != group || givers.contains(to) || !open(from, s.hanging())) continue;
                if (to.type instanceof WorkMachine m && !m.pipeFluid(to, fluid)) continue;
                long most = left;
                for (Device v : s.leg().valves()) most = Math.min(most, valves.room(v, fluid));
                long in = to.fluids.fill(fluid, most, false);
                if (in == 0) continue;
                left -= in;
                last[group] = to;
                for (Device v : s.leg().valves()) valves.passed(v, in);
                for (Hangers.Step step : s.leg().steps()) crossings.passed(step.by(), step.to(), carry, in);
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
    public long given(Device d) { return given.lastMinute(d); }

    public long received(Device d) { return received.lastMinute(d); }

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
            for (Hangers.Hanging h : nets.net(n)) tanks.merge(h.device(), why(h, offers), (a, b) -> a == Why.READY ? a : b);
        }
        return new View(pieces, tanks.entrySet().stream().map(e -> new Hanging(e.getKey(), e.getValue())).toList(), List.copyOf(between));
    }

    /** Quién da algo que llega ahora a esa red, también desde el otro lado de una válvula, un puente o un enlace, y qué. */
    private Map<Device, Set<String>> offers(EnergyGraph.Network to) {
        Map<Device, Set<String>> out = new LinkedHashMap<>();
        for (EnergyGraph.Network n : nets.sources(to, v -> true, s -> true)) {
            for (Hangers.Hanging h : nets.net(n)) if (h.touches(Faces.Mode.OUT)) offers(h.device(), n, to, out);
            for (var b : nets.behind(n)) { // pegado detrás de un puente, sin tubería
                Device d = b.getValue();
                Device bridge = b.getKey().by();
                if (crossings.lets(bridge, null, carry) && Faces.mode(d, Front.face(bridge)) == Faces.Mode.OUT) offers(d, n, to, out);
            }
        }
        return out;
    }

    /** Apunta lo que da {@code d} desde la red {@code n} y llega a {@code to}. */
    private void offers(Device d, EnergyGraph.Network n, EnergyGraph.Network to, Map<Device, Set<String>> out) {
        for (int i = 0; i < d.fluids.size(); i++) {
            String f = d.fluids.role(i) == FluidRole.INPUT ? null : d.fluids.fluid(i);
            if (f == null || Experience.FLUID.equals(f) != (carry == Carry.EXPERIENCE)) continue;
            if (nets.sources(to, v -> valves.lets(v, f), s -> crossings.lets(s.by(), s.to(), carry)).contains(n)) {
                out.computeIfAbsent(d, k -> new LinkedHashSet<>()).add(f);
            }
        }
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

    /** Quién va antes: los que lo gastan, los que lo guardan y las papeleras. */
    private static int group(Device d) { return d.type instanceof TrashType ? 2 : stores(d) ? 1 : 0; }

    /** Un tanque: recibe y da lo mismo. */
    private static boolean stores(Device d) {
        for (int i = 0; i < d.fluids.size(); i++) if (d.fluids.role(i) == FluidRole.BUFFER) return true;
        return false;
    }
}
