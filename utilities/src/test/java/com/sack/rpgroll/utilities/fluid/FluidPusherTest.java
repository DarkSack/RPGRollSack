package com.sack.rpgroll.utilities.fluid;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.FluidRole;
import com.sack.rpgroll.utilities.api.TankSpec;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.DeviceRow.FluidAmount;
import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.machine.Faces;
import com.sack.rpgroll.utilities.machine.ItemPusher;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class FluidPusherTest {
    private static final int EAST = 2;
    private static final int WEST = 3;
    private static final TankSpec BUFFER = new TankSpec(FluidRole.BUFFER, 16_000);
    private static final TankSpec IN = new TankSpec(FluidRole.INPUT, 8_000);
    private static final TankSpec OUT = new TankSpec(FluidRole.OUTPUT, 8_000);

    private final ChunkIndex index = new ChunkIndex();
    private final List<List<Device>> moved = new ArrayList<>();
    private boolean mutual = true;
    private final ItemPusher pusher = new ItemPusher(index, (a, b) -> mutual, (a, b) -> moved.add(List.of(a, b)),
            new FluidPusher(() -> BucketsTest.FLUIDS, tier -> EnergyConfig.DEFAULTS.tier(tier).fluidTransfer(), List.of()));

    private Device device(int x, int tier, int slots, TankSpec... tanks) {
        DeviceType t = new DeviceType() {
            @Override public String id() { return "test"; }
            @Override public int tier() { return tier; }
            @Override public int inventorySize() { return slots; }
            @Override public List<TankSpec> tanks() { return List.of(tanks); }
        };
        Device d = new Device(UUID.randomUUID(), t, new BlockPos("w", x, 64, 0), UUID.randomUUID(), "PRIVATE",
                DeviceState.OFF, new HashMap<>(), new DeviceInventory(slots, new FakeStacks()));
        index.put(d);
        return d;
    }

    /** Un dispositivo con eso en su primer depósito y la cara del este en salida. */
    private Device source(int tier, String fluid, long amount, TankSpec... tanks) {
        Device d = device(0, tier, 0, tanks);
        d.fluids.load(Map.of(0, new FluidAmount(fluid, amount)));
        Faces.cycle(d, EAST);
        d.dirty = false;
        return d;
    }

    @Test void pushesUpToTheTierRate() {
        long[] rates = {250, 1_000, 4_000};
        for (int tier = 1; tier <= 3; tier++) {
            Device from = source(tier, "water", 5_000, BUFFER);
            Device to = device(1, 1, 0, BUFFER);
            pusher.push(from);
            assertEquals(rates[tier - 1], to.fluids.amount(0));
            assertEquals(5_000 - rates[tier - 1], from.fluids.amount(0));
        }
    }

    /** El caudal es por cara, no por depósito. */
    @Test void twoTanksShareTheRate() {
        Device from = source(1, "water", 200, OUT, OUT);
        from.fluids.load(Map.of(0, new FluidAmount("water", 200), 1, new FluidAmount("lava", 200)));
        Device to = device(1, 1, 0, IN, IN);
        pusher.push(from);
        assertEquals(200, to.fluids.amount(0));
        assertEquals(50, to.fluids.amount(1));
    }

    @Test void movesOnlyWhatFits() {
        Device from = source(2, "water", 5_000, BUFFER);
        Device to = device(1, 1, 0, BUFFER);
        to.fluids.load(Map.of(0, new FluidAmount("water", 15_900)));
        pusher.push(from);
        assertEquals(16_000, to.fluids.amount(0));
        assertEquals(4_900, from.fluids.amount(0));
        moved.clear();
        pusher.push(from);
        assertTrue(moved.isEmpty());
    }

    @Test void onlyIntoAnInFace() {
        Device from = source(1, "water", 1_000, BUFFER);
        Device to = device(1, 1, 0, BUFFER);
        Faces.cycle(to, WEST); // OUT
        pusher.push(from);
        Faces.cycle(to, WEST); // OFF
        pusher.push(from);
        assertEquals(0, to.fluids.amount(0));
        Faces.cycle(to, WEST); // IN
        pusher.push(from);
        assertEquals(250, to.fluids.amount(0));
    }

    /** Una cara en salida deja de admitir también los ítems en cualquier dispositivo con depósitos. */
    @Test void facesCountInAnyDeviceWithTanks() {
        assertTrue(Faces.has(device(1, 1, 2, BUFFER).type));
        assertFalse(Faces.has(device(1, 1, 2).type));
    }

    @Test void onlyFromGivingTanks() {
        Device from = source(1, "water", 1_000, IN);
        Device to = device(1, 1, 0, BUFFER);
        pusher.push(from);
        assertEquals(0, to.fluids.amount(0));
    }

    @Test void notWithoutMutualAccess() {
        Device from = source(1, "water", 1_000, BUFFER);
        Device to = device(1, 1, 0, BUFFER);
        mutual = false;
        pusher.push(from);
        assertEquals(0, to.fluids.amount(0));
        assertTrue(moved.isEmpty());
    }

    @Test void notIntoPendingOrBusy() {
        Device from = source(1, "water", 1_000, BUFFER);
        Device to = device(1, 1, 0, BUFFER);
        to.state = DeviceState.PENDING;
        pusher.push(from);
        to.state = DeviceState.OFF;
        to.busy = true;
        pusher.push(from);
        assertEquals(0, to.fluids.amount(0));
    }

    @Test void hiddenTankIsNotPushed() {
        Device from = source(1, "water", 1_000, new TankSpec(FluidRole.OUTPUT, 0), OUT);
        Device to = device(1, 1, 0, BUFFER);
        pusher.push(from);
        assertEquals(0, to.fluids.amount(0));
        assertEquals(1_000, from.fluids.amount(0));
    }

    @Test void unknownFluidStays() {
        Device from = source(1, "tar", 1_000, BUFFER);
        Device to = device(1, 1, 0, BUFFER);
        pusher.push(from);
        assertEquals(0, to.fluids.amount(0));
        assertEquals(1_000, from.fluids.amount(0));
    }

    @Test void movedLinksBoth() {
        Device from = source(1, "water", 1_000, BUFFER);
        Device to = device(1, 1, 0, BUFFER);
        pusher.push(from);
        assertEquals(List.of(List.of(from, to)), moved);
        assertTrue(from.dirty && to.dirty);
        assertTrue(from.fluids.changed() && to.fluids.changed());
    }

    /** Solo las máquinas tienen salidas de ítems: las ranuras de cubo de un tanque no salen por las caras. */
    @Test void bucketSlotsAreNotPushed() {
        FakeStacks stacks = new FakeStacks();
        Device from = device(0, 1, 9, BUFFER);
        from.inventory.insertAll(List.of(stacks.of("BUCKET", 1)), 7, 8, false);
        Faces.cycle(from, EAST);
        Device to = device(1, 1, 9, BUFFER);
        pusher.push(from);
        assertTrue(moved.isEmpty());
        assertEquals(0, to.inventory.get(0).getAmount());
    }
}
