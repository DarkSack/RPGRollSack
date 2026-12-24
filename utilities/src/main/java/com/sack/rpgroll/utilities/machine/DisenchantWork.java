package com.sack.rpgroll.utilities.machine;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.WorkSpec;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.fluid.Experience;
import com.sack.rpgroll.utilities.fluid.FluidTanks;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * El desencantador: en la primera entrada, el ítem; en las demás, libros. Cada operación pasa un encantamiento a un libro.
 * En automático los quita todos; con uno elegido en el reloj, solo ese. Las maldiciones y lo que no es del juego se quedan.
 */
public final class DisenchantWork implements ItemWork {
    private final BlockDef def;
    private final WorkSpec spec;
    private final Gear gear;
    private final Stacks stacks;
    private final Supplier<RecipeItems> items;

    public DisenchantWork(BlockDef def, Gear gear, Stacks stacks, Supplier<RecipeItems> items) {
        this.def = def;
        this.spec = def.work();
        this.gear = gear;
        this.stacks = stacks;
        this.items = items;
    }

    @Override public boolean experience() { return true; }

    @Override public boolean accepts(DeviceView d, int slot, ItemStack item) {
        if (slot > 0) return Material.BOOK.name().equals(items.get().keyOf(item));
        if (stacks.maxStack(item) != 1 || !spec.foreignItems() && gear.foreign(item)) return false;
        String pick = d.data(MachineType.PICK);
        List<String> all = removable(item);
        return pick == null ? !all.isEmpty() : all.contains(pick);
    }

    /** Los que se pueden quitar, en el orden del ítem. */
    private List<String> removable(ItemStack item) {
        return stacks.empty(item) ? List.of() : gear.enchants(item).keySet().stream()
                .filter(k -> k.startsWith(EnchantWork.VANILLA) && !spec.deny().contains(k) && !gear.cursed(k)).toList();
    }

    @Override public Step next(DeviceView d) {
        DeviceInventory inv = (DeviceInventory) d.items(); // la base crea todos los dispositivos
        FluidTanks tanks = (FluidTanks) d.fluids();
        ItemStack item = inv.get(0);
        List<String> all = removable(item);
        String pick = d.data(MachineType.PICK);
        int book = -1;
        for (int i = 1; i < def.inputs() && book < 0; i++) if (!stacks.empty(inv.get(i))) book = i;
        if (all.isEmpty() || book < 0 || pick != null && !all.contains(pick)) return Step.wait(DeviceState.NO_INPUT);
        String enchant = pick == null ? all.getFirst() : pick;
        Map<String, Integer> rest = new LinkedHashMap<>(gear.enchants(item));
        int level = rest.remove(enchant);
        long mb = EnchantMath.removal(enchant, level, gear, spec.xpPerLevel()) * Experience.MB_PER_POINT;
        if (tanks.inInputs(Experience.FLUID) < mb) return Step.wait(DeviceState.NO_INPUT);
        ItemStack after = gear.withEnchants(item, rest);
        boolean last = pick != null || all.size() == 1;
        List<ItemStack> made = new ArrayList<>(List.of(gear.book(enchant, level)));
        if (last) made.add(after);
        int out = MachineType.OUTPUT + def.outputs();
        if (!inv.insertAll(made, MachineType.OUTPUT, out, true)) return Step.wait(DeviceState.OUTPUT_FULL);
        int blank = book;
        return Step.of(new Plan("disenchant:" + inv.fingerprint(0) + ":" + enchant, spec.ticks(), spec.energy(), () -> {
            if (!inv.insertAll(made, MachineType.OUTPUT, out, false)) return false;
            tanks.drainInputs(Experience.FLUID, mb);
            inv.extract(blank, 1, false);
            inv.extract(0, 1, false);
            if (!last) inv.insertAll(List.of(after), 0, 1, false); // el hueco que acaba de dejar
            return true;
        }));
    }

    @Override public boolean canPick(DeviceView d) {
        return d.data(MachineType.PICK) != null || !removable(d.items().get(0)).isEmpty();
    }

    @Override public Component picked(DeviceView d) {
        String pick = d.data(MachineType.PICK);
        return pick == null ? null : gear.name(pick);
    }

    /** Entre automático y los que lleva el ítem; con uno elegido que ya no está dentro, vuelve a automático. */
    @Override public void pick(DeviceView d, int step) {
        List<String> all = removable(d.items().get(0));
        String pick = d.data(MachineType.PICK);
        if (all.isEmpty() && pick == null) return;
        int next = Math.floorMod((pick == null ? 0 : all.indexOf(pick) + 1) + step, all.size() + 1);
        d.data(MachineType.PICK, pick != null && !all.contains(pick) || next == 0 ? null : all.get(next - 1));
    }
}
