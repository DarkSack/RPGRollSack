package com.sack.rpgroll.vehicles.store;

import com.sack.rpgroll.utilities.device.ChunkKey;
import com.sack.rpgroll.vehicles.store.ChunkDug.Entry;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.LongSupplier;

/**
 * Cuadra lo picado después de una caída. El mundo lo guarda Paper y la bodega, nuestra base, cada uno a su ritmo; cada
 * rotura lleva un número y se apunta en los dos lados. Al cargar un chunk:
 * <ul>
 * <li>lo que la base sabe y el chunk no: el mundo recuperó el bloque, pero su mineral sigue en la bodega → se vacía;</li>
 * <li>lo que el chunk sabe y la base no: el bloque falta, pero su mineral se perdió → vuelve a la bodega.</li>
 * </ul>
 * Los números crecen con el reloj (microsegundos), así que nunca se repiten entre arranques. Solo hilo principal.
 */
public final class DugLog {
    /** Una fila de {@code mv_dug}; {@code material} vacío es un mineral devuelto. */
    public record Row(long seq, String world, int x, int y, int z, String material) {
        ChunkKey chunk() { return new ChunkKey(world, x >> 4, z >> 4); }
    }

    /** Lo que ninguna transacción llegó a guardar: {@code (from, to]}. */
    public record Lost(long from, long to) {
        boolean has(long seq) { return seq > from && seq <= to; }
    }

    /** @param clear bloques que vaciar si siguen siendo de ese material; @param credit minerales que devolver */
    public record Fix(List<Row> clear, List<Entry> credit) {}

    private final LongSupplier millis;
    private final long start;
    private final List<Lost> lost;
    /** Lo de antes de este arranque, hasta que su chunk se carga. */
    private final Map<ChunkKey, List<Row>> before = new HashMap<>();
    /** Los chunks cargados en los que se ha picado. */
    private final Map<ChunkKey, ChunkDug> live = new HashMap<>();
    private List<Row> unsaved = new ArrayList<>();
    private long last;
    private long confirmed;

    /** @param start el primer número libre de este arranque */
    public DugLog(long start, List<Row> rows, List<Lost> lost, LongSupplier millis) {
        this.start = start;
        this.last = start;
        this.confirmed = start;
        this.lost = List.copyOf(lost);
        this.millis = millis;
        rows.forEach(r -> before.computeIfAbsent(r.chunk(), k -> new ArrayList<>()).add(r));
    }

    public long start() { return start; }
    public long last() { return last; }

    /** Se picó un bloque: lo que hay que escribir ya en los datos de su chunk. */
    public ChunkDug dug(UUID vehicle, String world, int x, int y, int z, String material, List<byte[]> items) {
        last = Math.max(last + 1, millis.getAsLong() * 1000);
        Row row = new Row(last, world, x, y, z, material);
        unsaved.add(row);
        List<Entry> open = new ArrayList<>(live.getOrDefault(row.chunk(), ChunkDug.NONE).open());
        open.removeIf(e -> e.seq() <= confirmed);
        open.add(new Entry(last, vehicle, x, y, z, List.copyOf(items)));
        ChunkDug now = new ChunkDug(last, List.copyOf(open));
        live.put(row.chunk(), now);
        return now;
    }

    /** El chunk se cargó con esos datos: qué corregir. Después hay que escribir en él {@link #current}. */
    public Fix load(ChunkKey k, ChunkDug world) {
        List<Row> rows = before.getOrDefault(k, List.of());
        Set<Long> known = new HashSet<>();
        long max = world.last();
        List<Row> clear = new ArrayList<>();
        for (Row r : rows) {
            known.add(r.seq());
            max = Math.max(max, r.seq());
            if (r.seq() > world.last() && !r.material().isEmpty()) clear.add(r);
        }
        List<Entry> credit = new ArrayList<>(), open = new ArrayList<>();
        for (Entry e : world.open()) {
            if (e.seq() > start) {
                if (e.seq() > confirmed) open.add(e); // de este arranque: sigue pendiente
            } else if (!known.contains(e.seq()) && lost.stream().anyMatch(l -> l.has(e.seq()))) {
                credit.add(e);
                unsaved.add(new Row(e.seq(), k.world(), e.x(), e.y(), e.z(), "")); // con la bodega, para no devolverlo dos veces
            }
        }
        before.remove(k);
        if (!rows.isEmpty() || !world.equals(ChunkDug.NONE)) live.put(k, new ChunkDug(max, List.copyOf(open)));
        return new Fix(clear, credit);
    }

    public ChunkDug current(ChunkKey k) {
        return live.getOrDefault(k, ChunkDug.NONE);
    }

    public void unload(ChunkKey k) {
        live.remove(k);
    }

    /** Si ese chunk tiene algo de antes que aún no se ha cuadrado. */
    public boolean waiting(ChunkKey k) {
        return before.containsKey(k);
    }

    // --- Guardar ---

    boolean pending() { return !unsaved.isEmpty(); }

    List<Row> take() {
        List<Row> out = unsaved;
        unsaved = new ArrayList<>();
        return out;
    }

    void failed(List<Row> rows) {
        unsaved.addAll(0, rows);
    }

    void confirmed(long seq) {
        confirmed = Math.max(confirmed, seq);
    }
}
