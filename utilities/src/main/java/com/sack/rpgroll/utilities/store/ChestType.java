package com.sack.rpgroll.utilities.store;

import com.sack.rpgroll.utilities.api.LimitGroup;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.function.Consumer;
import java.util.function.Supplier;

/** Cofre mejorado (tipo {@code chest}): hasta 270 huecos en un bloque. */
public final class ChestType implements StoreType {
    private final BlockDef def;
    private final Supplier<BlockLook> look;
    private final Stacks stacks;
    private final Consumer<Device> touched;

    /** @param touched recibe el cofre después de cada cambio: hay que guardarlo con el otro lado y repintar su menú */
    public ChestType(BlockDef def, Supplier<BlockLook> look, Stacks stacks, Consumer<Device> touched) {
        this.def = def;
        this.look = look;
        this.stacks = stacks;
        this.touched = touched;
    }

    /** Lo cambió un jugador. */
    public void changed(Device d) { touched.accept(d); }

    @Override public int slots(Device d) { return d.inventory.size(); }

    @Override public ItemStack item(Device d, int slot) {
        ItemStack s = d.inventory.get(slot);
        return stacks.empty(s) ? s : stacks.withAmount(s, 1);
    }

    @Override public long amount(Device d, int slot) { return d.inventory.get(slot).getAmount(); }
    @Override public long count(Device d, ItemStack s) { return d.inventory.count(s, d.inventory.size()); }
    @Override public boolean holds(Device d, ItemStack s) { return count(d, s) > 0; }

    @Override public int insert(Device d, ItemStack s, boolean simulate) {
        int in = d.inventory.insert(s, simulate);
        if (in > 0 && !simulate) touched.accept(d);
        return in;
    }

    @Override public int take(Device d, int slot, int amount) {
        int out = d.inventory.extract(slot, amount, false).getAmount();
        if (out > 0) touched.accept(d);
        return out;
    }

    @Override public int inventorySize() { return def.numbers().get("slots").intValue(); }
    @Override public String id() { return def.id(); }
    @Override public int tier() { return def.tier(); }
    @Override public Material carrier() { return Material.BARRIER; }
    @Override public String itemModel() { return look.get().model(); }
    @Override public LimitGroup limitGroup() { return LimitGroup.STORAGE; }
}
