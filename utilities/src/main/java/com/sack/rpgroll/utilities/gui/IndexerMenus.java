package com.sack.rpgroll.utilities.gui;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Los menús de indexador abiertos, que leen por turnos: con ninguno abierto no se lee nada. */
public final class IndexerMenus {
    private final Set<IndexerMenu> open = new LinkedHashSet<>();

    void opened(IndexerMenu m) {
        if (open.add(m)) m.watching(true);
    }

    /** @param nanos lo que pueden gastar entre todos en este tick */
    public void tick(long now, long nanos) {
        if (open.isEmpty()) return;
        long each = nanos / open.size();
        for (IndexerMenu m : List.copyOf(open)) {
            if (!m.tick(now, each)) {
                open.remove(m);
                m.watching(false);
            }
        }
    }
}
