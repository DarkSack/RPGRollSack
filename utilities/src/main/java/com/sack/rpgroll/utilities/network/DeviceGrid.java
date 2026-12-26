package com.sack.rpgroll.utilities.network;

import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.energy.EnergyGraph;
import com.sack.rpgroll.utilities.energy.EnergyService.AccessModel;
import com.sack.rpgroll.utilities.pipe.Crossing;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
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
import java.util.function.Predicate;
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
     * El acceso y las caras cerradas de cada pieza cuando entró en el grafo: las aristas se calculan con ellos y no con los
     * vivos, así el grafo no cambia a medias si alguien los cambia; {@link #recheck} ve la diferencia y rehace sus aristas.
     */
    private record Seen(Device device, String access, int closed, boolean cable) {}

    private final Function<Device, Optional<Part>> part;
    private final ToIntFunction<Device> closed;
    private final Predicate<Device> isApart;
    private final Set<BlockPos> apart = new LinkedHashSet<>();
    private final Set<Device> crossings = new LinkedHashSet<>();
    private final EnergyGraph graph = new EnergyGraph(this::linked);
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
        this(part, d -> 0);
    }

    /** @param closed las caras por las que un dispositivo no se une a nada, un bit por cada una */
    public DeviceGrid(Function<Device, Optional<Part>> part, ToIntFunction<Device> closed) {
        this(part, closed, d -> false);
    }

    /** @param apart las que unen lo que cuelga de ellas sin fundirse con las otras que unen: cada una es su propia red */
    public DeviceGrid(Function<Device, Optional<Part>> part, ToIntFunction<Device> closed, Predicate<Device> apart) {
        this.part = part;
        this.closed = closed;
        this.isApart = apart;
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
        boolean in = at(d.pos) == d;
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
        if (is == null || !d.usable() || at(d.pos) == d) return;
        List<BlockPos> at = positions(d);
        if (d.type instanceof Crossing) crossings.add(d);
        Seen now = new Seen(d, d.access, closed.applyAsInt(d), is.role() == EnergyRole.CABLE);
        for (BlockPos p : at) {
            if (now.cable() && isApart.test(d)) apart.add(p);
            seen.put(p, now);
            graph.add(p, is.role(), is.transfer());
        }
        version++;
        at.forEach(changes);
    }

    /** Salió del juego (chunk descargado, rotura, {@code remove} o {@code evict}). */
    public void deactivate(Device d) {
        if (at(d.pos) != d) return;
        crossings.remove(d);
        List<BlockPos> at = positions(d);
        for (BlockPos p : at) {
            graph.remove(p); // antes de olvidarlo: las aristas se calculan con lo que hay aquí
            seen.remove(p);
            apart.remove(p);
        }
        version++;
        at.forEach(changes);
    }

    /** Cambió su papel o su acceso: sale y vuelve a entrar, si estaba dentro. */
    public void refresh(Device d) {
        if (at(d.pos) != d) return; // pausado o fuera de juego: al activarse ya entrará con lo suyo
        deactivate(d);
        activate(d);
    }

    /** Rehace las aristas de lo que cambió de acceso, de caras cerradas o de confianza: nunca se reparte con las viejas. */
    public void recheck() {
        Set<Device> changed = new LinkedHashSet<>();
        for (Seen was : seen.values()) {
            Device d = was.device();
            if (!Objects.equals(d.access, was.access()) || closed.applyAsInt(d) != was.closed()) changed.add(d);
        }
        // La confianza solo cuenta entre dueños distintos: basta con las piezas que tienen al lado una de otro dueño
        // (unidas o no: dar confianza también tiene que unirlas).
        long trustNow = trustVersion.getAsLong();
        if (trustNow != trustSeen) {
            trustSeen = trustNow;
            for (Seen s : seen.values()) if (nextToAnotherOwner(s.device())) changed.add(s.device());
        }
        changed.forEach(this::refresh);
    }

    public EnergyGraph graph() { return graph; }

    /** El dispositivo de esa posición; de uno de varios bloques, por cualquiera de ellas. Null si no está en la red. */
    public Device at(BlockPos p) {
        Seen s = seen.get(p);
        return s == null ? null : s.device();
    }

    /** Los de esas posiciones, una vez cada uno: uno grande puede tocar la red por varias. */
    public Set<Device> at(Collection<BlockPos> positions) {
        Set<Device> out = new LinkedHashSet<>();
        for (BlockPos p : positions) {
            Device d = at(p);
            if (d != null) out.add(d);
        }
        return out;
    }

    /** Sube con cada pieza que entra o sale. */
    public long version() { return version; }

    private boolean nextToAnotherOwner(Device d) {
        for (BlockPos p : positions(d)) {
            for (BlockPos q : p.neighbours()) {
                Device n = at(q);
                if (n != null && !n.owner.equals(d.owner)) return true;
            }
        }
        return false;
    }

    /** Si dos piezas vecinas se unen. */
    public boolean linked(BlockPos p, BlockPos q) {
        return joins(p, q) && !divides(p, q);
    }

    /** Si dos vecinas se unirían de no ser una de las que van aparte: por ahí se cruza de una red a otra. */
    public boolean borders(BlockPos p, BlockPos q) {
        return divides(p, q) && joins(p, q);
    }

    /** Dónde están las que van aparte. */
    public Set<BlockPos> apart() { return Collections.unmodifiableSet(apart); }

    /** Los puentes y los extremos de enlaces que están dentro. */
    public Set<Device> crossings() { return Collections.unmodifiableSet(crossings); }

    /** Si lo que hay en {@code q}, detrás de un puente, puede pasar por él: el puente está cerrado por ahí y no se unen. */
    public boolean behind(BlockPos bridge, BlockPos q) {
        return at(bridge) != null && at(q) != null && open(q, bridge) && mutual(bridge, q);
    }

    private boolean divides(BlockPos p, BlockPos q) {
        if (!apart.contains(p) && !apart.contains(q)) return false;
        Seen a = seen.get(p);
        Seen b = seen.get(q);
        return a != null && b != null && a.cable() && b.cable();
    }

    private boolean joins(BlockPos p, BlockPos q) {
        return at(p) != null && at(q) != null && open(p, q) && open(q, p) && mutual(p, q);
    }

    private boolean mutual(BlockPos p, BlockPos q) {
        Device a = at(p);
        Device b = at(q);
        return accessModel.allows(a.owner, b.owner, seen.get(q).access()) && accessModel.allows(b.owner, a.owner, seen.get(p).access());
    }

    private boolean open(BlockPos p, BlockPos to) {
        int closed = seen.get(p).closed();
        for (int f = 0; f < 6; f++) if ((closed & 1 << f) != 0 && p.neighbour(f).equals(to)) return false;
        return true;
    }
}
