package com.sack.rpgroll.utilities.energy.generator;

import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.api.FluidRole;
import com.sack.rpgroll.utilities.api.TankSpec;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.fluid.FluidDef;
import com.sack.rpgroll.utilities.fluid.FluidsConfig;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CombustionGeneratorTest {
    private final FakeStacks stacks = new FakeStacks();
    private final RecipeItems items = new RecipeItems(id -> Optional.empty(), s -> Optional.empty(), s -> false,
            m -> stacks.of(m.name(), 1), stacks);
    /** Con un cubo para el combustible, que el de serie no tiene. */
    private final FluidsConfig fluids = new FluidsConfig(Map.of(
            "fuel", new FluidDef("fuel", Map.of(), 0xC9A227, Material.MILK_BUCKET, null),
            "water", new FluidDef("water", Map.of(), 0x3F76E4, Material.WATER_BUCKET, Material.WATER)), List.of());
    private final CombustionGenerator type = new CombustionGenerator(TestBlocks.def("gen_combustion",
            "{type: generator_combustion, tier: 2, re-per-tick: 100, mb-per-tick: 1}"), GeneratorsTest.CFG,
            () -> BlockLook.generic("generator_combustion", 2, false), () -> fluids, () -> items);
    private final Device d = new Device(UUID.randomUUID(), type, new BlockPos("w", 0, 64, 0), UUID.randomUUID(), "PRIVATE",
            DeviceState.OFF, new HashMap<>(), new DeviceInventory(type.inventorySize(), stacks));

    @Test void shape() {
        assertEquals("gen_combustion", type.id());
        assertEquals(2, type.tier());
        assertEquals(new EnergySpec(100_000, 0, 500, EnergyRole.PRODUCER, 0), type.energy());
        assertEquals(List.of(new TankSpec(FluidRole.INPUT, 8_000)), type.tanks());
        assertEquals("rpgroll_utilities:gen_combustion_on", type.model(DeviceState.ON));
        assertNull(type.model(DeviceState.OFF));
        assertEquals("rpgroll_utilities:gen_combustion", type.itemModel());
        assertEquals("fluid_device", type.menu());
    }

    @Test void burnsFuelAtItsRate() {
        d.fluids.fill("fuel", 500, false);
        type.tick(d, 10);
        assertEquals(490, d.fluids.amount(0));
        assertEquals(1_000, EnergySpec.stored(d));
        assertEquals(DeviceState.ON, d.state);
        type.tick(d, 5_000); // solo quedaban 490 ticks: 500 mB son 50 000 RE
        assertEquals(0, d.fluids.amount(0));
        assertEquals(50_000, EnergySpec.stored(d));
        type.tick(d, 10);
        assertEquals(DeviceState.OFF, d.state);
        assertEquals(50_000, EnergySpec.stored(d));
    }

    @Test void stopsWhenBufferIsFull() {
        d.fluids.fill("fuel", 500, false);
        EnergySpec.setStored(d, 99_950);
        type.tick(d, 10); // no cabe un tick entero
        assertEquals(500, d.fluids.amount(0));
        assertEquals(99_950, EnergySpec.stored(d));
        assertEquals(DeviceState.OFF, d.state);
        EnergySpec.setStored(d, 99_750);
        type.tick(d, 10); // caben dos
        assertEquals(498, d.fluids.amount(0));
        assertEquals(99_950, EnergySpec.stored(d));
    }

    @Test void onlyFuelEnters() {
        assertEquals(0, d.fluids.fill("water", 100, false));
        assertEquals(0, d.inventory.insert(stacks.of("WATER_BUCKET", 1), false));
        assertEquals(0, d.inventory.insert(stacks.of("BUCKET", 1), false)); // no da nada
        assertEquals(8_000, d.fluids.fill("fuel", 9_000, false));
    }

    @Test void aFluidWithABucketWorks() {
        assertEquals(1, d.inventory.insert(stacks.of("MILK_BUCKET", 1), false));
        type.tick(d, 10);
        assertEquals(990, d.fluids.amount(0));
        assertEquals("BUCKET", stacks.kind(d.inventory.get(1)));
    }
}
