package com.sack.rpgroll.cooking.contest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Quién hace mejor un plato antes de que acabe el plazo. */
public final class Contest {

    /**
     * Lo que entregó un jugador.
     *
     * @param quality la posición de su calidad
     * @param made    cuándo lo entregó, en milisegundos
     */
    public record Entry(UUID player, String name, int quality, long made) {
    }

    /** La mejor calidad y, a igualdad, quien entregó antes. */
    private static final Comparator<Entry> BEST = Comparator.comparingInt((Entry e) -> -e.quality()).thenComparingLong(Entry::made);

    private final UUID id;
    private final String dish;
    private final long starts;
    private final long ends;
    private final List<Entry> entries;
    boolean closed;

    public Contest(UUID id, String dish, long starts, long ends, boolean closed, List<Entry> entries) {
        this.id = id;
        this.dish = dish;
        this.starts = starts;
        this.ends = ends;
        this.closed = closed;
        this.entries = new ArrayList<>(entries);
        this.entries.sort(BEST);
    }

    public UUID id() {
        return id;
    }

    /** El id del plato. */
    public String dish() {
        return dish;
    }

    public long starts() {
        return starts;
    }

    public long ends() {
        return ends;
    }

    public boolean closed() {
        return closed;
    }

    /** Del primer puesto al último. */
    public List<Entry> ranking() {
        return Collections.unmodifiableList(entries);
    }

    public Optional<Entry> of(UUID player) {
        return entries.stream().filter(e -> e.player().equals(player)).findFirst();
    }

    /** Sustituye a la que tuviera. */
    void enter(Entry entry) {
        entries.removeIf(e -> e.player().equals(entry.player()));
        entries.add(entry);
        entries.sort(BEST);
    }
}
