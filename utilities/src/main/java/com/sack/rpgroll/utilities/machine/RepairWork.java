package com.sack.rpgroll.utilities.machine;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.WorkSpec;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.Stacks;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/**
 * El reparador: en la primera entrada, el ítem; en las demás, su material. Cada unidad quita un cuarto del desgaste máximo,
 * como en el yunque, y el ítem sale al quedar sin desgaste.
 */
public final class RepairWork implements ItemWork {
    private static final String MENDING = "minecraft:mending";

    private final BlockDef def;
    private final WorkSpec spec;
    private final Gear gear;
    private final Stacks stacks;

    public RepairWork(BlockDef def, Gear gear, Stacks stacks) {
        this.def = def;
        this.spec = def.work();
        this.gear = gear;
        this.stacks = stacks;
    }

    @Override public boolean accepts(DeviceView d, int slot, ItemStack item) {
        if (slot == 0) {
            return gear.damage(item) > 0 && gear.maxDamage(item) > 0 && (spec.foreignItems() || !gear.foreign(item))
                    && (spec.mending() || !gear.enchants(item).containsKey(MENDING));
        }
        if (gear.maxDamage(item) > 0 || gear.foreign(item)) return false; // como en el yunque, nada con datos de un plugin
        ItemStack broken = d.items().get(0);
        return stacks.empty(broken) ? gear.repairMaterial(item) : gear.repairs(broken, item);
    }

    @Override public Step next(DeviceView d) {
        DeviceInventory inv = (DeviceInventory) d.items(); // la base crea todos los dispositivos
        ItemStack item = inv.get(0);
        if (stacks.empty(item) || gear.damage(item) <= 0) return Step.wait(DeviceState.NO_INPUT);
        int material = material(inv, item);
        if (material < 0) return Step.wait(DeviceState.NO_INPUT);
        ItemStack after = gear.withDamage(item, Math.max(0, gear.damage(item) - Math.max(1, gear.maxDamage(item) / 4)));
        boolean done = gear.damage(after) == 0;
        int out = MachineType.OUTPUT + def.outputs();
        if (done && !inv.insertAll(List.of(after), MachineType.OUTPUT, out, true)) return Step.wait(DeviceState.OUTPUT_FULL);
        return Step.of(new Plan("repair:" + inv.fingerprint(0), spec.ticks(), spec.energy(), () -> {
            if (done && !inv.insertAll(List.of(after), MachineType.OUTPUT, out, false)) return false;
            inv.extract(material, 1, false);
            inv.extract(0, item.getAmount(), false);
            if (!done) inv.insertAll(List.of(after), 0, 1, false); // el hueco que acaba de dejar
            return true;
        }));
    }

    private int material(DeviceInventory inv, ItemStack item) {
        for (int i = 1; i < def.inputs(); i++) {
            ItemStack s = inv.get(i);
            if (!stacks.empty(s) && gear.repairs(item, s)) return i;
        }
        return -1;
    }
}
