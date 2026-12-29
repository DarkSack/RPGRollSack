package com.sack.rpgroll.utilities.disk;

import com.sack.rpgroll.utilities.api.UtilitiesStorage;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.disk.DiskRepository.Row;
import com.sack.rpgroll.utilities.storage.SqlWork;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.function.ToLongFunction;

/**
 * Los discos que hacen falta ahora, y su guardado en la misma transacción que los dispositivos. Un disco es de quien lleve su número y
 * su llave; la llave cambia cada vez que sale de una unidad, así que de dos copias solo vale una. Mientras está en memoria, manda la
 * memoria y no la base. Solo hilo principal.
 */
public final class DiskStore implements UtilitiesStorage.Companion {
    /** El número y la llave que lleva un ítem. */
    public record Ticket(UUID id, String key) {}

    /** COPY: su llave ya no vale. INSIDE: ya está puesto en una unidad. */
    public enum Entry { OK, COPY, INSIDE, UNKNOWN }

    /** Lo que se mandó a guardar en un {@link #take}. */
    private record Sent(List<Disk> disks, List<UUID> deleted) {}

    private final DiskRepository repo;
    private final Stacks stacks;
    private final Function<ItemStack, ?> same;
    private final ToLongFunction<String> bytes;
    private final Executor main;
    private final LongSupplier clock;
    private final Map<UUID, Disk> here = new HashMap<>();
    private final Set<Disk> dirty = new LinkedHashSet<>();
    /** Los que se vaciaron y aún no se han borrado de la base; los que van en un guardado cuentan hasta que termina. */
    private final Set<UUID> dead = new LinkedHashSet<>();
    private final Set<UUID> unsent = new LinkedHashSet<>();
    private final Set<UUID> open = new HashSet<>();
    private final Deque<Sent> sent = new ArrayDeque<>();

    /**
     * @param same  lo mismo para dos objetos que se apilarían entre sí
     * @param bytes el tamaño de cada tipo de disco; 0 si no existe
     */
    public DiskStore(DiskRepository repo, Stacks stacks, Function<ItemStack, ?> same, ToLongFunction<String> bytes, Executor main, LongSupplier clock) {
        this.repo = repo;
        this.stacks = stacks;
        this.same = same;
        this.bytes = bytes;
        this.main = main;
        this.clock = clock;
    }

    // --- Entrar y salir ---

    /** Si el ítem con ese número se puede poner ahora; responde en el hilo principal. */
    public CompletableFuture<Entry> check(Ticket t) {
        if (here.containsKey(t.id()) || dead.contains(t.id())) return CompletableFuture.completedFuture(now(t));
        CompletableFuture<Entry> out = new CompletableFuture<>();
        repo.byId(t.id()).whenComplete((row, ex) -> main.execute(() -> {
            if (ex != null) {
                out.completeExceptionally(ex);
                return;
            }
            row.ifPresent(this::remember);
            out.complete(now(t));
        }));
        return out;
    }

    private Entry now(Ticket t) {
        Disk d = dead.contains(t.id()) ? null : here.get(t.id());
        if (d == null) return Entry.UNKNOWN;
        return !d.key.equals(t.key()) ? Entry.COPY : d.drive != null ? Entry.INSIDE : Entry.OK;
    }

    /** Uno nuevo, puesto en esa unidad; {@code holder} puede ser null. */
    public Disk create(String type, UUID drive, UUID holder) {
        Disk d = disk(UUID.randomUUID(), type, key());
        d.drive = drive;
        d.holder = holder;
        here.put(d.id(), d);
        dirty.add(d);
        return d;
    }

    /** Lo pone; solo si {@link #check} acaba de decir OK, en el mismo tick. */
    public void enter(Ticket t, UUID drive, UUID holder) {
        if (now(t) != Entry.OK) throw new IllegalStateException("Ese disco no se puede poner: " + now(t));
        Disk d = here.get(t.id());
        d.drive = drive;
        found(d, holder);
    }

    /** Lo saca, con otra llave; vacío si no guardaba nada: deja de tener número. */
    public Optional<Ticket> leave(UUID id, UUID holder) {
        Disk d = here.get(id);
        if (d.lines() == 0) {
            here.remove(id);
            dirty.remove(d);
            dead.add(id);
            unsent.add(id);
            return Optional.empty();
        }
        d.key = key();
        d.drive = null;
        d.holder = holder;
        dirty.add(d);
        return Optional.of(new Ticket(id, d.key));
    }

    /** Vuelve a estar en manos de alguien. */
    private void found(Disk d, UUID holder) {
        d.whole |= d.lostAt != null; // la limpieza pudo borrar su fila mientras tanto: se escribe entero
        d.lostAt = null;
        d.holder = holder;
        dirty.add(d);
    }

    /** Uno que está fuera pasa a tener otra llave: el ítem de antes deja de valer. */
    public Ticket renew(UUID id, UUID holder) {
        Disk d = here.get(id);
        if (d.drive != null) throw new IllegalStateException("Ese disco está puesto en una unidad");
        d.key = key();
        found(d, holder);
        return new Ticket(id, d.key);
    }

    private static String key() { return UUID.randomUUID().toString(); }

    // --- Los de cada unidad ---

    public long bytes(String type) { return bytes.applyAsLong(type); }

    /** Trae los de una unidad; hasta que acaba, {@link #open} dice que no. */
    public CompletableFuture<Void> load(UUID drive) {
        CompletableFuture<Void> out = new CompletableFuture<>();
        repo.inside(drive).whenComplete((rows, ex) -> main.execute(() -> {
            if (ex != null) {
                out.completeExceptionally(ex);
                return;
            }
            rows.forEach(this::remember);
            open.add(drive);
            out.complete(null);
        }));
        return out;
    }

    /** Si los de esa unidad ya están aquí. */
    public boolean open(UUID drive) { return open.contains(drive); }

    public void unload(UUID drive) {
        open.remove(drive);
        here.values().removeIf(d -> drive.equals(d.drive) && settled(d));
    }

    public Optional<Disk> get(UUID id) { return Optional.ofNullable(here.get(id)); }

    /** En memoria manda lo que ya hay: la fila pudo leerse antes de un cambio. */
    private void remember(Row r) {
        if (here.containsKey(r.id()) || dead.contains(r.id())) return;
        Disk d = disk(r.id(), r.type(), r.key());
        d.drive = r.drive();
        d.holder = r.holder();
        d.lostAt = r.lostAt();
        d.load(r.lines());
        here.put(r.id(), d);
    }

    private Disk disk(UUID id, String type, String key) {
        Disk d = new Disk(id, type, () -> bytes.applyAsLong(type), key, stacks, same);
        d.touched = dirty::add;
        return d;
    }

    // --- Perdidos ---

    /** El de ese número, esté donde esté; responde en el hilo principal. */
    public CompletableFuture<Optional<Disk>> find(UUID id) {
        return rows(repo.byId(id).thenApply(r -> r.stream().toList())).thenApply(v -> dead.contains(id) ? Optional.empty() : get(id));
    }

    /** Los que esa persona fue la última en tener. */
    public CompletableFuture<List<Disk>> heldBy(UUID who) {
        return rows(repo.heldBy(who)).thenApply(v -> here.values().stream().filter(d -> who.equals(d.holder)).toList());
    }

    private CompletableFuture<Void> rows(CompletableFuture<List<Row>> read) {
        CompletableFuture<Void> out = new CompletableFuture<>();
        read.whenComplete((rows, ex) -> main.execute(() -> {
            if (ex != null) {
                out.completeExceptionally(ex);
                return;
            }
            rows.forEach(this::remember);
            out.complete(null);
        }));
        return out;
    }

    /** Borra los que se perdieron antes de ese momento y nadie está usando. */
    public CompletableFuture<Integer> forgetLost(long before) { return repo.forgetLost(before, Set.copyOf(here.keySet())); }

    /** Se vio destruirse el ítem con ese número. De una copia que ya no vale no se hace caso. */
    public CompletableFuture<Void> lost(Ticket t) {
        Disk d = here.get(t.id());
        if (d == null) return repo.lost(t.id(), t.key(), clock.getAsLong());
        if (d.drive == null && d.key.equals(t.key())) {
            d.lostAt = clock.getAsLong();
            dirty.add(d);
        }
        return CompletableFuture.completedFuture(null);
    }

    /** Se vio destruirse el ítem de una unidad, o la borró un admin. De la copia de una que está puesta no se hace caso. */
    public CompletableFuture<Void> lostDrive(UUID drive) {
        return open.contains(drive) ? CompletableFuture.completedFuture(null) : removedDrive(drive);
    }

    /** Un admin borró esa unidad, con lo que llevara. */
    public CompletableFuture<Void> removedDrive(UUID drive) {
        open.remove(drive);
        for (Disk d : here.values()) {
            if (!drive.equals(d.drive)) continue;
            d.drive = null;
            d.lostAt = clock.getAsLong();
            dirty.add(d);
        }
        return repo.lostDrive(drive, clock.getAsLong());
    }

    // --- Guardado ---

    @Override public boolean pending() { return !dirty.isEmpty() || !unsent.isEmpty(); }

    @Override public SqlWork<Void> take() {
        if (!pending()) return null;
        List<Row> rows = new ArrayList<>();
        for (Disk d : dirty) {
            rows.add(new Row(d.id(), d.type(), d.key, d.drive, d.holder, d.lostAt, d.whole, d.whole ? d.snapshot() : d.snapshot(d.changed)));
            d.whole = false;
            d.changed.clear();
        }
        Sent s = new Sent(List.copyOf(dirty), List.copyOf(unsent));
        dirty.clear();
        unsent.clear();
        sent.addLast(s);
        return DiskRepository.write(rows, s.deleted());
    }

    @Override public void done(Throwable failure) {
        Sent s = sent.removeFirst();
        if (failure != null) {
            for (Disk d : s.disks()) {
                if (here.get(d.id()) != d) continue; // se vació después: se borrará
                d.whole = true; // no se sabe qué líneas faltan
                dirty.add(d);
            }
            unsent.addAll(s.deleted());
            return;
        }
        dead.removeAll(s.deleted());
        here.values().removeIf(d -> (d.drive == null || !open.contains(d.drive)) && settled(d));
    }

    /** Si la base ya tiene lo último. */
    private boolean settled(Disk d) { return !dirty.contains(d) && sent.stream().noneMatch(s -> s.disks().contains(d)); }
}
