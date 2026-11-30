package com.sack.rpgroll.utilities.energy;

import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.math.SafeMath;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
 * Dos piezas vecinas solo se unen si el dueño de cada una puede usar la otra con el modelo de acceso de los menús
 * (mismo dueño, de confianza o PUBLIC): sin eso, un cable ajeno junto a una batería privada se llevaría su energía, y
 * una batería pública colgada del cable de otro se llevaría la de sus generadores.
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

    private final EnergyGraph graph = new EnergyGraph(this::linked);
    private final Map<BlockPos, Device> devices = new HashMap<>();
    /**
     * El acceso de cada pieza cuando entró en el grafo: las aristas se calculan con él y no con el vivo, así el grafo
     * no cambia a medias si alguien lo cambia; {@link #cycle} ve la diferencia y rehace sus aristas.
     */
    private final Map<BlockPos, String> accessSeen = new HashMap<>();
    private Map<Long, Integer> rrOffsets = new HashMap<>();
    private Map<Long, Long> moved = new HashMap<>();
    private EnergyConfig config;
    private Consumer<BlockPos> changes = p -> { };
    private AccessModel accessModel = (who, owner, access) -> true;
    private LongSupplier trustVersion = () -> 0;
    private long trustSeen;

    /** Si {@code who} puede usar una pieza de {@code owner} con ese acceso. */
    @FunctionalInterface
    public interface AccessModel {
        boolean allows(UUID who, UUID owner, String access);
    }

    /** El modelo de acceso entre piezas vecinas (el plugin pone el de los menús); sin él, todo se une. */
    public void access(AccessModel model) {
        this.accessModel = model;
    }

    /**
     * Como {@link #access(AccessModel)}, cuando el modelo mira además la confianza: si {@code trustVersion} cambia (se
     * dio o se quitó), el ciclo siguiente rehace las aristas entre dueños distintos antes de repartir.
     */
    public void access(AccessModel model, LongSupplier trustVersion) {
        this.accessModel = model;
        this.trustVersion = trustVersion;
        this.trustSeen = trustVersion.getAsLong();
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
        this.changes = listener;
    }

    /** El dispositivo entró en juego (colocado, reclamado o cargado con su chunk). Sin energía, nada. */
    public void onActivate(Device d) {
        EnergySpec spec = d.type.energy();
        if (spec == null || devices.get(d.pos) == d) return;
        devices.put(d.pos, d);
        accessSeen.put(d.pos, d.access);
        graph.add(d.pos, d.type.energyRole(d), spec.maxIn());
        changes.accept(d.pos);
    }

    /** El dispositivo salió del juego (chunk descargado, rotura, {@code remove} o {@code evict}). */
    public void onDeactivate(Device d) {
        if (devices.get(d.pos) != d) return;
        graph.remove(d.pos); // antes de olvidarlo: las aristas se calculan con lo que hay aquí
        devices.remove(d.pos);
        accessSeen.remove(d.pos);
        changes.accept(d.pos);
    }

    /**
     * El rol del dispositivo cambió (la estación de carga cambió de modo) o su acceso: sale y vuelve a entrar, si estaba
     * dentro.
     */
    public void refreshRole(Device d) {
        if (devices.get(d.pos) != d) return; // pausado o fuera de juego: al activarse ya entrará con su rol
        onDeactivate(d);
        onActivate(d);
    }

    /** La red de una pieza; si un dispositivo toca varias, una cualquiera. */
    public Optional<NetworkInfo> networkAt(BlockPos p) {
        return graph.networkOf(p).map(this::info);
    }

    /** Todas las redes de una pieza (un dispositivo puede tocar varias); vacío si no es de ninguna. */
    public List<NetworkInfo> networksAt(BlockPos p) {
        return graph.networksOf(p).stream().map(this::info).toList();
    }

    /** Los {@code limit} dispositivos con más energía entre todas las redes de la pieza (sin repetir ninguno). */
    public List<NodeInfo> topNodes(BlockPos p, int limit) {
        Map<BlockPos, NodeInfo> found = new HashMap<>();
        for (EnergyGraph.Network n : graph.networksOf(p)) {
            for (Set<BlockPos> set : List.of(n.producers(), n.consumers(), n.storages())) {
                for (BlockPos at : set) {
                    Device d = devices.get(at);
                    if (d != null) {
                        found.put(at, new NodeInfo(at, d.type.id(),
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
        // Un cambio de acceso (menú, comando o API) rehace sus aristas antes de repartir: nunca se reparte con las viejas.
        Set<Device> changed = new java.util.LinkedHashSet<>();
        for (Device d : devices.values()) if (!Objects.equals(d.access, accessSeen.get(d.pos))) changed.add(d);
        // Lo mismo con la confianza: solo cuenta entre dueños distintos, así que basta con las piezas que tienen al
        // lado una de otro dueño (unidas o no: dar confianza también tiene que unirlas).
        long trustNow = trustVersion.getAsLong();
        if (trustNow != trustSeen) {
            trustSeen = trustNow;
            for (Device d : devices.values()) if (nextToAnotherOwner(d)) changed.add(d);
        }
        changed.forEach(this::refreshRole);
        Map<Device, EnergyDistributor.Node> nodes = new HashMap<>();
        Map<Long, Integer> nextRr = new HashMap<>();
        Map<Long, Long> nextMoved = new HashMap<>();
        for (EnergyGraph.Network n : graph.networks()) {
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

    private boolean nextToAnotherOwner(Device d) {
        for (BlockPos q : CableDisplays.neighbours(d.pos)) {
            Device n = devices.get(q);
            if (n != null && !n.owner.equals(d.owner)) return true;
        }
        return false;
    }

    /** El dueño de cada pieza puede usar la otra (con el acceso que tenía al entrar en el grafo). */
    private boolean linked(BlockPos p, BlockPos q) {
        Device a = devices.get(p);
        Device b = devices.get(q);
        return a != null && b != null && accessModel.allows(a.owner, b.owner, accessSeen.get(q))
                && accessModel.allows(b.owner, a.owner, accessSeen.get(p));
    }

    private List<EnergyDistributor.Node> nodes(Set<BlockPos> at, Map<Device, EnergyDistributor.Node> built,
            long elapsed) {
        List<EnergyDistributor.Node> out = new ArrayList<>(at.size());
        for (BlockPos p : at) {
            Device d = devices.get(p);
            if (d == null || d.busy) continue;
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
            for (BlockPos p : set) {
                Device d = devices.get(p);
                if (d == null) continue;
                long cap = d.type.energy().capacity();
                count++;
                stored = SafeMath.add(stored, Math.min(EnergySpec.stored(d), cap));
                capacity = SafeMath.add(capacity, cap);
            }
        }
        return new NetworkInfo(n.id(), count, stored, capacity, moved.getOrDefault(n.id(), 0L), n.throughput());
    }
}
