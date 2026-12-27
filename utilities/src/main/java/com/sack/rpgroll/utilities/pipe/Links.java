package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.pipe.Crossings.Why;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/** A qué receptores envía cada extremo: su dato {@code links}, identificadores separados por comas. Solo hilo principal. */
public final class Links {
    public static final int MAX = 8;
    private static final String KEY = "links";

    /** @param range bloques que alcanza el inalámbrico, -1 = sin límite; worlds, los que une el dimensional */
    public record Rules(long range, Set<String> worlds) {}

    private final ChunkIndex index;
    private final Supplier<Rules> rules;
    private final BiPredicate<Device, Device> mutual;

    public Links(ChunkIndex index, Supplier<Rules> rules, BiPredicate<Device, Device> mutual) {
        this.index = index;
        this.rules = rules;
        this.mutual = mutual;
    }

    /** Sin repetidos ni entradas rotas. */
    public static List<UUID> of(DeviceView d) {
        List<UUID> out = new ArrayList<>();
        String raw = d.data(KEY);
        if (raw == null) return out;
        for (String s : raw.split(",")) {
            try {
                UUID id = UUID.fromString(s);
                if (!out.contains(id)) out.add(id);
            } catch (IllegalArgumentException broken) {
                // no es un receptor: se olvida al guardar el siguiente cambio
            }
        }
        return out;
    }

    /** Enlaza o suelta; falso si ya hay {@link #MAX}. */
    public static boolean toggle(DeviceView d, UUID receiver) {
        List<UUID> all = of(d);
        if (!all.remove(receiver)) {
            if (all.size() >= MAX) return false;
            all.add(receiver);
        }
        d.data(KEY, all.isEmpty() ? null : all.stream().map(UUID::toString).collect(Collectors.joining(",")));
        return true;
    }

    /** El receptor cargado y en juego, o null. */
    Device loaded(UUID receiver) {
        Device r = index.byId(receiver).orElse(null);
        return r == null || r.state == DeviceState.PENDING || r.state == DeviceState.PAUSED || r.state == DeviceState.ERROR ? null : r;
    }

    /** WORKING, UNLOADED, NOT_RECEIVING, NO_PERMISSION, WORLD o FAR. */
    public Why why(Device from, UUID receiver) {
        Device r = loaded(receiver);
        return r == null ? Why.UNLOADED : why(from, r);
    }

    Why why(Device from, Device to) {
        LinkType mine = (LinkType) from.type;
        if (!(to.type instanceof LinkType t) || !t.receives(to) || t.dimensional() != mine.dimensional()) return Why.NOT_RECEIVING;
        return mutual.test(from, to) ? why(from, to.pos) : Why.NO_PERMISSION;
    }

    /** El motivo sin tenerlo cargado: WORKING, WORLD o FAR. */
    public Why why(Device from, BlockPos to) {
        Rules r = rules.get();
        if (((LinkType) from.type).dimensional()) {
            return r.worlds().contains(from.pos.world()) && r.worlds().contains(to.world()) ? Why.WORKING : Why.WORLD;
        }
        if (!from.pos.world().equals(to.world())) return Why.WORLD;
        long x = from.pos.x() - to.x();
        long y = from.pos.y() - to.y();
        long z = from.pos.z() - to.z();
        return r.range() < 0 || x * x + y * y + z * z <= r.range() * r.range() ? Why.WORKING : Why.FAR;
    }

    /** Los que ahora valen. */
    public List<Device> receivers(Device from) {
        List<Device> out = new ArrayList<>();
        for (UUID id : of(from)) {
            Device r = loaded(id);
            if (r != null && why(from, r) == Why.WORKING) out.add(r);
        }
        return out;
    }
}
