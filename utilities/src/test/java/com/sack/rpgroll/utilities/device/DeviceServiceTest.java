package com.sack.rpgroll.utilities.device;

import com.sack.rpgroll.utilities.MainQueue;
import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.journal.BreakPayload;
import com.sack.rpgroll.utilities.journal.Journal;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import com.sack.rpgroll.utilities.registry.UtilitiesRegistry;
import com.sack.rpgroll.utilities.scheduler.TickRegistry;
import com.sack.rpgroll.utilities.storage.CoreMigrations;
import com.sack.rpgroll.utilities.storage.Database;
import com.sack.rpgroll.utilities.storage.Dialect;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class DeviceServiceTest {
    @TempDir Path dir;
    Database db;
    DeviceRepository repo;
    Journal journal;
    final FakeStacks stacks = new FakeStacks();
    final ChunkIndex index = new ChunkIndex();
    final ChunkMarkers markers = new ChunkMarkers();
    final MainQueue main = new MainQueue(Logger.getAnonymousLogger());
    final DeviceDisplays displays = mock(DeviceDisplays.class);
    final TickRegistry ticks = mock(TickRegistry.class);
    final UtilitiesItems items = mock(UtilitiesItems.class);
    final UtilitiesRegistry registry = mock(UtilitiesRegistry.class);
    final World world = mock(World.class);
    final Block block = mock(Block.class);
    final Chunk chunk = mock(Chunk.class);
    final DeviceType type = mock(DeviceType.class);
    final ItemStack deviceItem = stacks.of("device", 1);
    final ItemStack boundItem = stacks.of("bound", 1);
    final BlockPos pos = new BlockPos("w", 5, 64, 3);
    final Map<String, Boolean> cancelNext = new HashMap<>();
    DeviceService service;
    final Block block2 = mock(Block.class);

    @BeforeEach void setUp() throws Exception {
        db = Database.open(Dialect.SQLITE, "jdbc:sqlite:" + dir.resolve("data.db"), "", "", Logger.getAnonymousLogger(),
                List.of(new CoreMigrations()));
        repo = new DeviceRepository(db);
        journal = new Journal(db);
        when(type.id()).thenReturn("furnace");
        when(type.carrier()).thenReturn(Material.STONE);
        when(type.inventorySize()).thenReturn(9);
        when(items.create(any(), eq(1))).thenReturn(deviceItem);
        when(items.createBound(any(), any())).thenReturn(boundItem);
        when(registry.get("furnace")).thenReturn(Optional.of(type));
        when(world.getName()).thenReturn("w");
        when(world.getBlockAt(5, 64, 3)).thenReturn(block);
        when(world.getBlockAt(6, 64, 3)).thenReturn(block2);
        when(block2.getWorld()).thenReturn(world);
        when(block2.getX()).thenReturn(6);
        when(block2.getY()).thenReturn(64);
        when(block2.getZ()).thenReturn(3);
        when(block2.getChunk()).thenReturn(chunk);
        when(block.getWorld()).thenReturn(world);
        when(block.getX()).thenReturn(5);
        when(block.getY()).thenReturn(64);
        when(block.getZ()).thenReturn(3);
        when(block.getType()).thenReturn(Material.STONE);
        when(block.getChunk()).thenReturn(chunk);
        when(chunk.getWorld()).thenReturn(world);
        when(chunk.isLoaded()).thenReturn(true);
        when(block2.getType()).thenReturn(Material.STONE);
        when(world.isChunkLoaded(anyInt(), anyInt())).thenReturn(true);
        when(world.getChunkAtAsync(anyInt(), anyInt()))
                .thenReturn(java.util.concurrent.CompletableFuture.completedFuture(chunk));
        chunkPdc();
        service = new DeviceService(db, repo, journal, new AuditLog(db), index, markers, displays, items, registry,
                stacks, main, ticks, n -> world, ev -> {
                    if (ev instanceof Cancellable c && cancelNext.containsKey(ev.getClass().getSimpleName())) {
                        c.setCancelled(true);
                    }
                }, d -> { });
    }

    @AfterEach void close() { db.close(); }

    /** Un PDC de chunk que guarda de verdad lo que se le escribe. */
    @SuppressWarnings("unchecked")
    private void chunkPdc() {
        Map<Object, Object> store = new HashMap<>();
        PersistentDataContainer pdc = mock(PersistentDataContainer.class);
        when(pdc.get(any(), any(PersistentDataType.class))).thenAnswer(i -> store.get(i.getArgument(0)));
        doAnswer(i -> store.put(i.getArgument(0), i.getArgument(2))).when(pdc).set(any(), any(PersistentDataType.class), any());
        doAnswer(i -> store.remove(i.getArgument(0))).when(pdc).remove(any());
        when(chunk.getPersistentDataContainer()).thenReturn(pdc);
    }

    /** Un dispositivo ya colocado: en la base, el índice y el marcador. */
    private Device placed(DeviceState state, ItemStack... contents) {
        Device d = new Device(UUID.randomUUID(), type, pos, UUID.randomUUID(), "PRIVATE", state, new HashMap<>(),
                new DeviceInventory(9, stacks));
        for (ItemStack s : contents) {
            d.inventory.insert(s, false);
        }
        repo.insert(d.toRow()).join();
        index.put(d);
        markers.put(chunk, pos, d.id, "furnace", d.owner);
        return d;
    }

    private void settle() {
        for (int i = 0; i < 5; i++) {
            db.submit(c -> null).join();
            main.drain();
        }
    }

    private Player player(boolean online) {
        Player p = mock(Player.class);
        when(p.getUniqueId()).thenReturn(UUID.randomUUID());
        when(p.getName()).thenReturn("Sack");
        when(p.isOnline()).thenReturn(online);
        when(p.getInventory()).thenReturn(mock(PlayerInventory.class));
        return p;
    }

    private void crashedBreak(Device d) {
        db.transaction(c -> {
            journal.begin(c, "device.break", new BreakPayload(d.id, pos, "furnace", d.owner).toJson());
            DeviceRepository.toItemForm(c, d.toRow());
            return null;
        }).join();
    }

    @Test void breakDropsOneBoundItemAndKeepsContentsInDb() {
        Device d = placed(DeviceState.OFF, stacks.of("iron", 5));
        assertTrue(service.breakDevice(d, null));
        settle();
        verify(world, times(1)).dropItemNaturally(any(), eq(boundItem));
        verify(world, times(1)).dropItemNaturally(any(), any());
        verify(items).createBound(type, d.id);
        verify(block).setType(Material.AIR);
        verify(displays).remove(d);
        assertTrue(markers.read(chunk).isEmpty());
        assertTrue(index.at(pos).isEmpty());
        DeviceRow row = repo.loadById(d.id).join().orElseThrow();
        assertNull(row.pos());
        assertEquals(1, row.inventory().size());
        assertTrue(journal.pending().join().isEmpty());
        verify(ticks).unregister(d.id);
    }

    @Test void secondBreakWhileBusyIsRejected() {
        Device d = placed(DeviceState.OFF);
        assertTrue(service.breakDevice(d, null));
        assertFalse(service.breakDevice(d, null));
        Device pending = new Device(UUID.randomUUID(), type, new BlockPos("w", 9, 64, 9), UUID.randomUUID(),
                "PRIVATE", DeviceState.PENDING, new HashMap<>(), new DeviceInventory(9, stacks));
        assertFalse(service.breakDevice(pending, null));
    }

    @Test void failedBreakTransactionLeavesWorldUntouched() {
        Device d = placed(DeviceState.OFF, stacks.of("iron", 5));
        db.close();
        assertTrue(service.breakDevice(d, null));
        main.drain();
        assertFalse(d.busy);
        verify(block, never()).setType(any());
        verify(world, never()).dropItemNaturally(any(), any());
        assertEquals(1, markers.read(chunk).size());
        verify(ticks).register(d);
    }

    @Test void unloadedWorldDuringBreakReleasesBusyWithoutWorldChanges() {
        Device d = placed(DeviceState.OFF);
        DeviceService s2 = new DeviceService(db, repo, journal, new AuditLog(db), index, markers, displays, items,
                registry, stacks, main, ticks, n -> null, ev -> { }, x -> { });
        assertTrue(s2.breakDevice(d, null));
        settle();
        assertFalse(d.busy);
        assertEquals(1, journal.pending().join().size());
    }

    @Test void reconcileRevertsWhenCarrierStillThere() {
        Device d = placed(DeviceState.OFF);
        crashedBreak(d);
        service.registerJournalHandlers(journal);
        journal.reconcileAll(Runnable::run).join();
        settle();
        assertEquals(pos, repo.loadById(d.id).join().orElseThrow().pos());
        assertTrue(journal.pending().join().isEmpty());
    }

    @Test void reconcileAppliesWhenCarrierGone() {
        Device d = placed(DeviceState.OFF);
        crashedBreak(d);
        when(block.getType()).thenReturn(Material.AIR);
        markers.remove(chunk, pos);
        service.registerJournalHandlers(journal);
        assertEquals(1, journal.reconcileAll(Runnable::run).join());
        assertNull(repo.loadById(d.id).join().orElseThrow().pos());
        assertTrue(journal.pending().join().isEmpty());
    }

    @Test void reconcileRevertsOnlyWhenMarkerHasSameId() {
        Device d = placed(DeviceState.OFF);
        crashedBreak(d);
        markers.put(chunk, pos, UUID.randomUUID(), "furnace", UUID.randomUUID()); // otro dispositivo ocupa el sitio
        service.registerJournalHandlers(journal);
        assertEquals(1, journal.reconcileAll(Runnable::run).join());
        assertNull(repo.loadById(d.id).join().orElseThrow().pos());
    }

    @Test void revertDoesNotOverrideALaterBoundPlacement() {
        Device d = placed(DeviceState.OFF, stacks.of("iron", 5));
        crashedBreak(d); // caída: portador y marcador siguen en P, la fila ya es un ítem
        BlockPos q = new BlockPos("w", 6, 64, 3);
        assertTrue(repo.placeBound(d.id, q, UUID.randomUUID()).join().row().isPresent());
        service.registerJournalHandlers(journal);
        journal.reconcileAll(Runnable::run).join();
        settle();
        assertEquals(q, repo.loadById(d.id).join().orElseThrow().pos());
        assertFalse(markers.read(chunk).containsKey(pos));
        verify(block).setType(Material.AIR);
        verify(displays).remove(any());
        verify(world, never()).dropItemNaturally(any(), any());
        assertTrue(journal.pending().join().isEmpty());
    }

    @Test void journalStaysPendingWhenReconcileWriteFails() {
        Device d = placed(DeviceState.OFF);
        crashedBreak(d);
        DeviceRepository bad = spy(repo);
        doReturn(java.util.concurrent.CompletableFuture.failedFuture(new java.sql.SQLException("boom")))
                .when(bad).restorePosition(any(), any());
        DeviceService s2 = new DeviceService(db, bad, journal, new AuditLog(db), index, markers, displays, items,
                registry, stacks, main, ticks, n -> world, ev -> { }, x -> { });
        s2.registerJournalHandlers(journal);
        journal.reconcileAll(Runnable::run).join();
        settle();
        assertEquals(1, journal.pending().join().size());
    }

    /** Un servicio cuya base rechaza toda colocación nueva (UNIQUE u otra causa). */
    private DeviceService failingPlacements(List<String> told) {
        DeviceRepository bad = spy(repo);
        doReturn(java.util.concurrent.CompletableFuture.failedFuture(new java.sql.SQLException("UNIQUE")))
                .when(bad).placeNew(any());
        DeviceService s2 = new DeviceService(db, bad, journal, new AuditLog(db), index, markers, displays, items,
                registry, stacks, main, ticks, n -> world, ev -> { }, x -> { });
        s2.notifier((pl, key) -> told.add(key));
        return s2;
    }

    @Test void placeFailureReturnsItemAndClearsCarrier() {
        List<String> told = new java.util.ArrayList<>();
        Player p = player(true);
        failingPlacements(told).place(p, block, type, null);
        settle();
        verify(block).setType(Material.AIR);
        verify(p.getInventory()).addItem(deviceItem);
        assertTrue(index.at(pos).isEmpty());
        assertTrue(markers.read(chunk).isEmpty());
        verify(displays).remove(any());
        verify(ticks, never()).register(any());
        assertEquals(List.of("place.failed"), told); // I4d: el jugador sabe qué pasó
    }

    @Test void placeFailureWithPlayerOfflineDropsItemAtTheBlock() {
        List<String> told = new java.util.ArrayList<>();
        failingPlacements(told).place(player(false), block, type, null);
        settle();
        verify(world).dropItemNaturally(any(), eq(deviceItem));
        assertTrue(told.isEmpty());
    }

    @Test void placeSuccessTurnsOffAndRegistersTicks() {
        service.place(player(true), block, type, null);
        assertEquals(DeviceState.PENDING, index.at(pos).orElseThrow().state);
        settle();
        assertEquals(DeviceState.OFF, index.at(pos).orElseThrow().state);
        verify(ticks).register(index.at(pos).orElseThrow());
        assertEquals(1, markers.read(chunk).size());
    }

    @Test void newDeviceRowIsOffAndTrusted() {
        service.place(player(true), block, type, null);
        settle();
        DeviceRow row = repo.loadById(index.at(pos).orElseThrow().id).join().orElseThrow();
        assertEquals(DeviceState.OFF, row.state());
        assertEquals("TRUSTED", row.access());
    }

    @Test void placingBoundItemRestoresContents() {
        Device d = placed(DeviceState.OFF, stacks.of("iron", 5));
        service.breakDevice(d, null);
        settle();
        Player p = player(true);
        service.place(p, block, type, d.id);
        settle();
        Device live = index.at(pos).orElseThrow();
        assertEquals(d.id, live.id);
        assertEquals(p.getUniqueId(), live.owner);
        assertEquals(DeviceState.OFF, live.state);
        assertEquals(5, live.inventory.get(0).getAmount());
        verify(ticks).register(live);
    }

    @Test void placingACopyOfABoundItemIsRejectedAndAudited() {
        Device d = placed(DeviceState.OFF, stacks.of("iron", 5));
        service.breakDevice(d, null);
        settle();
        service.place(player(true), block, type, d.id);
        settle();
        Device live = index.at(pos).orElseThrow();
        clearInvocations(displays);
        service.place(player(true), block2, type, d.id); // la copia
        settle();
        verify(block2).setType(Material.AIR);
        assertSame(live, index.byId(d.id).orElseThrow()); // el vivo no se toca
        assertTrue(index.at(new BlockPos("w", 6, 64, 3)).isEmpty());
        assertFalse(markers.read(chunk).containsKey(new BlockPos("w", 6, 64, 3)));
        verify(displays, never()).remove(any());
        assertTrue(new AuditLog(db).last(10).join().stream().anyMatch(l -> l.contains("device.copy-rejected")));
    }
    // --- Tarea 9: carga y descarga de chunks ---

    private void load() {
        service.onChunkLoad(chunk);
        settle();
    }

    /** Fila en forma de ítem, como tras una rotura o antes de colocar un ítem ligado. */
    private Device inItemForm(ItemStack... contents) {
        Device d = placed(DeviceState.OFF, contents);
        index.remove(d.id);
        db.transaction(c -> {
            DeviceRepository.toItemForm(c, d.toRow());
            return null;
        }).join();
        return d;
    }

    @Test void chunkLoadActivatesStoredDevice() {
        Device d = placed(DeviceState.ON, stacks.of("iron", 5));
        index.remove(d.id); // un arranque: índice vacío
        load();
        Device live = index.at(pos).orElseThrow();
        assertEquals(d.id, live.id);
        assertEquals(DeviceState.ON, live.state);
        assertEquals(5, live.inventory.get(0).getAmount());
        verify(displays).ensureOne(live);
        verify(ticks).register(live);
    }

    @Test void chunkLoadLeavesUnknownTypesAlone() {
        UUID id = UUID.randomUUID();
        markers.put(chunk, pos, id, "ghost", UUID.randomUUID()); // su expansión no está cargada
        load();
        assertTrue(markers.read(chunk).containsKey(pos));
        assertTrue(repo.loadById(id).join().isEmpty());
        verify(block, never()).setType(any());
    }

    @Test void unloadFlushesDirtyDevices() {
        Device d = placed(DeviceState.OFF);
        d.setState(DeviceState.ON);
        d.data("fuel", "7");
        service.onChunkUnload(chunk);
        settle();
        DeviceRow row = repo.loadChunk(pos.chunk()).join().get(0);
        assertEquals(DeviceState.ON, row.state());
        assertTrue(row.dataJson().contains("fuel"));
        assertTrue(index.byId(d.id).isEmpty());
        verify(ticks).unregister(d.id);
    }

    @Test void unloadSkipsBusyDevices() {
        Device d = placed(DeviceState.OFF);
        d.busy = true; // rotura en curso: su fila está (o va a estar) en forma de ítem
        d.setState(DeviceState.ON);
        service.onChunkUnload(chunk);
        settle();
        assertEquals(DeviceState.OFF, repo.loadById(d.id).join().orElseThrow().state());
        assertSame(d, index.byId(d.id).orElseThrow());
        verify(ticks, never()).unregister(any());
    }

    @Test void claimUnconfirmedBoundPlacementActivatesIt() {
        Device d = inItemForm(stacks.of("iron", 5));
        UUID placer = UUID.randomUUID();
        markers.put(chunk, pos, d.id, "furnace", placer); // el portador y el marcador llegaron al disco; el UPDATE no
        load();
        DeviceRow row = repo.loadById(d.id).join().orElseThrow();
        assertEquals(pos, row.pos());
        assertEquals(placer, row.owner());
        Device live = index.at(pos).orElseThrow();
        assertEquals(d.id, live.id);
        assertEquals(5, live.inventory.get(0).getAmount());
        verify(ticks).register(live);
        verify(block, never()).setType(any());
    }

    @Test void claimOfAnUnknownIdInsertsANewDevice() {
        UUID id = UUID.randomUUID();
        UUID owner = UUID.randomUUID();
        markers.put(chunk, pos, id, "furnace", owner); // la inserción no llegó a confirmarse
        load();
        DeviceRow row = repo.loadById(id).join().orElseThrow();
        assertEquals(pos, row.pos());
        assertEquals(DeviceState.OFF, row.state());
        assertEquals("TRUSTED", row.access());
        assertEquals(owner, row.owner());
        assertEquals(id, index.at(pos).orElseThrow().id);
    }

    @Test void claimOfACopyRemovesTheCarrierAndAudits() {
        BlockPos q = new BlockPos("w", 6, 64, 3);
        Device d = placed(DeviceState.OFF, stacks.of("iron", 5));
        index.remove(d.id);
        markers.remove(chunk, pos);
        db.transaction(c -> { // el vivo está en Q
            DeviceRepository.toItemForm(c, d.toRow());
            return null;
        }).join();
        repo.placeBound(d.id, q, d.owner).join().row().orElseThrow();
        markers.put(chunk, q, d.id, "furnace", d.owner);
        markers.put(chunk, pos, d.id, "furnace", d.owner); // y una copia en P
        load();
        verify(block).setType(Material.AIR);
        verify(block2, never()).setType(any());
        assertFalse(markers.read(chunk).containsKey(pos));
        assertTrue(markers.read(chunk).containsKey(q));
        assertTrue(index.at(pos).isEmpty());
        assertEquals(d.id, index.at(q).orElseThrow().id);
        assertEquals(q, repo.loadById(d.id).join().orElseThrow().pos());
        verify(world, never()).dropItemNaturally(any(), any());
        assertTrue(new AuditLog(db).last(10).join().stream().anyMatch(l -> l.contains("device.copy-rejected")));
    }

    @Test void revertAfterChunkClaimIsHarmless() {
        Device d = placed(DeviceState.OFF, stacks.of("iron", 5));
        index.remove(d.id); // caída durante la rotura: portador y marcador en P, fila en forma de ítem
        crashedBreak(d);
        service.registerJournalHandlers(journal);
        load(); // el chunk de P carga antes de reconciliar el diario
        assertEquals(d.id, index.at(pos).orElseThrow().id);
        journal.reconcileAll(Runnable::run).join();
        settle();
        assertTrue(journal.pending().join().isEmpty());
        assertEquals(pos, repo.loadById(d.id).join().orElseThrow().pos());
        assertEquals(d.id, index.at(pos).orElseThrow().id);
        assertTrue(markers.read(chunk).containsKey(pos));
        verify(block, never()).setType(any());
        verify(displays, never()).remove(any());
    }

    @Test void failedUnloadSaveKeepsStateForReloadAndRetry() {
        Device d = placed(DeviceState.OFF);
        DeviceRepository bad = spy(repo);
        var boom = java.util.concurrent.CompletableFuture.<Void>failedFuture(new java.sql.SQLException("boom"));
        doReturn(boom).doReturn(boom).doCallRealMethod().when(bad).saveBatch(any());
        DeviceService s2 = new DeviceService(db, bad, journal, new AuditLog(db), index, markers, displays, items,
                registry, stacks, main, ticks, n -> world, ev -> { }, x -> { });
        d.setState(DeviceState.ON);
        s2.onChunkUnload(chunk); // la base falla: el estado sucio no se pierde
        settle();
        assertEquals(DeviceState.OFF, repo.loadById(d.id).join().orElseThrow().state());
        assertTrue(s2.unsaved.containsKey(d.id));

        s2.onChunkLoad(chunk); // al recargar manda lo no guardado, no la fila vieja
        settle();
        Device live = index.at(pos).orElseThrow();
        assertEquals(DeviceState.ON, live.state);
        assertTrue(live.dirty);
        assertTrue(s2.unsaved.isEmpty());

        live.data("fuel", "9");
        s2.onChunkUnload(chunk); // vuelve a fallar
        settle();
        assertTrue(s2.unsaved.containsKey(d.id));
        s2.onChunkUnload(chunk); // otra descarga, ya con la base sana: reintenta lo pendiente
        settle();
        DeviceRow row = repo.loadById(d.id).join().orElseThrow();
        assertEquals(DeviceState.ON, row.state());
        assertTrue(row.dataJson().contains("fuel"));
        assertTrue(s2.unsaved.isEmpty());
    }

    @Test void evictKeepsAForeignBlockAtThePosition() {
        UUID id = UUID.randomUUID();
        UUID owner = UUID.randomUUID();
        markers.put(chunk, pos, id, "furnace", owner);
        when(block.getType()).thenReturn(Material.CHEST); // algo que un jugador construyó donde estaba el portador

        service.evict(id, pos, owner, type);

        verify(block, never()).setType(any());
        assertTrue(markers.read(chunk).isEmpty());
    }

    @Test void evictTurnsTheCarrierIntoAir() {
        UUID id = UUID.randomUUID();
        UUID owner = UUID.randomUUID();
        markers.put(chunk, pos, id, "furnace", owner);

        service.evict(id, pos, owner, type);

        verify(block).setType(Material.AIR);
        assertTrue(markers.read(chunk).isEmpty());
    }

    @Test void evictWithAnUnregisteredTypeNeverTouchesTheBlock() {
        UUID id = UUID.randomUUID();
        UUID owner = UUID.randomUUID();
        markers.put(chunk, pos, id, "furnace", owner);

        service.evict(id, pos, owner, null);

        verify(block, never()).setType(any());
    }

    // --- Revisión final: C1, I2, I4 ---

    private long audits(String action, String target) {
        return new AuditLog(db).last(100).join().stream()
                .filter(l -> l.contains(" " + action + " ") && l.contains(target)).count();
    }

    @Test void poisonedRowDoesNotBlockTheRestOfTheBatch() {
        Device good = placed(DeviceState.OFF);
        good.setState(DeviceState.ON);
        // Un dispositivo ya borrado con inventario: antes, la FK del inventario tumbaba el lote entero.
        DeviceRow gone = new DeviceRow(UUID.randomUUID(), "furnace", null, UUID.randomUUID(), "TRUSTED",
                DeviceState.OFF, "{}", false, Map.of(0, new byte[]{1}));
        // Una fila que la base rechaza por sí sola (access NOT NULL).
        UUID badId = UUID.randomUUID();
        repo.insert(new DeviceRow(badId, "furnace", new BlockPos("w", 6, 64, 3), UUID.randomUUID(), "TRUSTED",
                DeviceState.OFF, "{}", false, Map.of())).join();
        DeviceRow poison = new DeviceRow(badId, "furnace", new BlockPos("w", 6, 64, 3), UUID.randomUUID(), null,
                DeviceState.ON, "{}", false, Map.of());

        service.save(List.of(good.toRow(), gone, poison));
        settle();

        assertEquals(DeviceState.ON, repo.loadById(good.id).join().orElseThrow().state());
        assertTrue(repo.loadById(gone.id()).join().isEmpty());
        assertFalse(service.unsaved.containsKey(gone.id()));
        assertTrue(service.unsaved.containsKey(badId));
        assertEquals(1, audits("device.save.failed", badId.toString()));

        service.flushUnsaved(); // el reintento vuelve a fallar con la misma causa: no se audita otra vez
        settle();
        assertTrue(service.unsaved.containsKey(badId));
        assertEquals(1, audits("device.save.failed", badId.toString()));
    }

    @Test void removedDeviceIsDroppedFromUnsaved() {
        UUID id = UUID.randomUUID();
        UUID owner = UUID.randomUUID();
        service.unsaved.put(id, new DeviceService.Unsaved(new DeviceRow(id, "furnace", pos, owner, "TRUSTED",
                DeviceState.OFF, "{}", false, Map.of()), 1));

        service.evict(id, pos, owner, type);

        assertFalse(service.unsaved.containsKey(id));
    }

    @Test void pausedDeviceStaysOutOfTheSchedulerAfterReload() {
        when(type.tickInterval()).thenReturn(1);
        var scheduler = new com.sack.rpgroll.utilities.scheduler.UtilitiesScheduler(() -> 0, () -> 0, () -> 20,
                1_000_000_000L, 100, new AuditLog(db), com.sack.rpgroll.utilities.scheduler.DegradeLevel.Thresholds.DEFAULTS);
        DeviceService s2 = new DeviceService(db, repo, journal, new AuditLog(db), index, markers, displays, items,
                registry, stacks, main, scheduler, n -> world, ev -> { }, x -> { });
        Device paused = placed(DeviceState.PAUSED);
        index.remove(paused.id); // un arranque: índice vacío

        s2.onChunkLoad(chunk);
        settle();

        assertEquals(DeviceState.PAUSED, index.at(pos).orElseThrow().state);
        assertEquals(0, scheduler.stats().active());
    }

    @Test void placingOnAPositionWithAStaleRowSucceeds() {
        // La base va por delante del mundo: la fila dice P, pero en P no hay nada (caída sin guardar el chunk).
        Device stale = placed(DeviceState.OFF, stacks.of("iron", 5));
        index.remove(stale.id);
        markers.remove(chunk, pos);
        Player p = player(true);

        service.place(p, block, type, null);
        settle();

        Device live = index.at(pos).orElseThrow();
        assertNotEquals(stale.id, live.id);
        assertEquals(pos, repo.loadById(live.id).join().orElseThrow().pos());
        DeviceRow old = repo.loadById(stale.id).join().orElseThrow();
        assertNull(old.pos());
        assertFalse(old.broken());
        assertEquals(1, old.inventory().size()); // el contenido sigue en la base
        verify(block, never()).setType(any());
        assertEquals(1, audits("device.stale-row", stale.id.toString()));
        assertEquals(0, audits("device.copy-rejected", stale.id.toString()));
    }

    @Test void rollbackLeftoverItemRebindsInsteadOfConfiscating() {
        // El ítem ligado se colocó en Q y la base lo confirmó, pero el mundo y el inventario volvieron atrás:
        // en Q no hay portador y el jugador vuelve a tener el ítem.
        BlockPos q = new BlockPos("w", 6, 64, 3);
        Device d = inItemForm(stacks.of("iron", 5));
        markers.remove(chunk, pos);
        repo.placeBound(d.id, q, d.owner).join().row().orElseThrow();
        when(block2.getType()).thenReturn(Material.AIR);
        Player p = player(true);

        service.place(p, block, type, d.id);
        settle();

        assertEquals(pos, repo.loadById(d.id).join().orElseThrow().pos());
        Device live = index.at(pos).orElseThrow();
        assertEquals(d.id, live.id);
        assertEquals(5, live.inventory.get(0).getAmount());
        verify(block, never()).setType(any());
        assertTrue(markers.read(chunk).containsKey(pos));
        assertEquals(0, audits("device.copy-rejected", d.id.toString()));
    }

    @Test void trueCopyIsStillConfiscated() {
        // El dispositivo de verdad está en Q, con portador y marcador; en P se coloca una copia de su ítem.
        BlockPos q = new BlockPos("w", 6, 64, 3);
        Device d = inItemForm(stacks.of("iron", 5));
        markers.remove(chunk, pos);
        repo.placeBound(d.id, q, d.owner).join().row().orElseThrow();
        markers.put(chunk, q, d.id, "furnace", d.owner);

        service.place(player(true), block, type, d.id);
        settle();

        verify(world).getChunkAtAsync(0, 0); // se miró Q antes de confiscar
        assertEquals(q, repo.loadById(d.id).join().orElseThrow().pos());
        verify(block).setType(Material.AIR);
        verify(world, never()).dropItemNaturally(any(), any());
        assertTrue(index.at(pos).isEmpty());
        assertEquals(1, audits("device.copy-rejected", d.id.toString()));
    }

    // --- Revisión final: I3, I5, I6, m1, m2, m3 ---

    @Test void adminRemoveDestroysTheDeviceAndItsRow() {
        Device d = placed(DeviceState.OFF, stacks.of("iron", 5));
        service.unsaved.put(d.id, new DeviceService.Unsaved(d.toRow(), 1));

        service.remove(d.id, d.pos, d.owner, type).join();
        settle();

        assertTrue(repo.loadById(d.id).join().isEmpty());
        assertTrue(index.byId(d.id).isEmpty());
        assertFalse(service.unsaved.containsKey(d.id));
        verify(block).setType(Material.AIR);
        verify(world, never()).dropItemNaturally(any(), any()); // el contenido se destruye: nada para el griefer
    }

    @Test void lateTypeRegistrationActivatesLoadedChunks() {
        UUID id = UUID.randomUUID();
        repo.insert(new DeviceRow(id, "late", pos, UUID.randomUUID(), "TRUSTED", DeviceState.OFF, "{}", false,
                Map.of())).join();
        markers.put(chunk, pos, id, "late", UUID.randomUUID());
        when(world.getLoadedChunks()).thenReturn(new Chunk[]{chunk});
        when(registry.get("late")).thenReturn(Optional.empty());

        service.onTypeRegistered(List.of(world)); // antes de ServerLoadEvent no se recorre nada
        service.onServerLoaded(List.of(world)); // la expansión aún no registró su tipo
        settle();
        assertTrue(index.byId(id).isEmpty());

        when(registry.get("late")).thenReturn(Optional.of(type)); // registro tardío
        service.onTypeRegistered(List.of(world));
        settle();

        assertEquals(id, index.at(pos).orElseThrow().id);
        verify(world, times(2)).getLoadedChunks();
    }

    @Test void closingDeviceMenuSavesImmediately() {
        Device d = placed(DeviceState.OFF);
        d.inventory.insert(stacks.of("iron", 3), false);
        d.markDirty(); // lo que hace DeviceMenu al mover algo

        service.saveNow(d); // lo que llama el cierre del menú
        assertFalse(d.dirty); // instantánea en el hilo principal, como el volcado
        settle();

        assertEquals(1, repo.loadById(d.id).join().orElseThrow().inventory().size());
    }

    @Test void brokenFlagClearsWhenTheCarrierIsBack() {
        Device d = placed(DeviceState.OFF);
        index.remove(d.id);
        repo.setBroken(d.id, pos, true).join();

        load();

        assertEquals(d.id, index.at(pos).orElseThrow().id);
        assertFalse(repo.loadById(d.id).join().orElseThrow().broken());
    }

    @Test void markBrokenRemovesTheDisplay() {
        Device d = placed(DeviceState.OFF);
        index.remove(d.id);
        when(block.getType()).thenReturn(Material.AIR); // el portador ya no está

        load();

        assertTrue(repo.loadById(d.id).join().orElseThrow().broken());
        verify(displays).remove(argThat(x -> x.id.equals(d.id) && x.pos.equals(pos)));
    }

    @Test void corruptRowDoesNotBlockTheRestOfTheChunk() {
        Device good = placed(DeviceState.OFF);
        index.remove(good.id);
        BlockPos q = new BlockPos("w", 6, 64, 3);
        UUID bad = UUID.randomUUID();
        repo.insert(new DeviceRow(bad, "furnace", q, UUID.randomUUID(), "TRUSTED", DeviceState.OFF, "{no es json",
                false, Map.of())).join();

        load();

        assertEquals(good.id, index.at(pos).orElseThrow().id);
        assertTrue(index.byId(bad).isEmpty());
        assertEquals(1, audits("device.load.failed", bad.toString()));
    }

    @Test void newPlacementWhoseCarrierVanishedIsUndoneAndReturned() {
        Player p = player(true);
        service.place(p, block, type, null);
        UUID id = index.at(pos).orElseThrow().id;
        when(block.getType()).thenReturn(Material.AIR); // el portador desapareció antes de que la base confirmara

        settle();

        assertTrue(index.byId(id).isEmpty());
        assertTrue(repo.loadById(id).join().isEmpty());
        assertTrue(markers.read(chunk).isEmpty());
        verify(p.getInventory()).addItem(deviceItem);
        verify(ticks, never()).register(any());
    }

    @Test void boundPlacementWhoseCarrierVanishedGoesBackToItemForm() {
        Device d = inItemForm(stacks.of("iron", 5));
        markers.remove(chunk, pos);
        Player p = player(true);
        service.place(p, block, type, d.id);
        when(block.getType()).thenReturn(Material.AIR);

        settle();

        DeviceRow row = repo.loadById(d.id).join().orElseThrow();
        assertNull(row.pos());
        assertEquals(1, row.inventory().size());
        assertTrue(index.byId(d.id).isEmpty());
        verify(p.getInventory()).addItem(boundItem);
        verify(ticks, never()).register(any());
    }

    @Test void placementConfirmedAfterTheChunkUnloadedWaitsForTheNextLoad() {
        Player p = player(true);
        service.place(p, block, type, null);
        UUID id = index.at(pos).orElseThrow().id;
        when(world.isChunkLoaded(anyInt(), anyInt())).thenReturn(false);

        settle();

        assertTrue(index.byId(id).isEmpty());
        assertEquals(pos, repo.loadById(id).join().orElseThrow().pos()); // la próxima carga lo concilia
        verify(p.getInventory(), never()).addItem(any(ItemStack[].class));
        verify(ticks, never()).register(any());
    }

    /** Volcado S1 con inventario (fallará) y descarga S2 con solo datos: S2 debe llevar el inventario completo. */
    private DeviceService unloadAfterInventoryFlush(Device d, int failures) {
        DeviceRepository bad = spy(repo);
        var boom = java.util.concurrent.CompletableFuture.<Void>failedFuture(new java.sql.SQLException("boom"));
        var stub = org.mockito.Mockito.doReturn(boom);
        for (int n = 1; n < failures; n++) {
            stub = stub.doReturn(boom);
        }
        stub.doCallRealMethod().when(bad).saveBatch(any());
        DeviceService s2 = new DeviceService(db, bad, journal, new AuditLog(db), index, markers, displays, items,
                registry, stacks, main, ticks, n -> world, ev -> { }, x -> { });
        d.inventory.insert(stacks.of("gold", 3), false);
        d.markDirty();
        DeviceRow s1 = d.toFlushRow(); // S1: lleva inventario y limpia las marcas
        d.dirty = false;
        d.inventory.setChanged(false);
        s2.save(List.of(s1));
        d.data("fuel", "7"); // solo datos
        s2.onChunkUnload(chunk); // S2
        settle();
        return s2;
    }

    @Test void unloadAfterFailedInventoryFlushKeepsTheInventory() {
        Device d = placed(DeviceState.OFF);
        unloadAfterInventoryFlush(d, 1);
        DeviceRow row = repo.loadById(d.id).join().orElseThrow();
        assertEquals(1, row.inventory().size());
        assertTrue(row.dataJson().contains("fuel"));
    }

    @Test void unloadAlsoFailingThenHealthyFlushPersistsTheInventory() {
        Device d = placed(DeviceState.OFF);
        DeviceService s2 = unloadAfterInventoryFlush(d, 2);
        assertEquals(0, repo.loadById(d.id).join().orElseThrow().inventory().size());
        s2.flushUnsaved();
        settle();
        DeviceRow row = repo.loadById(d.id).join().orElseThrow();
        assertEquals(1, row.inventory().size());
        assertTrue(row.dataJson().contains("fuel"));
    }
}
