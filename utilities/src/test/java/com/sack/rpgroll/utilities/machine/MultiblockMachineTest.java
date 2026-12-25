package com.sack.rpgroll.utilities.machine;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.api.MachineSpec;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Device.Standing;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.fluid.FluidsConfig;
import com.sack.rpgroll.utilities.multiblock.Body;
import com.sack.rpgroll.utilities.multiblock.Pattern;
import com.sack.rpgroll.utilities.recipe.MachineRecipes;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.recipe.UtilRecipe;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MultiblockMachineTest {
    /** 100 ticks y 1 000 RE por operación, como el horno. */
    private static final UtilRecipe IRON = new UtilRecipe("big/iron", "big", 3, 0, List.of(new Part("RAW_IRON", 1)),
            new Part("IRON_INGOT", 1), 1_000, 100);

    private final FakeStacks stacks = new FakeStacks();
    private int looked; // cuántas veces se crearon las salidas
    private final RecipeItems items = new RecipeItems(id -> Optional.of(stacks.of("PAPER#" + id, 1)),
            s -> Optional.of(stacks.kind(s)).filter(k -> k.startsWith("PAPER#")).map(k -> k.split("#")[1]),
            s -> stacks.kind(s).startsWith("PAPER#"), m -> {
                looked++;
                return stacks.of(m.name(), 1);
            }, stacks);
    private final List<DeviceView> pushed = new ArrayList<>();
    private final MachineType type = new MachineType(new MachineSpec("big", 3, 6, false), EnergyConfig.DEFAULTS,
            () -> new MachineRecipes(List.of(IRON)), () -> items, pushed::add, () -> BlockLook.of("big"), () -> FluidsConfig.NONE,
            Random::new, false, new Body(Pattern.parse(List.of(List.of("C#")), Map.of('#', "frame")), 16, true));
    private final Device d = new Device(UUID.randomUUID(), type, new BlockPos("w", 0, 64, 0), UUID.randomUUID(), "PRIVATE",
            DeviceState.OFF, new HashMap<>(), new DeviceInventory(type.inventorySize(), stacks));

    MultiblockMachineTest() {
        stacks.max = k -> k.startsWith("PAPER#upgrade_") ? 1 : 64;
        EnergySpec.setStored(d, 1_000_000);
        d.standing = Standing.WHOLE;
    }

    private int count(int from, int to) {
        int n = 0;
        for (int i = from; i < to; i++) n += d.inventory.get(i).getAmount();
        return n;
    }

    private void tick(int times) {
        for (int i = 0; i < times; i++) type.tick(d, 10);
    }

    @Test void itWorksInBatches() {
        assertEquals(Material.BARRIER, type.carrier());
        d.inventory.insert(stacks.of("RAW_IRON", 40), false);
        tick(1);
        assertEquals(16, MachineType.job(d).operations());
        tick(9);
        assertEquals(16, count(6, 12));
        tick(10);
        assertEquals(32, count(6, 12));
        tick(10);
        assertEquals(40, count(6, 12));
        assertEquals(960_000, EnergySpec.stored(d)); // lo mismo por ítem que de uno en uno
    }

    @Test void theParallelUpgradeMultipliesTheBatch() {
        for (int i = 0; i < 2; i++) d.inventory.insert(stacks.of("PAPER#" + Upgrades.PARALLEL, 1), false);
        d.inventory.insert(stacks.of("RAW_IRON", 60), false);
        tick(1);
        assertEquals(48, MachineType.job(d).operations());
    }

    /** Cuántas caben, lo mismo que contando de una en una, y sin crear las salidas una vez por cada una. */
    @Test void itDoesAsManyAsFit() {
        for (int room = 0; room <= 130; room++) {
            Device x = new Device(UUID.randomUUID(), type, d.pos, d.owner, "PRIVATE", DeviceState.OFF, new HashMap<>(),
                    new DeviceInventory(type.inventorySize(), stacks));
            x.standing = Standing.WHOLE;
            EnergySpec.setStored(x, 1_000_000);
            for (int i = 0; i < 4; i++) x.inventory.insert(stacks.of("PAPER#" + Upgrades.PARALLEL, 1), false);
            x.inventory.insert(stacks.of("RAW_IRON", 128), false);
            for (int left = 384 - room; left > 0; left -= 64) {
                assertTrue(x.inventory.insertAll(List.of(stacks.of("IRON_INGOT", Math.min(64, left))), 6, 12, false));
            }
            looked = 0;
            type.tick(x, 10);
            assertTrue(looked <= 12, room + ": " + looked);
            MachineJob job = MachineType.job(x);
            assertEquals(Math.min(64, room), job == null ? 0 : job.operations(), "hueco " + room);
        }
    }

    @Test void incompleteItKeepsEverything() {
        d.inventory.insert(stacks.of("RAW_IRON", 16), false);
        tick(4);
        MachineJob job = MachineType.job(d);
        long stored = EnergySpec.stored(d);
        int push = pushed.size();
        d.standing = Standing.INCOMPLETE;
        tick(20);
        assertEquals(DeviceState.INCOMPLETE, d.state());
        assertEquals(job, MachineType.job(d));
        assertEquals(stored, EnergySpec.stored(d));
        assertEquals(16, count(0, 6));
        assertEquals(push, pushed.size()); // tampoco empuja
        assertTrue(d.inventory.insert(stacks.of("RAW_IRON", 1), true) > 0); // a mano, sí
        d.standing = Standing.WAITING;
        tick(1);
        assertEquals(DeviceState.OFF, d.state());
        d.standing = Standing.WHOLE;
        tick(1);
        assertEquals(DeviceState.PROCESSING, d.state());
        assertEquals(50, MachineType.job(d).progress());
        tick(5);
        assertEquals(16, count(6, 12));
    }
}
