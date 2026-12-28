package com.sack.rpgroll.utilities.store;

import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.pipe.PipeRoutes.Priority;

import java.util.Locale;

/** Con qué prioridad recibe por tubería una pieza que guarda: baja si no se cambia, para que antes coman las máquinas. */
public final class StorePriority {
    private static final String KEY = "priority";
    private static final Priority[] ORDER = {Priority.LOW, Priority.NORMAL, Priority.HIGH};

    private StorePriority() {}

    public static Priority of(DeviceView d) {
        String s = d.data(KEY);
        for (Priority p : ORDER) if (p.name().toLowerCase(Locale.ROOT).equals(s)) return p;
        return Priority.LOW;
    }

    /** Baja, normal, alta y otra vez baja. */
    public static void cycle(DeviceView d) {
        Priority next = ORDER[(java.util.List.of(ORDER).indexOf(of(d)) + 1) % ORDER.length];
        d.data(KEY, next == Priority.LOW ? null : next.name().toLowerCase(Locale.ROOT));
    }
}
