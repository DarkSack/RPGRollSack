package com.sack.rpgroll.structures.workbench;

import com.sack.rpgroll.structures.storage.WorkbenchRecord;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Piloto de las mesas: cada segundo mira el estado de las mesas cargadas y solo repinta las que cambiaron. Las
 * que dejan de estar cargadas se olvidan, así que al volver se repintan aunque el estado sea el mismo. Solo en
 * el hilo principal.
 */
public final class BenchPilots {
    private final Supplier<Collection<WorkbenchRecord>> loaded;
    private final Function<UUID, WorkbenchState> state;
    private final BiConsumer<WorkbenchRecord, WorkbenchState> show;
    private final Map<UUID, WorkbenchState> shown = new HashMap<>();

    public BenchPilots(Supplier<Collection<WorkbenchRecord>> loaded, Function<UUID, WorkbenchState> state,
                       BiConsumer<WorkbenchRecord, WorkbenchState> show) {
        this.loaded = loaded;
        this.state = state;
        this.show = show;
    }

    /** La cadena del custom_model_data que elige la variante del modelo (items/workbench/<nivel>.json). */
    public static String key(WorkbenchState s) {
        return s.name().toLowerCase(Locale.ROOT);
    }

    public void tick() {
        Set<UUID> seen = new HashSet<>();
        for (WorkbenchRecord r : loaded.get()) {
            seen.add(r.id());
            WorkbenchState s = state.apply(r.id());
            if (shown.put(r.id(), s) != s) {
                show.accept(r, s);
            }
        }
        shown.keySet().retainAll(seen);
    }
}
