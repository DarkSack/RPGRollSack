package com.sack.rpgroll.utilities.device;

import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.MainQueue;
import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.energy.CableType;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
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
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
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
                List.of(new CoreMigrations(), new com.sack.rpgroll.utilities.energy.EnergyMigrations()));
        repo = new DeviceRepository(db);
        journal = new Journal(db);
        when(type.id()).thenReturn("furnace");
        when(type.carrier()).thenReturn(Material.STONE);
        when(type.inventorySize()).thenReturn(9);
        when(type.accepts(any(), anyInt(), any())).thenReturn(true);
        when(items.create(any(), eq(1))).thenReturn(deviceItem);
        when(items.createBound(any(), any())).thenReturn(boundItem);
        when(items.createBound(any(), any(), anyLong())).thenReturn(boundItem);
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

    /** Sin su expansión no aparece, pero sigue ahí. */
    @Test void oneOfAMissingExpansionIsStillThere() {
        assertFalse(service.dormant(pos));
        Device d = placed(DeviceState.OFF);
        assertFalse(service.dormant(pos), "en juego");
        index.remove(d.id);
        assertFalse(service.dormant(pos), "su tipo sí está: aún no apareció");
        when(registry.get("furnace")).thenReturn(Optional.empty());
        assertTrue(service.dormant(pos));
        when(world.isChunkLoaded(anyInt(), anyInt())).thenReturn(false);
        assertFalse(service.dormant(pos), "sin cargar no se sabe");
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

    @Test void brokenChargedBatteryKeepsItsEnergyInTheBoundItem() {
        when(type.energy()).thenReturn(new com.sack.rpgroll.utilities.api.EnergySpec(10_000, 100, 100,
                com.sack.rpgroll.utilities.api.EnergyRole.STORAGE, 0));
        Device d = placed(DeviceState.OFF);
        d.data("energy", "7500");
        service.breakDevice(d, null);
        settle();
        verify(items).createBound(type, d.id, 7500L);
        service.place(player(true), block, type, d.id);
        settle();
        assertEquals("7500", index.at(pos).orElseThrow().data("energy"));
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

    /** Un ítem creado con el portador de una versión anterior: sin normalizarlo, queda el bloque y vuelve un ítem. */
    @Test void itemWithAnOldCarrierIsNormalizedInsteadOfDuplicated() {
        Player p = player(true);
        when(block.getType()).thenReturn(Material.IRON_BLOCK);
        doAnswer(i -> {
            when(block.getType()).thenReturn(i.getArgument(0));
            return null;
        }).when(block).setType(any(), eq(false));

        service.place(p, block, type, null);
        settle();

        verify(block).setType(Material.STONE, false);
        verify(p.getInventory(), never()).addItem(any(ItemStack[].class));
        assertTrue(index.at(pos).isPresent());
        verify(ticks).register(any());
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
    // --- Fase 2: avisos de activación (EnergyService) ---

    private final List<Device> activated = new java.util.ArrayList<>();
    private final List<Device> deactivated = new java.util.ArrayList<>();

    private void hooks() {
        service.lifecycle(activated::add, deactivated::add);
    }

    @Test void placeAnnouncesActivationOnceConfirmed() {
        hooks();
        service.place(player(true), block, type, null);
        assertTrue(activated.isEmpty()); // PENDING: aún no
        settle();
        assertEquals(List.of(index.at(pos).orElseThrow()), activated);
    }

    @Test void chunkLoadAnnouncesActivation() {
        hooks();
        Device d = placed(DeviceState.OFF);
        index.remove(d.id);
        load();
        assertEquals(List.of(index.at(pos).orElseThrow()), activated);
        assertEquals(d.id, activated.get(0).id);
    }

    @Test void unloadAnnouncesDeactivation() {
        hooks();
        Device d = placed(DeviceState.OFF);
        service.onChunkUnload(chunk);
        assertEquals(List.of(d), deactivated);
    }

    @Test void breakAnnouncesDeactivationWhenItStarts() {
        hooks();
        Device b = placed(DeviceState.OFF);
        assertTrue(service.breakDevice(b, null));
        assertEquals(List.of(b), deactivated);
        settle();
        assertEquals(List.of(b), deactivated);
        assertTrue(activated.isEmpty());
    }

    @Test void evictAnnouncesDeactivationOnlyForALiveDevice() {
        hooks();
        Device e = placed(DeviceState.OFF);
        service.evict(UUID.randomUUID(), pos, e.owner, type); // otro id, sin vivo: no avisa
        assertTrue(deactivated.isEmpty());
        service.evict(e.id, pos, e.owner, type);
        assertEquals(List.of(e), deactivated);
    }

    @Test void failedBreakAnnouncesReactivation() {
        hooks();
        Device d = placed(DeviceState.OFF);
        db.close();
        assertTrue(service.breakDevice(d, null));
        main.drain();
        assertEquals(List.of(d), deactivated);
        assertEquals(List.of(d), activated);
    }

    @Test void unloadDoesNotAnnounceBusyDevices() {
        hooks();
        Device d = placed(DeviceState.OFF);
        d.busy = true;
        service.onChunkUnload(chunk);
        assertTrue(deactivated.isEmpty());
    }

    @Test void pausedDeviceStaysOutOfTheGraph() {
        var energy = new com.sack.rpgroll.utilities.energy.EnergyService(
                com.sack.rpgroll.utilities.energy.EnergyConfig.DEFAULTS);
        var cable = new com.sack.rpgroll.utilities.api.EnergySpec(0, 100, 100,
                com.sack.rpgroll.utilities.api.EnergyRole.CABLE, 0);
        when(type.energy()).thenReturn(cable);
        when(type.energyRole(any())).thenReturn(com.sack.rpgroll.utilities.api.EnergyRole.CABLE);
        service.lifecycle(energy::onActivate, energy::onDeactivate);
        Device d = placed(DeviceState.OFF);
        index.remove(d.id);
        load();
        Device live = index.at(pos).orElseThrow();
        assertTrue(energy.networkAt(pos).isPresent());

        service.pause(live);
        assertEquals(DeviceState.PAUSED, live.state);
        assertTrue(energy.networkAt(pos).isEmpty());
        verify(ticks).unregister(live.id);

        service.onChunkUnload(chunk); // se guarda PAUSED
        settle();
        load(); // al recargar sigue fuera
        Device reloaded = index.at(pos).orElseThrow();
        assertEquals(DeviceState.PAUSED, reloaded.state);
        assertTrue(energy.networkAt(pos).isEmpty());

        clearInvocations(ticks); // la carga también lo ofrece al planificador, que rechaza PAUSED
        service.resume(reloaded);
        assertEquals(DeviceState.OFF, reloaded.state);
        assertTrue(energy.networkAt(pos).isPresent());
        verify(ticks).register(reloaded);
    }

    @Test void failedBreakAfterEvictDoesNotResurrect() {
        hooks();
        Device d = placed(DeviceState.OFF);
        db.close();
        assertTrue(service.breakDevice(d, null));
        service.evict(d.id, pos, d.owner, type); // un admin lo quita mientras la base falla
        main.drain();
        assertFalse(d.busy);
        assertTrue(activated.isEmpty());
        verify(ticks, never()).register(d);
        assertTrue(index.byId(d.id).isEmpty());
    }

    // --- Fase 2, Tarea 5: cables (plainDrop) ---

    /** Un cable ya colocado en {@code pos}: en la base, el índice y el marcador. */
    private Device placedCable() {
        CableType cable = TestBlocks.cable(1);
        when(registry.get(cable.id())).thenReturn(Optional.of(cable));
        when(block.getType()).thenReturn(Material.BARRIER);
        Device d = new Device(UUID.randomUUID(), cable, pos, UUID.randomUUID(), "PRIVATE", DeviceState.OFF,
                new HashMap<>(), new DeviceInventory(0, stacks));
        repo.insert(d.toRow()).join();
        index.put(d);
        markers.put(chunk, pos, d.id, cable.id(), d.owner);
        return d;
    }

    @Test void cableBreakDropsAStackablePlainItemAndDeletesTheRow() {
        Device d = placedCable();
        List<Device> left = new java.util.ArrayList<>();
        service.lifecycle(x -> { }, left::add);
        Player p = player(true);

        assertTrue(service.breakDevice(d, p));
        settle();

        verify(items).create(d.type, 1);
        verify(world, times(1)).dropItemNaturally(any(), eq(deviceItem));
        verify(world, times(1)).dropItemNaturally(any(), any());
        verify(block).setType(Material.AIR);
        verify(displays).remove(d);
        assertTrue(markers.read(chunk).isEmpty());
        assertTrue(index.byId(d.id).isEmpty());
        assertTrue(repo.loadById(d.id).join().isEmpty(), "la fila se borra: no queda en forma de ítem");
        assertTrue(journal.pending().join().isEmpty(), "sin diario: no hay contenido que proteger");
        assertEquals(1, audits("device.break", d.id.toString()));
        assertEquals(List.of(d), left);
    }

    @Test void cableNeverProducesABoundItem() {
        Device d = placedCable();
        assertTrue(service.breakDevice(d, null));
        assertFalse(service.breakDevice(d, null), "una rotura doble no suelta dos ítems");
        settle();
        verify(items, never()).createBound(any(), any());
        verify(world, times(1)).dropItemNaturally(any(), any());

        Device again = placedCable();
        Player creative = player(true);
        when(creative.getGameMode()).thenReturn(org.bukkit.GameMode.CREATIVE);
        assertTrue(service.breakDevice(again, creative));
        settle();
        verify(items, never()).createBound(any(), any());
        verify(world, times(1)).dropItemNaturally(any(), any()); // en creativo no suelta nada, como un bloque
        assertTrue(repo.loadById(again.id).join().isEmpty());
    }

    // --- I1: los guardados inmediatos llevan también la carga de los ítems ---

    /** Pilas por identidad: la estación lee el PDC de la batería de la ranura 0 y una copia de mock lo perdería. */
    private static final Stacks SAME = new Stacks() {
        @Override public boolean empty(ItemStack s) { return s == null || s.getAmount() <= 0; }
        @Override public boolean similar(ItemStack a, ItemStack b) { return a == b; }
        @Override public int maxStack(ItemStack s) { return 1; }
        @Override public ItemStack withAmount(ItemStack s, int amount) { return amount == s.getAmount() ? s : air(); }
        @Override public byte[] toBytes(ItemStack s) { return new byte[0]; }
        @Override public ItemStack fromBytes(byte[] b) { return air(); }
        @Override public ItemStack air() {
            ItemStack s = mock(ItemStack.class);
            when(s.getAmount()).thenReturn(0);
            return s;
        }
    };

    record Draining(Device station, UUID reserve,
            com.sack.rpgroll.utilities.energy.charge.ItemEnergyRepository charge) {
    }

    /**
     * Una estación en DRAIN con una batería de 1000 RE ya guardada; tras un tick de 7 pasan 700 RE de la batería al
     * búfer. La caché de ítems queda sucia y se engancha al servicio como en el plugin.
     */
    private Draining drainingStation() {
        var charge = new com.sack.rpgroll.utilities.energy.charge.ItemEnergyRepository(db, main);
        charge.registerType(com.sack.rpgroll.utilities.energy.charge.PortableBattery.ID, 10_000);
        UUID reserve = UUID.randomUUID();
        ItemStack bat = mock(ItemStack.class);
        PersistentDataContainer pdc = mock(PersistentDataContainer.class);
        when(bat.getAmount()).thenReturn(1);
        when(bat.getPersistentDataContainer()).thenReturn(pdc);
        when(pdc.get(UtilitiesItems.ID_KEY, PersistentDataType.STRING))
                .thenReturn(com.sack.rpgroll.utilities.energy.charge.PortableBattery.ID);
        when(pdc.get(new org.bukkit.NamespacedKey("rpgroll_utilities", "charge"), PersistentDataType.STRING))
                .thenReturn(reserve.toString());
        charge.idOf(bat);
        settle();
        assertEquals(1000, charge.insert(reserve, 1000, false));
        charge.flush();
        settle();

        var type = new com.sack.rpgroll.utilities.energy.charge.ChargingStation(com.sack.rpgroll.utilities.block.TestBlocks.def("charging_station", "{type: charging_station, tier: 1}"), EnergyConfig.DEFAULTS, () -> com.sack.rpgroll.utilities.block.BlockLook.of("charging_station"), charge,
                (item, stored) -> item, x -> { });
        Device d = new Device(UUID.randomUUID(), type, pos, UUID.randomUUID(), "PRIVATE", DeviceState.OFF,
                new HashMap<>(), new DeviceInventory(type.inventorySize(), SAME));
        d.inventory.insert(bat, false);
        repo.insert(d.toRow()).join();
        index.put(d);
        markers.put(chunk, pos, d.id, type.id(), d.owner);
        type.toggleMode(d);
        type.tick(d, 7);
        assertEquals(300, charge.cachedStored(reserve));
        assertEquals(700, com.sack.rpgroll.utilities.api.EnergySpec.stored(d));
        service.afterImmediateSave(() -> charge.flush());
        return new Draining(d, reserve, charge);
    }

    /** Lo que vería el servidor al volver de una caída justo ahora: el búfer y la reserva de la base. */
    private void assertSavedTogether(Draining s) {
        String data = repo.loadById(s.station().id).join().orElseThrow().dataJson();
        assertTrue(data.contains("\"energy\":\"700\""), data);
        var fresh = new com.sack.rpgroll.utilities.energy.charge.ItemEnergyRepository(db, main);
        var stored = fresh.stored(s.reserve());
        settle();
        assertEquals(300L, stored.join(), "la reserva de la batería debe ir en la misma tanda que la fila");
    }

    @Test void menuCloseSavesTheStationAndTheBatteryReserveTogether() {
        Draining s = drainingStation();
        service.saveNow(s.station());
        settle();
        assertSavedTogether(s);
    }

    @Test void chunkUnloadSavesTheStationAndTheBatteryReserveTogether() {
        Draining s = drainingStation();
        service.onChunkUnload(chunk);
        settle();
        assertSavedTogether(s);
    }

    @Test void breakSavesTheStationAndTheBatteryReserveTogether() {
        Draining s = drainingStation();
        assertTrue(service.breakDevice(s.station(), null));
        settle();
        assertNull(repo.loadById(s.station().id).join().orElseThrow().pos()); // en forma de ítem
        assertSavedTogether(s);
    }

    // --- M3: pausa y reanudación durante una rotura ---

    /** Fallo F2 del banco de la fase 2: un generador encendido seguía mostrando el modelo apagado. */
    @Test void stateChangeRedrawsTheModelOncePerTick() {
        Device d = placed(DeviceState.OFF);
        index.remove(d.id);
        load();
        Device live = index.at(pos).orElseThrow();

        live.setState(DeviceState.ON);
        live.setState(DeviceState.OFF);
        live.setState(DeviceState.ON);
        verify(displays, never()).update(any()); // en la cola, no dentro del tick del dispositivo
        main.drain();
        verify(displays, times(1)).update(live);

        live.setState(DeviceState.ON); // sin cambio
        main.drain();
        verify(displays, times(1)).update(live);

        live.setState(DeviceState.OFF);
        main.drain();
        verify(displays, times(2)).update(live);
    }

    /** Buscar el display carga el chunk: lo que ya salió (o se está rompiendo) no se redibuja. */
    @Test void pendingModelRedrawSkipsUnloadedAndBreakingDevices() {
        Device d = placed(DeviceState.OFF);
        index.remove(d.id);
        load();
        Device unloaded = index.at(pos).orElseThrow();
        unloaded.setState(DeviceState.ON);
        service.onChunkUnload(chunk);
        settle(); // ya no está en el índice
        verify(displays, never()).update(any());
        load();
        Device breaking = index.at(pos).orElseThrow();
        assertNotSame(unloaded, breaking);
        breaking.setState(DeviceState.OFF);
        assertTrue(service.breakDevice(breaking, null));
        settle();

        verify(displays, never()).update(any());
    }

    @Test void failedBreakRedrawsTheModelItSkipped() {
        redrawnAfterFailedBreak(placed(DeviceState.OFF));
    }

    @Test void failedPlainBreakRedrawsTheModelItSkipped() {
        redrawnAfterFailedBreak(placedCable());
    }

    /** El cambio de estado quedó en la cola y la rotura, en curso, hizo saltar su redibujo. */
    private void redrawnAfterFailedBreak(Device d) {
        service.resume(d); // entra en juego
        main.drain();
        clearInvocations(displays);
        d.setState(DeviceState.ON);
        db.close();
        assertTrue(service.breakDevice(d, null));
        for (int i = 0; i < 3; i++) main.drain();

        assertFalse(d.busy);
        verify(displays, times(1)).update(d);
    }

    @Test void pauseAndResumeIgnoreADeviceThatIsBreaking() {
        hooks();
        Device d = placed(DeviceState.OFF);
        assertTrue(service.breakDevice(d, null));
        clearInvocations(ticks);
        activated.clear();
        deactivated.clear();

        service.resume(d); // un admin en mitad de la rotura: no vuelve al planificador ni a la red
        service.pause(d);
        verify(ticks, never()).register(any());
        verify(ticks, never()).unregister(any());
        assertTrue(activated.isEmpty());
        assertTrue(deactivated.isEmpty());
        assertEquals(DeviceState.OFF, d.state);
        settle();
        assertTrue(index.byId(d.id).isEmpty());
    }

    // --- Fase 4A: dos dispositivos entre los que se movieron ítems se guardan juntos ---

    /** Otro dispositivo en el chunk de al lado (x = 16), ya en la base. */
    private Device partner(ItemStack... contents) {
        Device d = new Device(UUID.randomUUID(), type, new BlockPos("w", 16, 64, 3), UUID.randomUUID(), "PRIVATE",
                DeviceState.OFF, new HashMap<>(), new DeviceInventory(9, stacks));
        for (ItemStack s : contents) d.inventory.insert(s, false);
        repo.insert(d.toRow()).join();
        index.put(d);
        return d;
    }

    private static DeviceService spied(DeviceServiceTest t, DeviceRepository repo) {
        return new DeviceService(t.db, repo, t.journal, new AuditLog(t.db), t.index, t.markers, t.displays, t.items,
                t.registry, t.stacks, t.main, t.ticks, n -> t.world, ev -> { }, d -> { });
    }

    /** Pasa un ítem de uno a otro, como el empuje. */
    private void move(DeviceService s, Device from, Device to) {
        assertEquals(1, to.inventory.insert(from.inventory.extract(0, 1, false), false));
        from.markDirty();
        to.markDirty();
        s.moved(from, to);
    }

    private int storedSlots(Device d) {
        return repo.loadById(d.id).join().orElseThrow().inventory().size();
    }

    @Test void closingOneMenuSavesBothMachines() {
        DeviceRepository seen = spy(repo);
        service = spied(this, seen);
        Device a = placed(DeviceState.OFF, stacks.of("iron", 1));
        Device b = partner();
        move(service, a, b);
        service.saveNow(b);
        verify(seen, times(1)).saveBatch(argThat(rows -> rows.size() == 2));
        assertFalse(a.dirty || b.dirty || a.inventory.changed() || b.inventory.changed());
        settle();
        assertEquals(0, storedSlots(a));
        assertEquals(1, storedSlots(b));
        a.data("x", "1");
        b.data("x", "1");
        service.saveNow(a); // ya no van juntos
        verify(seen, times(1)).saveBatch(argThat(rows -> rows.size() == 1));
    }

    @Test void unloadingOneChunkSavesThePartner() {
        Device b = partner(stacks.of("gold", 1));
        Device a = placed(DeviceState.OFF); // el chunk que se descarga es el suyo
        move(service, b, a);
        service.onChunkUnload(chunk);
        assertTrue(index.byId(a.id).isEmpty());
        assertSame(b, index.byId(b.id).orElseThrow());
        assertFalse(b.dirty);
        settle();
        assertEquals(0, storedSlots(b));
        assertEquals(1, storedSlots(a));
    }

    /** Volar por el mundo descarga chunks sin parar: los que no tienen dispositivos no escriben nada. */
    @Test void unloadingAnEmptyChunkSavesNothing() {
        DeviceRepository seen = spy(repo);
        service = spied(this, seen);
        Device a = placed(DeviceState.OFF, stacks.of("iron", 1));
        Device b = partner();
        move(service, a, b);
        Chunk empty = mock(Chunk.class);
        when(empty.getWorld()).thenReturn(world);
        when(empty.getX()).thenReturn(40);
        service.onChunkUnload(empty);
        verify(seen, never()).saveBatch(any());
        assertTrue(a.dirty && b.dirty);
        service.saveNow(b); // siguen enlazados
        verify(seen).saveBatch(argThat(rows -> rows.size() == 2));
    }

    @Test void breakingSavesThePartnerFirst() {
        DeviceRepository seen = spy(repo);
        service = spied(this, seen);
        Device a = placed(DeviceState.OFF, stacks.of("iron", 1));
        Device b = partner();
        move(service, a, b);
        // Cuando llega el lote, la fila de `a` sigue colocada: la rotura va detrás
        List<BlockPos> placedAt = new java.util.ArrayList<>();
        doAnswer(i -> {
            assertFalse(a.busy);
            placedAt.add(repo.loadById(a.id).join().orElseThrow().pos());
            return i.callRealMethod();
        }).when(seen).saveBatch(argThat(rows -> rows.size() == 2));
        assertTrue(service.breakDevice(a, null));
        assertEquals(List.of(pos), placedAt);
        assertFalse(b.dirty);
        settle();
        assertNull(repo.loadById(a.id).join().orElseThrow().pos());
        assertEquals(0, storedSlots(a));
        assertEquals(1, storedSlots(b));
    }

    @Test void linksSkipWhatIsNoLongerLive() {
        DeviceRepository seen = spy(repo);
        service = spied(this, seen);
        Device a = placed(DeviceState.OFF, stacks.of("iron", 1));
        Device b = partner();
        move(service, a, b);
        index.remove(a.id);
        service.saveNow(b);
        verify(seen).saveBatch(argThat(rows -> rows.size() == 1 && rows.get(0).id().equals(b.id)));
    }

    @Test void failedBatchLinksThemAgain() {
        DeviceRepository bad = spy(repo);
        doReturn(java.util.concurrent.CompletableFuture.failedFuture(new java.sql.SQLException("boom")))
                .doCallRealMethod().when(bad).saveBatch(any());
        service = spied(this, bad);
        Device a = placed(DeviceState.OFF, stacks.of("iron", 1));
        Device b = partner();
        move(service, a, b);
        service.saveNow(b);
        settle();
        assertTrue(a.dirty && b.dirty);
        service.saveNow(a);
        settle();
        assertEquals(0, storedSlots(a));
        assertEquals(1, storedSlots(b));
    }

    @Test void redrawQueuesOnlyLoadedDevicesOfThoseTypes() throws Exception {
        Device a = new Device(UUID.randomUUID(), type, pos, UUID.randomUUID(), "PRIVATE", DeviceState.OFF, new HashMap<>(),
                new DeviceInventory(9, stacks));
        DeviceType other = mock(DeviceType.class);
        when(other.id()).thenReturn("press");
        Device b = new Device(UUID.randomUUID(), other, new BlockPos("w", 6, 64, 3), UUID.randomUUID(), "PRIVATE",
                DeviceState.OFF, new HashMap<>(), new DeviceInventory(9, stacks));
        index.put(a);
        index.put(b);
        service.redraw(Set.of("furnace"));
        main.drain();
        verify(displays).update(a);
        verify(displays, never()).update(b);
    }

    /** Lo escondido de una máquina cargada sale de la memoria: si saliera de la base, el próximo guardado lo devolvería. */
    @Test void takeSlotsTakesFromTheLoadedDevice() {
        DeviceInventory inv = new DeviceInventory(9, stacks);
        inv.insertInternal(stacks.of("RAW_IRON", 5), false); // ranura 0
        Device a = new Device(UUID.randomUUID(), type, pos, UUID.randomUUID(), "PRIVATE", DeviceState.OFF, new HashMap<>(), inv);
        index.put(a);
        List<ItemStack> got = service.takeSlots(a.id, Set.of(0, 4));
        assertEquals(1, got.size());
        assertEquals(5, got.get(0).getAmount());
        assertNull(inv.snapshot()[0]);
        assertFalse(a.dirty); // guardado ya (revisión final)
        assertNull(service.takeSlots(UUID.randomUUID(), Set.of(0))); // no cargada
    }

    // Revisión final: una rotura en curso ya hizo su instantánea; sacar ahora lo duplicaría al colocar el ítem.
    @Test void takeSlotsSkipsABreakingDevice() {
        DeviceInventory inv = new DeviceInventory(9, stacks);
        inv.insertInternal(stacks.of("RAW_IRON", 5), false);
        Device a = new Device(UUID.randomUUID(), type, pos, UUID.randomUUID(), "PRIVATE", DeviceState.OFF, new HashMap<>(), inv);
        index.put(a);
        a.busy = true;
        assertNull(service.takeSlots(a.id, Set.of(0)));
        assertNotNull(inv.snapshot()[0]);
        a.busy = false;
        Device p = new Device(UUID.randomUUID(), type, pos, UUID.randomUUID(), "PRIVATE", DeviceState.PENDING, new HashMap<>(), inv);
        index.remove(a.id);
        index.put(p);
        assertNull(service.takeSlots(p.id, Set.of(0)));
        assertNotNull(inv.snapshot()[0]);
    }

    // Revisión final: lo sacado se guarda ya; si el servidor cae antes del volcado, la base no lo vuelve a dar.
    @Test void takeSlotsSavesImmediately() {
        Device d = placed(DeviceState.OFF);
        d.inventory.insert(stacks.of("iron", 3), false);
        d.markDirty();
        service.saveNow(d);
        settle();
        assertEquals(1, repo.loadById(d.id).join().orElseThrow().inventory().size());

        List<ItemStack> got = service.takeSlots(d.id, Set.of(0));
        assertEquals(1, got.size());
        assertFalse(d.dirty);
        settle();
        assertEquals(0, repo.loadById(d.id).join().orElseThrow().inventory().size());
    }

    // --- Fase 4B-2: fluidos ---

    private void fluidType() {
        when(type.tanks()).thenReturn(List.of(new com.sack.rpgroll.utilities.api.TankSpec(
                com.sack.rpgroll.utilities.api.FluidRole.BUFFER, 8000)));
        when(type.acceptsFluid(any(), anyInt(), any())).thenReturn(true);
    }

    private Map<Integer, DeviceRow.FluidAmount> storedFluids(Device d) {
        return repo.loadById(d.id).join().orElseThrow().fluids();
    }

    /** Un repositorio cuyos primeros {@code failures} lotes fallan enteros. */
    private DeviceRepository failing(int failures) {
        DeviceRepository bad = spy(repo);
        var boom = java.util.concurrent.CompletableFuture.<java.util.Map<UUID, Exception>>failedFuture(
                new java.sql.SQLException("boom"));
        var stub = org.mockito.Mockito.doReturn(boom);
        for (int n = 1; n < failures; n++) stub = stub.doReturn(boom);
        stub.doCallRealMethod().when(bad).saveBatch(any());
        return bad;
    }

    @Test void pendingFluidsSurviveANewerRowWithoutThem() {
        fluidType();
        Device d = placed(DeviceState.OFF);
        DeviceService s2 = spied(this, failing(1));
        index.remove(d.id); // ya no está viva: lo que falle queda pendiente
        d.fluids.fill("water", 700, false);
        DeviceRow withFluids = d.toFlushRow();
        d.fluids.setChanged(false);
        s2.save(List.of(withFluids));
        settle();
        d.data("x", "1");
        DeviceRow onlyData = d.toFlushRow();
        assertNull(onlyData.fluids());
        s2.save(List.of(onlyData));
        settle();
        assertEquals(Map.of(0, new DeviceRow.FluidAmount("water", 700)), storedFluids(d));
        assertTrue(repo.loadById(d.id).join().orElseThrow().dataJson().contains("x"));
    }

    @Test void failedSaveMarksFluidsChangedAgain() {
        fluidType();
        Device d = placed(DeviceState.OFF);
        DeviceService s2 = spied(this, failing(1));
        d.fluids.fill("water", 700, false);
        DeviceRow row = d.toFlushRow();
        d.dirty = false;
        d.fluids.setChanged(false);
        s2.save(List.of(row));
        settle();
        assertTrue(d.fluids.changed());
        assertTrue(d.dirty);
    }

    @Test void flushClearsTheFluidMark() {
        fluidType();
        Device d = placed(DeviceState.OFF);
        d.fluids.fill("water", 300, false);
        d.markDirty();
        new com.sack.rpgroll.utilities.scheduler.Flusher(index, service).flush();
        assertFalse(d.fluids.changed());
        settle();
        assertEquals(Map.of(0, new DeviceRow.FluidAmount("water", 300)), storedFluids(d));
    }

    @Test void unloadSavesChangedFluids() {
        fluidType();
        Device d = placed(DeviceState.OFF);
        d.fluids.fill("lava", 250, false); // sin markDirty: basta con el cambio de fluidos
        service.onChunkUnload(chunk);
        settle();
        assertEquals(Map.of(0, new DeviceRow.FluidAmount("lava", 250)), storedFluids(d));
    }

    @Test void movedPairSavesFluidsTogether() {
        fluidType();
        Device a = placed(DeviceState.OFF);
        a.fluids.fill("water", 1000, false);
        a.markDirty();
        service.saveNow(a);
        settle();
        Device b = partner();
        DeviceService s2 = spied(this, failing(1));
        assertEquals(500, b.fluids.fill("water", a.fluids.drain(0, 500, false), false));
        a.markDirty();
        b.markDirty();
        s2.moved(a, b);
        s2.saveNow(b); // falla el lote entero: ninguno de los dos se guarda
        settle();
        assertEquals(Map.of(0, new DeviceRow.FluidAmount("water", 1000)), storedFluids(a));
        assertEquals(Map.of(), storedFluids(b));
        s2.saveNow(b);
        settle();
        assertEquals(Map.of(0, new DeviceRow.FluidAmount("water", 500)), storedFluids(a));
        assertEquals(Map.of(0, new DeviceRow.FluidAmount("water", 500)), storedFluids(b));
    }

    @Test void reloadedDeviceKeepsItsFluids() {
        fluidType();
        Device d = placed(DeviceState.OFF);
        d.fluids.fill("water", 450, false);
        service.onChunkUnload(chunk);
        settle();
        load();
        assertEquals(450, index.byId(d.id).orElseThrow().fluids.amount(0));
    }

    // --- Fase 4D-2: entidades recogidas ---

    private java.util.Set<UUID> stored() {
        return repo.absorbed().join();
    }

    @Test void absorbedAreSavedWithoutWaitingForTheFlush() {
        DeviceRepository seen = spy(repo);
        service = spied(this, seen);
        Device a = placed(DeviceState.OFF, stacks.of("iron", 1));
        Device b = partner();
        service.saveAbsorbed();
        verify(seen, never()).saveBatch(any()); // nadie recogió nada
        UUID entity = UUID.randomUUID();
        a.absorbed(List.of(entity));
        move(service, a, b); // lo recogido ya pasó al vecino: van juntos
        service.saveAbsorbed();
        settle();
        verify(seen, times(1)).saveBatch(argThat(rows -> rows.size() == 2));
        assertEquals(java.util.Set.of(entity), stored());
        assertEquals(1, storedSlots(b));
        assertFalse(a.unsaved());
        service.saveAbsorbed();
        verify(seen, times(1)).saveBatch(any());
    }

    @Test void unloadAndBreakSaveTheAbsorbed() {
        Device d = placed(DeviceState.OFF);
        UUID first = UUID.randomUUID();
        d.absorbed(List.of(first));
        service.onChunkUnload(chunk);
        settle();
        assertEquals(java.util.Set.of(first), stored());
        Device e = partner();
        UUID second = UUID.randomUUID();
        e.absorbed(List.of(second));
        when(world.getBlockAt(16, 64, 3)).thenReturn(block);
        assertTrue(service.breakDevice(e, null));
        settle();
        assertEquals(java.util.Set.of(first, second), stored());
    }

    @Test void failedSaveKeepsTheAbsorbedOfALiveDevice() {
        service = spied(this, failing(1));
        Device d = placed(DeviceState.OFF);
        UUID entity = UUID.randomUUID();
        d.absorbed(List.of(entity));
        service.saveAbsorbed();
        settle();
        assertEquals(java.util.Set.of(), stored());
        service.saveAbsorbed();
        settle();
        assertEquals(java.util.Set.of(entity), stored());
    }

    @Test void pendingRowsAddUpTheirAbsorbed() {
        service = spied(this, failing(2));
        Device d = placed(DeviceState.OFF);
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        d.absorbed(List.of(first));
        DeviceRow one = d.toFlushRow();
        d.clearChanged();
        d.absorbed(List.of(second));
        DeviceRow two = d.toFlushRow();
        index.remove(d.id);
        service.save(List.of(one));
        settle();
        service.save(List.of(two));
        settle();
        service.flushUnsaved();
        settle();
        assertEquals(java.util.Set.of(first, second), stored());
    }

    @Test void reloadedDeviceStillOwesItsAbsorbed() {
        service = spied(this, failing(1));
        Device d = placed(DeviceState.OFF);
        UUID entity = UUID.randomUUID();
        d.absorbed(List.of(entity));
        service.onChunkUnload(chunk);
        settle();
        load();
        service.saveAbsorbed();
        settle();
        assertEquals(java.util.Set.of(entity), stored());
    }

    // --- Fase 4D-2: cara de trabajo ---

    private com.sack.rpgroll.utilities.machine.WorkMachine frontType() {
        var t = mock(com.sack.rpgroll.utilities.machine.WorkMachine.class);
        when(t.id()).thenReturn("furnace");
        when(t.carrier()).thenReturn(Material.STONE);
        when(t.inventorySize()).thenReturn(9);
        when(t.front()).thenReturn(true);
        return t;
    }

    @Test void theFrontIsWhereThePlayerLooks() {
        var t = frontType();
        Player p = player(true);
        when(p.getYaw()).thenReturn(90f);
        service.place(p, block, t, null);
        assertEquals("3", index.at(pos).orElseThrow().data("front")); // ya al salir el primer modelo
        settle();
        UUID id = index.at(pos).orElseThrow().id;
        assertTrue(repo.loadById(id).join().orElseThrow().dataJson().contains("\"front\":\"3\""));
        when(p.getPitch()).thenReturn(80f);
        service.place(p, block2, type, null); // sin cara de trabajo no se apunta nada
        assertNull(index.at(new BlockPos("w", 6, 64, 3)).orElseThrow().data("front"));
    }

    @Test void aBoundItemTurnsToTheNewLook() {
        var t = frontType();
        Device old = inItemForm();
        old.data("front", "3");
        repo.saveBatch(List.of(old.toRow())).join();
        Player p = player(true);
        when(p.getPitch()).thenReturn(-80f);
        service.place(p, block, t, old.id);
        settle();
        Device live = index.byId(old.id).orElseThrow();
        assertEquals("4", live.data("front"));
        assertTrue(live.dirty);
    }

    @Test void turningItRedrawsTheModel() {
        Device d = placed(DeviceState.OFF);
        service.onChunkUnload(chunk);
        settle();
        load();
        Device live = index.byId(d.id).orElseThrow();
        settle();
        clearInvocations(displays);
        com.sack.rpgroll.utilities.world.Front.set(live, 2);
        settle();
        verify(displays).update(live);
    }

    /** Un detector parado del todo ya no se tickea: su señal se quita al pausarlo y al fallar. */
    @Test void aStoppedDetectorGoesSilent() {
        var detector = mock(com.sack.rpgroll.utilities.world.DetectorType.class);
        Device d = new Device(UUID.randomUUID(), detector, pos, UUID.randomUUID(), "PRIVATE", DeviceState.PAUSED, new HashMap<>(),
                new DeviceInventory(0, stacks));
        index.put(d);
        service.resume(d);
        main.drain();
        d.setState(DeviceState.PROCESSING);
        main.drain();
        verify(detector, never()).silence(any());
        service.pause(d);
        main.drain();
        verify(detector).silence(d);
        d.setState(DeviceState.ERROR);
        main.drain();
        verify(detector, times(2)).silence(d);
    }

    // ---- presencia (4E) ----

    private final List<String> seen = new java.util.ArrayList<>();

    private void watch(DeviceService s) {
        s.lifecycle(d -> seen.add("red+"), d -> seen.add("red-"));
        s.presence(new DeviceService.Presence() {
            @Override public void arrived(Device d) { seen.add("llega"); }
            @Override public void left(Device d) { seen.add("se va"); }
            @Override public void ready(ChunkKey k) { seen.add("listo " + k.cx() + " " + k.cz()); }
            @Override public void gone(ChunkKey k) { seen.add("fuera " + k.cx() + " " + k.cz()); }
            @Override public void placed(Player p, Device d) { seen.add("puesta"); }
        });
    }

    @Test void placingAnnouncesTheDeviceAndWhoPutIt() {
        watch(service);
        service.place(player(true), block, type, null);
        assertEquals(List.of(), seen);
        settle();
        assertEquals(List.of("llega", "red+", "puesta"), seen);
    }

    @Test void aChunkIsReadyAfterItsRows() {
        Device d = placed(DeviceState.PAUSED);
        index.remove(d.id);
        watch(service);
        load();
        assertEquals(List.of("llega", "listo 0 0"), seen); // en pausa no entra en la red, pero está
        seen.clear();
        service.onChunkUnload(chunk);
        assertEquals(List.of("fuera 0 0", "se va", "red-"), seen); // primero el chunk: así no parece una rotura
    }

    @Test void anEmptyOrNewChunkIsReadyToo() {
        watch(service);
        load();
        service.onNewChunk(chunk);
        service.onChunkUnload(chunk);
        assertEquals(List.of("listo 0 0", "listo 0 0", "fuera 0 0"), seen);
    }

    @Test void breakingAnnouncesItsStartAndItsFailure() {
        Device d = placed(DeviceState.OFF);
        watch(service);
        cancelNext.put("DeviceBreakEvent", true);
        assertFalse(service.breakDevice(d, null));
        assertEquals(List.of(), seen);
        cancelNext.clear();
        db.close();
        assertTrue(service.breakDevice(d, null));
        main.drain();
        assertEquals(List.of("se va", "red-", "llega", "red+"), seen);
        seen.clear();
        service.pause(d);
        service.resume(d);
        assertEquals(List.of("red-", "red+"), seen);
    }

    @Test void evictingAnnouncesItLeft() {
        Device d = placed(DeviceState.OFF);
        watch(service);
        service.evict(d.id, pos, d.owner, type);
        assertEquals(List.of("se va", "red-"), seen);
    }

    /** Los cofres del juego: lo pendiente y las respuestas, en orden. */
    private static final class Chests implements DeviceService.ChestMoves {
        final java.util.ArrayDeque<List<com.sack.rpgroll.utilities.chest.ChestLedger.Row>> next = new java.util.ArrayDeque<>();
        final List<String> heard = new java.util.ArrayList<>();
        @Override public boolean pending() { return !next.isEmpty(); }
        @Override public List<com.sack.rpgroll.utilities.chest.ChestLedger.Row> take() { return next.isEmpty() ? List.of() : next.poll(); }
        @Override public void saved(List<com.sack.rpgroll.utilities.chest.ChestLedger.Row> rows) { heard.add("saved " + rows.size()); }
        @Override public void failed(List<com.sack.rpgroll.utilities.chest.ChestLedger.Row> rows) { heard.add("failed " + rows.size()); }
    }

    private static final UUID CHEST = UUID.randomUUID();

    private static List<com.sack.rpgroll.utilities.chest.ChestLedger.Row> chestRows(long seq) {
        return List.of(new com.sack.rpgroll.utilities.chest.ChestLedger.Row(CHEST, new BlockPos("w", 9, 64, 3), seq, Map.of("iron", -1)));
    }

    private int storedMoves() {
        return db.submit(c -> {
            try (var st = c.createStatement(); var rs = st.executeQuery("SELECT COUNT(*) FROM u_chest_move")) {
                rs.next();
                return rs.getInt(1);
            }
        }).join();
    }

    @Test void everySaveOfAPairCarriesTheChests() {
        DeviceRepository seen = spy(repo);
        service = spied(this, seen);
        Chests chests = new Chests();
        service.chests(chests);
        Device a = placed(DeviceState.OFF, stacks.of("iron", 5));
        Device b = partner();
        List<Runnable> ways = List.of(() -> service.saveNow(b), service::saveAbsorbed, service::flushMoves, service::flushUnsaved,
                () -> new com.sack.rpgroll.utilities.scheduler.Flusher(index, service).flush());
        for (int i = 0; i < ways.size(); i++) {
            move(service, a, b);
            chests.next.add(chestRows(i + 1));
            ways.get(i).run();
            verify(seen, times(i + 1)).saveBatch(argThat(rows -> rows.size() == 2), argThat(rows -> rows.size() == 1));
            settle();
            assertEquals(i + 1, storedMoves(), "camino " + i);
        }
        assertEquals(java.util.Collections.nCopies(5, "saved 1"), chests.heard);
        assertEquals(5, repo.loadById(b.id).join().orElseThrow().inventory().values().stream()
                .mapToInt(x -> stacks.fromBytes(x).getAmount()).sum());
    }

    @Test void aChestMoveIsSavedEvenIfNoMachineChanged() {
        Chests chests = new Chests();
        service.chests(chests);
        chests.next.add(chestRows(1));
        service.saveAbsorbed();
        settle();
        assertEquals(1, storedMoves());
        service.saveAbsorbed(); // nada nuevo
        settle();
        assertEquals(List.of("saved 1"), chests.heard);
    }

    @Test void unloadAndBreakCarryTheChests() {
        Chests chests = new Chests();
        service.chests(chests);
        Device b = partner(stacks.of("gold", 2));
        Device a = placed(DeviceState.OFF);
        move(service, b, a);
        chests.next.add(chestRows(1));
        service.breakDevice(b, null);
        settle();
        assertEquals(1, storedMoves());
        chests.next.add(chestRows(2));
        service.onChunkUnload(chunk);
        settle();
        assertEquals(2, storedMoves());
    }

    @Test void aFailedSaveTellsTheChests() {
        DeviceRepository bad = spy(repo);
        doReturn(java.util.concurrent.CompletableFuture.failedFuture(new RuntimeException("db caída")))
                .doReturn(java.util.concurrent.CompletableFuture.completedFuture(Map.of(CHEST, new RuntimeException("solo el cofre"))))
                .doCallRealMethod().when(bad).saveBatch(any(), any());
        service = spied(this, bad);
        Chests chests = new Chests();
        service.chests(chests);
        for (int i = 0; i < 3; i++) {
            chests.next.add(chestRows(1));
            service.saveAbsorbed();
            settle();
        }
        assertEquals(List.of("failed 1", "failed 1", "saved 1"), chests.heard);
    }

    // --- Fase 6A: cantidades ---

    private Device binned() {
        when(type.bins()).thenReturn(List.of(2048L));
        return placed(DeviceState.OFF);
    }

    private long storedBin(Device d) {
        var a = repo.loadById(d.id).join().orElseThrow().bins().get(0);
        return a == null ? 0 : a.amount();
    }

    @Test void unloadSavesChangedBins() {
        Device d = binned();
        d.bins.add(0, stacks.of("A", 1), 700, false); // sin markDirty
        service.onChunkUnload(chunk);
        settle();
        assertEquals(700, storedBin(d));
    }

    @Test void pendingBinsSurviveANewerRowWithoutThem() {
        Device d = binned();
        DeviceService s2 = spied(this, failing(1));
        index.remove(d.id);
        d.bins.add(0, stacks.of("A", 1), 700, false);
        DeviceRow full = d.toFlushRow();
        d.clearChanged();
        s2.save(List.of(full));
        settle();
        d.data("x", "1");
        DeviceRow onlyData = d.toFlushRow();
        assertNull(onlyData.bins());
        s2.save(List.of(onlyData));
        settle();
        assertEquals(700, storedBin(d));
    }

    @Test void failedSaveMarksBinsChangedAgain() {
        Device d = binned();
        DeviceService s2 = spied(this, failing(1));
        d.bins.add(0, stacks.of("A", 1), 700, false);
        DeviceRow row = d.toFlushRow();
        d.clearChanged();
        s2.save(List.of(row));
        settle();
        assertTrue(d.bins.changed());
        assertTrue(d.unsaved());
    }

    @Test void movedPairSavesBinsTogether() {
        Device a = binned();
        a.bins.add(0, stacks.of("A", 1), 1000, false);
        service.saveNow(a);
        settle();
        Device b = partner();
        DeviceService s2 = spied(this, failing(1));
        assertEquals(400, b.bins.add(0, stacks.of("A", 1), a.bins.remove(0, 400, true), false));
        s2.moved(a, b);
        s2.saveNow(b); // falla el lote entero: ninguno de los dos se guarda
        settle();
        assertEquals(1000, storedBin(a));
        assertEquals(0, storedBin(b));
        s2.saveNow(b);
        settle();
        assertEquals(600, storedBin(a));
        assertEquals(400, storedBin(b));
    }

    /** Otro tipo con el mismo portador y 18 ranuras. */
    private DeviceType bigger() {
        DeviceType to = mock(DeviceType.class);
        when(to.id()).thenReturn("furnace2");
        when(to.carrier()).thenReturn(Material.STONE);
        when(to.inventorySize()).thenReturn(18);
        when(to.accepts(any(), anyInt(), any())).thenReturn(true);
        when(registry.get("furnace2")).thenReturn(Optional.of(to));
        return to;
    }

    @Test void retypingKeepsEverythingButTheType() {
        Device d = placed(DeviceState.OFF, stacks.of("iron", 5));
        d.data("front", "2");
        DeviceType to = bigger();
        service.moved(d);
        var done = service.retype(d, to);
        assertTrue(d.busy);
        assertTrue(service.retype(d, to).isCompletedExceptionally(), "dos a la vez, no");
        assertFalse(service.breakDevice(d, null));
        settle();
        assertTrue(done.isDone() && !done.isCompletedExceptionally());
        Device now = index.at(pos).orElseThrow();
        assertNotSame(d, now);
        assertEquals(List.of(d.id, d.owner, "PRIVATE", "2"), List.of(now.id, now.owner, now.access, now.data("front")));
        assertSame(to, now.type);
        assertEquals(18, now.inventory.size());
        assertEquals(5, now.inventory.count(stacks.of("iron", 1), 18));
        assertEquals("furnace2", markers.read(chunk).get(pos).type());
        DeviceRow row = repo.loadById(d.id).join().orElseThrow();
        assertEquals("furnace2", row.type());
        assertEquals(1, row.inventory().size());
        verify(block, never()).setType(any());
        verify(displays).remove(d);
        verify(displays).spawn(now);
        verify(ticks).register(now);
    }

    @Test void aFailedRetypeLeavesItAsItWas() {
        Device d = placed(DeviceState.OFF, stacks.of("iron", 5));
        DeviceType to = bigger();
        db.transaction(c -> { // la fila ya no está ahí
            try (var s = c.createStatement()) { return s.executeUpdate("UPDATE u_device SET x = 99"); }
        }).join();
        var done = service.retype(d, to);
        settle();
        assertTrue(done.isCompletedExceptionally());
        assertFalse(d.busy);
        assertSame(d, index.at(pos).orElseThrow());
        assertEquals("furnace", repo.loadById(d.id).join().orElseThrow().type());
        verify(ticks).register(d);
        verify(displays, never()).remove(any());
    }

    /** Fase 6B: una unidad borrada por un admin deja sus discos fuera; una rota se los lleva. */
    @Test void onlyADeletedDeviceIsAnnounced() {
        List<UUID> gone = new java.util.ArrayList<>();
        service.onDeleted(gone::add);
        Device d = placed(DeviceState.OFF, stacks.of("iron", 5));
        assertTrue(service.breakDevice(d, null));
        settle();
        assertEquals(List.of(), gone);
        assertEquals(5, repo.loadById(d.id).join().orElseThrow().inventory().values().stream().map(stacks::fromBytes).findFirst().orElseThrow().getAmount());
        service.remove(d.id, null, d.owner, type).join();
        settle();
        assertEquals(List.of(d.id), gone);
    }
}
