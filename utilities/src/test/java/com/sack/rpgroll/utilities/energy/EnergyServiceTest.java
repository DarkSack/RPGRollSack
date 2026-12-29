package com.sack.rpgroll.utilities.energy;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.DeviceRow;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class EnergyServiceTest {
    static final EnergySpec PRODUCER = new EnergySpec(1000, 0, 10, EnergyRole.PRODUCER, 0);
    static final EnergySpec CONSUMER = new EnergySpec(1000, 10, 0, EnergyRole.CONSUMER, 0);
    static final EnergySpec STORAGE = new EnergySpec(1000, 10, 10, EnergyRole.STORAGE, 0);
    static final EnergySpec CABLE = new EnergySpec(0, 100, 100, EnergyRole.CABLE, 0);

    final EnergyService service = new EnergyService(EnergyConfig.DEFAULTS);
    final List<BlockPos> changes = new ArrayList<>();

    EnergyServiceTest() {
        service.onChange(changes::add);
    }

    /** Un tipo mínimo con energía (o sin ella, con {@code spec == null}). */
    record Kind(EnergySpec spec) implements DeviceType {
        @Override public String id() { return "test"; }
        @Override public int tier() { return 1; }
        @Override public Material carrier() { return null; }
        @Override public EnergySpec energy() { return spec; }
    }

    static Device device(EnergySpec spec, int x, int y, long stored) {
        Device d = new Device(UUID.randomUUID(), new Kind(spec), new BlockPos("w", x, y, 0), UUID.randomUUID(),
                "PRIVATE", DeviceState.OFF, new HashMap<>(), new DeviceInventory(0, null));
        if (stored > 0) d.data.put("energy", Long.toString(stored));
        return d;
    }

    private void activate(Device... ds) {
        for (Device d : ds) service.onActivate(d);
    }

    private static long total(Device... ds) {
        long t = 0;
        for (Device d : ds) t += EnergySpec.stored(d);
        return t;
    }

    @Test void stationModeChangeMovesItFromConsumerToProducer() {
        var station = new com.sack.rpgroll.utilities.energy.charge.ChargingStation(com.sack.rpgroll.utilities.block.TestBlocks.def("charging_station", "{type: charging_station, tier: 1}"), EnergyConfig.DEFAULTS, () -> com.sack.rpgroll.utilities.block.BlockLook.of("charging_station"),
                org.mockito.Mockito.mock(com.sack.rpgroll.utilities.api.ChargeableItems.class), (i, s) -> i,
                service::refreshRole);
        Device st = new Device(UUID.randomUUID(), station, new BlockPos("w", 0, 0, 0), UUID.randomUUID(), "PRIVATE",
                DeviceState.OFF, new HashMap<>(), new DeviceInventory(9, null));
        st.data.put("energy", "1000");
        Device c = device(CABLE, 1, 0, 0);
        Device k = device(CONSUMER, 2, 0, 0);
        activate(st, c, k);
        service.cycle(10);
        assertEquals(0, EnergySpec.stored(k)); // llenando es consumidora: no da nada

        station.toggleMode(st); // DRAIN: refreshRole la vuelve a meter como productora
        service.cycle(10);
        assertEquals(100, EnergySpec.stored(k));
        assertEquals(900, EnergySpec.stored(st));

        service.onDeactivate(st);
        station.toggleMode(st); // fuera del grafo (descargada o pausada): no vuelve a entrar
        assertTrue(service.networkAt(st.pos).isEmpty());
    }

    @Test void activationJoinsAndDeactivationLeaves() {
        Device p = device(PRODUCER, 0, 0, 1000);
        Device c = device(CABLE, 1, 0, 0);
        Device k = device(CONSUMER, 2, 0, 0);
        Device plain = device(null, 1, 1, 0); // sin energía: ni entra ni avisa
        activate(p, c, k, plain);
        assertEquals(List.of(p.pos, c.pos, k.pos), changes);

        EnergyService.NetworkInfo info = service.networkAt(c.pos).orElseThrow();
        assertEquals(2, info.nodes());
        assertEquals(1000, info.stored());
        assertEquals(2000, info.capacity());
        assertEquals(100, info.throughput());
        assertEquals(0, info.movedLastCycle());
        assertTrue(service.networkAt(plain.pos).isEmpty());

        service.cycle(10); // 10 RE/t × 10 ticks
        assertEquals(900, EnergySpec.stored(p));
        assertEquals(100, EnergySpec.stored(k));
        assertEquals(100, service.networkAt(k.pos).orElseThrow().movedLastCycle());

        service.onDeactivate(k);
        assertTrue(service.networkAt(k.pos).isEmpty());
        assertEquals(1, service.networkAt(c.pos).orElseThrow().nodes());
        service.cycle(10);
        assertEquals(900, EnergySpec.stored(p)); // ya no hay a quién dar
        assertEquals(100, EnergySpec.stored(k));

        service.onDeactivate(c);
        assertTrue(service.networkAt(p.pos).isEmpty());
        assertTrue(service.networkAt(c.pos).isEmpty());
        assertEquals(List.of(p.pos, c.pos, k.pos, k.pos, c.pos), changes);
    }

    @Test void breakingMidCycleConservesEnergy() {
        // P - c1 - c2 - c3 - S, con un consumidor K encima de c2
        Device p = device(PRODUCER, 0, 0, 1000);
        Device c1 = device(CABLE, 1, 0, 0);
        Device c2 = device(CABLE, 2, 0, 0);
        Device c3 = device(CABLE, 3, 0, 0);
        Device s = device(STORAGE, 4, 0, 0);
        Device k = device(CONSUMER, 2, 1, 0);
        activate(p, c1, c2, c3, s, k);
        long before = total(p, s, k);

        service.cycle(10);
        assertEquals(before, total(p, s, k));
        assertEquals(100, EnergySpec.stored(k)); // el consumidor va antes que el almacén

        // Empieza la rotura de K: su fila ya está tomada y no debe cambiar hasta que termine.
        k.busy = true;
        DeviceRow snapshot = k.toRow();
        service.cycle(10);
        assertEquals(snapshot.dataJson(), k.toRow().dataJson());
        assertEquals(100, EnergySpec.stored(s)); // lo que K ya no toma va al almacén
        assertEquals(before, total(p, s, k));

        // Se rompe el cable del medio: la red se parte y nada aparece ni desaparece.
        service.onDeactivate(c2);
        assertNotEquals(service.networkAt(c1.pos).orElseThrow().id(), service.networkAt(c3.pos).orElseThrow().id());
        long p0 = EnergySpec.stored(p);
        service.cycle(10);
        assertEquals(p0, EnergySpec.stored(p)); // la mitad de P ya no tiene receptores
        assertEquals(before, total(p, s, k));
    }

    @Test void unloadingOneChunkSplitsAndReloadRejoins() {
        // Cables de x=14 a x=17: 14 y 15 en el chunk 0, 16 y 17 en el chunk 1.
        Device p = device(PRODUCER, 13, 0, 1000);
        List<Device> cables = new ArrayList<>();
        for (int x = 14; x <= 17; x++) cables.add(device(CABLE, x, 0, 0));
        Device s = device(STORAGE, 18, 0, 0);
        activate(p, s);
        cables.forEach(service::onActivate);
        long id = service.networkAt(p.pos).orElseThrow().id();
        assertEquals(id, service.networkAt(s.pos).orElseThrow().id());

        List<Device> chunk1 = new ArrayList<>(cables.subList(2, 4));
        chunk1.add(s);
        chunk1.forEach(service::onDeactivate);
        assertEquals(1, service.networkAt(p.pos).orElseThrow().nodes());
        assertTrue(service.networkAt(s.pos).isEmpty());
        service.cycle(10);
        assertEquals(1000, EnergySpec.stored(p));

        chunk1.forEach(service::onActivate);
        assertEquals(service.networkAt(p.pos).orElseThrow().id(), service.networkAt(s.pos).orElseThrow().id());
        assertEquals(2, service.networkAt(cables.get(3).pos).orElseThrow().nodes());
        service.cycle(10);
        assertEquals(900, EnergySpec.stored(p));
        assertEquals(100, EnergySpec.stored(s));
    }

    @Test void busyDevicesAreSkipped() {
        Device p = device(PRODUCER, 0, 0, 1000);
        Device c = device(CABLE, 1, 0, 0);
        Device k1 = device(CONSUMER, 2, 0, 0);
        Device k2 = device(CONSUMER, 1, 1, 0);
        activate(p, c, k1, k2);
        k1.busy = true;
        k1.dirty = false;
        service.cycle(10);
        assertEquals(0, EnergySpec.stored(k1));
        assertFalse(k1.dirty);
        assertEquals(100, EnergySpec.stored(k2)); // le llega todo lo que P puede dar

        p.busy = true;
        service.cycle(10);
        assertEquals(900, EnergySpec.stored(p));
        assertEquals(100, EnergySpec.stored(k2));
    }

    @Test void energyPersistsThroughRowRoundTrip() {
        Device p = device(PRODUCER, 0, 0, 1000);
        Device c = device(CABLE, 1, 0, 0);
        Device s = device(STORAGE, 2, 0, 0);
        activate(p, c, s);
        service.cycle(7);
        assertEquals(70, EnergySpec.stored(s));
        assertTrue(s.dirty);
        DeviceRow row = s.toRow();
        Device back = Device.fromRow(row, s.type, null);
        assertEquals("70", back.data("energy"));
        assertEquals(70, EnergySpec.stored(back));
    }

    @Test void deviceInTwoNetworksSharesItsBudget() {
        // P toca dos cables de redes distintas, cada una con un consumidor: en total no da más de 10 RE/t.
        Device p = device(PRODUCER, 0, 0, 1000);
        Device ca = device(CABLE, 1, 0, 0);
        Device cb = device(CABLE, -1, 0, 0);
        Device ka = device(CONSUMER, 2, 0, 0);
        Device kb = device(CONSUMER, -2, 0, 0);
        activate(p, ca, cb, ka, kb);
        assertNotEquals(service.networkAt(ca.pos).orElseThrow().id(), service.networkAt(cb.pos).orElseThrow().id());
        service.cycle(10);
        assertEquals(900, EnergySpec.stored(p));
        assertEquals(100, total(ka, kb));
    }

    @Test void storedAboveCapacityIsClampedWhenBuildingNodes() {
        Device p = device(PRODUCER, 0, 0, 5000); // fila vieja con más de lo que cabe
        Device c = device(CABLE, 1, 0, 0);
        Device k = device(CONSUMER, 2, 0, 0);
        activate(p, c, k);
        assertEquals(1000, service.networkAt(c.pos).orElseThrow().stored());
        service.cycle(10);
        assertEquals(900, EnergySpec.stored(p));
        assertEquals(100, EnergySpec.stored(k));
    }

    // --- I2: la red respeta el dueño y el acceso de cada pieza ---

    final UUID owner = UUID.randomUUID();
    final UUID stranger = UUID.randomUUID();

    /** El modelo de los menús, sin nadie de confianza. */
    private void ownership() {
        var trust = org.mockito.Mockito.mock(com.sack.rpgroll.utilities.device.TrustRepository.class);
        service.access((who, o, access) ->
                com.sack.rpgroll.utilities.device.DeviceListener.canAccess(who, o, access, trust, true));
    }

    private static Device owned(EnergySpec spec, int x, UUID owner, String access, long stored) {
        Device d = new Device(UUID.randomUUID(), new Kind(spec), new BlockPos("w", x, 0, 0), owner, access,
                DeviceState.OFF, new HashMap<>(), new DeviceInventory(0, null));
        if (stored > 0) d.data.put("energy", Long.toString(stored));
        return d;
    }

    @Test void strangersCableNextToAPrivateBatteryDoesNotJoinItsNetwork() {
        ownership();
        Device battery = owned(STORAGE, 0, owner, "PRIVATE", 1000);
        Device cable = owned(CABLE, 1, stranger, "TRUSTED", 0);
        Device sink = owned(CONSUMER, 2, stranger, "PRIVATE", 0);
        activate(battery, cable, sink);

        assertTrue(service.networkAt(battery.pos).isEmpty());
        assertEquals(1, service.networkAt(cable.pos).orElseThrow().nodes()); // solo su propia máquina
        service.cycle(10);
        assertEquals(1000, EnergySpec.stored(battery));
        assertEquals(0, EnergySpec.stored(sink));

        Device mine = owned(CABLE, -1, owner, "TRUSTED", 0); // un cable del dueño al otro lado sí conecta
        activate(mine);
        assertEquals(1, service.networkAt(battery.pos).orElseThrow().nodes());
    }

    @Test void sameOwnerConnects() {
        ownership();
        Device battery = owned(STORAGE, 0, owner, "PRIVATE", 1000);
        Device cable = owned(CABLE, 1, owner, "TRUSTED", 0);
        Device sink = owned(CONSUMER, 2, owner, "PRIVATE", 0);
        activate(battery, cable, sink);
        service.cycle(10);
        assertEquals(900, EnergySpec.stored(battery));
        assertEquals(100, EnergySpec.stored(sink));
    }

    @Test void publicPiecesConnectAcrossOwners() {
        ownership();
        Device battery = owned(STORAGE, 0, owner, "PUBLIC", 1000);
        Device cable = owned(CABLE, 1, stranger, "PUBLIC", 0);
        Device sink = owned(CONSUMER, 2, stranger, "PRIVATE", 0);
        activate(battery, cable, sink);
        service.cycle(10);
        assertEquals(900, EnergySpec.stored(battery));
        assertEquals(100, EnergySpec.stored(sink));
    }

    @Test void publicOnOneSideIsNotEnoughTheOtherEndMustAllowItToo() {
        ownership();
        // La batería es pública, pero el cable del extraño no está abierto al dueño de la batería: así nadie cuelga
        // una batería pública del cable de otro para llevarse lo de sus generadores.
        Device battery = owned(STORAGE, 0, owner, "PUBLIC", 1000);
        Device cable = owned(CABLE, 1, stranger, "TRUSTED", 0);
        Device sink = owned(CONSUMER, 2, stranger, "PRIVATE", 0);
        activate(battery, cable, sink);
        service.cycle(10);
        assertEquals(1000, EnergySpec.stored(battery));
        assertEquals(0, EnergySpec.stored(sink));
    }

    @Test void switchingAccessConnectsAndDisconnects() {
        ownership();
        Device battery = owned(STORAGE, 0, owner, "PRIVATE", 1000);
        Device cable = owned(CABLE, 1, stranger, "PUBLIC", 0);
        Device sink = owned(CONSUMER, 2, stranger, "PRIVATE", 0);
        activate(battery, cable, sink);
        service.cycle(10);
        assertEquals(0, EnergySpec.stored(sink));

        battery.access = "PUBLIC"; // lo que hace el menú de acceso
        service.cycle(10);
        assertEquals(100, EnergySpec.stored(sink));
        assertEquals(900, EnergySpec.stored(battery));
        assertTrue(service.networkAt(battery.pos).isPresent());

        battery.access = "PRIVATE";
        service.cycle(10);
        assertEquals(100, EnergySpec.stored(sink));
        assertEquals(900, EnergySpec.stored(battery));
        assertTrue(service.networkAt(battery.pos).isEmpty());
        assertEquals(1, service.networkAt(cable.pos).orElseThrow().nodes());
    }

    // --- I2, ronda 2: la confianza también rehace las aristas ---

    final com.sack.rpgroll.utilities.device.TrustRepository trust =
            org.mockito.Mockito.mock(com.sack.rpgroll.utilities.device.TrustRepository.class);

    /** Batería del dueño, cable y máquina del extraño, todo TRUSTED (lo que trae una colocación). */
    private Device[] trustedPieces(boolean mutual) {
        org.mockito.Mockito.when(trust.isTrusted(owner, stranger)).thenReturn(mutual);
        org.mockito.Mockito.when(trust.isTrusted(stranger, owner)).thenReturn(mutual);
        service.access((who, o, access) ->
                com.sack.rpgroll.utilities.device.DeviceListener.canAccess(who, o, access, trust, true), trust::version);
        Device battery = owned(STORAGE, 0, owner, "TRUSTED", 1000);
        Device cable = owned(CABLE, 1, stranger, "TRUSTED", 0);
        Device sink = owned(CONSUMER, 2, stranger, "PRIVATE", 0);
        activate(battery, cable, sink);
        return new Device[]{battery, cable, sink};
    }

    @Test void untrustDisconnectsOnTheNextCycle() {
        Device[] p = trustedPieces(true);
        service.cycle(10);
        assertEquals(100, EnergySpec.stored(p[2]));

        org.mockito.Mockito.when(trust.isTrusted(owner, stranger)).thenReturn(false); // el dueño retira la confianza
        org.mockito.Mockito.when(trust.version()).thenReturn(1L);
        service.cycle(10);
        service.cycle(10);
        assertEquals(100, EnergySpec.stored(p[2]));
        assertEquals(900, EnergySpec.stored(p[0]));
        assertTrue(service.networkAt(p[0].pos).isEmpty());
    }

    @Test void trustConnectsOnTheNextCycle() {
        Device[] p = trustedPieces(false);
        service.cycle(10);
        assertEquals(0, EnergySpec.stored(p[2]));

        org.mockito.Mockito.when(trust.isTrusted(owner, stranger)).thenReturn(true);
        org.mockito.Mockito.when(trust.isTrusted(stranger, owner)).thenReturn(true);
        org.mockito.Mockito.when(trust.version()).thenReturn(1L);
        service.cycle(10);
        assertEquals(100, EnergySpec.stored(p[2]));
    }

    @Test void noRebuildWhileTheTrustVersionIsUnchanged() {
        Device[] p = trustedPieces(false);
        service.cycle(10);
        changes.clear();
        org.mockito.Mockito.when(trust.isTrusted(owner, stranger)).thenReturn(true);
        org.mockito.Mockito.when(trust.isTrusted(stranger, owner)).thenReturn(true);
        service.cycle(10); // sin versión nueva no se recorre nada
        assertTrue(changes.isEmpty());
        assertEquals(0, EnergySpec.stored(p[2]));
    }

    // ---- máquinas de varios bloques (4E) ----

    private static BlockPos p(int x, int y) {
        return new BlockPos("w", x, y, 0);
    }

    /** Tres cables suyos y uno de otra red tocan la misma máquina: cuenta una vez y no recibe más. */
    @Test void aBigMachineIsOneConsumer() {
        Device a = device(PRODUCER, 0, 0, 2000);
        Device c1 = device(CABLE, 1, 0, 0);
        Device c2 = device(CABLE, 1, 1, 0);
        Device c3 = device(CABLE, 1, 2, 0);
        Device b = device(PRODUCER, 6, 0, 2000);
        Device c4 = device(CABLE, 5, 0, 0);
        Device big = device(CONSUMER, 3, 0, 0);
        big.standing = Device.Standing.INCOMPLETE;
        activate(a, c1, c2, c3, b, c4, big);
        service.cycle(10);
        assertEquals(0, EnergySpec.stored(big));
        assertEquals(1, service.networkAt(c1.pos).orElseThrow().nodes());

        big.standing = Device.Standing.WHOLE;
        changes.clear();
        service.extent(big, java.util.Set.of(p(2, 0), p(2, 1), p(2, 2), p(4, 0)));
        activate(big);
        assertEquals(java.util.Set.of(p(3, 0), p(2, 0), p(2, 1), p(2, 2), p(4, 0)), java.util.Set.copyOf(changes));
        assertEquals(2, service.networkAt(c1.pos).orElseThrow().nodes());
        assertEquals(2, service.networksAt(p(2, 1)).size() + service.networksAt(p(4, 0)).size());
        assertEquals(List.of(big.pos), service.topNodes(p(2, 1), 5).stream().map(EnergyService.NodeInfo::pos)
                .filter(q -> !q.equals(a.pos)).toList());
        service.cycle(10);
        assertEquals(10 * CONSUMER.maxIn(), EnergySpec.stored(big));

        service.onDeactivate(big); // en pausa
        service.cycle(10);
        assertEquals(10 * CONSUMER.maxIn(), EnergySpec.stored(big));
        activate(big);
        assertEquals(2, service.networkAt(c2.pos).orElseThrow().nodes()); // recuerda dónde está

        service.extent(big, java.util.Set.of()); // desmontada
        assertTrue(service.networksAt(p(2, 1)).isEmpty());
        assertEquals(1, service.networkAt(c2.pos).orElseThrow().nodes());
    }

    @Test void changingItsAccessRedoesEveryLink() {
        Device c = device(CABLE, 1, 0, 0);
        Device big = device(CONSUMER, 3, 0, 0);
        service.access((who, owner, access) -> who.equals(owner) || access.equals("PUBLIC"));
        big.standing = Device.Standing.WHOLE;
        service.extent(big, java.util.Set.of(p(2, 0)));
        c.access = "PUBLIC";
        activate(c, big);
        assertEquals(0, service.networkAt(c.pos).orElseThrow().nodes());
        big.access = "PUBLIC";
        service.cycle(10);
        assertEquals(1, service.networkAt(c.pos).orElseThrow().nodes());
    }

    private final com.sack.rpgroll.utilities.store.TrashLog burned = new com.sack.rpgroll.utilities.store.TrashLog(audit(), s -> "");
    private long gone;

    private com.sack.rpgroll.utilities.audit.AuditLog audit() {
        return org.mockito.Mockito.mock(com.sack.rpgroll.utilities.audit.AuditLog.class, i -> {
            if (i.getMethod().getName().equals("record")) gone += Long.parseLong(i.<String>getArgument(3).split(" ")[0]);
            return null;
        });
    }

    private Device trash(int x, int y) {
        var type = new com.sack.rpgroll.utilities.store.TrashType(com.sack.rpgroll.utilities.block.TestBlocks.def("t", "{type: trash, tier: 1, of: energy, rate: 50}"),
                () -> com.sack.rpgroll.utilities.block.BlockLook.of("t"), () -> null, () -> null, null, burned, d -> { });
        return new Device(UUID.randomUUID(), type, new BlockPos("w", x, y, 0), UUID.randomUUID(), "PRIVATE", DeviceState.OFF, new HashMap<>(), new DeviceInventory(0, null));
    }

    @Test void theTrashBurnsOnlyWhatFitsInNoBattery() {
        Device p = device(PRODUCER, 0, 0, 1000);
        Device c = device(CABLE, 1, 0, 0);
        Device battery = device(STORAGE, 2, 0, 900);
        Device user = device(CONSUMER, 1, 1, 950);
        Device bin = trash(1, -1);
        activate(p, c, battery, user, bin);
        for (int i = 0; i < 4; i++) service.cycle(10); // 100 RE cada una: 50 a la que gasta y 100 a la batería
        assertEquals(List.of(1000L, 1000L), List.of(EnergySpec.stored(user), EnergySpec.stored(battery)));
        assertEquals(850, EnergySpec.stored(p));
        burned.minute();
        assertEquals(0, gone, "apagada");
        com.sack.rpgroll.utilities.store.TrashType.toggle(bin);
        service.cycle(10);
        burned.minute();
        assertEquals(100, gone);
        assertEquals(750, EnergySpec.stored(p));
        assertEquals(1000, EnergySpec.stored(battery), "nada de lo que guardan");
        assertEquals(0, EnergySpec.stored(bin));
        assertEquals(100, service.networkAt(c.pos).orElseThrow().movedLastCycle());
        battery.data.put("energy", "0");
        service.cycle(10);
        burned.minute();
        assertEquals(100, gone, "con sitio en la batería, no");
        assertEquals(850 + 1000 + 1000, total(p, battery, user) + gone + 1000, "cuadra");
    }

    @Test void theCableStillLimitsWhatIsBurned() {
        Device p = device(new EnergySpec(1000, 0, 1000, EnergyRole.PRODUCER, 0), 0, 0, 1000);
        Device c = device(new EnergySpec(0, 3, 3, EnergyRole.CABLE, 0), 1, 0, 0);
        Device user = device(CONSUMER, 1, 1, 990);
        Device bin = trash(1, -1);
        com.sack.rpgroll.utilities.store.TrashType.toggle(bin);
        activate(p, c, user, bin);
        service.cycle(10);
        burned.minute();
        assertEquals(List.of(1000L, 20L), List.of(EnergySpec.stored(user), gone));
    }
}
