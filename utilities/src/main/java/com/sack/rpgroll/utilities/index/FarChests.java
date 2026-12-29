package com.sack.rpgroll.utilities.index;

import com.sack.rpgroll.utilities.chest.ChestStore;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkKey;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.pipe.NetChests;
import com.sack.rpgroll.utilities.store.MonitorType;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.function.Predicate;

/** Los cofres que recuerda cada indexador: por dónde se llega y qué tenían al descargarse. Solo hilo principal. */
public final class FarChests {
    /** Un camino más largo no se carga nunca; guardar más no sirve. */
    static final int LONGEST = 64;
    /** Milisegundos entre dos miradas a la red de un indexador. */
    private static final long AGAIN = 5_000;

    /** @param path del indexador al cofre; seenAt, cuándo tenía eso */
    public record Far(BlockPos chest, List<ChunkKey> path, long seenAt) {}

    /** Cuántos cofres ve un indexador, y cuántos más recuerda sin tenerlos cargados. */
    public record Seen(int loaded, int far) {}

    private record Turn(Device indexer, long due) {}

    private final FarRepository repo;
    private final Map<UUID, Map<BlockPos, List<ChunkKey>>> known;
    /** Los de {@link #known} por chunk, para no repasarlos todos al descargar uno; y cuántos indexadores ven cada uno. */
    private final Map<ChunkKey, Set<BlockPos>> byChunk = new HashMap<>();
    private final Map<BlockPos, Integer> users = new HashMap<>();
    /** Los que faltaban la última vez que se miró. */
    private final Map<UUID, Set<BlockPos>> missing = new HashMap<>();
    private final Deque<Turn> turns = new ArrayDeque<>();
    private final NetChests nets;
    private final ChestStore chests;
    private final Stacks stacks;
    private final Function<ItemStack, ?> key;
    private final Predicate<ChunkKey> loaded;
    private final Executor main;
    private final LongSupplier clock;

    /** @param known lo que dio {@link FarRepository#links}; key, igual para dos pilas que se apilan */
    public FarChests(FarRepository repo, Map<UUID, Map<BlockPos, List<ChunkKey>>> known, NetChests nets, ChestStore chests, Stacks stacks,
                     Function<ItemStack, ?> key, Predicate<ChunkKey> loaded, Executor main, LongSupplier clock) {
        this.repo = repo;
        this.known = new HashMap<>(known);
        this.nets = nets;
        this.chests = chests;
        this.stacks = stacks;
        this.key = key;
        this.loaded = loaded;
        this.main = main;
        this.clock = clock;
        known.values().forEach(all -> all.keySet().forEach(this::use));
    }

    // --- Qué cofres ve cada uno ---

    public void arrived(Device indexer) {
        turns.addFirst(new Turn(indexer, 0));
    }

    public void left(Device indexer) {
        turns.removeIf(t -> t.indexer() == indexer);
    }

    /** Cada tick mira, como mucho, la red de uno; los monitores de una misma red van con él, que recorrerla es lo caro. */
    public void turn() {
        Turn next = turns.peekFirst();
        if (next == null || next.due() > clock.getAsLong()) return;
        List<Device> all = together(next.indexer());
        turns.removeIf(t -> all.contains(t.indexer()));
        // Siempre desde el mismo: si cambiara, cambiarían los caminos y habría que volver a guardarlos todos.
        List<NetChests.Found> found = nets.of(Collections.min(all, Comparator.comparing(d -> d.id)));
        for (Device d : all) {
            tick(d, found);
            turns.addLast(new Turn(d, clock.getAsLong() + AGAIN));
        }
    }

    private List<Device> together(Device d) {
        Set<Long> in = d.type instanceof MonitorType ? nets.networks(d) : Set.of();
        if (in.isEmpty()) return List.of(d);
        return turns.stream().map(Turn::indexer).filter(x -> x.type instanceof MonitorType && nets.networks(x).equals(in)).toList();
    }

    public void tick(Device indexer) { tick(indexer, nets.of(indexer)); }

    /** Apunta los nuevos y suelta los que, con todo su camino cargado, ya no están unidos. */
    private void tick(Device indexer, List<NetChests.Found> found) {
        Map<BlockPos, List<ChunkKey>> mine = known.computeIfAbsent(indexer.id, k -> new HashMap<>());
        Map<BlockPos, List<ChunkKey>> joined = new HashMap<>();
        int room = nets.max() - mine.size();
        Set<BlockPos> now = new HashSet<>();
        for (NetChests.Found f : found) {
            now.add(f.chest());
            List<ChunkKey> path = f.chunks().size() <= LONGEST ? f.chunks() : f.chunks().subList(0, LONGEST + 1);
            List<ChunkKey> was = mine.get(f.chest());
            if (!path.equals(was) && (was != null || room-- > 0)) joined.put(f.chest(), path);
        }
        Set<BlockPos> gone = new HashSet<>();
        mine.forEach((p, path) -> {
            if (!now.contains(p) && path.stream().allMatch(loaded) && chests.ready(p) != ChestStore.Ready.WAITING) gone.add(p);
        });
        // Recién cargado puede faltar algo por aparecer: se suelta si falta dos veces seguidas.
        Set<BlockPos> before = missing.getOrDefault(indexer.id, Set.of());
        Set<BlockPos> dropped = new HashSet<>(gone);
        dropped.retainAll(before);
        gone.removeAll(dropped);
        if (gone.isEmpty()) missing.remove(indexer.id); else missing.put(indexer.id, gone);
        joined.forEach((p, path) -> {
            if (mine.put(p, path) == null) use(p);
        });
        drop(indexer.id, joined, dropped);
    }

    private void drop(UUID indexer, Map<BlockPos, List<ChunkKey>> joined, Set<BlockPos> dropped) {
        if (joined.isEmpty() && dropped.isEmpty()) return;
        Map<BlockPos, List<ChunkKey>> mine = known.get(indexer);
        for (BlockPos p : dropped) if (mine.remove(p) != null) unuse(p);
        repo.link(indexer, joined, dropped);
    }

    /** Roto o recogido: puesto en otro sitio empieza de cero. */
    public void removed(UUID indexer) {
        Map<BlockPos, List<ChunkKey>> mine = known.get(indexer);
        if (mine != null) drop(indexer, Map.of(), Set.copyOf(mine.keySet()));
        known.remove(indexer);
        missing.remove(indexer);
    }

    public void forget(Device indexer, BlockPos chest) {
        if (known(indexer).contains(chest)) drop(indexer.id, Map.of(), Set.of(chest));
    }

    public Set<BlockPos> known(Device indexer) {
        return Set.copyOf(known.getOrDefault(indexer.id, Map.of()).keySet());
    }

    public Seen seen(Device indexer) {
        Set<BlockPos> here = new HashSet<>();
        for (NetChests.Found f : nets.of(indexer)) here.add(f.chest());
        return new Seen(here.size(), (int) known(indexer).stream().filter(p -> !here.contains(p)).count());
    }

    private void use(BlockPos p) {
        if (users.merge(p, 1, Integer::sum) == 1) around(p).forEach(k -> byChunk.computeIfAbsent(k, x -> new HashSet<>()).add(p));
    }

    private void unuse(BlockPos p) {
        if (users.merge(p, -1, (a, b) -> a + b == 0 ? null : a + b) != null) return;
        around(p).forEach(k -> byChunk.computeIfPresent(k, (x, all) -> all.remove(p) && all.isEmpty() ? null : all));
    }

    /** Su chunk y los que toca: ahí puede estar la otra mitad de uno doble. */
    private static Set<ChunkKey> around(BlockPos p) {
        Set<ChunkKey> out = new HashSet<>(Set.of(p.chunk()));
        for (BlockPos q : p.neighbours()) out.add(q.chunk());
        return out;
    }

    // --- Qué tenían ---

    /** Se va a descargar; aún está entero. */
    public void onUnload(ChunkKey k) {
        photo(byChunk.getOrDefault(k, Set.of()).stream()
                .filter(p -> chests.ready(p) == ChestStore.Ready.YES && chests.halves(p).stream().anyMatch(h -> h.chunk().equals(k))).toList());
    }

    /** Lo mismo con uno de otro plugin, que avisa él. */
    public void onBoxUnload(BlockPos anchor) {
        photo(List.of(anchor));
    }

    /** Al apagar: el chunk de los cargados ya no avisa. */
    public void stop() {
        photo(users.keySet());
    }

    /** Apunta lo que tienen ahora los que se pueden leer; los demás se quedan como estaban. */
    public void photo(Collection<BlockPos> which) {
        Map<BlockPos, List<ItemStack>> all = new HashMap<>();
        for (BlockPos p : which) if (users.containsKey(p) && chests.ready(p) == ChestStore.Ready.YES) all.put(p, together(chests.contents(p)));
        if (!all.isEmpty()) repo.photo(all, clock.getAsLong());
    }

    /** Copias, una por objeto distinto: pasarlas a bytes es lo caro y lo hace el hilo de la base. */
    private List<ItemStack> together(List<ItemStack> contents) {
        Map<Object, Integer> amounts = new LinkedHashMap<>();
        Map<Object, ItemStack> items = new HashMap<>();
        for (ItemStack s : contents) {
            if (stacks.empty(s)) continue;
            Object k = key.apply(s);
            amounts.merge(k, s.getAmount(), Integer::sum);
            items.putIfAbsent(k, s);
        }
        List<ItemStack> out = new ArrayList<>();
        amounts.forEach((k, n) -> out.add(stacks.withAmount(items.get(k), n)));
        return out;
    }

    /** Lo último que tenían los que recuerda, sin los de {@code here}. Acaba en el hilo principal. */
    public CompletableFuture<Map<Far, List<ItemStack>>> of(Device indexer, Set<BlockPos> here) {
        Map<BlockPos, List<ChunkKey>> away = new HashMap<>(known.getOrDefault(indexer.id, Map.of()));
        away.keySet().removeAll(here);
        return repo.photos(Set.copyOf(away.keySet())).thenApplyAsync(photos -> {
            Map<Far, List<ItemStack>> out = new HashMap<>();
            photos.forEach((p, photo) -> out.put(new Far(p, away.get(p), photo.seenAt()), photo.contents()));
            return out;
        }, main);
    }
}
