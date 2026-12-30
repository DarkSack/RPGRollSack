package com.sack.rpgroll.utilities.index;

import com.sack.rpgroll.utilities.chest.ChestStore;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkKey;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.index.FarChests.Far;
import com.sack.rpgroll.utilities.pipe.NetChests;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Predicate;

/** Saca de los cofres sin cargar: carga su camino, saca como de cualquiera y lo suelta cuando todo está guardado. Solo hilo principal. */
public final class FarFetch {
    /** LEFT: quien lo pidió, o el indexador, ya no están. */
    public enum Why { OK, BUSY, TOO_FAR, NO_WORLD, LATE, CUT, NO_PERMISSION, GONE, FULL, LEFT }

    /** @param why por qué no salió todo lo pedido; OK si salió, o si se pidió todo lo que hubiera y salió algo */
    public record Result(int moved, Why why) {}

    /** Peticiones a la vez en todo el servidor. */
    private static final int AT_ONCE = 4;
    /** Milisegundos para una petición entera, y los que se espera a una tubería que no aparece. */
    private static final long LONGEST = 10_000;
    private static final long MISSING = 1_000;

    /** De donde ya se sacó: sus chunks esperan a que esté guardado. */
    private record Taken(BlockPos chest, List<ChunkKey> chunks) {}

    private static final class Request {
        final FarTaker to;
        final Device indexer;
        final ItemStack what;
        final int amount;
        final Deque<Far> from;
        final Consumer<Result> done;
        final long until;
        final List<Taken> taken = new ArrayList<>();
        int moved;
        Why why = Why.GONE;
        boolean over;
        Far now;
        long missing;

        Request(FarTaker to, Device indexer, List<Far> from, ItemStack what, int amount, Consumer<Result> done, long until) {
            this.to = to;
            this.indexer = indexer;
            this.from = new ArrayDeque<>(from);
            this.what = what;
            this.amount = amount;
            this.done = done;
            this.until = until;
        }
    }

    private static final class Hold {
        final CompletableFuture<Void> loaded;
        int users;

        Hold(CompletableFuture<Void> loaded) { this.loaded = loaded; }
    }

    private final ChunkLoads loads;
    private final Withdraw withdraw;
    private final FarChests memory;
    private final NetChests nets;
    private final ChestStore chests;
    private final Predicate<ChunkKey> active;
    private final BiPredicate<Player, Device> valid;
    private final LongSupplier clock;
    private final Map<ChunkKey, Hold> holds = new HashMap<>();
    private final List<Request> requests = new ArrayList<>();

    /**
     * @param active si los dispositivos de ese chunk ya aparecieron
     * @param valid  si ese jugador sigue pudiendo usar ese indexador
     */
    public FarFetch(ChunkLoads loads, Withdraw withdraw, FarChests memory, NetChests nets, ChestStore chests, Predicate<ChunkKey> active,
                    BiPredicate<Player, Device> valid, LongSupplier clock) {
        this.loads = loads;
        this.withdraw = withdraw;
        this.memory = memory;
        this.nets = nets;
        this.chests = chests;
        this.active = active;
        this.valid = valid;
        this.clock = clock;
    }

    /** Para el inventario de ese jugador. */
    public void fetch(Player p, Device indexer, List<Far> from, ItemStack what, int amount, Consumer<Result> done) {
        fetch(new FarTaker() {
            @Override public Object who() { return p; }
            @Override public boolean valid() { return valid.test(p, indexer); }
            @Override public int room(ItemStack s) { return withdraw.room(p, s); }
            @Override public Withdraw.Result take(BlockPos chest, ItemStack s, int n) { return withdraw.take(p, indexer, List.of(chest), s, n); }
            @Override public boolean saved() { return withdraw.saved(p); }
        }, indexer, from, what, amount, done);
    }

    /** Saca hasta {@code amount} de esos cofres, por orden, y llama a {@code done} una vez: quizá antes de volver de aquí. */
    public void fetch(FarTaker to, Device indexer, List<Far> from, ItemStack what, int amount, Consumer<Result> done) {
        if (requests.size() >= AT_ONCE || requests.stream().anyMatch(r -> r.to.who() == to.who())) {
            done.accept(new Result(0, Why.BUSY));
            return;
        }
        Request r = new Request(to, indexer, from, what, amount, done, clock.getAsLong() + LONGEST);
        requests.add(r);
        next(r);
    }

    /** Cada pocos ticks. */
    public void tick() {
        for (Request r : List.copyOf(requests)) {
            if (!r.over) step(r);
            r.taken.removeIf(t -> {
                if (!chests.settled(t.chest()) || !r.to.saved()) return false;
                t.chunks().forEach(this::release);
                return true;
            });
            if (r.over && r.taken.isEmpty()) requests.remove(r);
        }
    }

    private void step(Request r) {
        if (!r.to.valid()) {
            end(r, Why.LEFT);
        } else if (clock.getAsLong() >= r.until) {
            end(r, Why.LATE);
        } else if (r.now.path().stream().allMatch(k -> holds.get(k).loaded.isDone() && active.test(k))) {
            take(r);
        }
    }

    private void take(Request r) {
        BlockPos chest = r.now.chest();
        if (chests.ready(chest) == ChestStore.Ready.WAITING) return;
        if (nets.of(r.indexer).stream().noneMatch(f -> f.chest().equals(chest))) {
            if (r.missing == 0) r.missing = clock.getAsLong();
            if (clock.getAsLong() - r.missing < MISSING) return;
            memory.forget(r.indexer, chest);
            leave(r, Why.CUT);
            return;
        }
        Withdraw.Result out = r.to.take(chest, r.what, r.amount - r.moved);
        if (out.why() == Withdraw.Why.WAITING) return;
        memory.photo(List.of(chest));
        if (out.moved() == 0) {
            leave(r, Why.valueOf(out.why().name()));
            return;
        }
        r.moved += out.moved();
        r.taken.add(new Taken(chest, r.now.path()));
        r.now = null;
        if (r.moved == r.amount) end(r, Why.OK); else next(r);
    }

    /** De ese no salió nada: sus chunks se sueltan ya y se prueba con el siguiente, si cabe algo más. */
    private void leave(Request r, Why why) {
        r.why = why;
        r.now.path().forEach(this::release);
        r.now = null;
        next(r);
    }

    private void next(Request r) {
        r.missing = 0;
        if (r.to.room(r.what) == 0) {
            end(r, Why.FULL); // no se carga nada para eso
            return;
        }
        while (!r.from.isEmpty()) {
            Far f = r.from.removeFirst();
            if (f.path().size() > FarChests.LONGEST) {
                r.why = Why.TOO_FAR;
            } else if (!f.path().stream().allMatch(k -> loads.exists(k.world()))) {
                r.why = Why.NO_WORLD;
            } else {
                r.now = f;
                for (ChunkKey k : f.path()) {
                    Hold h = holds.get(k);
                    if (h == null) holds.put(k, h = new Hold(loads.hold(k)));
                    h.users++;
                }
                return;
            }
        }
        end(r, r.why);
    }

    private void end(Request r, Why why) {
        if (r.now != null) r.now.path().forEach(this::release);
        r.now = null;
        r.over = true;
        if (r.taken.isEmpty()) requests.remove(r);
        boolean all = r.amount == Integer.MAX_VALUE && r.moved > 0 && (why == Why.GONE || why == Why.FULL);
        r.done.accept(new Result(r.moved, all ? Why.OK : why));
    }

    private void release(ChunkKey k) {
        Hold h = holds.get(k);
        if (--h.users > 0) return;
        holds.remove(k);
        loads.release(k);
    }

    /** Al apagar. */
    public void stop() {
        requests.clear();
        List.copyOf(holds.keySet()).forEach(loads::release);
        holds.clear();
    }
}
