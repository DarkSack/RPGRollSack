package com.sack.rpgroll.utilities.energy;

import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceDisplays;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class CableTypeTest {

    @Test void cableTypesTakeTheTierTransferFromTheConfig() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString("tiers:\n  1:\n    transfer: 7\n  2:\n    transfer: 70\n  3:\n    transfer: 700\n");
        EnergyConfig config = EnergyConfig.load(y);
        long[] expected = {7, 70, 700};
        for (int t = 1; t <= 3; t++) {
            String id = "energy_cable_t" + t;
            CableType c = new CableType(TestBlocks.def(id, "{type: cable, tier: " + t + "}"), config, () -> BlockLook.of(id));
            assertEquals(id, c.id());
            assertEquals(t, c.tier());
            assertEquals("rpgroll_utilities:" + id, c.itemModel());
            assertEquals(Material.BARRIER, c.carrier());
            assertTrue(c.plainDrop());
            assertEquals(0, c.inventorySize());
            assertEquals(1.0f, c.displayScale());
            assertEquals(new EnergySpec(0, expected[t - 1], expected[t - 1], EnergyRole.CABLE, 0), c.energy());
        }
    }

    @Test void copiedCableUsesItsTransfer() {
        CableType fast = new CableType(TestBlocks.def("cable_super", "{type: cable, tier: 3, transfer: 8000}"),
                EnergyConfig.DEFAULTS, () -> BlockLook.of("energy_cable_t3"));
        assertEquals("cable_super", fast.id());
        assertEquals(new EnergySpec(0, 8_000, 8_000, EnergyRole.CABLE, 0), fast.energy());
        CableType plain = new CableType(TestBlocks.def("cable_plain", "{type: cable, tier: 2}"),
                EnergyConfig.DEFAULTS, () -> BlockLook.of("energy_cable_t2"));
        assertEquals(500, plain.energy().maxIn()); // sin transfer, el del nivel 2
    }

    // --- brazos ---

    final ChunkIndex index = new ChunkIndex();
    final DeviceDisplays displays = mock(DeviceDisplays.class);
    final CableDisplays cables = new CableDisplays(index, displays, Runnable::run, LOG); // sin esperar al tick
    static final CableType CABLE = TestBlocks.cable(1);
    static final java.util.logging.Logger LOG = java.util.logging.Logger.getAnonymousLogger();

    CableTypeTest() {
        when(displays.flags(any(), any())).thenReturn(true); // cada cable tiene su display
    }

    record Kind(EnergySpec spec) implements DeviceType {
        @Override public String id() { return "test"; }
        @Override public int tier() { return 1; }
        @Override public Material carrier() { return Material.STONE; }
        @Override public EnergySpec energy() { return spec; }
    }

    private Device put(DeviceType type, int x, int y, int z) {
        Device d = new Device(UUID.randomUUID(), type, new BlockPos("w", x, y, z), UUID.randomUUID(), "PRIVATE",
                DeviceState.OFF, new HashMap<>(), new DeviceInventory(0, null));
        index.put(d);
        return d;
    }

    @Test void connectionFlagsFollowNeighbours() {
        Device center = put(CABLE, 0, 64, 0);
        Device north = put(CABLE, 0, 64, -1);
        put(new Kind(new EnergySpec(1000, 10, 0, EnergyRole.CONSUMER, 0)), 0, 65, 0); // arriba: máquina con energía
        put(new Kind(null), 1, 64, 0);                                               // este: sin energía, no cuenta
        Device breaking = put(CABLE, -1, 64, 0);                                     // oeste: rotura en curso
        breaking.busy = true;

        cables.refresh(center.pos);

        // N, S, E, W, UP, DOWN
        verify(displays).flags(center, List.of(true, false, false, false, true, false));
        verify(displays).flags(north, List.of(false, true, false, false, false, false));
        verify(displays).flags(eq(breaking), any()); // también se redibuja: su display se va con la rotura
        verify(displays, times(3)).flags(any(), any()); // la máquina y el bloque sin energía no tienen brazos
    }

    @Test void manyRefreshesInOneTickDrawEachCableOnceAndUnchangedArmsAreSkipped() {
        var main = new com.sack.rpgroll.utilities.MainQueue(java.util.logging.Logger.getAnonymousLogger());
        CableDisplays queued = new CableDisplays(index, displays, main, LOG);
        List<Device> row = new java.util.ArrayList<>();
        for (int x = 0; x < 5; x++) row.add(put(CABLE, x, 64, 0));

        row.forEach(d -> queued.refresh(d.pos)); // como al cargar un chunk: una activación por cable en el mismo tick
        verify(displays, never()).flags(any(), any()); // se dibuja en la vuelta siguiente del hilo principal
        main.drain();
        for (Device d : row) verify(displays, times(1)).flags(eq(d), any());
        verify(displays, times(5)).flags(any(), any());
        // N, S, E, W, UP, DOWN
        verify(displays).flags(row.get(0), List.of(false, false, true, false, false, false));
        verify(displays).flags(row.get(2), List.of(false, false, true, true, false, false));

        clearInvocations(displays);
        queued.refresh(row.get(2).pos); // nada cambió alrededor: ni búsqueda ni setItemStack
        main.drain();
        verify(displays, never()).flags(any(), any());

        index.remove(row.get(4).id); // se va el último: solo cambia el brazo de su vecino
        queued.refresh(row.get(4).pos);
        main.drain();
        verify(displays).flags(row.get(3), List.of(false, false, false, true, false, false));
        verify(displays, times(1)).flags(any(), any());
        clearInvocations(displays);

        Device again = put(CABLE, 4, 64, 0); // uno nuevo en la misma posición tiene un display nuevo: se dibuja
        queued.refresh(again.pos);
        main.drain();
        verify(displays).flags(again, List.of(false, false, false, true, false, false));
    }

    @Test void oneFailingDrawDoesNotDropTheRest() {
        var main = new com.sack.rpgroll.utilities.MainQueue(LOG);
        CableDisplays queued = new CableDisplays(index, displays, main, LOG);
        Device bad = put(CABLE, 0, 64, 0);
        Device far = put(CABLE, 10, 64, 0);
        doThrow(new IllegalStateException("display roto")).when(displays).flags(eq(bad), any());
        queued.refresh(bad.pos);
        queued.refresh(far.pos);
        main.drain();
        verify(displays).flags(eq(far), any()); // el que va detrás del que falla también se dibuja
    }

    @Test void aCableWithoutDisplayIsRetriedOnTheNextRefresh() {
        var main = new com.sack.rpgroll.utilities.MainQueue(LOG);
        CableDisplays queued = new CableDisplays(index, displays, main, LOG);
        Device c = put(CABLE, 0, 64, 0);
        when(displays.flags(eq(c), any())).thenReturn(false); // su display aún no está (entidades sin cargar)
        queued.refresh(c.pos);
        main.drain();
        queued.refresh(c.pos); // mismos brazos, pero no se dibujó nada: se vuelve a intentar
        main.drain();
        verify(displays, times(2)).flags(eq(c), any());
    }
}
