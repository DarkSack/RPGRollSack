package com.sack.rpgroll.utilities.energy;

import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.device.BlockPos;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;

/**
 * Grafo incremental de redes de energía. Solo los cables conectan: un dispositivo pertenece a la red de cada cable
 * vecino (puede ser a varias) y dos dispositivos pegados sin cable no forman red. Dos piezas vecinas solo se unen si
 * {@code linked} lo permite (dueño y acceso, ver EnergyService). Sin Bukkit; no es seguro entre hilos.
 * <p>
 * {@code linked} tiene que dar lo mismo al poner y al quitar una pieza; quien cambie lo que mira la saca y la vuelve a
 * poner. Aun así, quitar un dispositivo lo borra de todas las redes vecinas sin preguntar.
 */
public final class EnergyGraph {

    /** Una red: sus cables y los dispositivos pegados a ellos. */
    public static final class Network {
        private final long id;
        private final Map<BlockPos, Long> cables = new HashMap<>();
        private final Set<BlockPos> producers = new LinkedHashSet<>();
        private final Set<BlockPos> consumers = new LinkedHashSet<>();
        private final Set<BlockPos> storages = new LinkedHashSet<>();
        private final Set<BlockPos> sinks = new LinkedHashSet<>();
        private long throughput = -1; // -1 = por recalcular

        private Network(long id) {
            this.id = id;
        }

        public long id() { return id; }
        public Set<BlockPos> cables() { return Collections.unmodifiableSet(cables.keySet()); }
        public Set<BlockPos> producers() { return Collections.unmodifiableSet(producers); }
        public Set<BlockPos> consumers() { return Collections.unmodifiableSet(consumers); }
        public Set<BlockPos> storages() { return Collections.unmodifiableSet(storages); }
        public Set<BlockPos> sinks() { return Collections.unmodifiableSet(sinks); }

        /** Transferencia del cable más lento (la «capacidad de paso»); 0 si no queda ningún cable. */
        public long throughput() {
            if (throughput < 0) {
                long min = Long.MAX_VALUE;
                for (long t : cables.values()) min = Math.min(min, t);
                throughput = cables.isEmpty() ? 0 : min;
            }
            return throughput;
        }

        private Set<BlockPos> setOf(EnergyRole role) {
            return switch (role) {
                case PRODUCER -> producers;
                case CONSUMER -> consumers;
                case STORAGE -> storages;
                case SINK -> sinks;
                case CABLE -> throw new IllegalArgumentException("CABLE no es un dispositivo");
            };
        }
    }

    private record Node(EnergyRole role, long transfer) {}

    private static final int[][] FACES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    private final BiPredicate<BlockPos, BlockPos> linked;
    private final Map<BlockPos, Node> nodes = new HashMap<>();
    private final Map<BlockPos, Network> cableNet = new HashMap<>();
    private final Map<Long, Network> networks = new LinkedHashMap<>();
    private long nextId = 1;

    /** Posiciones recorridas por el último {@link #remove}; solo para las pruebas. */
    int lastRemoveVisits;

    /** Todo lo vecino se une. */
    public EnergyGraph() {
        this((a, b) -> true);
    }

    public EnergyGraph(BiPredicate<BlockPos, BlockPos> linked) {
        this.linked = linked;
    }

    /** Añade o reemplaza (quita y vuelve a poner) la pieza de {@code p}. */
    public void add(BlockPos p, EnergyRole role, long cableTransfer) {
        if (nodes.containsKey(p)) remove(p);
        nodes.put(p, new Node(role, cableTransfer));
        if (role == EnergyRole.CABLE) {
            Set<Network> adjacent = adjacentNetworks(p);
            Network target = null;
            for (Network n : adjacent) if (target == null || n.cables.size() > target.cables.size()) target = n;
            if (target == null) {
                target = new Network(nextId++);
                networks.put(target.id, target);
            }
            for (Network n : adjacent) if (n != target) merge(target, n);
            target.cables.put(p, cableTransfer);
            target.throughput = -1;
            cableNet.put(p, target);
            for (BlockPos q : neighbours(p)) {
                Node d = nodes.get(q);
                if (d != null && d.role != EnergyRole.CABLE && linked.test(p, q)) target.setOf(d.role).add(q);
            }
        } else {
            for (Network n : adjacentNetworks(p)) n.setOf(role).add(p);
        }
    }

    public void remove(BlockPos p) {
        Node node = nodes.remove(p);
        lastRemoveVisits = 0;
        if (node == null) return;
        if (node.role != EnergyRole.CABLE) {
            for (BlockPos q : neighbours(p)) {
                Network n = cableNet.get(q);
                if (n != null) n.setOf(node.role).remove(p);
            }
            return;
        }
        Network net = cableNet.remove(p);
        net.cables.remove(p);
        net.throughput = -1;
        // los dispositivos pegados a p solo siguen en la red si les queda otro cable de ella al lado
        for (BlockPos q : neighbours(p)) {
            Node d = nodes.get(q);
            if (d != null && d.role != EnergyRole.CABLE && !touches(q, net)) net.setOf(d.role).remove(q);
        }
        List<BlockPos> starts = new ArrayList<>();
        for (BlockPos q : neighbours(p)) if (net.cables.containsKey(q)) starts.add(q);
        if (starts.isEmpty()) {
            networks.remove(net.id);
            return;
        }
        if (starts.size() == 1) return; // hoja: no puede partir la red
        List<Set<BlockPos>> components = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        for (BlockPos s : starts) {
            if (seen.contains(s)) continue;
            components.add(bfs(s, seen));
        }
        lastRemoveVisits = seen.size();
        if (components.size() == 1) return;
        // la parte mayor conserva id y objeto; las demás pasan a redes nuevas
        Set<BlockPos> largest = components.get(0);
        for (Set<BlockPos> c : components) if (c.size() > largest.size()) largest = c;
        for (Set<BlockPos> comp : components) {
            if (comp == largest) continue;
            Network n = new Network(nextId++);
            networks.put(n.id, n);
            for (BlockPos c : comp) {
                net.cables.remove(c);
                n.cables.put(c, nodes.get(c).transfer);
                cableNet.put(c, n);
                for (BlockPos q : neighbours(c)) {
                    Node d = nodes.get(q);
                    if (d != null && d.role != EnergyRole.CABLE && linked.test(c, q)) n.setOf(d.role).add(q);
                }
            }
        }
        net.throughput = -1;
        for (EnergyRole r : new EnergyRole[]{EnergyRole.PRODUCER, EnergyRole.CONSUMER, EnergyRole.STORAGE, EnergyRole.SINK}) {
            net.setOf(r).removeIf(d -> !touches(d, net));
        }
    }

    /** La red del cable, o una cualquiera de las del dispositivo (usa {@link #networksOf} para todas). */
    public Optional<Network> networkOf(BlockPos p) {
        return networksOf(p).stream().findFirst();
    }

    /** Todas las redes a las que pertenece la pieza; vacío si no es de ninguna o no se conoce. */
    public Collection<Network> networksOf(BlockPos p) {
        Node n = nodes.get(p);
        if (n == null) return List.of();
        if (n.role == EnergyRole.CABLE) return List.of(cableNet.get(p));
        return adjacentNetworks(p);
    }

    /** Si la red con ese id sigue existiendo; al cambiar, la parte mayor conserva el suyo. */
    public boolean exists(long id) {
        return networks.containsKey(id);
    }

    public Collection<Network> networks() {
        return Collections.unmodifiableCollection(networks.values());
    }

    private Set<BlockPos> bfs(BlockPos start, Set<BlockPos> seen) {
        Set<BlockPos> comp = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start);
        seen.add(start);
        while (!queue.isEmpty()) {
            BlockPos c = queue.poll();
            comp.add(c);
            for (BlockPos q : neighbours(c)) {
                Node n = nodes.get(q);
                if (n != null && n.role == EnergyRole.CABLE && linked.test(c, q) && seen.add(q)) queue.add(q);
            }
        }
        return comp;
    }

    private void merge(Network into, Network from) {
        into.cables.putAll(from.cables);
        for (BlockPos c : from.cables.keySet()) cableNet.put(c, into);
        into.producers.addAll(from.producers);
        into.consumers.addAll(from.consumers);
        into.storages.addAll(from.storages);
        into.sinks.addAll(from.sinks);
        into.throughput = -1;
        networks.remove(from.id);
    }

    private Set<Network> adjacentNetworks(BlockPos p) {
        Set<Network> out = new LinkedHashSet<>();
        for (BlockPos q : neighbours(p)) {
            Network n = cableNet.get(q);
            if (n != null && linked.test(p, q)) out.add(n);
        }
        return out;
    }

    private boolean touches(BlockPos device, Network net) {
        for (BlockPos q : neighbours(device)) if (net.cables.containsKey(q) && linked.test(device, q)) return true;
        return false;
    }

    private static List<BlockPos> neighbours(BlockPos p) {
        List<BlockPos> out = new ArrayList<>(6);
        for (int[] f : FACES) out.add(new BlockPos(p.world(), p.x() + f[0], p.y() + f[1], p.z() + f[2]));
        return out;
    }
}
