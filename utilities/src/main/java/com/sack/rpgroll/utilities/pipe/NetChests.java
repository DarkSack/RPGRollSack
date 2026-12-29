package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.chest.ChestStore;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkKey;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.energy.EnergyGraph;
import com.sack.rpgroll.utilities.machine.Faces;
import com.sack.rpgroll.utilities.network.DeviceGrid;
import com.sack.rpgroll.utilities.store.ControllerType;
import com.sack.rpgroll.utilities.store.DrawerWall;
import com.sack.rpgroll.utilities.store.StoreType;
import com.sack.rpgroll.utilities.world.Front;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;
import java.util.function.Predicate;

/** Los cofres que dan a la red de un indexador, mientras no cambie, o los cajones de un controlador. Solo hilo principal. */
public final class NetChests {
    /** Lo que nadie avisa, como un cofre puesto por un comando, se ve pasados estos ticks. */
    private static final int KEEP = 100;

    /**
     * @param cells    sus bloques conocidos: las dos mitades de uno doble; de uno de otro plugin, el principal y el que se toca
     * @param chunks   los del camino, del indexador al cofre, sin repetir
     * @param networks las redes que lo tocan
     */
    public record Found(BlockPos chest, List<BlockPos> cells, List<ChunkKey> chunks, Set<EnergyGraph.Network> networks) {}

    /** Un sitio y los chunks por los que se llega a él; los vecinos comparten la lista. */
    private record Spot(BlockPos pos, List<ChunkKey> way) {
        Spot next(BlockPos p) { return new Spot(p, with(way, p.chunk())); }
    }

    private record Seen(long version, long until, Set<Hangers.Step> steps, List<Found> all) {}

    private final DeviceGrid grid;
    private final Hangers nets;
    private final ChestStore chests;
    private final Crossings crossings;
    private final DrawerWall wall;
    private final IntSupplier max;
    private final LongSupplier now;
    private final Map<Device, Seen> seen = new WeakHashMap<>();

    /** @param grid la red de objetos; max, cuántos cofres ve un indexador */
    public NetChests(DeviceGrid grid, ChestStore chests, Crossings crossings, DrawerWall wall, IntSupplier max, LongSupplier now) {
        this.grid = grid;
        this.nets = new Hangers(Carry.ITEM, grid, crossings.links());
        this.chests = chests;
        this.crossings = crossings;
        this.wall = wall;
        this.max = max;
        this.now = now;
    }

    /** Los de menos tuberías antes, hasta el máximo. */
    public List<Found> of(Device indexer) {
        List<Found> all = all(indexer);
        return all.size() <= max.getAsInt() ? all : all.subList(0, max.getAsInt());
    }

    /** Cambia cuando cambia alguna red. */
    public long version() { return grid.version(); }

    /** Cuántos ve un indexador. */
    public int max() {
        return max.getAsInt();
    }

    /** Los que no entraron por el máximo. */
    public int left(Device indexer) {
        return Math.max(0, all(indexer).size() - max.getAsInt());
    }

    /** Un cofre apareció o se fue: la próxima vez se miran de nuevo. */
    public void forget() {
        seen.clear();
    }

    /** Si eso puede llegar de ese cofre al indexador ahora. */
    public boolean arrives(Device indexer, Found from, ItemStack s) {
        if (indexer.type instanceof ControllerType) return true;
        Set<EnergyGraph.Network> mine = nets.networks(indexer, f -> true);
        if (!Collections.disjoint(mine, from.networks())) return true;
        for (EnergyGraph.Network n : mine) {
            if (!Collections.disjoint(from.networks(), nets.sources(n, v -> true, step -> crossings.lets(step.by(), step.to(), s)))) return true;
        }
        return false;
    }

    /** Si eso puede ir ahora del indexador a ese contenedor. */
    public boolean leaves(Device indexer, Found to, ItemStack s) {
        if (indexer.type instanceof ControllerType) return true;
        for (EnergyGraph.Network n : nets.networks(indexer, f -> true)) {
            if (to.networks().contains(n)) return true;
            for (Hangers.Leg leg : nets.reach(new Hangers.Start(n, null), v -> true, step -> crossings.lets(step.by(), step.to(), s))) {
                if (to.networks().contains(leg.network())) return true;
            }
        }
        return false;
    }

    /** La pieza que es ese contenedor; null si es un cofre del juego o de otro plugin. */
    public Device store(Found f) { return store(f.chest()); }

    /** Lo mismo por su sitio. */
    public Device store(BlockPos at) {
        Device d = grid.at(at);
        return d != null && d.type instanceof StoreType ? d : null;
    }

    /** Las redes que toca, por su número: cambia si la red cambia. */
    public Set<Long> networks(Device d) {
        return nets.networks(d, f -> true).stream().map(EnergyGraph.Network::id).collect(java.util.stream.Collectors.toSet());
    }

    /** Lo que cuelga de las redes desde las que algo puede llegar a esa pieza. */
    public Set<Device> hanging(Device indexer, Predicate<Device> what) {
        Set<Device> out = new LinkedHashSet<>();
        for (EnergyGraph.Network n : nets.networks(indexer, f -> true)) {
            for (EnergyGraph.Network m : nets.sources(n, v -> true, step -> crossings.lets(step.by(), step.to(), Carry.ITEM))) {
                for (Device d : grid.at(m.consumers())) if (what.test(d)) out.add(d);
            }
        }
        return out;
    }

    /** Lo que cuelga de sus redes por alguna cara sin cerrar, si una cosa puede ir y también volver. */
    public Set<Device> around(Device from, Predicate<Device> what) {
        Predicate<Hangers.Step> open = step -> crossings.lets(step.by(), step.to(), Carry.ITEM);
        Set<Device> back = new HashSet<>();
        Set<Device> out = new LinkedHashSet<>();
        for (EnergyGraph.Network n : nets.networks(from, f -> true)) {
            for (EnergyGraph.Network m : nets.sources(n, v -> true, open)) for (Hangers.Hanging h : nets.net(m)) if (h.open()) back.add(h.device());
            for (Hangers.Leg l : nets.reach(new Hangers.Start(n, null), v -> true, open)) for (Hangers.Hanging h : l.all()) if (h.open()) out.add(h.device());
        }
        out.retainAll(back);
        out.removeIf(d -> d == from || !what.test(d));
        return out;
    }

    /** La versión de lo que guarda ({@link StoreType#version}); -1 si no se sabe, o si el camino solo deja pasar algunas cosas. */
    public long version(Device indexer, Found f) {
        Device d = store(f);
        if (d == null) return -1;
        return Collections.disjoint(nets.networks(indexer, x -> true), f.networks()) ? -1 : ((StoreType) d.type).version(d);
    }

    /** Lo de su pared; de un controlador no hay más. */
    private List<Found> pieces(Device controller) {
        return wall.pieces(controller).stream().filter(p -> chests.ready(p.device().pos) == ChestStore.Ready.YES)
                .map(p -> new Found(p.device().pos, List.of(p.device().pos), p.way(), Set.of())).toList();
    }

    private List<Found> all(Device indexer) {
        if (indexer.type instanceof ControllerType) return pieces(indexer);
        Set<Hangers.Step> steps = new LinkedHashSet<>();
        Predicate<Hangers.Step> open = step -> crossings.lets(step.by(), step.to(), Carry.ITEM) && (steps.add(step) || true);
        for (EnergyGraph.Network n : nets.networks(indexer, f -> true)) nets.sources(n, v -> true, open);
        Seen was = seen.get(indexer);
        if (was != null && was.version() == grid.version() && now.getAsLong() < was.until() && was.steps().equals(steps)) return was.all();
        boolean[] waiting = {false};
        List<Found> all = walk(indexer, steps, waiting);
        seen.put(indexer, new Seen(grid.version(), waiting[0] ? 0 : now.getAsLong() + KEEP, steps, all));
        return all;
    }

    /** Del indexador hacia atrás, tubería a tubería: así los más cercanos salen antes y se sabe por dónde se llega. */
    private List<Found> walk(Device indexer, Set<Hangers.Step> steps, boolean[] waiting) {
        Map<BlockPos, Found> found = new LinkedHashMap<>();
        Map<BlockPos, Found> touched = new HashMap<>();
        Map<Device, List<BlockPos>> back = new HashMap<>();
        for (Hangers.Step s : steps) {
            // Un puente se cruza hacia lo que tiene detrás; un receptor, hacia quien le envía.
            if (s.to() == null) back.put(s.by(), List.of(s.by().pos.neighbour(Faces.opposite(Front.face(s.by())))));
            else back.computeIfAbsent(s.to(), k -> new ArrayList<>()).add(s.by().pos);
        }
        Set<BlockPos> visited = new HashSet<>();
        List<Spot> queue = new ArrayList<>();
        for (BlockPos p : grid.positions(indexer)) queue.add(new Spot(p, List.of(p.chunk())));
        for (int i = 0; i < queue.size(); i++) {
            Spot at = queue.get(i);
            Device d = grid.at(at.pos());
            for (BlockPos q : at.pos().neighbours()) {
                Device t = grid.at(q);
                if (t == null) {
                    if (d != indexer && Pipes.reachesChests(d)) add(found, touched, q, at, at.pos(), waiting);
                } else if (grid.linked(at.pos(), q)) {
                    Spot next = at.next(q);
                    if (Pipes.pipe(t, Carry.ITEM)) {
                        if (visited.add(q)) queue.add(next);
                    } else if (d != indexer && t.type instanceof StoreType) {
                        if (Pipes.reachesChests(d)) add(found, touched, q, at, at.pos(), waiting);
                    } else if (d != indexer && t.type instanceof EndType) {
                        add(found, touched, ChestPermit.chest(t), next, at.pos(), waiting);
                    }
                }
            }
            for (BlockPos q : back.getOrDefault(d, List.of())) if (visited.add(q)) queue.add(at.next(q));
        }
        return List.copyOf(found.values());
    }

    private static List<ChunkKey> with(List<ChunkKey> way, ChunkKey next) {
        if (way.contains(next)) return way;
        List<ChunkKey> out = new ArrayList<>(way);
        out.add(next);
        return List.copyOf(out);
    }

    private void add(Map<BlockPos, Found> found, Map<BlockPos, Found> known, BlockPos touched, Spot last, BlockPos pipe, boolean[] waiting) {
        Device d = grid.at(touched);
        if (d != null && d.type instanceof ControllerType) {
            for (DrawerWall.Piece p : wall.pieces(d)) {
                List<ChunkKey> way = last.way();
                for (ChunkKey k : p.way()) way = with(way, k);
                add(found, known, p.device().pos, new Spot(p.device().pos, way), pipe, waiting);
            }
            return;
        }
        Collection<EnergyGraph.Network> here = grid.graph().networksOf(pipe);
        Found before = known.get(touched);
        if (before != null) {
            before.networks().addAll(here);
            return;
        }
        ChestStore.Ready ready = chests.ready(touched);
        waiting[0] |= ready == ChestStore.Ready.WAITING;
        if (ready != ChestStore.Ready.YES) return;
        List<BlockPos> halves = chests.halves(touched);
        Found was = found.get(halves.getFirst());
        if (was != null) {
            was.networks().addAll(here);
            known.put(touched, was);
            return;
        }
        Set<BlockPos> cells = new LinkedHashSet<>(halves);
        cells.add(touched);
        List<ChunkKey> way = last.way();
        for (BlockPos c : cells) way = with(way, c.chunk());
        Found now = new Found(halves.getFirst(), List.copyOf(cells), way, new HashSet<>(here));
        found.put(halves.getFirst(), now);
        cells.forEach(c -> known.put(c, now));
    }
}
