package com.sack.rpgroll.utilities.energy;

import com.sack.rpgroll.utilities.store.TrashType;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.math.SafeMath;
import com.sack.rpgroll.utilities.network.DeviceGrid;
import com.sack.rpgroll.utilities.machine.Faces;
import com.sack.rpgroll.utilities.pipe.BridgeType;
import com.sack.rpgroll.utilities.pipe.Carry;
import com.sack.rpgroll.utilities.pipe.Crossing;
import com.sack.rpgroll.utilities.pipe.LinkType;
import com.sack.rpgroll.utilities.pipe.Pipes;
import com.sack.rpgroll.utilities.world.Front;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.function.Predicate;

/**
 * Las redes de energía en juego: lleva el grafo con los dispositivos activos (los avisos de {@code DeviceService}) y,
 * en cada ciclo de la tarea de sistema, reparte y escribe la energía en {@code data["energy"]}. Solo hilo principal.
 * <p>
 * La transferencia de un cable es {@code energy().maxIn()} de su tipo.
 * <p>
 * Quién se une con quién lo decide {@link DeviceGrid}.
 */
public final class EnergyService {

    /**
     * Resumen de una red. {@code nodes} cuenta los dispositivos (sin los cables); almacenado y capacidad son sus
     * sumas, saturadas.
     */
    public record NetworkInfo(long id, int nodes, long stored, long capacity, long movedLastCycle, long throughput) {
    }

    /** Un dispositivo de una red, para inspeccionarla. */
    public record NodeInfo(BlockPos pos, String type, long stored) {
    }

    private final DeviceGrid grid = new DeviceGrid(d -> Optional.ofNullable(d.type.energy())
            .map(e -> d.type instanceof Crossing ? CROSSING : new DeviceGrid.Part(d.type.energyRole(d), e.maxIn())), Pipes::closed);
    /** Une como un cable, pero no frena la línea: lo suyo lo limita su reserva. */
    private static final DeviceGrid.Part CROSSING = new DeviceGrid.Part(EnergyRole.CABLE, Long.MAX_VALUE);
    private Map<Long, Integer> rrOffsets = new HashMap<>();
    private Map<Long, Long> moved = new HashMap<>();
    private EnergyConfig config;
    private Function<Device, List<Device>> receivers = d -> List.of();
    private Predicate<Device> lets = d -> true;
    private Moved crossed = (from, to, n) -> { };
    private Consumer<Device> changed = d -> { };
    private Map<Device, Integer> turns = new HashMap<>();
    private List<Edge> known = List.of();
    private Set<Device> looping = Set.of();

    /** Energía que cruzó: {@code to} es el receptor, o null en un puente. */
    @FunctionalInterface
    public interface Moved {
        void moved(Device from, Device to, long amount);
    }

    /**
     * Por dónde cruza la energía de una red a otra.
     *
     * @param receivers a quién envía ahora cada extremo
     * @param lets      si ese puente o enlace deja pasar energía ahora
     */
    public void crossings(Function<Device, List<Device>> receivers, Predicate<Device> lets, Moved moved) {
        this.receivers = receivers;
        this.lets = lets;
        this.crossed = moved;
    }

    /** Recibe cada dispositivo al que un ciclo le cambió la energía: se guardan juntos, o una caída entre dos guardados la duplicaría. */
    public void onMoved(Consumer<Device> changed) {
        this.changed = changed;
    }

    /** Si {@code who} puede usar una pieza de {@code owner} con ese acceso. */
    @FunctionalInterface
    public interface AccessModel {
        boolean allows(UUID who, UUID owner, String access);
    }

    /** El modelo de acceso entre piezas vecinas (el plugin pone el de los menús); sin él, todo se une. */
    public void access(AccessModel model) {
        access(model, () -> 0);
    }

    /**
     * Como {@link #access(AccessModel)}, cuando el modelo mira además la confianza: si {@code trustVersion} cambia (se
     * dio o se quitó), el ciclo siguiente rehace las aristas entre dueños distintos antes de repartir.
     */
    public void access(AccessModel model, LongSupplier trustVersion) {
        grid.access(model, trustVersion);
    }

    public EnergyService(EnergyConfig config) {
        this.config = config;
    }

    /** Un {@code energy.yml} recargado; vale desde el ciclo siguiente. */
    public void reconfigure(EnergyConfig config) {
        this.config = config;
    }

    /**
     * Se llama con la posición de cada pieza con energía que entra o sale del grafo (para refrescar los brazos de los
     * cables de ahí y de sus vecinas). Uno solo: el último que se registra.
     */
    public void onChange(Consumer<BlockPos> listener) {
        grid.onChange(listener);
    }

    /** Ver {@link DeviceGrid#extent}. */
    public void extent(Device d, Set<BlockPos> pieces) {
        grid.extent(d, pieces);
    }

    /** El dispositivo entró en juego (colocado, reclamado o cargado con su chunk). Sin energía o incompleto, nada. */
    public void onActivate(Device d) {
        grid.activate(d);
    }

    /** El dispositivo salió del juego (chunk descargado, rotura, {@code remove} o {@code evict}). */
    public void onDeactivate(Device d) {
        grid.deactivate(d);
    }

    /**
     * El rol del dispositivo cambió (la estación de carga cambió de modo) o su acceso: sale y vuelve a entrar, si estaba
     * dentro.
     */
    public void refreshRole(Device d) {
        grid.refresh(d);
    }

    /** La red de una pieza; si un dispositivo toca varias, una cualquiera. */
    public Optional<NetworkInfo> networkAt(BlockPos p) {
        return grid.graph().networkOf(p).map(this::info);
    }

    /** Todas las redes de una pieza (un dispositivo puede tocar varias); vacío si no es de ninguna. */
    public List<NetworkInfo> networksAt(BlockPos p) {
        return grid.graph().networksOf(p).stream().map(this::info).toList();
    }

    /** Los {@code limit} dispositivos con más energía entre todas las redes de la pieza (sin repetir ninguno). */
    public List<NodeInfo> topNodes(BlockPos p, int limit) {
        Map<BlockPos, NodeInfo> found = new HashMap<>();
        for (EnergyGraph.Network n : grid.graph().networksOf(p)) {
            for (Set<BlockPos> set : List.of(n.producers(), n.consumers(), n.storages())) {
                for (BlockPos at : set) {
                    Device d = grid.at(at);
                    if (d != null) {
                        found.put(d.pos, new NodeInfo(d.pos, d.type.id(),
                                Math.min(EnergySpec.stored(d), d.type.energy().capacity())));
                    }
                }
            }
        }
        return found.values().stream().sorted((a, b) -> Long.compare(b.stored(), a.stored())).limit(limit).toList();
    }

    /**
     * Un ciclo de reparto. Cada dispositivo tiene un solo nodo, compartido entre todas sus redes, así que su tope de
     * entrada y salida vale para la suma de ellas. Los ocupados (rotura en curso: su fila ya se tomó) no participan.
     */
    public void cycle(long elapsedTicks) {
        grid.recheck();
        List<Edge> edges = edges();
        if (!edges.equals(known)) { // redes, enlaces o botones: lo demás no cambia los caminos
            looping = circles(edges);
            known = edges;
        }
        Map<Device, EnergyDistributor.Node> nodes = new HashMap<>();
        Map<Long, List<EnergyDistributor.Node>> giving = new HashMap<>();
        for (Device d : grid.crossings()) {
            if (d.busy || d.type instanceof LinkType t && t.sends(d)) continue;
            for (long n : ids(d.pos)) giving.computeIfAbsent(n, k -> new ArrayList<>()).add(node(d, nodes, elapsedTicks));
        }
        List<Edge> open = edges.stream().filter(e -> !e.from().busy && !looping.contains(e.from()) && lets.test(e.from())).toList();
        Map<Long, List<EnergyDistributor.Node>> late = new HashMap<>();
        for (Edge e : open) {
            if (e.attached() != null) continue;
            for (long n : e.sources()) late.computeIfAbsent(n, k -> new ArrayList<>()).add(node(e.from(), nodes, elapsedTicks));
        }
        Map<Long, Integer> nextRr = new HashMap<>();
        Map<Long, Long> nextMoved = new HashMap<>();
        for (EnergyGraph.Network n : grid.graph().networks()) {
            List<EnergyDistributor.Node> producers = nodes(n.producers(), nodes, elapsedTicks);
            producers.addAll(giving.getOrDefault(n.id(), List.of()));
            EnergyDistributor.Result r = EnergyDistributor.distribute(producers,
                    nodes(n.consumers(), nodes, elapsedTicks), late.getOrDefault(n.id(), List.of()), nodes(n.storages(), nodes, elapsedTicks),
                    n.throughput(), elapsedTicks, config.lossPercent(), rrOffsets.getOrDefault(n.id(), 0));
            nextRr.put(n.id(), r.nextRrOffset());
            nextMoved.put(n.id(), r.moved());
        }
        burn(nodes, nextMoved, elapsedTicks);
        List<Runnable> told = new ArrayList<>();
        Map<Device, Integer> nextTurns = new HashMap<>();
        for (Edge e : open) {
            EnergyDistributor.Node from = node(e.from(), nodes, elapsedTicks);
            if (e.from().type instanceof BridgeType) {
                if (e.attached() != null && !e.attached().busy) {
                    EnergyDistributor.distribute(List.of(node(e.attached(), nodes, elapsedTicks)), List.of(), List.of(from), List.of(),
                            Long.MAX_VALUE, elapsedTicks, config.lossPercent(), 0);
                }
                long in = SafeMath.sub(SafeMath.mul(from.spec.maxIn(), elapsedTicks), from.inBudget);
                if (in > 0) told.add(() -> crossed.moved(e.from(), null, in));
                continue;
            }
            // de una reserva a las otras, a partes iguales y sin pérdida: ya se cobró al entrar
            List<Device> to = e.to().stream().filter(d -> !d.busy).toList();
            List<EnergyDistributor.Node> ends = to.stream().map(d -> node(d, nodes, elapsedTicks)).toList();
            long[] had = ends.stream().mapToLong(x -> x.stored).toArray();
            nextTurns.put(e.from(), EnergyDistributor.distribute(List.of(from), ends, List.of(), List.of(), Long.MAX_VALUE, elapsedTicks, 0,
                    turns.getOrDefault(e.from(), 0)).nextRrOffset());
            for (int i = 0; i < had.length; i++) {
                Device d = to.get(i);
                long in = ends.get(i).stored - had[i];
                if (in > 0) told.add(() -> crossed.moved(e.from(), d, in));
            }
        }
        nodes.forEach((d, node) -> {
            if (d.type instanceof TrashType t) {
                t.burned(d, node.stored);
                return;
            }
            if (EnergySpec.stored(d) != node.stored) changed.accept(d);
            EnergySpec.setStored(d, node.stored);
        });
        told.forEach(Runnable::run);
        rrOffsets = nextRr; // así se van las redes que ya no existen
        turns = nextTurns;
        moved = nextMoved;
    }

    /** Con todo repartido, lo que les quede a los productores de una red sin sitio en sus baterías va a sus papeleras encendidas. */
    private void burn(Map<Device, EnergyDistributor.Node> nodes, Map<Long, Long> moved, long elapsed) {
        for (EnergyGraph.Network n : grid.graph().networks()) {
            if (n.sinks().isEmpty()) continue;
            List<EnergyDistributor.Node> sinks = new ArrayList<>();
            for (Device d : grid.at(n.sinks())) if (!d.busy && TrashType.burns(d)) sinks.add(node(d, nodes, elapsed));
            if (sinks.isEmpty() || nodes(n.storages(), nodes, elapsed).stream().anyMatch(s -> s.stored < s.spec.capacity())) continue;
            long left = SafeMath.sub(SafeMath.mul(n.throughput(), elapsed), moved.getOrDefault(n.id(), 0L)) / elapsed;
            EnergyDistributor.Result r = EnergyDistributor.distribute(nodes(n.producers(), nodes, elapsed), sinks, List.of(), List.of(),
                    left, elapsed, config.lossPercent(), 0);
            moved.merge(n.id(), r.moved(), Long::sum);
        }
    }

    private static EnergyDistributor.Node node(Device d, Map<Device, EnergyDistributor.Node> built, long elapsed) {
        return built.computeIfAbsent(d, k -> {
            EnergySpec spec = k.type.energy();
            // stored no recorta: una fila vieja puede traer más de lo que cabe
            return EnergyDistributor.Node.fresh(k, Math.min(EnergySpec.stored(k), spec.capacity()), spec, elapsed);
        });
    }

    private List<EnergyDistributor.Node> nodes(Set<BlockPos> at, Map<Device, EnergyDistributor.Node> built,
            long elapsed) {
        List<EnergyDistributor.Node> out = new ArrayList<>(at.size());
        for (Device d : grid.at(at)) {
            if (d.busy) continue;
            out.add(node(d, built, elapsed));
        }
        return out;
    }

    private NetworkInfo info(EnergyGraph.Network n) {
        int count = 0;
        long stored = 0;
        long capacity = 0;
        for (Set<BlockPos> set : List.of(n.producers(), n.consumers(), n.storages())) {
            for (Device d : grid.at(set)) {
                long cap = d.type.energy().capacity();
                count++;
                stored = SafeMath.add(stored, Math.min(EnergySpec.stored(d), cap));
                capacity = SafeMath.add(capacity, cap);
            }
        }
        return new NetworkInfo(n.id(), count, stored, capacity, moved.getOrDefault(n.id(), 0L), pace(n));
    }

    /** Un puente o un extremo que envía: de qué redes (o máquina pegada detrás) toma y a qué redes va. */
    private record Edge(Device from, List<Device> to, Device attached, Set<Long> sources, Set<Long> targets) {}

    /** Los puentes y enlaces con su botón de energía puesto; los apagados por la señal cuentan. */
    private List<Edge> edges() {
        List<Edge> all = new ArrayList<>();
        for (Device d : grid.crossings()) {
            if (!Crossing.carries(d, Carry.ENERGY)) continue;
            if (d.type instanceof LinkType t && t.sends(d)) {
                List<Device> to = receivers.apply(d).stream().filter(x -> grid.at(x.pos) == x).toList();
                Set<Long> targets = new HashSet<>();
                for (Device x : to) targets.addAll(ids(x.pos));
                all.add(new Edge(d, to, null, ids(d.pos), targets));
            } else if (d.type instanceof BridgeType) {
                BlockPos back = d.pos.neighbour(Faces.opposite(Front.face(d)));
                if (!grid.behind(d.pos, back)) continue;
                Device t = grid.at(back);
                EnergyRole role = t.type.energyRole(t);
                if (role == EnergyRole.CONSUMER || role == EnergyRole.SINK) continue;
                // un generador no se carga: lo que sale de él no puede volver
                all.add(new Edge(d, List.of(), role == EnergyRole.CABLE ? null : t,
                        role == EnergyRole.PRODUCER ? Set.of() : ids(back), ids(d.pos)));
            }
        }
        return all;
    }

    private Set<Long> ids(BlockPos p) {
        Set<Long> out = new HashSet<>();
        for (EnergyGraph.Network n : grid.graph().networksOf(p)) out.add(n.id());
        return out;
    }

    /** Los que tienen un camino desde donde dejan la energía hasta donde la toman. */
    private static Set<Device> circles(List<Edge> edges) {
        Set<Device> out = new HashSet<>();
        for (Edge e : edges) {
            Set<Long> seen = new HashSet<>(e.targets());
            List<Long> queue = new ArrayList<>(seen);
            for (int i = 0; i < queue.size(); i++) {
                for (Edge next : edges) {
                    if (next.sources().contains(queue.get(i))) for (long t : next.targets()) if (seen.add(t)) queue.add(t);
                }
            }
            if (!Collections.disjoint(seen, e.sources())) out.add(e.from());
        }
        return out;
    }

    /** Si la energía de ese puente o enlace podría volver a donde salió: entonces no pasa. */
    public boolean loops(Device from) {
        return looping.contains(from);
    }

    /** Lo que pasa por la red en un tick; en una sin más cables que enlaces o puentes, lo del mayor de ellos. */
    private long pace(EnergyGraph.Network n) {
        if (n.throughput() < Long.MAX_VALUE) return n.throughput();
        return grid.at(n.cables()).stream().mapToLong(d -> d.type.energy().maxIn()).max().orElse(0);
    }
}
