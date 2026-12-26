package com.sack.rpgroll.utilities.chest;

import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.chest.ChestLedger.Row;
import com.sack.rpgroll.utilities.chest.ChestRepository.History;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkKey;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.DeviceService;
import com.sack.rpgroll.utilities.device.Stacks;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.LongSupplier;
import java.util.function.Predicate;

/**
 * Los cofres del juego que usan las tuberías. Todo lo que entra o sale pasa por aquí y se apunta ({@link ChestLedger}); al
 * cargar un chunk se compara lo apuntado en cada cofre con la base y se corrige lo que una caída dejó distinto. Mientras no
 * se ha comparado, nadie lo toca. Solo hilo principal.
 */
public final class ChestStore implements DeviceService.ChestMoves {
    /** WAITING: sin cargar, sin comparar o con la base caída. */
    public enum Ready { YES, NO_CHEST, LOCKED, WAITING }

    /** Con tantas tandas sin confirmar (una por segundo) la base no responde: se deja de mover. */
    private static final int MAX_UNCONFIRMED = 200;

    private static final class Half {
        final UUID id;
        final BlockPos pos;
        final ChestLedger ledger;
        boolean changed = true;
        /** La marca que llevaba el cofre en {@code checkedAt}. */
        long checkedBase = -1;
        long checkedAt;

        Half(ChestMark m) {
            this.id = m.id();
            this.pos = m.pos();
            this.ledger = new ChestLedger(m);
        }
    }

    private final ChestWorld world;
    private final ChestRepository repo;
    private final Stacks stacks;
    private final Executor main;
    private final Runnable flush;
    private final AuditLog audit;
    private final LongSupplier clock;
    /** Los chunks con historia en la base; null si no se pudo leer y hay que preguntar siempre. */
    private final Set<ChunkKey> known;

    private final Map<BlockPos, Half> live = new HashMap<>();
    /** Todas las que tienen algo sin confirmar o están en {@link #live}. */
    private final Map<UUID, Half> byId = new HashMap<>();
    /** Con algo que enviar; las que fallaron, además, repiten lo enviado. */
    private final Set<Half> pending = new HashSet<>();
    private final Set<UUID> failed = new HashSet<>();
    private final Set<ChunkKey> compared = new HashSet<>();
    /** Los que esperan a la base, con el número de su carga. */
    private final Map<ChunkKey, Long> waiting = new HashMap<>();
    /** Las claves de lo último que se movió: sacarlas comprime el objeto, y se piden dos por envío. */
    private record Key(ItemStack item, String key) {}
    private static final int KEYS = 16;
    private final List<Key> keys = new ArrayList<>();
    private int oldest;
    private final Set<ChunkKey> retry = new HashSet<>();
    private long loads;

    /** @param flush guarda ya lo pendiente ({@code DeviceService.flushMoves}) */
    public ChestStore(ChestWorld world, ChestRepository repo, Stacks stacks, Executor main, Runnable flush, AuditLog audit,
                      LongSupplier clock, Set<ChunkKey> known) {
        this.world = world;
        this.repo = repo;
        this.stacks = stacks;
        this.main = main;
        this.flush = flush;
        this.audit = audit;
        this.clock = clock;
        this.known = known == null ? null : new HashSet<>(known);
    }

    // --- Mover ---

    public Ready ready(BlockPos p) {
        if (!compared.contains(p.chunk())) return Ready.WAITING;
        ChestWorld.Kind kind = world.kind(p);
        if (kind != ChestWorld.Kind.CHEST) return kind == ChestWorld.Kind.NONE ? Ready.NO_CHEST : Ready.LOCKED;
        for (BlockPos half : world.halves(p)) {
            if (!compared.contains(half.chunk())) return Ready.WAITING;
            Half h = live.get(half);
            if (h != null && h.ledger.unconfirmed().size() >= MAX_UNCONFIRMED) return Ready.WAITING;
        }
        return Ready.YES;
    }

    /** Sus mitades; por la primera se conoce el cofre. */
    public List<BlockPos> halves(BlockPos p) {
        return world.halves(p);
    }

    /** Las ranuras de las dos mitades seguidas; null o vacía = hueco. */
    public List<ItemStack> contents(BlockPos p) {
        List<ItemStack> out = new ArrayList<>();
        for (BlockPos half : world.halves(p)) out.addAll(java.util.Arrays.asList(world.read(half)));
        return out;
    }

    public int count(BlockPos p, Predicate<ItemStack> what) {
        int n = 0;
        for (ItemStack s : contents(p)) if (!stacks.empty(s) && what.test(s)) n += s.getAmount();
        return n;
    }

    /** Cuánto entra; con {@code simulate}, cuánto entraría. */
    public int insert(BlockPos p, ItemStack s, boolean simulate) {
        if (stacks.empty(s)) return 0;
        List<BlockPos> halves = world.halves(p);
        ItemStack[] before = contents(p).toArray(ItemStack[]::new);
        ItemStack[] after = before.clone();
        TreeSet<Integer> touched = new TreeSet<>();
        int in = DeviceInventory.fill(after, s, stacks, stacks::empty, i -> true, touched::add);
        if (simulate || in == 0) return in;
        String key = key(s);
        for (int i : touched) {
            int size = before.length / halves.size();
            BlockPos half = halves.get(i / size);
            world.write(half, i % size, after[i]);
            moved(half, key, after[i].getAmount() - (stacks.empty(before[i]) ? 0 : before[i].getAmount()));
        }
        return in;
    }

    /** Saca hasta {@code amount} de esa ranura de {@link #contents}; cuánto salió. */
    public int take(BlockPos p, int slot, int amount) {
        List<BlockPos> halves = world.halves(p);
        ItemStack[] first = world.read(halves.getFirst());
        BlockPos half = halves.get(slot / first.length);
        int at = slot % first.length;
        ItemStack s = world.read(half)[at];
        if (stacks.empty(s) || amount <= 0) return 0;
        int out = Math.min(amount, s.getAmount());
        String key = key(s);
        world.write(half, at, out == s.getAmount() ? stacks.air() : stacks.withAmount(s, s.getAmount() - out));
        moved(half, key, -out);
        return out;
    }

    private void moved(BlockPos half, String key, int signed) {
        Half h = live.computeIfAbsent(half, p -> {
            Half x = new Half(new ChestMark(UUID.randomUUID(), p, 0, Map.of())); // sin marca, o la copia de otro
            byId.put(x.id, x);
            remember(p);
            return x;
        });
        h.ledger.moved(key, signed);
        h.changed = true;
        pending.add(h);
    }

    private void remember(BlockPos p) {
        if (known != null) known.add(p.chunk());
        Set<BlockPos> all = new HashSet<>(world.marked(p.chunk()));
        if (all.add(p)) world.marked(p.chunk(), all);
    }

    private String key(ItemStack s) {
        for (Key k : keys) if (stacks.similar(k.item(), s)) return k.key();
        ItemStack one = stacks.withAmount(s, 1);
        Key k = new Key(one, Base64.getEncoder().encodeToString(stacks.toBytes(one)));
        if (keys.size() < KEYS) keys.add(k); else keys.set(oldest++ % KEYS, k);
        return k.key();
    }

    /** Al acabar cada tick: el chunk solo se guarda entre ticks, así que contenido y marca van siempre juntos. */
    public void endTick() {
        for (Half h : pending) write(h);
    }

    private void write(Half h) {
        if (!h.changed || live.get(h.pos) != h) return;
        h.changed = false;
        world.mark(h.pos, h.ledger.mark().encode());
    }

    // --- Guardar ---

    @Override public boolean pending() {
        return !pending.isEmpty();
    }

    @Override public List<Row> take() {
        endTick(); // antes de que salgan de `pending`
        List<Row> out = new ArrayList<>();
        for (Half h : pending) {
            if (failed.remove(h.id)) out.addAll(h.ledger.unconfirmed());
            h.ledger.take().ifPresent(out::add);
        }
        pending.clear();
        return out;
    }

    @Override public void saved(List<Row> rows) {
        for (Row r : rows) {
            Half h = byId.get(r.chest());
            if (h == null) continue;
            h.ledger.confirmed(r.seq()); // la marca se pone al día con el próximo movimiento: hasta entonces la vieja vale igual
            h.changed = true;
            if (live.get(h.pos) != h && idle(h)) byId.remove(h.id);
        }
    }

    @Override public void failed(List<Row> rows) {
        for (Row r : rows) {
            Half h = byId.get(r.chest());
            if (h == null) continue;
            failed.add(h.id);
            pending.add(h);
        }
    }

    private static boolean idle(Half h) {
        return h.ledger.unconfirmed().isEmpty() && h.ledger.mark().open().isEmpty();
    }

    // --- Cargar y comparar ---

    /** El chunk se cargó; {@code fresh} si se acaba de generar. */
    public void onChunk(ChunkKey k, boolean fresh) {
        Set<BlockPos> marked = fresh ? Set.of() : world.marked(k);
        if (marked.isEmpty() && (fresh || known != null && !known.contains(k))) {
            compared.add(k);
            return;
        }
        long load = ++loads;
        waiting.put(k, load);
        Map<BlockPos, ChestMark> marks = new HashMap<>();
        for (BlockPos p : marked) {
            ChestMark m = world.kind(p) == ChestWorld.Kind.NONE ? null : ChestMark.decode(world.mark(p));
            if (m != null && m.pos().equals(p)) marks.put(p, m);
        }
        Set<UUID> ids = new HashSet<>();
        marks.values().forEach(m -> ids.add(m.id()));
        repo.load(k, ids).whenComplete((histories, ex) -> main.execute(() -> {
            if (!Objects.equals(waiting.get(k), load)) return; // se descargó mientras tanto
            if (ex != null) {
                audit.record("-", "chest.load.failed", k.toString(), String.valueOf(ex));
                retry.add(k);
                return;
            }
            waiting.remove(k);
            compare(marked, marks, histories);
            Set<BlockPos> now = new HashSet<>();
            for (BlockPos p : live.keySet()) if (p.chunk().equals(k)) now.add(p);
            if (!now.equals(world.marked(k))) world.marked(k, now);
            compared.add(k);
        }));
    }

    private void compare(Set<BlockPos> marked, Map<BlockPos, ChestMark> marks, Map<UUID, History> histories) {
        marks.forEach((p, m) -> {
            Half before = byId.get(m.id());
            if (before != null) { // no hubo caída: su cuenta sigue en memoria, con lo que aún no confirmó la base
                before.changed = true;
                live.put(p, before);
                return;
            }
            History h = histories.get(m.id());
            List<Row> rows = h == null ? List.of() : h.rows();
            adopt(m, rows);
            if (h != null && h.gone()) repo.gone(m.id(), null);
            if (h != null) repo.forget(m.id(), m.base()); // el mundo ya las tiene guardadas
        });
        histories.forEach((id, h) -> {
            BlockPos p = h.pos();
            if (h.gone() || live.containsKey(p) && live.get(p).id.equals(id)) return;
            // Se empezó a usar después de su último guardado. Si el chunk lo tenía apuntado y no lleva marca, es otro cofre.
            if (!live.containsKey(p) && !marked.contains(p) && h.complete() && world.kind(p) != ChestWorld.Kind.NONE) {
                adopt(new ChestMark(id, p, 0, Map.of()), h.rows());
            } else {
                repo.gone(id, clock.getAsLong());
            }
        });
    }

    /** Pone el cofre al día y sigue su cuenta desde la última tanda de la base. */
    private void adopt(ChestMark m, List<Row> rows) {
        Map<String, Integer> fix = ChestLedger.correction(m, rows);
        fix.forEach((item, n) -> fix(m.pos(), item, n));
        long base = rows.isEmpty() ? m.base() : Math.max(m.base(), rows.getLast().seq());
        Half h = new Half(new ChestMark(m.id(), m.pos(), base, Map.of()));
        live.put(m.pos(), h);
        byId.put(h.id, h);
        if (!fix.isEmpty()) audit.record("-", "chest.fixed", m.pos().toString(), fix.size() + " objetos, " + m.base() + " -> " + base);
        write(h);
    }

    private void fix(BlockPos p, String item, int n) {
        ItemStack one;
        try {
            one = stacks.fromBytes(Base64.getDecoder().decode(item));
        } catch (RuntimeException e) { // de un plugin o una versión que ya no está
            audit.record("-", "chest.unreadable", p.toString(), n + " x " + item);
            return;
        }
        ItemStack[] t = world.read(p);
        if (n > 0) {
            int left = n;
            while (left > 0) {
                ItemStack s = stacks.withAmount(one, Math.min(left, stacks.maxStack(one)));
                ItemStack[] now = t;
                int in = DeviceInventory.fill(now, s, stacks, stacks::empty, i -> true, i -> world.write(p, i, now[i]));
                if (in < s.getAmount()) world.drop(p, stacks.withAmount(one, s.getAmount() - in)); // es suyo: no se pierde
                left -= s.getAmount();
            }
            return;
        }
        int left = -n;
        for (int i = 0; i < t.length && left > 0; i++) {
            if (stacks.empty(t[i]) || !stacks.similar(t[i], one)) continue;
            int out = Math.min(left, t[i].getAmount());
            world.write(p, i, out == t[i].getAmount() ? stacks.air() : stacks.withAmount(t[i], t[i].getAmount() - out));
            left -= out;
        }
        if (left > 0) audit.record("-", "chest.missing", p.toString(), left + " x " + item);
    }

    /** Si hay que esperar a compararlo para abrirlo. */
    public boolean waiting(BlockPos p) {
        return waiting.containsKey(p.chunk()) && world.marked(p.chunk()).contains(p);
    }

    public void onUnload(ChunkKey k) {
        compared.remove(k);
        waiting.remove(k);
        retry.remove(k);
        List<Half> leaving = live.values().stream().filter(h -> h.pos.chunk().equals(k)).toList();
        if (leaving.isEmpty()) return;
        endTick();
        if (leaving.stream().anyMatch(pending::contains)) flush.run(); // en la base antes de que nadie la vuelva a leer
        for (Half h : leaving) {
            live.remove(h.pos);
            if (idle(h)) byId.remove(h.id);
        }
    }

    /** Lo rompieron. Su cuenta se queda por si una caída lo devuelve. */
    public void onGone(BlockPos p) {
        Half h = live.get(p);
        if (h == null) return;
        if (pending.contains(h)) flush.run();
        live.remove(p);
        if (idle(h)) byId.remove(h.id);
        Set<BlockPos> all = new HashSet<>(world.marked(p.chunk()));
        if (all.remove(p)) world.marked(p.chunk(), all);
        repo.gone(h.id, clock.getAsLong());
    }

    /** Cada segundo: vuelve a pedir lo que la base no pudo dar. */
    public void second() {
        if (retry.isEmpty()) return;
        List<ChunkKey> again = List.copyOf(retry);
        retry.clear();
        again.stream().filter(world::loaded).forEach(k -> onChunk(k, false));
    }

    /** Olvida lo que cada cofre cargado ya llevaba apuntado hace {@code keep} ms: el mundo lo ha guardado desde entonces. */
    public void clean(long keep) {
        long now = clock.getAsLong();
        for (Half h : live.values()) {
            if (h.checkedBase >= 0 && now - h.checkedAt < keep || !world.autosaves(h.pos.world())) continue;
            if (h.checkedBase > 0) repo.forget(h.id, h.checkedBase);
            write(h);
            h.checkedBase = h.ledger.mark().base();
            h.checkedAt = now;
        }
        repo.purge(now);
    }
}
