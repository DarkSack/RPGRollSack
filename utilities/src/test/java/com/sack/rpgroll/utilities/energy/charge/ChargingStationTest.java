package com.sack.rpgroll.utilities.energy.charge;

import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.MainQueue;
import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.energy.EnergyMigrations;
import com.sack.rpgroll.utilities.storage.CoreMigrations;
import com.sack.rpgroll.utilities.storage.Database;
import com.sack.rpgroll.utilities.storage.Dialect;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ChargingStationTest {
    static final com.sack.rpgroll.utilities.block.BlockDef STATION = TestBlocks.def("charging_station",
            "{type: charging_station, tier: 1}");
    @TempDir Path dir;
    Database db;
    ItemEnergyRepository charge;
    /** El hilo principal de mentira: lo que la caché devuelve a él corre al llamar a {@link #await}. */
    final MainQueue main = new MainQueue(Logger.getAnonymousLogger());

    <T> T await(java.util.concurrent.CompletableFuture<T> f) throws InterruptedException {
        while (!f.isDone()) {
            if (main.drain() == 0) Thread.sleep(2);
        }
        main.drain();
        return f.join();
    }

    /** Pilas por identidad: un mock copiado perdería el PDC simulado, así que con la misma cantidad se devuelve el mismo. */
    static final class IdStacks implements Stacks {
        @Override public boolean empty(ItemStack s) { return s == null || s.getAmount() <= 0; }
        @Override public boolean similar(ItemStack a, ItemStack b) { return a == b; }
        @Override public int maxStack(ItemStack s) { return 1; }
        @Override public ItemStack withAmount(ItemStack s, int amount) {
            if (amount == s.getAmount()) return s;
            ItemStack c = mock(ItemStack.class);
            var pdc = s.getPersistentDataContainer();
            when(c.getAmount()).thenReturn(amount);
            when(c.getPersistentDataContainer()).thenReturn(pdc);
            return c;
        }
        @Override public byte[] toBytes(ItemStack s) { return new byte[0]; }
        @Override public ItemStack fromBytes(byte[] b) { return air(); }
        @Override public ItemStack air() {
            ItemStack s = mock(ItemStack.class);
            when(s.getAmount()).thenReturn(0);
            return s;
        }
    }

    static final IdStacks ST = new IdStacks();

    static Database open(Path dir) throws SQLException {
        return Database.open(Dialect.SQLITE, "jdbc:sqlite:" + dir.resolve("data.db"), "", "",
                Logger.getAnonymousLogger(), List.of(new CoreMigrations(), new EnergyMigrations()));
    }

    static ItemEnergyRepository repo(Database db, java.util.concurrent.Executor main) {
        ItemEnergyRepository r = new ItemEnergyRepository(db, main);
        r.registerType(PortableBattery.ID, 10_000);
        return r;
    }

    static ItemStack battery(UUID id) {
        ItemStack s = mock(ItemStack.class);
        PersistentDataContainer pdc = mock(PersistentDataContainer.class);
        when(s.getAmount()).thenReturn(1);
        when(s.getPersistentDataContainer()).thenReturn(pdc);
        when(pdc.get(com.sack.rpgroll.utilities.registry.UtilitiesItems.ID_KEY, PersistentDataType.STRING)).thenReturn(PortableBattery.ID);
        when(pdc.get(PortableBattery.CHARGE_KEY, PersistentDataType.STRING)).thenReturn(id.toString());
        return s;
    }

    static ItemStack plain() {
        ItemStack s = mock(ItemStack.class);
        when(s.getAmount()).thenReturn(1);
        when(s.getPersistentDataContainer()).thenReturn(mock(PersistentDataContainer.class));
        return s;
    }

    static Device device(ChargingStation t) {
        return new Device(UUID.randomUUID(), t, new BlockPos("w", 0, 64, 0), UUID.randomUUID(), "PRIVATE",
                DeviceState.OFF, new HashMap<>(), new DeviceInventory(t.inventorySize(), ST));
    }

    @BeforeEach void setUp() throws SQLException {
        db = open(dir);
        charge = repo(db, main);
    }

    @AfterEach void close() { db.close(); }

    @Test void copiesShareOneReserve() throws Exception {
        UUID id = UUID.randomUUID();
        ItemStack a = battery(id);
        ItemStack b = battery(id);
        assertEquals(Optional.of(id), charge.idOf(a));
        assertEquals(Optional.of(id), charge.idOf(b));
        assertEquals(10_000, charge.capacity(a));
        assertEquals(0L, await(charge.stored(id))); // nunca cargada: sin fila, se lee 0
        assertEquals(6_000, charge.insert(id, 6_000, false));
        assertEquals(6_000, charge.cachedStored(charge.idOf(b).orElseThrow()));
        assertEquals(4_000, charge.insert(charge.idOf(b).orElseThrow(), 9_000, true)); // simular no cambia nada
        assertEquals(6_000, charge.cachedStored(id));
        assertEquals(4_000, charge.insert(charge.idOf(b).orElseThrow(), 9_000, false)); // la copia no amplía la capacidad
        assertEquals(10_000, charge.extract(id, 20_000, false));
        assertEquals(0, charge.extract(charge.idOf(b).orElseThrow(), 1, false)); // vaciar una vacía la otra
        assertEquals(Optional.empty(), charge.idOf(plain()));
        assertEquals(0, charge.capacity(plain()));
    }

    @Test void unloadedItemIsNeverAssumedEmpty() throws Exception {
        UUID id = UUID.randomUUID();
        charge.idOf(battery(id));
        await(charge.stored(id));
        charge.insert(id, 5_000, false);
        await(charge.flush());

        ItemEnergyRepository fresh = repo(db, main);
        fresh.idOf(battery(id)); // ver el ítem pide la carga
        var loading = fresh.stored(id);
        db.submit(c -> null).join(); // la lectura ya terminó en el hilo de la base, pero el principal no la vio
        // Hasta que la carga vuelve al hilo principal, nada se mueve: ni se llena ni se vacía sobre un 0 supuesto.
        assertEquals(0, fresh.cachedStored(id));
        assertEquals(0, fresh.insert(id, 100, false));
        assertEquals(0, fresh.extract(id, 100, false));
        assertFalse(loading.isDone());
        assertEquals(5_000L, await(loading));
        assertEquals(5_000, fresh.cachedStored(id));
    }

    @Test void stationFillsAndDrainsWithinRate() throws Exception {
        List<Long> relored = new ArrayList<>();
        List<Device> roleChanges = new ArrayList<>();
        ChargingStation t = new ChargingStation(STATION, EnergyConfig.DEFAULTS, () -> BlockLook.of("charging_station"), charge,
                (item, stored) -> { relored.add(stored); return item; }, roleChanges::add);
        assertEquals(new EnergySpec(10_000, 100, 100, EnergyRole.CONSUMER, 0), t.energy());
        Device d = device(t);
        EnergySpec.setStored(d, 10_000);
        UUID id = UUID.randomUUID();
        ItemStack bat = battery(id);
        assertEquals(1, d.inventory.insert(bat, false));
        await(charge.stored(id));
        assertEquals(EnergyRole.CONSUMER, t.energyRole(d)); // por defecto llena

        t.tick(d, 20);
        assertEquals(2_000, charge.cachedStored(id)); // 100 RE/t × 20
        assertEquals(8_000, EnergySpec.stored(d));
        assertEquals(List.of(2_000L), relored);
        assertSame(bat, d.inventory.get(0)); // la lore se reescribe y el ítem sigue en la ranura 0

        t.tick(d, 1_000); // cabrían 100 000: la batería se llena y el búfer queda en 0
        assertEquals(10_000, charge.cachedStored(id));
        assertEquals(0, EnergySpec.stored(d));
        t.tick(d, 20); // nada que mover: no se toca la lore
        assertEquals(2, relored.size());

        t.toggleMode(d);
        assertEquals("DRAIN", d.data(ChargingStation.MODE));
        assertEquals(EnergyRole.PRODUCER, t.energyRole(d));
        assertEquals(List.of(d), roleChanges);
        t.tick(d, 30);
        assertEquals(7_000, charge.cachedStored(id));
        assertEquals(3_000, EnergySpec.stored(d));

        t.toggleMode(d);
        assertEquals(EnergyRole.CONSUMER, t.energyRole(d));
    }

    @Test void stationSkipsAnItemUntilItsReserveLoads() throws Exception {
        ChargingStation t = new ChargingStation(STATION, EnergyConfig.DEFAULTS, () -> BlockLook.of("charging_station"), charge, (item, stored) -> item, d -> { });
        assertEquals(org.bukkit.Material.WAXED_COPPER_GRATE, t.carrier()); // deja pasar la luz: F3
        Device d = device(t);
        EnergySpec.setStored(d, 10_000);
        UUID id = UUID.randomUUID();
        d.inventory.insert(battery(id), false);
        t.tick(d, 20); // la reserva aún no volvió al hilo principal
        assertEquals(10_000, EnergySpec.stored(d));
        await(charge.stored(id));
        t.tick(d, 20);
        assertEquals(8_000, EnergySpec.stored(d));
    }

    @Test void reserveSurvivesRestart() throws Exception {
        UUID id = UUID.randomUUID();
        charge.idOf(battery(id));
        await(charge.stored(id));
        charge.insert(id, 1_234, false);
        await(charge.flush());
        db.close();

        db = open(dir); // SQLite real reabierto: lo cierra @AfterEach
        ItemEnergyRepository again = repo(db, main);
        assertEquals(1_234L, await(again.stored(id)));
        again.idOf(battery(id));
        again.insert(id, 100, false); // ya hay fila: el segundo volcado la actualiza
        await(again.flush());
        db.close();

        db = open(dir);
        assertEquals(1_334L, await(repo(db, main).stored(id)));
    }

    @Test void failedFlushKeepsEntriesDirty() throws Exception {
        UUID id = UUID.randomUUID();
        charge.idOf(battery(id));
        await(charge.stored(id));
        charge.insert(id, 50, false);
        db.close();
        var f = charge.flush();
        assertThrows(java.util.concurrent.CompletionException.class, () -> await(f));
        main.drain();
        assertTrue(charge.dirty(id));
        db = open(dir);
    }

    @Test void eachCreatedBatteryGetsItsOwnReserve() {
        var meta = mock(org.bukkit.inventory.meta.ItemMeta.class);
        PersistentDataContainer pdc = mock(PersistentDataContainer.class);
        when(meta.getPersistentDataContainer()).thenReturn(pdc);
        PortableBattery battery = new PortableBattery(mock(com.sack.rpgroll.common.lang.LangManager.class,
                org.mockito.Mockito.RETURNS_MOCKS), 10_000, () -> {
                    ItemStack s = mock(ItemStack.class);
                    when(s.getItemMeta()).thenReturn(meta);
                    return s;
                });
        for (int i = 0; i < 3; i++) battery.create(); // /dar y /rpgu give N llaman N veces
        var ids = org.mockito.ArgumentCaptor.forClass(String.class);
        org.mockito.Mockito.verify(pdc, org.mockito.Mockito.times(3))
                .set(org.mockito.ArgumentMatchers.eq(PortableBattery.CHARGE_KEY),
                        org.mockito.ArgumentMatchers.eq(PersistentDataType.STRING), ids.capture());
        assertEquals(3, new java.util.HashSet<>(ids.getAllValues()).size());
        org.mockito.Mockito.verify(meta, org.mockito.Mockito.times(3)).setMaxStackSize(1);
    }

    @Test void registeredTypesBringTheirOwnCapacity() {
        charge.registerType("tool_drill", 500);
        UUID id = UUID.randomUUID();
        ItemStack drill = battery(id);
        when(drill.getPersistentDataContainer().get(com.sack.rpgroll.utilities.registry.UtilitiesItems.ID_KEY, PersistentDataType.STRING))
                .thenReturn("tool_drill");
        assertEquals(500, charge.capacity(drill));
        assertEquals(Optional.of(id), charge.idOf(drill));
        assertThrows(IllegalArgumentException.class, () -> charge.registerType("x", 0));
    }

    @Test void stationRejectsNonChargeableItems() {
        ChargingStation t = new ChargingStation(STATION, EnergyConfig.DEFAULTS, () -> BlockLook.of("charging_station"), charge, (item, stored) -> item, d -> { });
        Device d = device(t);
        assertEquals(0, d.inventory.insert(plain(), false));
        assertTrue(t.accepts(0, battery(UUID.randomUUID())));
        assertFalse(t.accepts(1, battery(UUID.randomUUID()))); // solo la ranura 0 carga
        assertEquals(1, d.inventory.insert(battery(UUID.randomUUID()), false));
        assertEquals(0, d.inventory.insert(battery(UUID.randomUUID()), false)); // 0 ocupada; 1..8 bloqueadas
        for (int i = 1; i < 9; i++) assertTrue(d.inventory.get(i).getAmount() == 0);
    }
}
