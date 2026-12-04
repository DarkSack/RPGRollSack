package com.sack.rpgroll.utilities.fluid;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.FluidRole;
import com.sack.rpgroll.utilities.api.TankSpec;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.DeviceRow.FluidAmount;
import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class BucketsTest {
    static final FluidsConfig FLUIDS = new FluidsConfig(Map.of(
            "water", new FluidDef("water", Map.of("es", "Agua"), 0x3F76E4, Material.WATER_BUCKET, Material.WATER),
            "lava", new FluidDef("lava", Map.of("es", "Lava"), 0xE85A12, Material.LAVA_BUCKET, Material.LAVA),
            "distilled_water", new FluidDef("distilled_water", Map.of("es", "Agua destilada"), 0x9FD8F0, null, null)),
            List.of());

    private final FakeStacks stacks = new FakeStacks();
    private final RecipeItems items = new RecipeItems(id -> Optional.empty(), s -> Optional.empty(), s -> false,
            m -> stacks.of(m.name(), 1), stacks);

    BucketsTest() {
        stacks.max = k -> k.endsWith("_BUCKET") ? 1 : k.equals("BUCKET") ? 16 : 64;
    }

    /** Un dispositivo de 9 ranuras con esos depósitos, que admite cualquier fluido. */
    private Device device(TankSpec... tanks) {
        DeviceType t = new DeviceType() {
            @Override public String id() { return "test"; }
            @Override public int tier() { return 1; }
            @Override public int inventorySize() { return 9; }
            @Override public List<TankSpec> tanks() { return List.of(tanks); }
        };
        return new Device(UUID.randomUUID(), t, new BlockPos("w", 0, 64, 0), UUID.randomUUID(), "PRIVATE",
                DeviceState.OFF, new HashMap<>(), new DeviceInventory(9, stacks));
    }

    private static final TankSpec IN = new TankSpec(FluidRole.INPUT, 8000);
    private static final TankSpec OUT = new TankSpec(FluidRole.OUTPUT, 8000);

    private void put(Device d, int slot, String kind, int n) {
        assertTrue(d.inventory.insertAll(List.of(stacks.of(kind, n)), slot, slot + 1, false));
    }

    private String at(Device d, int slot) {
        ItemStack s = d.inventory.get(slot);
        return s.getAmount() == 0 ? "" : stacks.kind(s) + "x" + s.getAmount();
    }

    private void transfer(Device d) {
        Buckets.transfer(d, 0, 1, FLUIDS, items);
    }

    @Test void fullBucketFillsInputTank() {
        Device d = device(IN, OUT);
        put(d, 0, "WATER_BUCKET", 1);
        transfer(d);
        assertEquals("water", d.fluids.fluid(0));
        assertEquals(1000, d.fluids.amount(0));
        assertEquals("", at(d, 0));
        assertEquals("BUCKETx1", at(d, 1));
        assertTrue(d.dirty);
    }

    @Test void emptyBucketTakesFromOutputTank() {
        Device d = device(IN, OUT);
        d.fluids.load(Map.of(1, new FluidAmount("water", 1500)));
        put(d, 0, "BUCKET", 2);
        transfer(d);
        assertEquals("BUCKETx1", at(d, 0));
        assertEquals("WATER_BUCKETx1", at(d, 1));
        assertEquals(500, d.fluids.amount(1));
        transfer(d); // la salida ya tiene un cubo lleno, que no se apila
        assertEquals("BUCKETx1", at(d, 0));
        assertEquals(500, d.fluids.amount(1));
    }

    @Test void emptyBucketDoesNotTakeFromAnInputTank() {
        Device d = device(IN, OUT);
        d.fluids.load(Map.of(0, new FluidAmount("water", 1500)));
        put(d, 0, "BUCKET", 1);
        transfer(d);
        assertEquals("BUCKETx1", at(d, 0));
        assertEquals(1500, d.fluids.amount(0));
    }

    @Test void bufferTankWorksBothWays() {
        Device d = device(new TankSpec(FluidRole.BUFFER, 16000));
        put(d, 0, "LAVA_BUCKET", 1);
        transfer(d);
        assertEquals(1000, d.fluids.amount(0));
        assertEquals("BUCKETx1", at(d, 1));
        d.inventory.extract(1, 1, false);
        put(d, 0, "BUCKET", 1);
        transfer(d);
        assertEquals(0, d.fluids.amount(0));
        assertEquals("LAVA_BUCKETx1", at(d, 1));
    }

    @Test void noRoomInBucketOutDoesNothing() {
        Device d = device(IN, OUT);
        put(d, 0, "WATER_BUCKET", 1);
        put(d, 1, "STONE", 64);
        transfer(d);
        assertEquals("WATER_BUCKETx1", at(d, 0));
        assertEquals(0, d.fluids.amount(0));
    }

    @Test void fullTankRejectsTheBucket() {
        Device d = device(IN, OUT);
        d.fluids.load(Map.of(0, new FluidAmount("water", 7500)));
        put(d, 0, "WATER_BUCKET", 1);
        transfer(d);
        assertEquals("WATER_BUCKETx1", at(d, 0));
        assertEquals(7500, d.fluids.amount(0));
    }

    @Test void otherFluidRejectsTheBucket() {
        Device d = device(IN, OUT);
        d.fluids.load(Map.of(0, new FluidAmount("lava", 100)));
        put(d, 0, "WATER_BUCKET", 1);
        transfer(d);
        assertEquals("WATER_BUCKETx1", at(d, 0));
    }

    @Test void fluidWithoutBucketIsNotBottled() {
        Device d = device(IN, OUT);
        d.fluids.load(Map.of(1, new FluidAmount("distilled_water", 2000)));
        put(d, 0, "BUCKET", 1);
        transfer(d);
        assertEquals("BUCKETx1", at(d, 0));
        assertEquals(2000, d.fluids.amount(1));
    }

    @Test void unknownFluidIsNotBottled() {
        Device d = device(IN, OUT);
        d.fluids.load(Map.of(1, new FluidAmount("tar", 2000)));
        put(d, 0, "BUCKET", 1);
        transfer(d);
        assertEquals("BUCKETx1", at(d, 0));
        assertEquals(2000, d.fluids.amount(1));
    }

    @Test void somethingElseInTheBucketSlotIsLeftAlone() {
        Device d = device(IN, OUT);
        put(d, 0, "STONE", 3);
        transfer(d);
        assertEquals("STONEx3", at(d, 0));
        assertEquals("", at(d, 1));
    }

    @Test void clickWithBucketOnTank() {
        Device d = device(IN, OUT);
        Buckets.Click c = Buckets.click(d, 0, stacks.of("WATER_BUCKET", 1), FLUIDS, items);
        assertNotNull(c);
        assertEquals("BUCKET", stacks.kind(c.cursor()));
        assertNull(c.extra());
        assertEquals(1000, d.fluids.amount(0));
        assertTrue(d.dirty);

        d.fluids.load(Map.of(0, new FluidAmount("water", 1000), 1, new FluidAmount("water", 1000)));
        c = Buckets.click(d, 1, stacks.of("BUCKET", 3), FLUIDS, items);
        assertEquals("BUCKET", stacks.kind(c.cursor()));
        assertEquals(2, c.cursor().getAmount());
        assertEquals("WATER_BUCKET", stacks.kind(c.extra()));
        assertEquals(0, d.fluids.amount(1));

        c = Buckets.click(d, 1, stacks.of("BUCKET", 1), FLUIDS, items); // ya vacío
        assertNull(c);
        assertNull(Buckets.click(d, 0, stacks.of("STONE", 1), FLUIDS, items));
        assertNull(Buckets.click(d, 0, stacks.of("LAVA_BUCKET", 1), FLUIDS, items)); // ya tiene agua
    }

    @Test void clickOnAHiddenTankDoesNothing() {
        Device d = device(new TankSpec(FluidRole.INPUT, 0), IN);
        d.fluids.load(Map.of(0, new FluidAmount("water", 1000)));
        assertNull(Buckets.click(d, 0, stacks.of("BUCKET", 1), FLUIDS, items));
        assertNull(Buckets.click(d, 0, stacks.of("WATER_BUCKET", 1), FLUIDS, items));
        assertEquals(1000, d.fluids.amount(0));
        assertEquals(0, d.fluids.amount(1));
    }
}
