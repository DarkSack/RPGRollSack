package com.sack.rpgroll.vehicles.store;

import com.sack.rpgroll.utilities.device.ChunkKey;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * Los cofres que una carretilla posó hace poco, con lo de dentro. Salen de la bodega en el acto y el mundo tarda minutos en
 * guardarse: tras una caída, si el chunk no lleva apuntado que lo recibió, se vuelve a poner. Los números crecen con el
 * reloj, como los de {@link DugLog}. Solo hilo principal.
 */
public final class PutLog {
    /** Una fila de {@code mv_put}. */
    public record Put(long seq, String world, int x, int y, int z, byte[] item) {
        ChunkKey chunk() { return new ChunkKey(world, x >> 4, z >> 4); }
        String at() { return PutLog.at(world, x, y, z); }
    }

    record Batch(List<Put> added, List<Long> removed) {}

    private final LongSupplier millis;
    private final long start;
    private long last;
    /** Lo de antes de este arranque, hasta que su chunk se carga. */
    private final Map<ChunkKey, List<Put>> before = new HashMap<>();
    private final Map<String, Long> live = new HashMap<>();
    private List<Put> added = new ArrayList<>();
    private List<Long> removed = new ArrayList<>();

    public PutLog(long start, List<Put> rows, LongSupplier millis) {
        this.start = start;
        this.last = start;
        this.millis = millis;
        for (Put p : rows) {
            before.computeIfAbsent(p.chunk(), k -> new ArrayList<>()).add(p);
            live.put(p.at(), p.seq());
        }
    }

    private static String at(String world, int x, int y, int z) { return world + " " + x + " " + y + " " + z; }

    /** Se posó uno. Devuelve lo que hay que apuntar en los datos de su chunk, que ya llevaba {@code marks}. */
    public long[] put(String world, int x, int y, int z, byte[] item, long[] marks) {
        last = Math.max(last + 1, millis.getAsLong() * 1000);
        added.add(new Put(last, world, x, y, z, item));
        live.put(at(world, x, y, z), last);
        long[] out = Arrays.copyOf(marks, marks.length + 1);
        out[marks.length] = last;
        return out;
    }

    /** Se levantó lo que hubiera ahí: vuelve a estar en una bodega. */
    public void lifted(String world, int x, int y, int z) {
        Long seq = live.remove(at(world, x, y, z));
        if (seq != null) removed.add(seq);
    }

    /** El chunk se cargó con esas marcas: lo que hay que volver a poner en él. Después hay que escribirle {@link #marks}. */
    public List<Put> load(ChunkKey k, long[] marks) {
        List<Put> rows = before.remove(k);
        return rows == null ? List.of() : rows.stream().filter(p -> Arrays.stream(marks).noneMatch(m -> m == p.seq())).toList();
    }

    /** Las marcas que siguen haciendo falta: las que aún tienen fila. */
    public long[] marks(ChunkKey k, long[] marks, List<Put> restored) {
        return java.util.stream.LongStream.concat(Arrays.stream(marks).filter(m -> m > start || live.containsValue(m)), restored.stream().mapToLong(Put::seq)).distinct().toArray();
    }

    public boolean waiting(ChunkKey k) { return before.containsKey(k); }

    boolean pending() { return !added.isEmpty() || !removed.isEmpty(); }

    Batch take() {
        Batch b = new Batch(added, removed);
        added = new ArrayList<>();
        removed = new ArrayList<>();
        return b;
    }

    void failed(Batch b) {
        added.addAll(0, b.added());
        removed.addAll(0, b.removed());
    }
}
