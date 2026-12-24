package com.sack.rpgroll.utilities.machine;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Una máquina de ítems montada sin servidor. */
public abstract class ItemMachineFixture {
    protected final FakeStacks stacks = new FakeStacks();
    protected final FakeGear gear = new FakeGear(stacks);
    protected final RecipeItems items = new RecipeItems(id -> Optional.of(stacks.of("PAPER#" + id, 1)),
            s -> Optional.of(stacks.kind(s)).filter(k -> k.startsWith("PAPER#")).map(k -> k.substring(6)),
            s -> stacks.kind(s).startsWith("PAPER#"), m -> stacks.of(m.name(), 1), stacks);
    protected final List<Object> pushed = new ArrayList<>();
    protected ItemMachineType type;
    protected Device d;

    protected ItemMachineFixture() {
        stacks.max = k -> k.contains("SWORD") || k.contains("CHESTPLATE") || k.startsWith("ENCHANTED_BOOK")
                || k.startsWith("PAPER#upgrade_") ? 1 : 64;
    }

    protected void place(BlockDef def, ItemWork work) {
        type = new ItemMachineType(def, EnergyConfig.DEFAULTS, work, () -> items, pushed::add, () -> BlockLook.of(def.id()));
        d = new Device(UUID.randomUUID(), type, new BlockPos("w", 0, 64, 0), UUID.randomUUID(), "PRIVATE", DeviceState.OFF,
                new HashMap<>(), new DeviceInventory(type.inventorySize(), stacks));
        EnergySpec.setStored(d, 1_000_000);
    }

    /** Lo que entra por el filtro, como desde un menú. */
    protected int put(String kind, int amount) {
        return d.inventory.insert(stacks.of(kind, amount), false);
    }

    protected String at(int slot) {
        ItemStack s = d.inventory.get(slot);
        return s.getAmount() == 0 ? "" : stacks.kind(s) + (s.getAmount() == 1 ? "" : " x" + s.getAmount());
    }

    protected String out(int i) {
        return at(MachineType.OUTPUT + i);
    }

    protected void fillOutput() {
        for (int i = 0; i < ((WorkMachine) d.type).outputSlots(); i++) {
            d.inventory.insertAll(List.of(stacks.of("STONE#" + i, 64)), MachineType.OUTPUT + i, MachineType.OUTPUT + i + 1, false);
        }
    }
}
