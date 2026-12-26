package com.sack.rpgroll.utilities.network;

import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.energy.EnergyGraph;
import com.sack.rpgroll.utilities.energy.EnergyService.AccessModel;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.function.ToIntFunction;

/**
 * Los dispositivos activos que forman redes de una clase (energía, objetos) y el grafo que sale de ellos. Solo hilo principal.
 * <p>
 * Dos piezas vecinas solo se unen si el dueño de cada una puede usar la otra con el modelo de acceso de los menús
 * (mismo dueño, de confianza o PUBLIC): sin eso, un cable ajeno junto a una batería privada se llevaría su energía, y
 * una batería pública colgada del cable de otro se llevaría la de sus generadores.
 */
public final class DeviceGrid {
    /** Lo que es un dispositivo en esta red: CABLE une; los demás cuelgan. */
    public record Part(EnergyRole role, long transfer) {}

    /**
     * El acceso y la cara cerrada de cada pieza cuando entró en el grafo: las aristas se calculan con ellos y no con los
     * vivos, así el grafo no cambia a medias si alguien los cambia; {@link #recheck} ve la diferencia y rehace sus aristas.
     */
    private record Seen(String access, int closed) {}

    private final Function<Device, Optional<Part>> part;
    private final ToIntFunction<Device> closed;
    private final EnergyGraph graph = new EnergyGraph(this::linked);
    private final Map<BlockPos, Device> devices = new HashMap<>();
    /** Las demás posiciones de una máquina montada; la red puede tocarla por cualquiera. */
    private final Map<Device, Set<BlockPos>> extents = new HashMap<>();
    private final Map<BlockPos, Seen> seen = new HashMap<>();
    private Consumer<BlockPos> changes = p -> { };
    private AccessModel accessModel = (who, owner, access) -> true;
    private LongSupplier trustVersion = () -> 0;
    private long trustSeen;
    private long version;

    /** @param part vacío = no entra en esta red */
    public DeviceGrid(Function<Device, Optional<Part>> part) {
        this(part, d -> -1);
    }

    /** @param closed la cara por la que un dispositivo no se une a nada, o -1 */
    public DeviceGrid(Function<Device, Optional<Part>> part, ToIntFunction<Device> closed) {
        this.part = part;
        this.closed = closed;
    }

    /** El modelo de acceso entre piezas vecinas; sin él, todo se une. Si {@code trustVersion} cambia, cambió la confianza. */
    public void access(AccessModel model, LongSupplier trustVersion) {
        this.accessModel = model;
        this.trustVersion = trustVersion;
        this.trustSeen = trustVersion.getAsLong();
    }

    /** Recibe la posición de cada pieza que entra o sale. Uno solo: el último que se registra. */
    public void onChange(Consumer<BlockPos> listener) {
        this.changes = listener;
    }

    /**
     * Dónde está además de en su posición; vacío, solo ahí. Vale también con el dispositivo fuera del grafo (en pausa):
     * lo recuerda hasta que se cambie. Si está dentro, sale y vuelve a entrar.
     */
    public void extent(Device d, Set<BlockPos> pieces) {
        boolean in = devices.get(d.pos) == d;
        if (in) deactivate(d);
        if (pieces.isEmpty()) extents.remove(d); else extents.put(d, Set.copyOf(pieces));
        if (in) activate(d);
    }

    /** Todas sus posiciones, la suya primero. */
    public List<BlockPos> positions(Device d) {
        List<BlockPos> out = new ArrayList<>();
        out.add(d.pos);
        out.addAll(extents.getOrDefault(d, Set.of()));
        return out;
    }

    /** Entró en juego (colocado, reclamado o cargado con su chunk). Si no es de esta red o está incompleto, nada. */
    public void activate(Device d) {
        Part is = part.apply(d).orElse(null);
        if (is == null || !d.usable() || devices.get(d.pos) == d) return;
        List<BlockPos> at = positions(d);
        Seen now = new Seen(d.access, closed.applyAsInt(d));
        for (BlockPos p : at) {
            devices.put(p, d);
            seen.put(p, now);
            graph.add(p, is.role(), is.transfer());
        }
        version++;
        at.forEach(changes);
    }

    /** Salió del juego (chunk descargado, rotura, {@code remove} o {@code evict}). */
    public void deactivate(Device d) {
        if (devices.get(d.pos) != d) return;
        List<BlockPos> at = positions(d);
        for (BlockPos p : at) {
            graph.remove(p); // antes de olvidarlo: las aristas se calculan con lo que hay aquí
            devices.remove(p);
            seen.remove(p);
        }
        version++;
        at.forEach(changes);
    }

    /** Cambió su papel o su acceso: sale y vuelve a entrar, si estaba dentro. */
    public void refresh(Device d) {
        if (devices.get(d.pos) != d) return; // pausado o fuera de juego: al activarse ya entrará con lo suyo
        deactivate(d);
        activate(d);
    }

    /** Rehace las aristas de lo que cambió de acceso, de cara cerrada o de confianza: nunca se reparte con las viejas. */
    public void recheck() {
        Set<Device> changed = new LinkedHashSet<>();
        for (Device d : devices.values()) {
            Seen was = seen.get(d.pos);
            if (!Objects.equals(d.access, was.access()) || closed.applyAsInt(d) != was.closed()) changed.add(d);
        }
        // La confianza solo cuenta entre dueños distintos: basta con las piezas que tienen al lado una de otro dueño
        // (unidas o no: dar confianza también tiene que unirlas).
        long trustNow = trustVersion.getAsLong();
        if (trustNow != trustSeen) {
            trustSeen = trustNow;
            for (Device d : devices.values()) if (nextToAnotherOwner(d)) changed.add(d);
        }
        changed.forEach(this::refresh);
    }

    public EnergyGraph graph() { return graph; }

    /** El dispositivo de esa posición; de uno de varios bloques, por cualquiera de ellas. Null si no está en la red. */
    public Device at(BlockPos p) { return devices.get(p); }

    /** Los de esas posiciones, una vez cada uno: uno grande puede tocar la red por varias. */
    public Set<Device> at(Collection<BlockPos> positions) {
        Set<Device> out = new LinkedHashSet<>();
        for (BlockPos p : positions) {
            Device d = devices.get(p);
            if (d != null) out.add(d);
        }
        return out;
    }

    /** Sube con cada pieza que entra o sale. */
    public long version() { return version; }

    private boolean nextToAnotherOwner(Device d) {
        for (BlockPos p : positions(d)) {
            for (BlockPos q : p.neighbours()) {
                Device n = devices.get(q);
                if (n != null && !n.owner.equals(d.owner)) return true;
            }
        }
        return false;
    }

    /** Si dos piezas vecinas se unen. */
    public boolean linked(BlockPos p, BlockPos q) {
        Device a = devices.get(p);
        Device b = devices.get(q);
        return a != null && b != null && open(p, q) && open(q, p) && accessModel.allows(a.owner, b.owner, seen.get(q).access())
                && accessModel.allows(b.owner, a.owner, seen.get(p).access());
    }

    private boolean open(BlockPos p, BlockPos to) {
        int face = seen.get(p).closed();
        return face < 0 || !p.neighbours().get(face).equals(to);
    }
}
