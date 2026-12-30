package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.energy.EnergyGraph;
import com.sack.rpgroll.utilities.machine.Faces;
import com.sack.rpgroll.utilities.network.DeviceGrid;
import com.sack.rpgroll.utilities.world.Front;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntPredicate;
import java.util.function.Predicate;

/** Lo que cuelga de cada red de una clase y por qué caras la toca, mientras no cambie ninguna. Solo hilo principal. */
final class Hangers {
    record Hanging(Device device, boolean[] faces) {
        /** Si toca la red por alguna cara en ese modo. */
        boolean touches(Faces.Mode mode) {
            for (int f = 0; f < 6; f++) if (faces[f] && Faces.mode(device, f) == mode) return true;
            return false;
        }

        /** Si la toca por alguna cara sin cerrar. */
        boolean open() { return !Faces.has(device.type) || touches(Faces.Mode.IN) || touches(Faces.Mode.OUT); }

        /** Si la red puede meterle algo: por una cara en entrada, o por cualquiera si no tiene caras. */
        boolean admits() { return !Faces.has(device.type) || touches(Faces.Mode.IN); }
    }

    /** Un paso de una red a otra, en un sentido: la pieza que lo permite y su receptor (null en un puente). */
    record Step(Device by, Device to, EnergyGraph.Network into) {}

    /** Por dónde se entra: una red que se toca, o el puente que se tiene pegado delante ({@code step}, si no null). */
    record Start(EnergyGraph.Network network, Step step) {}

    /** Una red a la que se llega, con lo que cuelga de ella y las válvulas y pasos del camino. */
    record Leg(EnergyGraph.Network network, List<Hanging> all, List<Device> valves, List<Step> steps) {}

    private final Carry carry;
    private final DeviceGrid grid;
    private final Links links;
    private final Map<Long, List<Hanging>> nets = new HashMap<>();
    /** A qué redes se pasa desde cada una, por las válvulas que las separan. */
    private final Map<Long, Set<EnergyGraph.Network>> next = new HashMap<>();
    /** Los pasos que salen de cada red y los que llegan a ella, con la red del otro lado. */
    private final Map<Long, List<Step>> out = new HashMap<>();
    private final Map<Long, List<Map.Entry<Step, EnergyGraph.Network>>> in = new HashMap<>();
    private long version = -1;

    Hangers(Carry carry, DeviceGrid grid, Links links) {
        this.links = links;
        this.carry = carry;
        this.grid = grid;
    }

    /** Las redes que toca por las caras que valen. */
    Set<EnergyGraph.Network> networks(Device d, IntPredicate faces) {
        Set<EnergyGraph.Network> out = new LinkedHashSet<>();
        for (BlockPos p : grid.positions(d)) {
            List<BlockPos> around = p.neighbours();
            for (int f = 0; f < 6; f++) {
                if (faces.test(f) && tube(p, around.get(f))) out.addAll(grid.graph().networksOf(around.get(f)));
            }
        }
        return out;
    }

    private boolean tube(BlockPos device, BlockPos q) {
        Device t = grid.at(q);
        return t != null && Pipes.pipe(t, carry) && grid.linked(device, q);
    }

    /** Olvida lo de antes si algo entró o salió. */
    private void update() {
        if (version == grid.version()) return;
        version = grid.version();
        nets.clear();
        next.clear();
        out.clear();
        in.clear();
        for (BlockPos p : grid.apart()) for (BlockPos q : p.neighbours()) {
            if (!grid.borders(p, q)) continue;
            EnergyGraph.Network a = grid.graph().networkOf(p).orElseThrow();
            EnergyGraph.Network b = grid.graph().networkOf(q).orElseThrow();
            next.computeIfAbsent(a.id(), k -> new LinkedHashSet<>()).add(b);
            next.computeIfAbsent(b.id(), k -> new LinkedHashSet<>()).add(a);
        }
        for (Device d : grid.crossings()) {
            if (d.type instanceof LinkType t) {
                if (!t.sends(d)) continue;
                EnergyGraph.Network mine = grid.graph().networkOf(d.pos).orElseThrow();
                for (UUID id : Links.of(d)) { // si vale se mira en cada envío
                    Device r = links.loaded(id);
                    if (r == null || grid.at(r.pos) != r || !(r.type instanceof LinkType)) continue;
                    EnergyGraph.Network into = grid.graph().networkOf(r.pos).orElseThrow();
                    if (into.id() != mine.id()) step(mine, new Step(d, r, into));
                }
                continue;
            }
            if (!(d.type instanceof BridgeType)) continue;
            BlockPos back = d.pos.neighbour(Faces.opposite(Front.face(d)));
            Device t = grid.at(back);
            if (t == null || !Pipes.pipe(t, carry) || !grid.behind(d.pos, back)) continue;
            step(grid.graph().networkOf(back).orElseThrow(), new Step(d, null, grid.graph().networkOf(d.pos).orElseThrow()));
        }
    }

    private void step(EnergyGraph.Network from, Step s) {
        out.computeIfAbsent(from.id(), k -> new ArrayList<>()).add(s);
        in.computeIfAbsent(s.into().id(), k -> new ArrayList<>()).add(Map.entry(s, from));
    }

    /** Por dónde sale algo de {@code d}: las redes que toca por las caras que valen y, después, los puentes que las miran. */
    List<Start> starts(Device d, IntPredicate faces) {
        List<Start> all = new ArrayList<>();
        for (EnergyGraph.Network n : networks(d, faces)) all.add(new Start(n, null));
        for (BlockPos p : grid.positions(d)) {
            for (int f = 0; f < 6; f++) {
                Device b = faces.test(f) ? grid.at(p.neighbour(f)) : null;
                if (b == null || !(b.type instanceof BridgeType) || Front.face(b) != f || !grid.behind(b.pos, p)) continue;
                EnergyGraph.Network n = grid.graph().networkOf(b.pos).orElseThrow();
                all.add(new Start(n, new Step(b, null, n)));
            }
        }
        return all;
    }

    /** Las redes a las que se llega cruzando las válvulas y los pasos que valgan ahora; las de menos saltos, antes. */
    List<Leg> reach(Start start, Predicate<Device> valve, Predicate<Step> step) {
        update();
        if (start.step() != null && !step.test(start.step())) return List.of();
        List<Leg> legs = new ArrayList<>();
        Set<Long> seen = new HashSet<>(Set.of(start.network().id()));
        List<Leg> queue = new ArrayList<>(List.of(new Leg(start.network(), null, List.of(), start.step() == null ? List.of() : List.of(start.step()))));
        for (int i = 0; i < queue.size(); i++) {
            Leg at = queue.get(i);
            EnergyGraph.Network n = at.network();
            List<Device> valves = at.valves();
            Device v = apart(n);
            if (v != null) {
                if (!valve.test(v)) continue;
                valves = plus(valves, v);
            }
            legs.add(new Leg(n, net(n), valves, at.steps()));
            for (EnergyGraph.Network m : next.getOrDefault(n.id(), Set.of())) if (seen.add(m.id())) queue.add(new Leg(m, null, valves, at.steps()));
            for (Step s : out.getOrDefault(n.id(), List.of())) {
                if (seen.contains(s.into().id()) || !step.test(s)) continue;
                seen.add(s.into().id());
                queue.add(new Leg(s.into(), null, valves, plus(at.steps(), s)));
            }
        }
        return legs;
    }

    private static <T> List<T> plus(List<T> all, T one) {
        List<T> out = new ArrayList<>(all);
        out.add(one);
        return out;
    }

    /** Las redes desde las que se llega a esa, ella incluida. */
    Set<EnergyGraph.Network> sources(EnergyGraph.Network to, Predicate<Device> valve, Predicate<Step> step) {
        update();
        Set<EnergyGraph.Network> seen = new LinkedHashSet<>(List.of(to));
        List<EnergyGraph.Network> queue = new ArrayList<>(seen);
        for (int i = 0; i < queue.size(); i++) {
            EnergyGraph.Network n = queue.get(i);
            Device v = apart(n);
            if (v != null && !valve.test(v)) continue;
            for (EnergyGraph.Network m : next.getOrDefault(n.id(), Set.of())) if (seen.add(m)) queue.add(m);
            for (var e : in.getOrDefault(n.id(), List.of())) if (step.test(e.getKey()) && seen.add(e.getValue())) queue.add(e.getValue());
        }
        return seen;
    }

    /** Los puentes de esa red con una máquina o un tanque pegado detrás, y cuál. */
    List<Map.Entry<Step, Device>> behind(EnergyGraph.Network n) {
        List<Map.Entry<Step, Device>> all = new ArrayList<>();
        for (Device b : grid.crossings()) {
            if (!(b.type instanceof BridgeType) || !n.cables().contains(b.pos)) continue;
            BlockPos back = b.pos.neighbour(Faces.opposite(Front.face(b)));
            Device d = grid.at(back);
            if (d != null && !Pipes.pipe(d, carry) && grid.behind(b.pos, back)) all.add(Map.entry(new Step(b, null, n), d));
        }
        return all;
    }

    /** Las redes vecinas; de una de conductos, siempre las de sus válvulas. */
    Set<EnergyGraph.Network> next(EnergyGraph.Network n) {
        update();
        return next.getOrDefault(n.id(), Set.of());
    }

    /** La válvula que es esa red ella sola, o null. */
    Device apart(EnergyGraph.Network n) {
        if (n.cables().size() != 1) return null;
        Device d = grid.at(n.cables().iterator().next());
        return Pipes.apart(d) ? d : null;
    }

    List<Hanging> net(EnergyGraph.Network n) {
        update();
        return nets.computeIfAbsent(n.id(), id -> {
            List<Hanging> all = new ArrayList<>();
            for (Device d : grid.at(n.consumers())) {
                boolean[] faces = new boolean[6];
                for (BlockPos p : grid.positions(d)) {
                    List<BlockPos> around = p.neighbours();
                    for (int f = 0; f < 6; f++) faces[f] |= tube(p, around.get(f)) && n.cables().contains(around.get(f));
                }
                all.add(new Hanging(d, faces));
            }
            return all;
        });
    }
}
