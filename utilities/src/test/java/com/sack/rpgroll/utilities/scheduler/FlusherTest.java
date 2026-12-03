package com.sack.rpgroll.utilities.scheduler;

import com.sack.rpgroll.utilities.MainQueue;
import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.DeviceRepository;
import com.sack.rpgroll.utilities.device.DeviceRow;
import com.sack.rpgroll.utilities.device.DeviceService;
import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.storage.CoreMigrations;
import com.sack.rpgroll.utilities.storage.Database;
import com.sack.rpgroll.utilities.storage.Dialect;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;
import org.bukkit.inventory.ItemStack;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

class FlusherTest {
    @TempDir Path dir;
    Database db;
    DeviceRepository repo;
    final ChunkIndex index = new ChunkIndex();
    final MainQueue main = new MainQueue(Logger.getAnonymousLogger());
    final DeviceType type = mock(DeviceType.class);
    DeviceService service;
    Flusher flusher;

    @BeforeEach void setUp() throws Exception {
        db = Database.open(Dialect.SQLITE, "jdbc:sqlite:" + dir.resolve("data.db"), "", "", Logger.getAnonymousLogger(),
                List.of(new CoreMigrations(), new com.sack.rpgroll.utilities.energy.EnergyMigrations()));
        repo = new DeviceRepository(db);
        when(type.id()).thenReturn("furnace");
        when(type.accepts(any(), anyInt(), any())).thenReturn(true);
        service = new DeviceService(db, repo, null, new AuditLog(db), index, null, null, null, null, null, main, null,
                null, null, null);
        flusher = new Flusher(index, service);
    }

    @AfterEach void close() { db.close(); }

    private Device placed(int x, DeviceState inDb) {
        Device d = new Device(UUID.randomUUID(), type, new BlockPos("w", x, 64, 0), UUID.randomUUID(), "PRIVATE",
                inDb, new HashMap<>(), new DeviceInventory(0, null));
        repo.insert(d.toRow()).join();
        index.put(d);
        return d;
    }

    private void settle() {
        for (int i = 0; i < 5; i++) {
            db.submit(c -> null).join();
            main.drain();
        }
    }

    private DeviceState stored(Device d) {
        return repo.loadById(d.id).join().orElseThrow().state();
    }

    @Test void onePeriodicFlushWritesDevicesAndItemEnergy() {
        var charge = new com.sack.rpgroll.utilities.energy.charge.ItemEnergyRepository(db, main);
        charge.registerType("battery_portable", 10_000);
        UUID reserve = UUID.randomUUID();
        ItemStack bat = mock(ItemStack.class);
        var pdc = mock(org.bukkit.persistence.PersistentDataContainer.class);
        when(bat.getAmount()).thenReturn(1);
        when(bat.getPersistentDataContainer()).thenReturn(pdc);
        when(pdc.get(new org.bukkit.NamespacedKey("rpgroll_utilities", "id"),
                org.bukkit.persistence.PersistentDataType.STRING)).thenReturn("battery_portable");
        when(pdc.get(new org.bukkit.NamespacedKey("rpgroll_utilities", "charge"),
                org.bukkit.persistence.PersistentDataType.STRING)).thenReturn(reserve.toString());
        charge.idOf(bat);
        settle();
        assertEquals(700, charge.insert(reserve, 700, false));
        Device d = placed(1, DeviceState.OFF);
        d.setState(DeviceState.ON);

        flusher = new Flusher(index, service, charge::flush);
        flusher.run(); // la misma llamada del runTaskTimer
        settle();

        assertEquals(DeviceState.ON, stored(d));
        var fresh = new com.sack.rpgroll.utilities.energy.charge.ItemEnergyRepository(db, main);
        var f = fresh.stored(reserve);
        settle();
        assertEquals(700L, f.join());
    }

    @Test void changeDuringFlushWindowStaysDirty() {
        Device d = placed(1, DeviceState.OFF);
        d.setState(DeviceState.ON);
        flusher.flush();
        d.setState(DeviceState.PROCESSING); // cambio entre la instantánea y la confirmación
        settle();
        assertTrue(d.dirty, "el cambio de la ventana no debe perderse");
        assertEquals(DeviceState.ON, stored(d));
        flusher.flush();
        settle();
        assertFalse(d.dirty);
        assertEquals(DeviceState.PROCESSING, stored(d));
    }

    @Test void flushClearsDirtyAtSnapshotAndSkipsBusy() {
        Device dirty = placed(1, DeviceState.OFF);
        Device busy = placed(2, DeviceState.OFF);
        Device clean = placed(3, DeviceState.OFF);
        dirty.setState(DeviceState.ON);
        busy.setState(DeviceState.ON);
        busy.busy = true;

        CompletableFuture<Void> f = flusher.flush();
        assertFalse(dirty.dirty, "se limpia en la instantánea; si el guardado falla, save lo vuelve a ensuciar");
        assertFalse(f.isDone());
        settle();

        assertTrue(f.isDone() && !f.isCompletedExceptionally());
        assertFalse(dirty.dirty);
        assertEquals(DeviceState.ON, stored(dirty));
        assertTrue(busy.dirty, "el ocupado (rotura en curso) no se vuelca");
        assertEquals(DeviceState.OFF, stored(busy));
        assertFalse(clean.dirty);
    }

    @Test void failedSaveMarksLiveDeviceDirtyAgain() {
        Device d = placed(1, DeviceState.OFF);
        DeviceRepository bad = spy(repo);
        doReturn(CompletableFuture.failedFuture(new RuntimeException("db caída"))).when(bad).saveBatch(any());
        flusher = new Flusher(index, new DeviceService(db, bad, null, new AuditLog(db), index, null, null, null, null,
                null, main, null, null, null, null));
        d.setState(DeviceState.ON);
        CompletableFuture<Void> f = flusher.flush();
        settle();
        assertTrue(f.isCompletedExceptionally());
        assertTrue(d.dirty);
    }

    @Test void withNothingDirtyItStillRetriesUnsaved() {
        Device d = placed(1, DeviceState.OFF);
        index.remove(d.id); // descargado: su fila solo puede ir a `unsaved`
        DeviceRow row = d.toRow();
        DeviceRow on = new DeviceRow(row.id(), row.type(), row.pos(), row.owner(), row.access(), DeviceState.ON,
                row.dataJson(), row.broken(), row.inventory());
        DeviceRepository bad = spy(repo);
        doReturn(CompletableFuture.failedFuture(new RuntimeException("db caída"))).doCallRealMethod()
                .when(bad).saveBatch(any());
        service = new DeviceService(db, bad, null, new AuditLog(db), index, null, null, null, null, null, main, null,
                null, null, null);
        service.save(List.of(on));
        settle();
        assertEquals(DeviceState.OFF, stored(d));
        new Flusher(index, service).flush(); // nada sucio: solo reintenta `unsaved`
        settle();
        assertEquals(DeviceState.ON, stored(d));
    }

    // --- B1: el inventario solo se reescribe si cambió ---

    private Device withItems(int x) {
        FakeStacks fake = new FakeStacks();
        DeviceInventory inv = new DeviceInventory(2, fake);
        inv.insert(fake.of("A", 5), false);
        Device d = new Device(UUID.randomUUID(), type, new BlockPos("w", x, 64, 0), UUID.randomUUID(), "PRIVATE",
                DeviceState.OFF, new HashMap<>(), inv);
        repo.insert(d.toRow()).join();
        d.inventory.setChanged(false); // recién guardado
        index.put(d);
        return d;
    }

    private int storedSlots(Device d) {
        return repo.loadById(d.id).join().orElseThrow().inventory().size();
    }

    @Test void dataOnlyChangeDoesNotRewriteInventory() {
        Device d = withItems(1);
        assertEquals(1, storedSlots(d));
        db.submit(c -> c.createStatement().executeUpdate("DELETE FROM u_device_inv")).join(); // marca para detectar reescritura
        d.data("ticks", "7"); // solo datos
        flusher.flush();
        settle();
        assertEquals("{\"ticks\":\"7\"}", repo.loadById(d.id).join().orElseThrow().dataJson());
        assertEquals(0, storedSlots(d), "el inventario no cambió: no se reescribe");
        d.inventory.insert(new FakeStacks().of("B", 1), false); // ahora sí cambia el inventario
        d.markDirty();
        flusher.flush();
        settle();
        assertEquals(2, storedSlots(d));
    }

    @Test void failedSaveRestoresInventoryDirty() {
        Device d = withItems(1);
        DeviceRepository bad = spy(repo);
        doReturn(CompletableFuture.failedFuture(new RuntimeException("db caída"))).when(bad).saveBatch(any());
        flusher = new Flusher(index, new DeviceService(db, bad, null, new AuditLog(db), index, null, null, null, null,
                null, main, null, null, null, null));
        d.inventory.insert(new FakeStacks().of("B", 1), false);
        d.markDirty();
        assertTrue(d.inventory.changed());
        CompletableFuture<Void> f = flusher.flush();
        assertFalse(d.inventory.changed(), "la instantánea limpia la marca");
        settle();
        assertTrue(f.isCompletedExceptionally());
        assertTrue(d.dirty);
        assertTrue(d.inventory.changed(), "si falla se restaura");
    }

    @Test void flushClearsTheLinks() {
        DeviceRepository seen = spy(repo);
        service = new DeviceService(db, seen, null, new AuditLog(db), index, null, null, null, null, null, main, null,
                null, null, null);
        flusher = new Flusher(index, service);
        Device a = placed(1, DeviceState.OFF);
        Device b = placed(2, DeviceState.OFF);
        a.markDirty();
        b.markDirty();
        service.moved(a, b);
        flusher.flush();
        settle();
        org.mockito.Mockito.verify(seen).saveBatch(org.mockito.ArgumentMatchers.argThat(rows -> rows.size() == 2));
        a.markDirty();
        b.markDirty();
        service.saveNow(a); // sin movimiento desde el volcado: solo el suyo
        org.mockito.Mockito.verify(seen).saveBatch(org.mockito.ArgumentMatchers.argThat(rows -> rows.size() == 1));
        assertTrue(b.dirty);
    }
}
