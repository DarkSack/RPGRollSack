package com.sack.rpgroll.utilities.multiblock;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.ChunkKey;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Device.Standing;
import com.sack.rpgroll.utilities.device.DeviceService;
import com.sack.rpgroll.utilities.world.Front;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

/**
 * Qué controlador tiene todas sus piezas. Mandan los bloques que hay: lo que se guarda ({@code whole} en el controlador y
 * {@code of} en cada pieza) solo dice qué modelo se estaba enseñando. Nada se mira en cada tick: un cambio apunta a los
 * controladores que lo esperan y se comprueban juntos en la vuelta siguiente. Solo hilo principal.
 */
public final class Multiblocks implements DeviceService.Presence {
    /** Lleva algo si el modelo grande está puesto. */
    public static final String WHOLE = "whole";
    /** En una pieza montada, la posición de su controlador: no se dibuja. */
    public static final String OF = "of";

    /** Falta; hay otra cosa; hay una pieza que no puede usar, por su dueño o porque ya es de otra máquina. */
    public enum Need { MISSING, BLOCKED, FOREIGN }

    /** Lo que pasa fuera al cambiar una máquina. {@code pieces}, sus casillas, tengan o no pieza. */
    public interface Effects {
        /** Le toca otro modelo, o ninguno: a un controlador o a una pieza. */
        void redraw(Device d);
        /** Si, montada, un modelo grande sustituye a sus piezas. */
        boolean hides(Device controller);
        /** @param now falso si ya lo estaba y solo se cargó su chunk */
        void formed(Device controller, Set<BlockPos> pieces, boolean now);
        /** Dejó de estar entera. */
        void broken(Device controller, Set<BlockPos> pieces);
        /** Alguno de sus chunks no está cargado. */
        void waiting(Device controller);
        /** Pudo cambiar lo que le falta. */
        default void changed(Device controller) { }
        /** Alguien acaba de colocar un controlador. */
        default void placed(Player p, Device controller) { }
    }

    private record Site(Device controller, Map<BlockPos, String> cells, Set<ChunkKey> chunks) {}

    private final ChunkIndex index;
    private final Executor main;
    private final BiPredicate<Device, Device> mutual;
    private final Predicate<BlockPos> free;
    private final Effects effects;
    private final Map<UUID, Site> sites = new LinkedHashMap<>();
    private final Map<BlockPos, Set<Site>> byCell = new HashMap<>();
    private final Map<ChunkKey, Set<Site>> byChunk = new HashMap<>();
    private final Set<ChunkKey> ready = new HashSet<>();
    private final Set<Site> dirty = new LinkedHashSet<>();
    /** Piezas cargadas que dicen ser de un controlador que aún no las reclamó. */
    private final Set<Device> orphans = new LinkedHashSet<>();
    private boolean queued;

    /**
     * @param main   la cola del hilo principal
     * @param mutual si el dueño de cada uno puede usar el otro
     * @param free   si en esa posición, sin dispositivo, se podría poner una pieza
     */
    public Multiblocks(ChunkIndex index, Executor main, BiPredicate<Device, Device> mutual, Predicate<BlockPos> free, Effects effects) {
        this.index = index;
        this.main = main;
        this.mutual = mutual;
        this.free = free;
        this.effects = effects;
    }

    // ---- avisos ----

    @Override public void arrived(Device d) {
        Body body = Body.of(d.type);
        if (body == null) {
            byCell.getOrDefault(d.pos, Set.of()).forEach(this::check);
            if (d.data(OF) != null) {
                orphans.add(d);
                queue();
            }
            return;
        }
        d.standing = Standing.WAITING;
        Map<BlockPos, String> cells = body.pattern().at(d.pos, Front.face(d));
        Set<ChunkKey> chunks = new HashSet<>();
        chunks.add(d.pos.chunk());
        cells.keySet().forEach(p -> chunks.add(p.chunk()));
        Site s = new Site(d, cells, chunks);
        sites.put(d.id, s);
        cells.keySet().forEach(p -> byCell.computeIfAbsent(p, k -> new LinkedHashSet<>()).add(s));
        chunks.forEach(k -> byChunk.computeIfAbsent(k, x -> new LinkedHashSet<>()).add(s));
        check(s);
    }

    @Override public void left(Device d) {
        orphans.remove(d);
        boolean unloading = !ready.contains(d.pos.chunk());
        Site s = sites.remove(d.id);
        if (s != null) {
            drop(byCell, s.cells().keySet(), s);
            drop(byChunk, s.chunks(), s);
            dirty.remove(s);
            if (unloading) index.release(d); else apart(s);
            // Quien compartía sitio con esta puede montarse ahora
            s.cells().keySet().forEach(p -> byCell.getOrDefault(p, Set.of()).forEach(this::check));
        }
        for (Site near : List.copyOf(byCell.getOrDefault(d.pos, Set.of()))) {
            if (!unloading && near.controller().standing == Standing.WHOLE
                    && index.whole(d.pos).orElse(null) == near.controller()) become(near, Standing.INCOMPLETE);
            check(near);
        }
    }

    private static <K> void drop(Map<K, Set<Site>> from, Collection<K> keys, Site s) {
        for (K k : keys) {
            Set<Site> at = from.get(k);
            if (at == null) continue;
            at.remove(s);
            if (at.isEmpty()) from.remove(k);
        }
    }

    /** Si ya aparecieron los dispositivos de ese chunk. */
    public boolean active(ChunkKey k) {
        return ready.contains(k);
    }

    @Override public void ready(ChunkKey k) {
        ready.add(k);
        byChunk.getOrDefault(k, Set.of()).forEach(this::check);
        if (!orphans.isEmpty()) queue();
    }

    @Override public void gone(ChunkKey k) {
        ready.remove(k);
        byChunk.getOrDefault(k, Set.of()).forEach(s -> become(s, Standing.WAITING));
    }

    @Override public void placed(Player p, Device d) {
        if (sites.containsKey(d.id)) effects.placed(p, d);
    }

    /** Vuelve a mirar todos: un cambio de confianza o de acceso, o un bloque que estorbaba, no avisa a nadie. */
    public void sweep() {
        sites.values().forEach(this::check);
    }

    // ---- comprobar ----

    private void check(Site s) {
        dirty.add(s);
        queue();
    }

    private void queue() {
        if (queued) return;
        queued = true;
        main.execute(this::run);
    }

    private void run() {
        queued = false;
        // Primero las que ya estaban montadas: al cargar, una vecina a medias no les quita una pieza
        List<Site> todo = new ArrayList<>(dirty);
        dirty.clear();
        todo.sort(java.util.Comparator.comparing(s -> s.controller().data(WHOLE) == null));
        for (Site s : todo) {
            if (sites.get(s.controller().id) != s || s.controller().busy) continue;
            boolean loaded = ready.containsAll(s.chunks());
            become(s, !missing(s).isEmpty() ? Standing.INCOMPLETE : loaded ? Standing.WHOLE : Standing.WAITING);
            effects.changed(s.controller());
        }
        orphans.removeIf(this::settled);
    }

    /** Si ya se sabe de quién es esa pieza; si de nadie, vuelve a verse. */
    private boolean settled(Device piece) {
        String of = piece.data(OF);
        if (of == null) return true;
        Device whole = index.whole(piece.pos).orElse(null);
        if (whole != null && whole != piece) return true;
        BlockPos at = position(piece.pos.world(), of);
        if (at != null && !ready.contains(at.chunk())) return false;
        Device c = at == null ? null : index.at(at).orElse(null);
        Site s = c == null ? null : sites.get(c.id);
        if (s != null && s.cells().containsKey(piece.pos) && c.standing == Standing.WAITING) return false;
        piece.data(OF, null);
        effects.redraw(piece);
        return true;
    }

    private void become(Site s, Standing next) {
        Device c = s.controller();
        Standing was = c.standing;
        if (was == next) return;
        if (next == Standing.INCOMPLETE) {
            apart(s);
            c.standing = next;
            return;
        }
        c.standing = next;
        if (next == Standing.WAITING) {
            index.release(c);
            effects.waiting(c);
            return;
        }
        boolean now = c.data(WHOLE) == null;
        List<List<BlockPos>> outside = new ArrayList<>();
        Pattern pattern = Body.of(c.type).pattern();
        for (int face = 0; face < 6; face++) outside.add(pattern.outside(c.pos, Front.face(c), face));
        index.claim(c, s.cells().keySet(), outside);
        if (now) {
            c.data(WHOLE, "1");
            effects.redraw(c);
        }
        String of = effects.hides(c) ? text(c.pos) : null;
        for (BlockPos p : s.cells().keySet()) {
            Device d = index.at(p).orElseThrow(); // recién comprobado
            if (Objects.equals(of, d.data(OF))) continue;
            d.data(OF, of);
            effects.redraw(d);
        }
        effects.formed(c, s.cells().keySet(), now);
    }

    /** Suelta las piezas y, si se enseñaba entera, avisa. */
    private void apart(Site s) {
        Device c = s.controller();
        index.release(c);
        String of = text(c.pos);
        boolean shown = c.data(WHOLE) != null;
        for (BlockPos p : s.cells().keySet()) {
            Device d = index.at(p).filter(x -> of.equals(x.data(OF))).orElse(null);
            if (d == null) continue;
            d.data(OF, null);
            effects.redraw(d);
            shown = true;
        }
        if (!shown) return;
        c.data(WHOLE, null);
        effects.redraw(c);
        effects.broken(c, s.cells().keySet());
    }

    private Map<BlockPos, Need> missing(Site s) {
        Map<BlockPos, Need> out = new LinkedHashMap<>();
        s.cells().forEach((p, id) -> {
            if (!ready.contains(p.chunk())) return; // no se sabe
            Need n = need(s.controller(), p, id);
            if (n != null) out.put(p, n);
        });
        return out;
    }

    private Need need(Device c, BlockPos p, String id) {
        Device d = index.at(p).orElse(null);
        if (d == null) return free.test(p) ? Need.MISSING : Need.BLOCKED;
        if (!d.type.id().equals(id)) return Need.BLOCKED;
        if (d.busy || d.state == DeviceState.PENDING) return Need.MISSING;
        Device whole = index.whole(p).orElse(d);
        return whole != d && whole != c || !mutual.test(c, d) ? Need.FOREIGN : null;
    }

    /** Qué falta y dónde, sin lo que esté en chunks sin cargar; vacío también si no es un controlador cargado. */
    public Map<BlockPos, Need> missing(Device controller) {
        Site s = sites.get(controller.id);
        return s == null ? Map.of() : missing(s);
    }

    /** Cuántas piezas faltan de cada tipo. */
    public Map<String, Integer> missingPieces(Device controller) {
        Site s = sites.get(controller.id);
        Map<String, Integer> out = new TreeMap<>();
        if (s != null) missing(s).keySet().forEach(p -> out.merge(s.cells().get(p), 1, Integer::sum));
        return out;
    }

    /** Qué pieza va en esa casilla; null si no es de ese controlador. */
    public String piece(Device controller, BlockPos p) {
        Site s = sites.get(controller.id);
        return s == null ? null : s.cells().get(p);
    }

    private static String text(BlockPos p) {
        return p.x() + "," + p.y() + "," + p.z();
    }

    private static BlockPos position(String world, String text) {
        String[] n = text.split(",");
        try {
            return n.length != 3 ? null : new BlockPos(world, Integer.parseInt(n[0]), Integer.parseInt(n[1]), Integer.parseInt(n[2]));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
