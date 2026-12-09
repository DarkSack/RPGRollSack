package com.sack.rpgroll.dungeons.instance;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.LongSupplier;

/**
 * Corridas suspendidas que esperan a que vuelva alguien del grupo. Cada una vale {@code windowMillis} desde que se
 * añadió (al suspenderse o al arrancar el servidor). Una corrida sale de aquí una sola vez: o la reclama un miembro o
 * vence.
 */
public final class SuspendedRuns {

    private final LongSupplier clock;
    private final long windowMillis;
    private final Map<UUID, Long> addedAt = new LinkedHashMap<>();
    private final Map<UUID, SessionRecord> records = new LinkedHashMap<>();

    public SuspendedRuns(LongSupplier clock, long windowMillis) {
        this.clock = clock;
        this.windowMillis = windowMillis;
    }

    public void add(SessionRecord record) {
        records.put(record.sessionId(), record);
        addedAt.put(record.sessionId(), clock.getAsLong());
    }

    /** La corrida de este jugador, que deja de estar suspendida; vacío si no tiene o ya venció. */
    public Optional<SessionRecord> claim(UUID playerId) {

        for (SessionRecord record : records.values()) {
            if (record.members().contains(playerId) && !expired(record)) {
                remove(record);
                return Optional.of(record);
            }
        }
        return Optional.empty();
    }

    /** Las vencidas, que dejan de estar aquí. */
    public List<SessionRecord> expire() {

        List<SessionRecord> out = new ArrayList<>();
        for (Iterator<SessionRecord> it = records.values().iterator(); it.hasNext();) {
            SessionRecord record = it.next();
            if (expired(record)) {
                it.remove();
                addedAt.remove(record.sessionId());
                out.add(record);
            }
        }
        return out;
    }

    /** Quita y devuelve las que cumplan {@code which}, vencidas o no. */
    public List<SessionRecord> removeIf(java.util.function.Predicate<SessionRecord> which) {
        List<SessionRecord> out = new ArrayList<>();
        for (SessionRecord record : List.copyOf(records.values())) {
            if (which.test(record)) {
                remove(record);
                out.add(record);
            }
        }
        return out;
    }

    public boolean isEmpty() {
        return records.isEmpty();
    }

    private boolean expired(SessionRecord record) {
        return clock.getAsLong() - addedAt.get(record.sessionId()) >= windowMillis;
    }

    private void remove(SessionRecord record) {
        records.remove(record.sessionId());
        addedAt.remove(record.sessionId());
    }
}
