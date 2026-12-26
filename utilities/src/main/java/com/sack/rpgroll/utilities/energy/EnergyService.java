package com.sack.rpgroll.utilities.energy;

import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.math.SafeMath;
import com.sack.rpgroll.utilities.network.DeviceGrid;
import com.sack.rpgroll.utilities.pipe.Crossing;
import com.sack.rpgroll.utilities.pipe.Pipes;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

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
        Map<Device, EnergyDistributor.Node> nodes = new HashMap<>();
        Map<Long, Integer> nextRr = new HashMap<>();
        Map<Long, Long> nextMoved = new HashMap<>();
        for (EnergyGraph.Network n : grid.graph().networks()) {
            EnergyDistributor.Result r = EnergyDistributor.distribute(nodes(n.producers(), nodes, elapsedTicks),
                    nodes(n.consumers(), nodes, elapsedTicks), nodes(n.storages(), nodes, elapsedTicks),
                    n.throughput(), elapsedTicks, config.lossPercent(), rrOffsets.getOrDefault(n.id(), 0));
            nextRr.put(n.id(), r.nextRrOffset());
            nextMoved.put(n.id(), r.moved());
        }
        nodes.forEach((d, node) -> EnergySpec.setStored(d, node.stored));
        rrOffsets = nextRr; // así se van las redes que ya no existen
        moved = nextMoved;
    }

    private List<EnergyDistributor.Node> nodes(Set<BlockPos> at, Map<Device, EnergyDistributor.Node> built,
            long elapsed) {
        List<EnergyDistributor.Node> out = new ArrayList<>(at.size());
        for (Device d : grid.at(at)) {
            if (d.busy) continue;
            out.add(built.computeIfAbsent(d, k -> {
                EnergySpec spec = k.type.energy();
                // stored no recorta: una fila vieja puede traer más de lo que cabe
                return EnergyDistributor.Node.fresh(k, Math.min(EnergySpec.stored(k), spec.capacity()), spec, elapsed);
            }));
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

    /** Lo que pasa por la red en un tick; en una sin más cables que enlaces o puentes, lo del mayor de ellos. */
    private long pace(EnergyGraph.Network n) {
        if (n.throughput() < Long.MAX_VALUE) return n.throughput();
        return grid.at(n.cables()).stream().mapToLong(d -> d.type.energy().maxIn()).max().orElse(0);
    }
}
