package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.device.BlockPos;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** Los permisos de una máquina de zona: recuerda un rato los sitios negados para no volver a preguntar en cada pasada. */
final class Permits {
    private static final int DENIED = 200;
    /** Las negativas que se piden en una pasada, como mucho; las demás esperan a la siguiente. */
    private static final int MAX_NO = 16;

    private final WorldAccess world;
    private final Map<DeviceView, Map<BlockPos, Long>> denied = new WeakHashMap<>();

    Permits(WorldAccess world) {
        this.world = world;
    }

    /** Las preguntas de una pasada. */
    Asking start(DeviceView d) {
        Map<BlockPos, Long> no = denied.computeIfAbsent(d, k -> new HashMap<>());
        no.values().removeIf(until -> world.now() >= until);
        return new Asking(d, no);
    }

    final class Asking {
        private final DeviceView d;
        private final Map<BlockPos, Long> no;
        private final Set<BlockPos> yes = new HashSet<>();
        private int asked;
        private boolean refused;

        private Asking(DeviceView d, Map<BlockPos, Long> no) {
            this.d = d;
            this.no = no;
        }

        /** Si el dueño puede tocar lo que hay en {@code at}. */
        boolean may(BlockPos at) {
            if (yes.contains(at)) return true;
            if (!no.containsKey(at) && asked < MAX_NO) {
                if (world.loaded(at) && world.mayBreak(d.owner(), at)) {
                    yes.add(at);
                    return true;
                }
                asked++;
                no.put(at, world.now() + DENIED);
            }
            refused = true;
            return false;
        }

        /** Si se le negó algún sitio en esta pasada. */
        boolean refused() { return refused; }
    }
}
