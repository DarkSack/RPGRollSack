package com.sack.rpgroll.utilities.machine;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.WorkSpec;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.fluid.Experience;
import com.sack.rpgroll.utilities.fluid.FluidTanks;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/**
 * El encantador: en la primera entrada, el ítem; en las demás, libros encantados. Cada operación aplica un libro y el ítem
 * sale con la última, cuando ningún otro libro de dentro le aporta nada.
 */
public final class EnchantWork implements ItemWork {
    static final String VANILLA = "minecraft:";

    private final BlockDef def;
    private final WorkSpec spec;
    private final Gear gear;
    private final Stacks stacks;

    public EnchantWork(BlockDef def, Gear gear, Stacks stacks) {
        this.def = def;
        this.spec = def.work();
        this.gear = gear;
        this.stacks = stacks;
    }

    @Override public boolean experience() { return true; }

    @Override public boolean accepts(DeviceView d, int slot, ItemStack item) {
        if (gear.plainBook(item)) return slot > 0 && gear.stored(item).keySet().stream().anyMatch(this::allowed);
        return slot == 0 && stacks.maxStack(item) == 1 && gear.stored(item).isEmpty() && (spec.foreignItems() || !gear.foreign(item));
    }

    private boolean allowed(String enchant) {
        return enchant.startsWith(VANILLA) && !spec.deny().contains(enchant) && !gear.cursed(enchant);
    }

    private EnchantMath.Result apply(ItemStack item, ItemStack book) {
        return stacks.empty(book) ? null
                : EnchantMath.apply(gear.enchants(item), gear.stored(book), this::allowed, gear, item, spec.xpPerLevel());
    }

    @Override public Step next(DeviceView d) {
        DeviceInventory inv = (DeviceInventory) d.items(); // la base crea todos los dispositivos
        FluidTanks tanks = (FluidTanks) d.fluids();
        ItemStack item = inv.get(0);
        if (stacks.empty(item)) return Step.wait(DeviceState.NO_INPUT);
        for (int i = 1; i < def.inputs(); i++) {
            EnchantMath.Result r = apply(item, inv.get(i));
            if (r == null) continue;
            long mb = r.points() * Experience.MB_PER_POINT;
            if (tanks.inInputs(Experience.FLUID) < mb) return Step.wait(DeviceState.NO_INPUT);
            int book = i;
            ItemStack after = gear.withEnchants(item, r.enchants());
            boolean done = true;
            for (int j = 1; j < def.inputs() && done; j++) done = j == book || apply(after, inv.get(j)) == null;
            boolean last = done;
            int out = MachineType.OUTPUT + def.outputs();
            if (last && !inv.insertAll(List.of(after), MachineType.OUTPUT, out, true)) return Step.wait(DeviceState.OUTPUT_FULL);
            return Step.of(new Plan("enchant:" + inv.fingerprint(0) + ":" + inv.fingerprint(book), spec.ticks(), spec.energy(), () -> {
                if (last && !inv.insertAll(List.of(after), MachineType.OUTPUT, out, false)) return false;
                tanks.drainInputs(Experience.FLUID, mb);
                inv.extract(book, 1, false);
                inv.extract(0, 1, false);
                if (!last) inv.insertAll(List.of(after), 0, 1, false); // el hueco que acaba de dejar
                return true;
            }));
        }
        return Step.wait(DeviceState.NO_INPUT);
    }
}
