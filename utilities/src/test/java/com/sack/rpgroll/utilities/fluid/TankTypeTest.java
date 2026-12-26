package com.sack.rpgroll.utilities.fluid;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.FluidRole;
import com.sack.rpgroll.utilities.api.TankSpec;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.DeviceRow.FluidAmount;
import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class TankTypeTest {
    private final FakeStacks stacks = new FakeStacks();
    private final RecipeItems items = new RecipeItems(id -> Optional.empty(), s -> Optional.empty(), s -> false,
            m -> stacks.of(m.name(), 1), stacks);
    private final List<Object> pushed = new ArrayList<>();
    private final TankType type = new TankType(PumpTypeTest.def("my_tank", "type: tank\ntier: 2\ncapacity: 16000\n"),
            () -> new BlockLook("a:off", "a:on", "menu"), () -> BucketsTest.FLUIDS, () -> items, pushed::add);
    private final Device tank = new Device(UUID.randomUUID(), type, new BlockPos("w", 0, 64, 0), UUID.randomUUID(),
            "PRIVATE", DeviceState.OFF, new HashMap<>(), new DeviceInventory(type.inventorySize(), stacks));

    @Test void shape() {
        assertEquals("my_tank", type.id());
        assertEquals(2, type.tier());
        assertEquals(List.of(new TankSpec(FluidRole.BUFFER, 16_000)), type.tanks());
        assertEquals(9, type.inventorySize());
        assertEquals(10, type.tickInterval());
        assertNull(type.energy());
        assertFalse(type.essential());
        assertEquals("a:off", type.itemModel());
        assertNull(type.model(DeviceState.OFF));
        assertEquals("a:on", type.model(DeviceState.ON));
    }

    @Test void bucketsInAndOut() {
        assertEquals(1, tank.inventory.insert(stacks.of("WATER_BUCKET", 1), false));
        assertEquals("WATER_BUCKET", stacks.kind(tank.inventory.get(0)));
        type.tick(tank, 10);
        assertEquals(1_000, tank.fluids.amount(0));
        assertEquals("BUCKET", stacks.kind(tank.inventory.get(1)));
        assertEquals(DeviceState.ON, tank.state); // con líquido se ve lleno
        tank.inventory.extract(1, 1, false);
        assertEquals(1, tank.inventory.insert(stacks.of("BUCKET", 1), false));
        type.tick(tank, 10);
        assertEquals(0, tank.fluids.amount(0));
        assertEquals("WATER_BUCKET", stacks.kind(tank.inventory.get(1)));
        assertEquals(DeviceState.OFF, tank.state);
    }

    @Test void onlyBucketsInTheFirstSlot() {
        assertEquals(0, tank.inventory.insert(stacks.of("STONE", 1), false));
        assertFalse(type.accepts(tank, 1, stacks.of("BUCKET", 1)));
        assertTrue(type.accepts(tank, 0, stacks.of("BUCKET", 1)));
        assertTrue(type.accepts(tank, 0, stacks.of("LAVA_BUCKET", 1)));
    }

    @Test void bufferAcceptsAnyKnownFluidThenOnlyThatOne() {
        assertEquals(0, tank.fluids.fill("tar", 100, false));
        assertEquals(100, tank.fluids.fill("lava", 100, false));
        assertEquals(0, tank.fluids.fill("water", 100, false));
        assertEquals(100, tank.fluids.fill("lava", 100, false));
        tank.fluids.drain(0, 200, false);
        assertEquals(100, tank.fluids.fill("water", 100, false));
    }

    @Test void pushesThroughOutFaces() {
        tank.fluids.load(Map.of(0, new FluidAmount("water", 500)));
        type.tick(tank, 10);
        assertEquals(List.of(tank), pushed);
    }

    @Test void fixedItOnlyAdmitsThatOne() {
        assertEquals(1, tank.inventory.insert(stacks.of("LAVA_BUCKET", 1), false)); // el cubo ya estaba en su ranura
        tank.data(TankType.FIXED, "water");
        type.tick(tank, 10);
        assertEquals(0, tank.fluids.amount(0));
        assertEquals("LAVA_BUCKET", stacks.kind(tank.inventory.get(0)));   // y se queda en ella
        tank.inventory.extract(0, 1, false);
        assertEquals(0, tank.inventory.insert(stacks.of("LAVA_BUCKET", 1), true));
        assertEquals(1, tank.inventory.insert(stacks.of("WATER_BUCKET", 1), true));
        assertEquals(0, tank.fluids.fill("lava", 100, false));
        assertNull(Buckets.click(tank, 0, stacks.of("LAVA_BUCKET", 1), BucketsTest.FLUIDS, items));
        assertEquals(100, tank.fluids.fill("water", 100, false));
        assertTrue(type.usesFluid(tank, "lava")); // fijarlo no lo quita de sus conductos
    }

    @Test void fixedToOtherItKeepsWhatItHasAndTakesNoMore() {
        tank.fluids.fill("lava", 1_500, false);
        tank.data(TankType.FIXED, "water");
        assertEquals(0, tank.fluids.fill("lava", 100, false));
        assertNull(Buckets.click(tank, 0, stacks.of("LAVA_BUCKET", 1), BucketsTest.FLUIDS, items));
        assertEquals(0, tank.fluids.fill("water", 100, false));
        assertEquals(1_500, tank.fluids.drain(0, 2_000, false));
        assertEquals(0, tank.fluids.fill("lava", 100, false));
        assertEquals(100, tank.fluids.fill("water", 100, false));
    }

    @Test void aLiquidThatNoLongerExistsFixesNothing() {
        tank.data(TankType.FIXED, "tar");
        assertNull(type.fixed(tank));
        assertEquals(100, tank.fluids.fill("lava", 100, false));
    }
}
