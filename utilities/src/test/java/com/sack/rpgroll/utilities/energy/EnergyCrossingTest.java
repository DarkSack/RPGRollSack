package com.sack.rpgroll.utilities.energy;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.pipe.BridgeType;
import com.sack.rpgroll.utilities.pipe.Carry;
import com.sack.rpgroll.utilities.pipe.Crossing;
import com.sack.rpgroll.utilities.pipe.LinkType;
import com.sack.rpgroll.utilities.world.Front;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** La energía por puentes y enlaces. Las filas van en z y las redes son de cable T5: 50 000 RE por tick. */
class EnergyCrossingTest {
    static final int EAST = 2;
    static final int WEST = 3;
    static final BridgeType BRIDGE = new BridgeType(TestBlocks.def("network_bridge", "{type: bridge, tier: 2}"), EnergyConfig.DEFAULTS,
            () -> BlockLook.of("b"), d -> true);
    static final LinkType SENDER = link("send");
    static final LinkType RECEIVER = link("receive");
    static final EnergySpec GEN = new EnergySpec(10_000_000, 0, 50_000, EnergyRole.PRODUCER, 0);
    static final EnergySpec SINK = new EnergySpec(10_000_000, 50_000, 0, EnergyRole.CONSUMER, 0);
    static final EnergySpec BATTERY = new EnergySpec(10_000_000, 50_000, 50_000, EnergyRole.STORAGE, 0);

    final EnergyService service = new EnergyService(EnergyConfig.DEFAULTS);
    final Map<Device, List<Device>> links = new HashMap<>();
    final Set<Device> shut = new HashSet<>();
    final Map<Device, Long> passed = new HashMap<>();
    final List<List<Device>> moved = new ArrayList<>();
    final List<Device> all = new ArrayList<>();

    EnergyCrossingTest() {
        service.crossings(d -> links.getOrDefault(d, List.of()), d -> !shut.contains(d) && Crossing.carries(d, Carry.ENERGY), (from, to, n) -> {
            passed.merge(from, n, Long::sum);
            if (to != null) moved.add(List.of(from, to));
        });
    }

    static LinkType link(String role) {
        return new LinkType(TestBlocks.def("link", "{type: link, tier: 4, role: " + role + ", reach: world}"), EnergyConfig.DEFAULTS,
                () -> BlockLook.of("l"), d -> true);
    }

    private Device put(DeviceType t, int x, int z, long stored) {
        Device d = new Device(UUID.randomUUID(), t, new BlockPos("w", x, 0, z), new UUID(0, 1), "TRUSTED", DeviceState.OFF,
                new HashMap<>(), new DeviceInventory(0, null));
        if (stored > 0) EnergySpec.setStored(d, stored);
        service.onActivate(d);
        all.add(d);
        return d;
    }

    private Device put(EnergySpec s, int x, int z, long stored) { return put(new EnergyServiceTest.Kind(s), x, z, stored); }

    private Device cable(int x, int z) { return put(TestBlocks.cable(5), x, z, 0); }

    private Device bridge(int x, int z, int face) {
        Device d = new Device(UUID.randomUUID(), BRIDGE, new BlockPos("w", x, 0, z), new UUID(0, 1), "TRUSTED", DeviceState.OFF,
                new HashMap<>(), new DeviceInventory(0, null));
        Front.set(d, face);
        service.onActivate(d);
        all.add(d);
        return d;
    }

    private static long in(Device d) { return EnergySpec.stored(d); }

    private long total() { return all.stream().mapToLong(EnergySpec::stored).sum(); }

    private void run(int cycles) { for (int i = 0; i < cycles; i++) service.cycle(10); }

    @Test void aBridgePassesItsOwnPaceAndSlowsNobody() {
        Device gen = put(GEN, 0, 0, 10_000_000);
        cable(1, 0);
        Device near = put(new EnergySpec(10_000_000, 49_000, 0, EnergyRole.CONSUMER, 0), 1, 1, 0);
        Device bridge = bridge(2, 0, EAST);
        cable(3, 0);
        Device far = put(SINK, 4, 0, 0);
        run(1);
        assertEquals(490_000, in(near));                   // todo lo que pide
        assertEquals(5_000, in(bridge) + in(far));         // 500 por tick
        run(9);
        assertEquals(50_000, in(bridge) + in(far));
        assertTrue(in(far) >= 45_000);
        assertEquals(50_000, passed.get(bridge));
        assertEquals(10_000_000, total());
        Device local = put(GEN, 3, 1, 1_000_000);
        long before = in(far);
        run(1);
        assertTrue(in(far) - before >= 500_000, () -> "" + in(far)); // el puente no frena la red de delante
        assertTrue(in(local) < 1_000_000);
    }

    /** Si uno de los dos lados se guarda (se descarga su chunk), los demás van con él: si no, una caída duplicaría la energía. */
    @Test void everyoneWhoseEnergyChangedIsTold() {
        Device from = put(BATTERY, 0, 0, 1_000_000);
        cable(1, 0);
        Device sender = put(SENDER, 2, 0, 0);
        Device receiver = put(RECEIVER, 20, 0, 0);
        cable(21, 0);
        Device to = put(BATTERY, 22, 0, 0);
        Device alone = put(BATTERY, 40, 0, 500);
        links.put(sender, List.of(receiver));
        Set<Device> told = new HashSet<>();
        service.onMoved(told::add);
        run(3);
        assertEquals(0, in(sender)); // recibe y entrega lo mismo en cada ciclo: su fila no cambia
        assertEquals(Set.of(from, receiver, to), told);
        assertEquals(500, in(alone));
        assertEquals(1_000_500, total());
    }

    @Test void nothingComesBack() {
        Device far = put(BATTERY, 0, 0, 100_000);
        cable(1, 0);
        bridge(2, 0, WEST);                                // da al oeste
        cable(3, 0);
        Device near = put(BATTERY, 4, 0, 0);
        run(5);
        assertEquals(List.of(100_000L, 0L), List.of(in(far), in(near)));
    }

    @Test void aBatteryRightBehindTheBridgeGivesToo() {
        Device battery = put(BATTERY, 0, 0, 100_000);
        bridge(1, 0, EAST);
        cable(2, 0);
        Device far = put(SINK, 3, 0, 0);
        run(3);
        assertTrue(in(far) >= 10_000);
        assertEquals(100_000, total());
        assertEquals(85_000, in(battery));
    }

    @Test void aTransmitterSharesAmongItsReceivers() {
        put(GEN, 0, 0, 10_000_000);
        Device s = put(SENDER, 1, 0, 0);
        Device a = put(RECEIVER, 0, 10, 0);
        Device b = put(RECEIVER, 0, 20, 0);
        Device full = put(RECEIVER, 0, 30, 200_000);
        links.put(s, List.of(a, b, full));
        run(1);
        assertEquals(List.of(50_000L, 50_000L, 200_000L), List.of(in(a), in(b), in(full)));
        assertEquals(List.of(List.of(s, a), List.of(s, b)), moved);
        assertEquals(100_000, passed.get(s));
        Device sink = put(SINK, 1, 10, 0);
        run(1);
        assertTrue(in(sink) > 0);
        shut.add(s);
        long before = in(b);
        run(3);
        assertEquals(before, in(b));
        assertEquals(10_200_000, total());
    }

    @Test void whatIsBusyWaits() {
        put(GEN, 0, 0, 1_000_000);
        Device s = put(SENDER, 1, 0, 0);
        Device r = put(RECEIVER, 0, 10, 0);
        links.put(s, List.of(r));
        r.busy = true;
        run(2);
        assertEquals(0, in(r));
        r.busy = false;
        s.busy = true;
        long held = in(s);
        run(2);
        assertEquals(List.of(held, 0L), List.of(in(s), in(r)));
    }

    /** Dos enlaces cruzados, tres en triángulo y un receptor en la red de quien le envía. */
    @Test void energyThatCouldComeBackDoesNotGo() {
        Device home = put(BATTERY, 0, 0, 1_000_000);
        cable(1, 0);
        Device s1 = put(SENDER, 2, 0, 0);
        Device r2 = put(RECEIVER, 1, 1, 0);
        put(BATTERY, 0, 10, 0);
        cable(1, 10);
        Device r1 = put(RECEIVER, 2, 10, 0);
        Device s2 = put(SENDER, 1, 11, 0);
        links.put(s1, List.of(r1));
        run(1);
        assertFalse(service.loops(s1));
        assertTrue(in(r1) > 0);
        links.put(s2, List.of(r2));
        long there = in(r1);
        run(3);
        assertTrue(service.loops(s1) && service.loops(s2));
        assertEquals(0, in(r2));
        assertTrue(in(r1) <= there);
        Crossing.toggle(s2, Carry.ENERGY);                 // se quita el botón a la vuelta
        run(1);
        assertFalse(service.loops(s1));
        long before = in(home);
        run(1);
        assertTrue(in(home) < before);
        assertEquals(1_000_000, total());
    }

    @Test void aTriangleAndAReceiverAtHome() {
        List<Device> s = new ArrayList<>();
        List<Device> r = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            cable(1, i * 10);
            s.add(put(SENDER, 2, i * 10, 0));
            r.add(put(RECEIVER, 0, i * 10, 0));
        }
        links.put(s.get(0), List.of(r.get(1)));
        links.put(s.get(1), List.of(r.get(2)));
        run(1);
        assertTrue(s.stream().noneMatch(service::loops));
        links.put(s.get(2), List.of(r.get(0)));
        run(1);
        assertTrue(s.stream().allMatch(service::loops));
        links.clear();
        links.put(s.get(0), List.of(r.get(0)));
        run(1);
        assertTrue(service.loops(s.get(0)));
        assertFalse(service.loops(s.get(1)));
    }

    /** Un círculo no estropea lo que cuelga de él ni lo que le llega de fuera. */
    @Test void onlyTheOnesInTheCircleStop() {
        put(GEN, 0, 50, 1_000_000);
        cable(1, 50);
        Device in = put(SENDER, 2, 50, 0);
        cable(1, 0);
        Device r0 = put(RECEIVER, 0, 0, 0);
        Device a = put(SENDER, 2, 0, 0);
        Device back = put(RECEIVER, 1, 1, 0);
        cable(1, 10);
        Device ra = put(RECEIVER, 0, 10, 0);
        Device b = put(SENDER, 2, 10, 0);
        Device out = put(SENDER, 1, 11, 0);
        Device end = put(RECEIVER, 0, 20, 0);
        links.put(in, List.of(r0));
        links.put(a, List.of(ra));
        links.put(b, List.of(back));
        links.put(out, List.of(end));
        run(1);
        assertEquals(List.of(false, true, true, false), List.of(service.loops(in), service.loops(a), service.loops(b), service.loops(out)));
        assertTrue(in(r0) > 0);
    }

    @Test void aThousandCyclesLoseNothing() {
        put(GEN, 0, 0, 9_999_999);
        cable(1, 0);
        put(BATTERY, 1, 1, 1_234_567);
        Device s = put(SENDER, 2, 0, 0);
        List<Device> rs = new ArrayList<>();
        for (int i = 1; i <= 3; i++) {
            rs.add(put(RECEIVER, 0, i * 10, 0));
            bridge(1, i * 10, EAST);
            put(BATTERY, 2, i * 10, 0);
        }
        links.put(s, rs);
        long before = total();
        run(1_000);
        assertEquals(before, total());
    }
}
