package com.sack.rpgroll.utilities.gui;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Los menús de indexador abiertos, que leen por turnos: con ninguno abierto no se lee nada. */
public final class IndexerMenus {
    /** Uno que lee su red mientras lo miran. */
    interface Live {
        /** Falso si ya no está delante del jugador. */
        boolean tick(long now, long nanos);

        void watching(boolean in);
    }

    private final Set<Live> open = new LinkedHashSet<>();
    private long now;

    void opened(Live m) {
        if (open.add(m)) m.watching(true);
    }

    /** @param elapsed ticks desde la última vez; nanos, lo que pueden gastar entre todos en esta */
    public void tick(long elapsed, long nanos) {
        now += elapsed;
        if (open.isEmpty()) return;
        long each = nanos / open.size();
        for (Live m : List.copyOf(open)) {
            if (!m.tick(now, each)) {
                open.remove(m);
                m.watching(false);
            }
        }
    }
}
