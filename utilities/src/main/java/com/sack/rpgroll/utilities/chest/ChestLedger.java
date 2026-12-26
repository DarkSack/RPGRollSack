package com.sack.rpgroll.utilities.chest;

import com.sack.rpgroll.utilities.device.BlockPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * La cuenta en marcha de un cofre del juego (una mitad, si es doble). Su contenido lo guarda Paper, a veces minutos después,
 * y las máquinas, la base; tras una caída cada uno vuelve a su momento. Lo movido se junta en tandas numeradas que la base
 * guarda con las máquinas, y {@link #correction} dice qué le falta o le sobra al cofre para coincidir con ella.
 * <p>
 * Un objeto es la base64 de los bytes de una unidad. Sin Bukkit; solo hilo principal.
 */
public final class ChestLedger {
    /** Una tanda: el neto de cada objeto, sin ceros. */
    public record Row(UUID chest, BlockPos pos, long seq, Map<String, Integer> net) {
        public Row {
            net = Map.copyOf(net);
        }
    }

    private final UUID id;
    private final BlockPos pos;
    private final Map<String, Integer> current = new HashMap<>();
    private final List<Row> sent = new ArrayList<>();
    /** Confirmadas que esperan a una anterior que falló: la marca no puede saltársela. */
    private final Set<Long> early = new HashSet<>();
    private long base;
    private long last;

    public ChestLedger(ChestMark mark) {
        this.id = mark.id();
        this.pos = mark.pos();
        this.base = mark.base();
        this.last = mark.base();
        current.putAll(mark.open());
    }

    /** + entra en el cofre, − sale. */
    public void moved(String item, int signed) {
        add(current, item, signed);
    }

    /** Cierra la tanda abierta; vacío si no quedó nada que apuntar. */
    public Optional<Row> take() {
        if (current.isEmpty()) return Optional.empty();
        Row r = new Row(id, pos, ++last, current);
        current.clear();
        sent.add(r);
        return Optional.of(r);
    }

    /** Las enviadas y sin confirmar, en orden y tal como salieron: repetirlas en la base no cambia nada. */
    public List<Row> unconfirmed() {
        return sent.stream().filter(r -> !early.contains(r.seq())).toList();
    }

    public void confirmed(long seq) {
        if (sent.stream().anyMatch(r -> r.seq() == seq)) early.add(seq);
        while (!sent.isEmpty() && early.remove(sent.getFirst().seq())) base = sent.removeFirst().seq();
    }

    public ChestMark mark() {
        Map<String, Integer> open = new HashMap<>(current);
        for (Row r : sent) r.net().forEach((k, n) -> add(open, k, n));
        return new ChestMark(id, pos, base, open);
    }

    /** Qué sumar (+) o quitar (−) al cofre guardado con esa marca para que diga lo que dice la base; sin ceros. */
    public static Map<String, Integer> correction(ChestMark saved, List<Row> rows) {
        Map<String, Integer> out = new HashMap<>();
        for (Row r : rows) if (r.seq() > saved.base()) r.net().forEach((k, n) -> add(out, k, n));
        saved.open().forEach((k, n) -> add(out, k, -n));
        return out;
    }

    private static void add(Map<String, Integer> to, String item, int n) {
        if (n != 0) to.merge(item, n, (a, b) -> a + b == 0 ? null : a + b);
    }
}
