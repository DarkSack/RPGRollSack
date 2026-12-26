package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.chest.ChestStore;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkKey;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.energy.EnergyGraph;
import com.sack.rpgroll.utilities.machine.Faces;
import com.sack.rpgroll.utilities.network.DeviceGrid;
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

/** Los cofres que dan a la red de un indexador, mientras no cambie. Solo hilo principal. */
public final class NetChests {
    /** Lo que nadie avisa, como un cofre puesto por un comando, se ve pasados estos ticks. */
    private static final int KEEP = 100;

    /**
     * @param cells    sus bloques conocidos: las dos mitades de uno doble; de uno de otro plugin, el principal y el que se toca
     * @param chunks   los del camino, del indexador al cofre, sin repetir
     * @param networks las redes que lo tocan
     */
    public record Found(BlockPos chest, List<BlockPos> cells, List<ChunkKey> chunks, Set<EnergyGraph.Network> networks) {}

    /** Un sitio del camino y de cuál se vino. */
    private record Spot(BlockPos pos, Spot from) {}

    private record Seen(long version, long until, Set<Hangers.Step> steps, List<Found> all) {}

    private final DeviceGrid grid;
    private final Hangers nets;
    private final ChestStore chests;
    private final Crossings crossings;
    private final IntSupplier max;
    private final LongSupplier now;
    private final Map<Device, Seen> seen = new WeakHashMap<>();

    /** @param grid la red de objetos; max, cuántos cofres ve un indexador */
    public NetChests(DeviceGrid grid, ChestStore chests, Crossings crossings, IntSupplier max, LongSupplier now) {
        this.grid = grid;
        this.nets = new Hangers(Carry.ITEM, grid, crossings.links());
        this.chests = chests;
        this.crossings = crossings;
        this.max = max;
        this.now = now;
    }

    /** Los de menos tuberías antes, hasta el máximo. */
    public List<Found> of(Device indexer) {
        List<Found> all = all(indexer);
        return all.size() <= max.getAsInt() ? all : all.subList(0, max.getAsInt());
    }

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
        Set<EnergyGraph.Network> mine = nets.networks(indexer, f -> true);
        if (!Collections.disjoint(mine, from.networks())) return true;
        for (EnergyGraph.Network n : mine) {
            if (!Collections.disjoint(from.networks(), nets.sources(n, v -> true, step -> crossings.lets(step.by(), step.to(), s)))) return true;
        }
        return false;
    }

    private List<Found> all(Device indexer) {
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
        Map<Device, List<BlockPos>> back = new HashMap<>();
        for (Hangers.Step s : steps) {
            // Un puente se cruza hacia lo que tiene detrás; un receptor, hacia quien le envía.
            if (s.to() == null) back.put(s.by(), List.of(s.by().pos.neighbour(Faces.opposite(Front.face(s.by())))));
            else back.computeIfAbsent(s.to(), k -> new ArrayList<>()).add(s.by().pos);
        }
        Set<BlockPos> visited = new HashSet<>();
        List<Spot> queue = new ArrayList<>();
        for (BlockPos p : grid.positions(indexer)) queue.add(new Spot(p, null));
        for (int i = 0; i < queue.size(); i++) {
            Spot at = queue.get(i);
            Device d = grid.at(at.pos());
            for (BlockPos q : at.pos().neighbours()) {
                Device t = grid.at(q);
                if (t == null) {
                    if (d != indexer && Pipes.reachesChests(d)) add(found, q, at, at.pos(), waiting);
                } else if (grid.linked(at.pos(), q)) {
                    Spot next = new Spot(q, at);
                    if (Pipes.pipe(t, Carry.ITEM)) {
                        if (visited.add(q)) queue.add(next);
                    } else if (d != indexer && t.type instanceof EndType) {
                        add(found, ChestPermit.chest(t), next, at.pos(), waiting);
                    }
                }
            }
            for (BlockPos q : back.getOrDefault(d, List.of())) if (visited.add(q)) queue.add(new Spot(q, at));
        }
        return List.copyOf(found.values());
    }

    private void add(Map<BlockPos, Found> found, BlockPos touched, Spot last, BlockPos pipe, boolean[] waiting) {
        ChestStore.Ready ready = chests.ready(touched);
        waiting[0] |= ready == ChestStore.Ready.WAITING;
        if (ready != ChestStore.Ready.YES) return;
        List<BlockPos> halves = chests.halves(touched);
        Collection<EnergyGraph.Network> here = grid.graph().networksOf(pipe);
        Found was = found.get(halves.getFirst());
        if (was != null) {
            was.networks().addAll(here);
            return;
        }
        Set<BlockPos> cells = new LinkedHashSet<>(halves);
        cells.add(touched);
        List<ChunkKey> way = new ArrayList<>();
        for (Spot s = last; s != null; s = s.from()) way.add(s.pos().chunk());
        Collections.reverse(way);
        cells.forEach(c -> way.add(c.chunk()));
        found.put(halves.getFirst(), new Found(halves.getFirst(), List.copyOf(cells), way.stream().distinct().toList(), new HashSet<>(here)));
    }
}
