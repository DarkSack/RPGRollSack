package com.sack.rpgroll.utilities.device;

import com.sack.rpgroll.utilities.api.UtilitiesStorage.Companion;
import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.event.DeviceBreakEvent;
import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.chest.ChestLedger;
import com.sack.rpgroll.utilities.journal.BreakPayload;
import com.sack.rpgroll.utilities.journal.Journal;
import com.sack.rpgroll.utilities.journal.JournalEntry;
import com.sack.rpgroll.utilities.journal.JournalHandler;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import com.sack.rpgroll.utilities.registry.UtilitiesRegistry;
import com.sack.rpgroll.utilities.scheduler.TickRegistry;
import com.sack.rpgroll.utilities.storage.Database;
import com.sack.rpgroll.utilities.storage.SqlWork;
import com.sack.rpgroll.utilities.store.MonitorType;
import com.sack.rpgroll.utilities.world.DetectorType;
import com.sack.rpgroll.utilities.world.Front;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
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
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Colocar y romper dispositivos. Todo corre en el hilo principal salvo la base de datos.
 * <p>
 * Por qué la rotura no duplica ni pierde contenido: desde 1.17 las entidades (ítems soltados, displays) se guardan
 * aparte de los bloques y del PDC del chunk, así que «portador ausente ⇒ ítems soltados» no es atómico. Por eso el
 * contenido nunca se suelta: vive solo en la base y viaja ligado al UUID del único ítem que se suelta. Colocar ese
 * ítem es un UPDATE condicional atómico: una copia solo puede colocarse una vez. Tras una caída, el portador y su
 * marcador (mismo chunk, guardados juntos) dicen si la rotura llegó al mundo: presentes ⇒ REVERT, ausentes ⇒ APPLY.
 */
public final class DeviceService {
    static final String KIND = "device.break";

    private final Database db;
    private final DeviceRepository repo;
    private final Journal journal;
    private final AuditLog audit;
    private final ChunkIndex index;
    private final ChunkMarkers markers;
    private final DeviceDisplays displays;
    private final UtilitiesItems items;
    private final UtilitiesRegistry registry;
    private final Stacks stacks;
    private final Executor main;
    private final TickRegistry ticks;
    private final Function<String, World> worlds;
    private final Consumer<Event> events;
    private final Consumer<Device> menuCloser;
    private BiConsumer<Player, String> notifier = (p, key) -> { };
    private Consumer<Device> activated = d -> { };
    private Consumer<Device> deactivated = d -> { };
    private ChestMoves chests = ChestMoves.NONE;
    private java.util.function.Consumer<UUID> deleted = id -> { };
    private Runnable afterImmediateSave = () -> { };
    /** Lo que las expansiones guardan con los dispositivos, por su plugin. */
    private final Map<Object, Companion> companions = new java.util.LinkedHashMap<>();
    private Presence presence = new Presence() { };
    /**
     * Filas de dispositivos ya descargados cuyo volcado falló; van en el lote de cada volcado siguiente. Solo el hilo
     * principal. Nunca contiene un dispositivo del índice: uno vivo guarda su estado en memoria, marcado como sucio.
     */
    final Map<UUID, Unsaved> unsaved = new HashMap<>();
    /** Última causa auditada de cada fila que no se pudo guardar: cada fila y causa se audita una sola vez. */
    private final Map<UUID, String> saveFailures = new HashMap<>();
    /** Dispositivos con un redibujo de modelo en la cola. Solo el hilo principal. */
    private final Set<Device> modelPending = new HashSet<>();
    /**
     * Dispositivos entre los que se movieron ítems desde el último guardado. Guardar uno sin los demás dejaría, tras una
     * caída, los mismos ítems en dos sitios o en ninguno. Solo el hilo principal.
     */
    private final Set<Device> linked = new LinkedHashSet<>();
    private long saveSeq;
    private boolean serverLoaded;

    /** {@code seq}: el volcado que la dejó aquí; uno posterior lleva una versión igual o más nueva. */
    record Unsaved(DeviceRow row, long seq) {
    }

    public DeviceService(Database db, DeviceRepository repo, Journal journal, AuditLog audit, ChunkIndex index,
            ChunkMarkers markers, DeviceDisplays displays, UtilitiesItems items, UtilitiesRegistry registry,
            Stacks stacks, Executor main, TickRegistry ticks, Function<String, World> worlds,
            Consumer<Event> events, Consumer<Device> menuCloser) {
        this.db = db;
        this.repo = repo;
        this.journal = journal;
        this.audit = audit;
        this.index = index;
        this.markers = markers;
        this.displays = displays;
        this.items = items;
        this.registry = registry;
        this.stacks = stacks;
        this.main = main;
        this.ticks = ticks;
        this.worlds = worlds;
        this.events = events;
        this.menuCloser = menuCloser;
    }

    /** Hilo principal: cómo avisar a un jugador con un texto de idioma (el plugin pone el LangManager). */
    public void notifier(BiConsumer<Player, String> notifier) {
        this.notifier = notifier;
    }

    /**
     * Hilo principal: a quién avisar cuando un dispositivo entra en juego (colocación confirmada, carga o reclamo del
     * chunk, rotura fallida) y cuando sale (empieza su rotura, se descarga su chunk, {@code evict} y {@code remove}).
     * Son los mismos puntos que el alta y la baja en el planificador. Lo usa EnergyService.
     */
    public void lifecycle(Consumer<Device> activated, Consumer<Device> deactivated) {
        this.activated = activated;
        this.deactivated = deactivated;
    }

    /**
     * Qué dispositivos hay, trabajen o no: a diferencia de {@link #lifecycle}, uno en pausa o con error sigue estando.
     * Hilo principal; cada aviso va antes que el de {@link #lifecycle}.
     */
    public interface Presence {
        /** Colocación confirmada, carga del chunk o rotura fallida; ya está en el índice. */
        default void arrived(Device d) { }
        /** Empieza su rotura, se descarga su chunk o lo saca un admin. */
        default void left(Device d) { }
        /** Ya se activaron todas las filas de ese chunk. */
        default void ready(ChunkKey k) { }
        /** Se descarga; va antes que los {@link #left} de los suyos. */
        default void gone(ChunkKey k) { }
        /** Alguien acaba de colocarlo; después de {@link #arrived}. */
        default void placed(Player p, Device d) { }
    }

    public void presence(Presence p) {
        this.presence = p;
    }

    private void leave(Device d) {
        presence.left(d);
        deactivated.accept(d);
    }

    private void appear(Device d) {
        presence.arrived(d);
        enter(d);
    }

    /**
     * Hilo principal: lo que va justo detrás de cada guardado inmediato (descarga del chunk, cierre del menú o salida,
     * rotura), encolado en el mismo hilo de la base después de la fila. El plugin pone el volcado de la carga de los
     * ítems (R12): el búfer de una estación y la reserva de su batería se guardan juntos también fuera del volcado
     * periódico, así una caída entre ambos no crea energía.
     */
    public void afterImmediateSave(Runnable r) {
        this.afterImmediateSave = r;
    }

    /** Hilo principal: {@code a} y {@code b} cambiaron en el mismo movimiento; se guardan en la misma transacción. */
    public void moved(Device a, Device b) {
        linked.add(a);
        linked.add(b);
    }

    /** Lo movido en los cofres del juego, que se guarda en la misma transacción que las máquinas. Solo hilo principal. */
    public interface ChestMoves {
        ChestMoves NONE = new ChestMoves() {
            @Override public boolean pending() { return false; }
            @Override public List<ChestLedger.Row> take() { return List.of(); }
            @Override public void saved(List<ChestLedger.Row> rows) { }
            @Override public void failed(List<ChestLedger.Row> rows) { }
        };

        boolean pending();
        /** Lo pendiente, también lo que falló antes. */
        List<ChestLedger.Row> take();
        void saved(List<ChestLedger.Row> rows);
        void failed(List<ChestLedger.Row> rows);
    }

    /** Recibe el id de cada dispositivo borrado del todo, cuando la base ya no lo tiene. */
    public void onDeleted(java.util.function.Consumer<UUID> deleted) {
        this.deleted = deleted;
    }

    public void chests(ChestMoves moves) {
        this.chests = moves;
    }

    /** Lo de una expansión, en la misma transacción que los dispositivos ({@link #moved}); null lo quita. Solo hilo principal. */
    public void companion(Object owner, Companion c) {
        if (c == null) companions.remove(owner); else companions.put(owner, c);
    }

    /** Hilo principal: ese dispositivo cambió junto con algo de un acompañante. */
    public void moved(Device d) {
        linked.add(d);
    }

    /** Hilo principal: guarda ya los de {@link #moved} con lo de los cofres. */
    public void flushMoves() {
        saveImmediately(takeLinked());
    }

    /** Hilo principal: el volcado periódico ya lleva todo lo sucio en un lote. */
    public void unlinkAll() {
        linked.clear();
    }

    /** Las filas pendientes de {@link #linked}, ya dadas por guardadas (si falla, {@link #save} lo deshace). */
    private List<DeviceRow> takeLinked() {
        List<DeviceRow> rows = new ArrayList<>();
        for (Device d : linked) {
            if (d.unsaved() && !d.busy && index.byId(d.id).orElse(null) == d) {
                rows.add(d.toFlushRow());
                d.clearChanged();
            }
        }
        linked.clear();
        return rows;
    }

    /**
     * Alta en el planificador y en la red. PAUSED y ERROR se quedan fuera de los dos (el planificador ya los rechaza),
     * así la pausa de un admin y el ERROR de un tick sobreviven a recargar el chunk también para la energía.
     */
    private void enter(Device d) {
        d.stateChanged = () -> redrawModel(d);
        ticks.register(d);
        if (d.state != DeviceState.PAUSED && d.state != DeviceState.ERROR) {
            activated.accept(d);
        }
    }

    /** Tras cambiar el aspecto con {@code /rpgu reload}: redibuja los dispositivos cargados de esos tipos. */
    public void redraw(java.util.Set<String> typeIds) {
        if (typeIds.isEmpty()) return;
        index.all().stream().filter(d -> typeIds.contains(d.type.id())).forEach(this::redrawModel);
    }

    /**
     * El modelo sigue al estado: un redibujo por dispositivo y vuelta de la cola. Lo que ya no está en juego se salta,
     * porque buscar su display volvería a cargar el chunk; su modelo se corrige en la próxima carga.
     */
    private void redrawModel(Device d) {
        if (modelPending.add(d)) {
            main.execute(() -> {
                modelPending.remove(d);
                if (!d.busy && index.byId(d.id).orElse(null) == d) {
                    displays.update(d);
                    // Parado del todo ya no se tickea: sin esto, su señal se quedaría dada
                    if (d.state == DeviceState.PAUSED || d.state == DeviceState.ERROR) {
                        if (d.type instanceof DetectorType t) t.silence(d);
                        if (d.type instanceof MonitorType t) t.silence(d);
                    }
                }
            });
        }
    }

    /**
     * Hilo principal: pausa de un admin. Sale del planificador y de la red; setState lo marca sucio. Con una rotura en
     * curso no hace nada: el dispositivo ya salió y {@code finishBreak} lo quita.
     */
    public void pause(Device d) {
        if (d.busy) return;
        d.setState(DeviceState.PAUSED);
        ticks.unregister(d.id);
        deactivated.accept(d);
    }

    /**
     * Hilo principal: fin de la pausa de un admin (vuelve a OFF, al planificador y a la red). Con una rotura en curso no
     * hace nada: volvería al planificador y a la red y se quedaría ahí de fantasma.
     */
    public void resume(Device d) {
        if (d.busy) return;
        d.setState(DeviceState.OFF);
        enter(d);
    }

    /**
     * El portador ya está puesto por el juego; aquí nace el dispositivo. Con {@code boundId} es un ítem de un
     * dispositivo roto: su contenido ya está en la base y solo se le da posición.
     * <p>
     * La base puede ir hasta un volcado por delante del mundo (una caída que no guardó el chunk): una fila que dice
     * estar en P cuando el evento de colocar acaba de comprobar que P estaba libre es obsoleta y pasa a forma de ítem
     * en la misma transacción. Y un ítem ligado cuya fila está en otra posición Q solo se confisca si en Q de verdad
     * está el portador (ver {@link #isStale}); si no, se re-liga a P.
     */
    public void place(Player p, Block block, DeviceType type, UUID boundId) {
        place(p, block, type, boundId, Front.has(type) ? Front.looking(type, p.getYaw(), p.getPitch()) : 0);
    }

    /** @param front hacia dónde mira, si es de los que tienen frente */
    public void place(Player p, Block block, DeviceType type, UUID boundId, int front) {
        // Un ítem de una versión con otro portador: sin esto, al confirmar volvería el ítem y el bloque se quedaría.
        if (block.getType() != type.carrier()) {
            block.setType(type.carrier(), false);
        }
        BlockPos pos = BlockPos.of(block);
        UUID id = boundId == null ? UUID.randomUUID() : boundId;
        Device d = new Device(id, type, pos, p.getUniqueId(), "TRUSTED", DeviceState.PENDING,
                new HashMap<>(), new DeviceInventory(type.inventorySize(), stacks));
        if (Front.has(type)) {
            Front.set(d, front);
        }
        // Con boundId el UUID puede ser el de un dispositivo vivo (una copia): ni índice ni display hasta confirmar.
        if (boundId == null) {
            index.put(d);
            displays.spawn(d);
        }
        markers.put(block.getChunk(), pos, d.id, type.id(), d.owner);
        CompletableFuture<DeviceRepository.Placement> write;
        if (boundId == null) {
            DeviceRow r = d.toRow();
            write = repo.placeNew(new DeviceRow(r.id(), r.type(), r.pos(), r.owner(), r.access(), DeviceState.OFF,
                    r.dataJson(), r.broken(), r.inventory(), r.fluids(), r.bins(), r.absorbed()));
        } else {
            write = repo.placeBound(boundId, pos, d.owner);
        }
        write.whenComplete((pl, ex) -> main.execute(() -> {
            if (ex != null) {
                failPlace(p, block, type, d, boundId != null, ex);
                return;
            }
            pl.stale().forEach(s -> audit.record(p.getName(), "device.stale-row", s.toString(), pos.toString()));
            if (pl.row().isPresent()) {
                confirmPlace(p, block, type, d, pl.row().get(), boundId != null);
            } else {
                rescueBound(p, block, type, d);
            }
        }));
    }

    /**
     * La base confirmó la colocación. Solo entra en el índice y el planificador si el portador sigue ahí; si el chunk
     * se descargó, la fila se queda como está y la próxima carga lo concilia (con portador se activa, sin él queda
     * rota): devolver el ítem ahí duplicaría el dispositivo, porque portador y marcador pueden seguir en el disco.
     */
    private void confirmPlace(Player p, Block block, DeviceType type, Device d, DeviceRow row, boolean bound) {
        if (!block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)) {
            if (index.byId(d.id).orElse(null) == d) {
                index.remove(d.id);
            }
            return;
        }
        if (block.getType() != type.carrier()) { // el portador desapareció mientras la base confirmaba
            if (!bound) {
                index.remove(d.id);
                displays.remove(d);
            }
            ChunkMarkers.Marker m = markers.read(block.getChunk()).get(d.pos);
            if (m != null && m.id().equals(d.id)) {
                markers.remove(block.getChunk(), d.pos);
            }
            // El ítem se devuelve solo cuando la base deshizo la colocación: nunca hay fila colocada e ítem a la vez.
            CompletableFuture<Boolean> undo = bound ? repo.recoverToItemForm(row)
                    : repo.delete(d.id).thenApply(v -> true);
            undo.whenComplete((ok, ex) -> main.execute(() -> {
                if (ex == null && ok) {
                    giveBack(p, block, bound ? boundItem(d) : items.create(type, 1));
                }
                audit.record(p.getName(), "device.place.failed", d.id.toString(),
                        ex == null ? "sin portador al confirmar" : String.valueOf(ex));
            }));
            return;
        }
        if (index.byId(d.id).filter(x -> x != d).isPresent()) {
            return; // una recarga del chunk ya lo activó desde la fila
        }
        Device live = bound ? Device.fromRow(row, type, stacks) : d;
        live.state = DeviceState.OFF;
        if (bound && Front.has(type)) {
            Front.set(live, Front.face(d)); // mira hacia donde se puso ahora
        }
        index.put(live);
        appear(live);
        if (bound) {
            displays.spawn(live);
        }
        presence.placed(p, live);
    }

    /** La base no confirmó nada: se quita lo puesto y se devuelve el ítem; sin riesgo de duplicado. */
    private void failPlace(Player p, Block block, DeviceType type, Device d, boolean bound, Throwable ex) {
        if (!bound) {
            index.remove(d.id);
            displays.remove(d);
        }
        markers.remove(block.getChunk(), d.pos);
        block.setType(Material.AIR);
        giveBack(p, block, bound ? boundItem(d) : items.create(type, 1));
        if (p.isOnline()) {
            notifier.accept(p, "place.failed");
        }
        audit.record(p.getName(), "device.place.failed", d.id.toString(), String.valueOf(ex));
    }

    /** Ítem ligado al dispositivo; con energía lleva la carga en la lore (sin ella, el ítem de siempre). */
    private ItemStack boundItem(Device d) {
        return d.type.energy() == null ? items.createBound(d.type, d.id)
                : items.createBound(d.type, d.id, com.sack.rpgroll.utilities.api.EnergySpec.stored(d));
    }

    private static void giveBack(Player p, Block block, ItemStack back) {
        if (p.isOnline()) {
            p.getInventory().addItem(back).values()
                    .forEach(left -> block.getWorld().dropItemNaturally(block.getLocation(), left));
        } else {
            block.getWorld().dropItemNaturally(block.getLocation(), back);
        }
    }

    /**
     * Una copia: se retira sin devolver nada. Si el chunk se descargó durante la verificación no se carga a la fuerza:
     * portador y marcador siguen en el disco y la próxima carga lo reclama (y vuelve a verificar).
     */
    private void rejectCopy(Player p, Block block, Device d) {
        if (!block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)) {
            return;
        }
        markers.remove(block.getChunk(), d.pos);
        block.setType(Material.AIR);
        audit.record(p.getName(), "device.copy-rejected", d.id.toString(), d.pos.toString());
    }

    /** Ítem ligado cuya fila no está en forma de ítem: copia de verdad, o fila obsoleta en otra posición. */
    private void rescueBound(Player p, Block block, DeviceType type, Device d) {
        repo.loadById(d.id).whenComplete((r, ex) -> main.execute(() -> {
            if (ex != null) {
                failPlace(p, block, type, d, true, ex);
                return;
            }
            BlockPos q = r.map(DeviceRow::pos).orElse(null);
            if (q == null) { // el UUID no existe
                rejectCopy(p, block, d);
                return;
            }
            isStale(d.id, q, type).thenAccept(stale -> {
                if (!stale) {
                    rejectCopy(p, block, d);
                    return;
                }
                repo.rebind(d.id, q, d.pos, d.owner).whenComplete((row, ex2) -> main.execute(() -> {
                    if (ex2 != null) {
                        failPlace(p, block, type, d, true, ex2);
                    } else if (row.isPresent()) {
                        audit.record(p.getName(), "device.stale-row", d.id.toString(), q + " -> " + d.pos);
                        confirmPlace(p, block, type, d, row.get(), true);
                    } else {
                        rejectCopy(p, block, d); // la fila se movió mientras tanto
                    }
                }));
            });
        }));
    }

    /**
     * Hilo principal, y el futuro se completa en él. true si la fila de {@code id} que dice estar en {@code q} es
     * obsoleta: en {@code q} no está el portador de {@code type} (ni el dispositivo vivo). Carga el chunk de {@code q}
     * con {@code getChunkAtAsync}. Sin el mundo de {@code q} no se puede verificar: false (se trata como copia).
     * <p>
     * Un portador sin el marcador del mismo id también cuenta como presente: la carga del chunk activa una fila con
     * portador aunque falte el marcador (ver {@link Reconciler#plan}), y re-ligarla dejaría el mismo id vivo en dos
     * sitios.
     */
    public CompletableFuture<Boolean> isStale(UUID id, BlockPos q, DeviceType type) {
        World w = worlds.apply(q.world());
        if (w == null) {
            return CompletableFuture.completedFuture(false);
        }
        CompletableFuture<Boolean> out = new CompletableFuture<>();
        w.getChunkAtAsync(q.x() >> 4, q.z() >> 4).whenComplete((c, ex) -> main.execute(() -> {
            if (ex != null) {
                out.complete(false);
                return;
            }
            boolean live = index.byId(id).filter(x -> q.equals(x.pos)).isPresent();
            out.complete(!live && w.getBlockAt(q.x(), q.y(), q.z()).getType() != type.carrier());
        }));
        return out;
    }

    /**
     * Saca enteras esas ranuras de un dispositivo cargado y lo guarda ya; null si no está cargado o se está rompiendo. Hilo principal.
     * Lo escondido de una máquina en marcha se saca así y no de la base: el próximo guardado lo volvería a escribir.
     */
    public List<ItemStack> takeSlots(UUID id, Set<Integer> slots) {
        Device d = index.byId(id).orElse(null);
        // Una rotura en curso ya hizo su instantánea: sacar ahora duplicaría lo sacado al colocar el ítem.
        if (d == null || d.busy || d.state == DeviceState.PENDING) {
            return null;
        }
        List<ItemStack> out = new ArrayList<>();
        for (int slot : slots) {
            if (slot < 0 || slot >= d.inventory.size()) continue;
            ItemStack it = d.inventory.extract(slot, Integer.MAX_VALUE, false);
            if (it != null && it.getAmount() > 0) out.add(it); // vacía: air(), cantidad 0
        }
        if (!out.isEmpty()) {
            d.dirty = true;
            saveNow(d); // si cae antes del volcado, la base no debe volver a tenerlo
        }
        return out;
    }

    /** Si ahí hay un dispositivo de una expansión que no está en este arranque: no aparece, pero su marca sigue. */
    public boolean dormant(BlockPos p) {
        World w = worlds.apply(p.world());
        if (w == null || !w.isChunkLoaded(p.x() >> 4, p.z() >> 4)) return false;
        ChunkMarkers.Marker m = markers.read(w.getBlockAt(p.x(), p.y(), p.z()).getChunk()).get(p);
        return m != null && registry.get(m.type()).isEmpty();
    }

    /** Si se le puede hacer algo ahora: en juego y sin una rotura o una colocación en curso. */
    public boolean ready(Device d) {
        return !d.busy && d.state != DeviceState.PENDING && index.byId(d.id).orElse(null) == d;
    }

    /**
     * Hilo principal: la misma pieza con otro tipo del mismo portador y al menos los mismos huecos, sin tocar el bloque. Mientras la base
     * confirma está fuera de juego, como en una rotura; si falla, sigue como estaba. Acaba en el hilo principal.
     */
    public CompletableFuture<Void> retype(Device d, DeviceType to) {
        if (!ready(d)) return CompletableFuture.failedFuture(new IllegalStateException("ocupado"));
        if (linked.contains(d)) { // sus ítems pueden estar a medias con el vecino: antes, como en la rotura
            saveImmediately(takeLinked());
        }
        d.busy = true;
        ticks.unregister(d.id);
        leave(d);
        menuCloser.accept(d);
        DeviceRow r = d.toRow();
        DeviceRow row = new DeviceRow(r.id(), to.id(), r.pos(), r.owner(), r.access(), r.state(), r.dataJson(), r.broken(), r.inventory(),
                r.fluids(), r.bins(), r.absorbed());
        CompletableFuture<Void> done = new CompletableFuture<>();
        repo.retype(row).whenComplete((v, ex) -> main.execute(() -> {
            d.busy = false;
            boolean here = index.byId(d.id).orElse(null) == d; // si un admin lo sacó mientras tanto, no vuelve
            if (ex != null) {
                if (here) {
                    appear(d);
                    redrawModel(d);
                }
                done.completeExceptionally(ex);
                return;
            }
            unsaved.remove(d.id);
            if (here) {
                index.remove(d.id);
                World w = worlds.apply(d.pos.world());
                if (w != null && w.isChunkLoaded(d.pos.x() >> 4, d.pos.z() >> 4)) { // si no, la próxima carga lee el tipo nuevo
                    Device now = Device.fromRow(row, to, stacks);
                    markers.put(w.getBlockAt(d.pos.x(), d.pos.y(), d.pos.z()).getChunk(), d.pos, d.id, to.id(), d.owner);
                    displays.remove(d);
                    index.put(now);
                    displays.spawn(now);
                    appear(now);
                }
            }
            done.complete(null);
        }));
        afterImmediateSave.run();
        return done;
    }

    /** true si empezó la rotura (el resto es asíncrono); false si no se pudo (ocupado, pendiente o cancelado). */
    public boolean breakDevice(Device d, Player actorOrNull) {
        if (d.busy || d.state == DeviceState.PENDING) {
            return false;
        }
        var ev = new DeviceBreakEvent(actorOrNull, d);
        events.accept(ev);
        if (ev.isCancelled()) {
            return false;
        }
        if (linked.contains(d)) { // antes que la rotura, en el mismo hilo de la base: sus ítems pueden estar en el vecino
            saveImmediately(takeLinked());
        }
        d.busy = true;
        ticks.unregister(d.id);
        leave(d);
        menuCloser.accept(d);
        if (d.type.plainDrop()) {
            breakPlain(d, actorOrNull);
            return true;
        }
        DeviceRow row = d.toRow();
        String payload = new BreakPayload(d.id, d.pos, d.type.id(), d.owner).toJson();
        db.transaction(c -> {
            long id = journal.begin(c, KIND, payload);
            DeviceRepository.toItemForm(c, row);
            return id;
        }).whenComplete((jid, ex) -> {
            // Solo para la prueba de caída de docs/utilities/QA.md: muere con el diario escrito y el mundo intacto.
            if (ex == null && Boolean.getBoolean("rpgu.test.haltAfterJournal")) Runtime.getRuntime().halt(1);
            main.execute(() -> {
                if (ex == null) {
                    finishBreak(d, jid);
                } else {
                    d.busy = false;
                    if (index.byId(d.id).orElse(null) == d) { // un evict durante la rotura no lo resucita
                        appear(d);
                        redrawModel(d); // la rotura en curso pudo saltarse uno pendiente
                    }
                    audit.record(actorOrNull == null ? "-" : actorOrNull.getName(), "device.break.failed",
                            d.id.toString(), String.valueOf(ex));
                }
            });
        });
        afterImmediateSave.run();
        return true;
    }

    /**
     * Sin contenido que proteger no hace falta el diario: primero se borra la fila y solo entonces se toca el mundo.
     * Una caída entre medias deja portador y marcador sin fila, y la carga del chunk la vuelve a crear (no se pierde
     * ni se duplica nada). Sale un ítem normal que se apila; en creativo nada, como con un bloque.
     */
    private void breakPlain(Device d, Player actorOrNull) {
        String actor = actorOrNull == null ? "-" : actorOrNull.getName();
        repo.delete(d.id).whenComplete((v, ex) -> main.execute(() -> {
            if (ex != null) {
                d.busy = false;
                if (index.byId(d.id).orElse(null) == d) {
                    appear(d);
                    redrawModel(d);
                }
                audit.record(actor, "device.break.failed", d.id.toString(), String.valueOf(ex));
                return;
            }
            index.remove(d.id);
            forget(d.id);
            World w = worlds.apply(d.pos.world());
            if (w == null) { // el mundo se descargó: portador y marcador se quedan y su carga recrea la fila
                return;
            }
            Block b = w.getBlockAt(d.pos.x(), d.pos.y(), d.pos.z());
            displays.remove(d);
            b.setType(Material.AIR);
            markers.remove(b.getChunk(), d.pos);
            if (actorOrNull == null || actorOrNull.getGameMode() != GameMode.CREATIVE) {
                w.dropItemNaturally(new Location(w, d.pos.x(), d.pos.y(), d.pos.z()), items.create(d.type, 1));
            }
            audit.record(actor, "device.break", d.id.toString(), d.pos.toString());
        }));
    }

    private void finishBreak(Device d, long jid) {
        World w = worlds.apply(d.pos.world());
        if (w == null) { // el mundo se descargó: el diario sigue pending y se reconcilia luego
            d.busy = false;
            return;
        }
        Block b = w.getBlockAt(d.pos.x(), d.pos.y(), d.pos.z());
        Location at = new Location(w, d.pos.x(), d.pos.y(), d.pos.z());
        displays.remove(d);
        b.setType(Material.AIR);
        markers.remove(b.getChunk(), d.pos);
        // El contenido NO se suelta: sigue en la base, ligado al UUID del ítem.
        w.dropItemNaturally(at, boundItem(d));
        index.remove(d.id);
        forget(d.id);
        journal.applied(jid).exceptionally(ex -> {
            audit.record("-", "device.break.cleanup-failed", d.id.toString(), String.valueOf(ex));
            return null;
        });
    }

    /**
     * Hilo principal. Saca un dispositivo del juego sin tocar la base: planificador, índice, menús y, en su sitio,
     * display y marcador (el del mismo id) y, solo si lo que hay es el portador de {@code type}, el bloque. Un bloque
     * ajeno (algo que un jugador construyó donde ya no había portador) no se toca; con {@code type == null} (la
     * expansión no está) tampoco. {@code pos} puede ser null (forma de ítem): no hay mundo. También lo quita de
     * {@link #unsaved}: un volcado posterior no debe resucitar nada suyo.
     */
    public void evict(UUID id, BlockPos pos, UUID owner, DeviceType type) {
        Device live = index.byId(id).orElse(null);
        if (live != null) {
            ticks.unregister(id);
            leave(live);
            menuCloser.accept(live);
        }
        World w = pos == null ? null : worlds.apply(pos.world());
        if (w != null) {
            Block b = w.getBlockAt(pos.x(), pos.y(), pos.z());
            ChunkMarkers.Marker m = markers.read(b.getChunk()).get(pos);
            if (live != null || m != null && m.id().equals(id)) {
                displays.remove(live != null ? live : ghost(id, type, pos, owner));
                if (type != null && b.getType() == type.carrier()) {
                    b.setType(Material.AIR);
                }
                if (m != null && m.id().equals(id)) {
                    markers.remove(b.getChunk(), pos);
                }
            }
        }
        index.remove(id);
        forget(id);
    }

    /**
     * Hilo principal. Eliminar de verdad ({@code /rpgu machine remove} y el menú de admin): lo saca del juego y borra
     * su fila; el contenido se destruye. Quien llama lo audita.
     */
    public CompletableFuture<Void> remove(UUID id, BlockPos pos, UUID owner, DeviceType type) {
        evict(id, pos, owner, type);
        return repo.delete(id).thenRun(() -> main.execute(() -> deleted.accept(id)));
    }

    /** El dispositivo dejó de existir como tal (eliminado o roto): nada suyo queda pendiente de volcar. */
    private void forget(UUID id) {
        unsaved.remove(id);
        saveFailures.remove(id);
    }

    /** Solo para localizar su display (por id y posición). */
    private Device ghost(UUID id, DeviceType type, BlockPos pos, UUID owner) {
        return new Device(id, type, pos, owner, "TRUSTED", DeviceState.OFF, new HashMap<>(),
                new DeviceInventory(0, stacks));
    }

    /** Portador, display y marcador que quedaron en P tras colocarse el ítem en otro sitio; no suelta nada. */
    private void dropStale(BreakPayload p, DeviceType type, Block b) {
        ChunkMarkers.Marker m = markers.read(b.getChunk()).get(p.pos());
        if (m != null && m.id().equals(p.deviceId())) {
            displays.remove(ghost(p.deviceId(), type, p.pos(), p.owner()));
            b.setType(Material.AIR);
            markers.remove(b.getChunk(), p.pos());
        }
        index.byId(p.deviceId()).filter(x -> p.pos().equals(x.pos)).ifPresent(x -> {
            index.remove(x.id);
            ticks.unregister(x.id);
            leave(x);
        });
    }

    public void registerJournalHandlers(Journal j) {
        j.register(new JournalHandler() {
            @Override public String kind() { return KIND; }

            @Override public Outcome reconcile(JournalEntry e) {
                BreakPayload p = BreakPayload.fromJson(e.payload());
                World w = worlds.apply(p.pos().world());
                DeviceType type = registry.get(p.type()).orElse(null);
                if (w == null || type == null) {
                    return Outcome.RETRY_LATER;
                }
                Block b = w.getBlockAt(p.pos().x(), p.pos().y(), p.pos().z());
                ChunkMarkers.Marker m = markers.read(b.getChunk()).get(p.pos());
                if (b.getType() == type.carrier() && m != null && m.id().equals(p.deviceId())) {
                    // La marca del diario va encadenada a la escritura: si falla, la entrada sigue pending. Por eso
                    // se marca aquí y se devuelve RETRY_LATER (Journal no marca ni cuenta nada).
                    // Si la fila ya no está en forma de ítem: o la reclamó la carga del chunk (ya está en P, nada que
                    // hacer) o el UUID se colocó en otro sitio y se limpia lo sobrante de P.
                    repo.restorePosition(p.deviceId(), p.pos()).thenCompose(n -> n > 0 ? journal.reverted(e.id())
                            : repo.loadById(p.deviceId()).thenCompose(r -> r.map(DeviceRow::pos)
                                    .filter(p.pos()::equals).isPresent() ? journal.reverted(e.id())
                                    : CompletableFuture.runAsync(() -> dropStale(p, type, b), main)
                                            .thenCompose(v -> journal.applied(e.id()))));
                    return Outcome.RETRY_LATER;
                }
                return Outcome.APPLY; // la fila ya está en forma de ítem: no hay nada que borrar
            }
        });
    }

    private static ChunkKey key(Chunk chunk) {
        return new ChunkKey(chunk.getWorld().getName(), chunk.getX(), chunk.getZ());
    }

    /** Hilo principal: lee las filas del chunk y, de vuelta aquí, aplica {@link Reconciler#plan}. */
    public void onChunkLoad(Chunk chunk) {
        ChunkKey k = key(chunk);
        repo.loadChunk(k).whenComplete((rows, ex) -> main.execute(() -> {
            if (ex != null) {
                audit.record("-", "device.load.failed", k.toString(), String.valueOf(ex));
                return;
            }
            if (chunk.isLoaded()) { // si se descargó mientras tanto, la próxima carga lo repite
                applyPlan(chunk, rows);
                presence.ready(k);
            }
        }));
    }

    /** Hilo principal: un chunk recién generado no tiene dispositivos, pero una máquina de al lado puede ocuparlo. */
    public void onNewChunk(Chunk chunk) {
        presence.ready(key(chunk));
    }

    /**
     * Hilo principal, en {@code ServerLoadEvent}: todos los plugins ya habilitaron y registraron sus tipos, así que
     * ahora se recorren los chunks ya cargados (no lanzan ChunkLoadEvent).
     */
    public void onServerLoaded(List<World> worlds) {
        serverLoaded = true;
        loadAll(worlds);
    }

    /**
     * Hilo principal: una expansión registró un tipo. Después de {@link #onServerLoaded} sus chunks ya cargados no
     * volverán a cargarse, así que se recorren otra vez; {@code applyPlan} no repite lo ya activo.
     */
    public void onTypeRegistered(List<World> worlds) {
        if (serverLoaded) {
            loadAll(worlds);
        }
    }

    private void loadAll(List<World> worlds) {
        for (World w : worlds) {
            for (Chunk c : w.getLoadedChunks()) {
                onChunkLoad(c);
            }
        }
    }

    /**
     * Hilo principal: guarda ya un dispositivo (al cerrar su menú o salir el jugador con él abierto), para que lo que
     * se movió en el menú no espere al volcado periódico, junto con los de {@link #moved}. Instantánea aquí (limpia
     * {@code dirty}), como el volcado.
     */
    public void saveNow(Device d) {
        if (!d.unsaved() && !linked.contains(d) || d.busy || index.byId(d.id).orElse(null) != d) {
            return;
        }
        linked.add(d);
        saveImmediately(takeLinked());
    }

    /**
     * Hilo principal, cada segundo: guarda ya los que recogieron algo del mundo o de un cofre, con los de {@link #moved}. Lo
     * recogido no espera al volcado: una caída lo perdería.
     */
    public void saveAbsorbed() {
        List<Device> pending = index.all().stream().filter(d -> d.absorbing() && !d.busy).toList();
        if (pending.isEmpty() && !chests.pending()) return;
        linked.addAll(pending);
        saveImmediately(takeLinked());
    }

    private void applyPlan(Chunk chunk, List<DeviceRow> rows) {
        Map<BlockPos, ChunkMarkers.Marker> found = markers.read(chunk);
        Map<BlockPos, DeviceType> types = new HashMap<>();
        // Fuera del plan: lo ya cargado (una rotura en curso, una carga repetida, una colocación en vuelo en esa
        // posición) y los tipos sin registrar (su expansión no está): sin conocer el portador se tomaría por ausente
        // y se borraría lo que no toca.
        Map<BlockPos, ChunkMarkers.Marker> candidates = new HashMap<>();
        found.forEach((p, m) -> registry.get(m.type()).filter(t -> index.at(p).isEmpty()).ifPresent(t -> {
            candidates.put(p, m);
            types.put(p, t);
        }));
        List<DeviceRow> live = new ArrayList<>();
        for (DeviceRow r : rows) {
            Optional<DeviceType> t = registry.get(r.type());
            if (t.isPresent() && index.byId(r.id()).isEmpty() && index.at(r.pos()).isEmpty()) {
                live.add(r);
                types.put(r.pos(), t.get());
            }
        }
        World w = chunk.getWorld();
        Reconciler.ReconcilePlan plan = Reconciler.plan(candidates, live,
                p -> w.getBlockAt(p.x(), p.y(), p.z()).getType() == types.get(p).carrier());
        // Cada elemento aparte: una fila corrupta se anota y no bloquea el resto del chunk.
        plan.activate().forEach(r -> each(r.id(), () -> activate(chunk, r, types.get(r.pos()), found.get(r.pos()))));
        // Fuera del índice; el contenido sigue en la base y la próxima carga vuelve a mirar el portador.
        plan.markBroken().forEach(r -> each(r.id(), () -> {
            displays.remove(ghost(r.id(), types.get(r.pos()), r.pos(), r.owner()));
            repo.setBroken(r.id(), r.pos(), true);
        }));
        plan.dropMarkers().forEach(p -> each(found.get(p).id(), () -> {
            ChunkMarkers.Marker m = found.get(p);
            displays.remove(ghost(m.id(), types.get(p), p, m.owner()));
            markers.remove(chunk, p);
        }));
        plan.recreateRows().forEach((p, m) -> each(m.id(), () -> claim(chunk, p, m, types.get(p))));
    }

    private void each(UUID id, Runnable step) {
        try {
            step.run();
        } catch (RuntimeException e) {
            audit.record("-", "device.load.failed", id.toString(), String.valueOf(e));
        }
    }

    private void activate(Chunk chunk, DeviceRow r, DeviceType type, ChunkMarkers.Marker marker) {
        Unsaved u = unsaved.remove(r.id()); // la base tiene una versión vieja: manda la que no se pudo guardar
        // ...salvo posición y dueño, que manda la base: un re-ligado de fila obsoleta pudo cambiarlos.
        DeviceRow src = u == null ? r : new DeviceRow(r.id(), r.type(), r.pos(), r.owner(), u.row().access(),
                u.row().state(), u.row().dataJson(), r.broken(),
                u.row().inventory() != null ? u.row().inventory() : r.inventory(),
                u.row().fluids() != null ? u.row().fluids() : r.fluids(), u.row().bins() != null ? u.row().bins() : r.bins(), List.of());
        Device d = Device.fromRow(src, type, stacks);
        d.dirty = u != null;
        d.inventory.setChanged(u != null && u.row().inventory() != null);
        d.fluids.setChanged(u != null && u.row().fluids() != null);
        d.bins.setChanged(u != null && u.row().bins() != null);
        if (u != null) d.absorbed(u.row().absorbed());
        if (r.broken()) { // volvió el portador: deja de contar como rota
            repo.setBroken(r.id(), r.pos(), false);
        }
        if (marker == null || !marker.id().equals(d.id)) {
            markers.put(chunk, d.pos, d.id, type.id(), d.owner);
        }
        displays.ensureOne(d);
        index.put(d);
        appear(d);
    }

    /**
     * Ver {@link DeviceRepository#claim}. Si la fila está en otra posición Q, antes de confiscar se mira Q ({@link
     * #isStale}): con portador en Q es una copia y se retira sin soltar nada; sin él, la fila es obsoleta y se re-liga.
     */
    private void claim(Chunk chunk, BlockPos p, ChunkMarkers.Marker m, DeviceType type) {
        repo.claim(m.id(), p, m.type(), m.owner()).whenComplete((c, ex) -> main.execute(() -> {
            if (ex != null) {
                audit.record("-", "device.claim.failed", m.id().toString(), String.valueOf(ex));
                return;
            }
            if (c.kind() != DeviceRepository.Claim.Kind.COPY) {
                activateClaimed(chunk, p, m, type, c.row());
                return;
            }
            BlockPos q = c.row().pos();
            isStale(m.id(), q, type).thenAccept(stale -> {
                if (!stale) {
                    if (stillMarked(chunk, p, m)) {
                        dropStale(new BreakPayload(m.id(), p, m.type(), m.owner()), type,
                                chunk.getWorld().getBlockAt(p.x(), p.y(), p.z()));
                        audit.record("-", "device.copy-rejected", m.id().toString(), p.toString());
                    }
                    return;
                }
                repo.rebind(m.id(), q, p, m.owner()).whenComplete((row, ex2) -> main.execute(() -> {
                    if (ex2 != null) {
                        audit.record("-", "device.claim.failed", m.id().toString(), String.valueOf(ex2));
                    } else if (row.isPresent()) {
                        audit.record("-", "device.stale-row", m.id().toString(), q + " -> " + p);
                        activateClaimed(chunk, p, m, type, row.get());
                    } // si la fila se movió mientras tanto, la próxima carga vuelve a reclamar
                }));
            });
        }));
    }

    /** Lo reclamado ya está en la base; si el chunk se descargó, la próxima carga lo activa como fila. */
    private void activateClaimed(Chunk chunk, BlockPos p, ChunkMarkers.Marker m, DeviceType type, DeviceRow row) {
        if (stillMarked(chunk, p, m) && index.byId(m.id()).isEmpty()) {
            activate(chunk, row, type, markers.read(chunk).get(p));
        }
    }

    /** El chunk sigue cargado y el marcador de {@code p} sigue siendo el mismo (el sitio no cambió mientras tanto). */
    private boolean stillMarked(Chunk chunk, BlockPos p, ChunkMarkers.Marker m) {
        if (!chunk.isLoaded()) {
            return false;
        }
        ChunkMarkers.Marker now = markers.read(chunk).get(p);
        return now != null && now.id().equals(m.id());
    }

    /**
     * Hilo principal: vuelca en una transacción lo sucio del chunk (y lo de {@link #moved}) y lo saca del índice y del planificador. Los
     * ocupados (rotura en curso) se quedan: su fila va a forma de ítem y {@code finishBreak} los saca.
     */
    public void onChunkUnload(Chunk chunk) {
        presence.gone(key(chunk));
        List<Device> leaving = index.in(key(chunk)).stream().filter(d -> !d.busy).toList();
        // Fila completa (con inventario): un dispositivo que sale del índice no restaura `changed` si falla un
        // volcado anterior suyo, así que esta instantánea debe cubrir el inventario pendiente.
        List<DeviceRow> dirty = new ArrayList<>(leaving.stream().filter(Device::unsaved)
                .map(Device::toRow).toList());
        leaving.forEach(d -> {
            index.remove(d.id);
            ticks.unregister(d.id);
            leave(d);
        });
        if (leaving.isEmpty()) {
            if (!unsaved.isEmpty()) saveImmediately(List.of()); // reintenta lo pendiente; los enlaces esperan a su volcado
            return;
        }
        dirty.addAll(takeLinked()); // los que siguen cargados
        saveImmediately(dirty);
    }

    private void saveImmediately(List<DeviceRow> rows) {
        save(withPairs(rows));
        afterImmediateSave.run();
    }

    /** Hilo principal: reintenta lo que quedó sin guardar (para el volcado periódico). */
    public CompletableFuture<Void> flushUnsaved() {
        return save(withPairs(List.of()));
    }

    /** {@link #save} lleva siempre lo de los cofres y lo de las expansiones: si hay algo, van también las máquinas con las que se movió. */
    private List<DeviceRow> withPairs(List<DeviceRow> rows) {
        return chests.pending() || companions.values().stream().anyMatch(Companion::pending) ? Stream.concat(rows.stream(), takeLinked().stream()).toList() : rows;
    }

    /**
     * Hilo principal: un {@code saveBatch} con {@code rows} y lo pendiente de {@link #unsaved}. Cada fila que falla
     * (sola o con todo el lote): si no está viva pasa a {@code unsaved} y si lo está queda sucia, y se audita una vez
     * por fila y causa. Cada fila que se confirma sale de {@code unsaved}, salvo que un volcado posterior haya dejado
     * ahí una versión más nueva.
     * <p>
     * El futuro devuelto se completa en el hilo principal, después de esa contabilidad: bien si la base confirmó
     * todas las filas, con error si alguna falló.
     */
    public CompletableFuture<Void> save(List<DeviceRow> rows) {
        Map<UUID, DeviceRow> batch = new HashMap<>();
        unsaved.forEach((id, u) -> batch.put(id, u.row()));
        rows.forEach(r -> {
            DeviceRow old = batch.get(r.id());
            // lo que una fila nueva no trae no debe tapar lo pendiente de una anterior
            batch.put(r.id(), old == null ? r
                    : new DeviceRow(r.id(), r.type(), r.pos(), r.owner(), r.access(), r.state(), r.dataJson(),
                            r.broken(), r.inventory() != null ? r.inventory() : old.inventory(),
                            r.fluids() != null ? r.fluids() : old.fluids(), r.bins() != null ? r.bins() : old.bins(),
                            Stream.concat(old.absorbed().stream(), r.absorbed().stream()).toList()));
        });
        List<ChestLedger.Row> moves = chests.pending() ? chests.take() : List.of();
        Map<UUID, SqlWork<Void>> extra = new java.util.LinkedHashMap<>();
        Map<UUID, Companion> from = new java.util.LinkedHashMap<>();
        for (Companion c : List.copyOf(companions.values())) {
            SqlWork<Void> work = c.pending() ? c.take() : null;
            if (work == null) continue;
            UUID key = UUID.randomUUID();
            extra.put(key, work);
            from.put(key, c);
        }
        if (batch.isEmpty() && moves.isEmpty() && extra.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }
        long seq = ++saveSeq;
        CompletableFuture<Void> done = new CompletableFuture<>();
        List<DeviceRow> all = List.copyOf(batch.values());
        (!extra.isEmpty() ? repo.saveBatch(all, moves, extra) : moves.isEmpty() ? repo.saveBatch(all)
                : repo.saveBatch(all, moves)).whenComplete((failed, ex) -> main.execute(() -> {
            Throwable first = null;
            List<ChestLedger.Row> lost = moves.stream().filter(r -> ex != null || failed.containsKey(r.chest())).toList();
            if (!lost.isEmpty()) {
                first = ex != null ? ex : failed.get(lost.getFirst().chest());
                chests.failed(lost);
            }
            if (lost.size() < moves.size()) chests.saved(moves.stream().filter(r -> !lost.contains(r)).toList());
            for (var e : from.entrySet()) {
                Throwable cause = ex != null ? ex : failed.get(e.getKey());
                first = first == null ? cause : first;
                try {
                    e.getValue().done(cause);
                } catch (RuntimeException bad) { // el fallo de una expansión no deja a medias la cuenta de los demás
                    audit.record("-", "companion.error", e.getKey().toString(), String.valueOf(bad));
                }
            }
            for (var e : batch.entrySet()) {
                UUID id = e.getKey();
                Throwable cause = ex != null ? ex : failed.get(id);
                Unsaved u = unsaved.get(id);
                if (cause == null) {
                    saveFailures.remove(id);
                    if (u != null && u.seq() <= seq) {
                        unsaved.remove(id);
                    }
                    continue;
                }
                first = first == null ? cause : first;
                String why = String.valueOf(cause);
                if (!why.equals(saveFailures.put(id, why))) {
                    audit.record("-", "device.save.failed", id.toString(), why);
                }
                if (index.byId(id).isPresent()) {
                    Device live = index.byId(id).get();
                    live.dirty = true;
                    linked.add(live); // pudo ir en el lote por un movimiento
                    if (e.getValue().inventory() != null) {
                        live.inventory.setChanged(true); // el inventario no llegó a la base
                    }
                    if (e.getValue().fluids() != null) {
                        live.fluids.setChanged(true); // los fluidos tampoco
                    }
                    if (e.getValue().bins() != null) {
                        live.bins.setChanged(true);
                    }
                    live.absorbed(e.getValue().absorbed());
                } else if (u == null || u.seq() < seq) {
                    unsaved.put(id, new Unsaved(e.getValue(), seq));
                }
            }
            if (first == null) {
                done.complete(null);
            } else {
                done.completeExceptionally(first);
            }
        }));
        return done;
    }
}
