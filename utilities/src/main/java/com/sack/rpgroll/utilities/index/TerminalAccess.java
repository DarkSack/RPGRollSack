package com.sack.rpgroll.utilities.index;

import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.pipe.IndexerType;
import org.bukkit.entity.Player;

import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiPredicate;

/**
 * Quién puede qué en una terminal: su dueño, todo; quien está en su lista, lo que diga ella; los demás, todo si pueden usarla. En un
 * indexador o un controlador no hay lista. Solo hilo principal.
 */
public final class TerminalAccess {
    /** SEE: abrirla y ver lo que hay. Sin él, los otros no sirven. */
    public enum Right {
        SEE, PUT, TAKE,
        /** Pedir que se fabrique algo. */
        ORDER;

        private String letter() { return name().substring(0, 1).toLowerCase(Locale.ROOT); }
    }

    /** Las que caben en la lista. */
    public static final int MAX = 45;
    private static final String KEY = "people";
    private static final String USE = "rpgutilities.machine.use";

    private final BiPredicate<Player, Device> access;
    private final BiPredicate<Player, BlockPos> mayUse;
    private final ChunkIndex index;

    /**
     * @param access quién puede usar una pieza, sin contar la lista
     * @param mayUse quién puede tocar un contenedor
     */
    public TerminalAccess(BiPredicate<Player, Device> access, BiPredicate<Player, BlockPos> mayUse, ChunkIndex index) {
        this.access = access;
        this.mayUse = mayUse;
        this.index = index;
    }

    /** Si tiene lista y se puede guardar por ella. */
    public static boolean terminal(DeviceView d) { return d.type() instanceof IndexerType t && t.stows(); }

    /** Cada persona de la lista y lo que puede, en el orden en que se añadieron; lo que no se entienda se salta. */
    public static Map<UUID, Set<Right>> people(DeviceView d) {
        Map<UUID, Set<Right>> out = new LinkedHashMap<>();
        String raw = d.data(KEY);
        if (raw == null || !terminal(d)) return out;
        for (String one : raw.split(";")) {
            int cut = one.indexOf(':');
            if (cut < 0) continue;
            try {
                Set<Right> rights = EnumSet.noneOf(Right.class);
                for (Right r : Right.values()) if (one.indexOf(r.letter(), cut) >= 0) rights.add(r);
                out.put(UUID.fromString(one.substring(0, cut)), rights);
            } catch (IllegalArgumentException e) { // tocado a mano
            }
        }
        return out;
    }

    /** Falso si ya no cabe nadie más. @param rights null la saca de la lista */
    public static boolean set(DeviceView d, UUID who, Set<Right> rights) {
        Map<UUID, Set<Right>> all = people(d);
        if (rights == null) all.remove(who);
        else if (all.size() >= MAX && !all.containsKey(who)) return false;
        else all.put(who, rights);
        StringBuilder s = new StringBuilder();
        all.forEach((id, has) -> {
            s.append(s.isEmpty() ? "" : ";").append(id).append(':');
            has.forEach(r -> s.append(r.letter()));
        });
        d.data(KEY, s.isEmpty() ? null : s.toString());
        return true;
    }

    /** Lo de la lista para esa persona; null si no está o si es suya. */
    private static Set<Right> listed(Player p, Device d) {
        return d.owner.equals(p.getUniqueId()) ? null : people(d).get(p.getUniqueId());
    }

    public boolean may(Player p, Device d, Right r) {
        Set<Right> listed = listed(p, d);
        if (listed == null) return access.test(p, d);
        return p.hasPermission(USE) && listed.contains(Right.SEE) && listed.contains(r);
    }

    /** Si puede tocar ese contenedor desde ahí: para quien está en la lista, las piezas del dueño de la terminal obedecen a la lista. */
    public boolean reaches(Player p, Device d, BlockPos at) {
        if (listed(p, d) != null && index.at(at).filter(x -> x.owner.equals(d.owner)).isPresent()) return true;
        return mayUse.test(p, at);
    }
}
