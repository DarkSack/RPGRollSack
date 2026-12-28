package com.sack.rpgroll.utilities.store;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.LimitGroup;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;

/** Controlador de cajones (tipo {@code drawer_controller}): los huecos de toda su pared, seguidos. No guarda nada suyo. */
public final class ControllerType implements StoreType {
    private final BlockDef def;
    private final Supplier<BlockLook> look;
    private final DrawerWall wall;
    private final Stacks stacks;

    public ControllerType(BlockDef def, Supplier<BlockLook> look, DrawerWall wall, Stacks stacks) {
        this.def = def;
        this.look = look;
        this.wall = wall;
        this.stacks = stacks;
    }

    public List<Device> pieces(Device d) { return wall.of(d); }

    private record Slot(Device device, DrawerType type, int slot) {}

    private Slot slot(Device d, int slot) {
        int at = slot;
        for (Device x : wall.of(d)) {
            DrawerType t = (DrawerType) x.type;
            if (at < t.slots(x)) return new Slot(x, t, at);
            at -= t.slots(x);
        }
        return null; // la pared cambió
    }

    @Override public int slots(Device d) { return wall.of(d).stream().mapToInt(x -> ((DrawerType) x.type).slots(x)).sum(); }

    @Override public ItemStack item(Device d, int slot) {
        Slot s = slot(d, slot);
        return s == null ? stacks.air() : s.type().item(s.device(), s.slot());
    }

    @Override public long amount(Device d, int slot) {
        Slot s = slot(d, slot);
        return s == null ? 0 : s.type().amount(s.device(), s.slot());
    }

    @Override public long count(Device d, ItemStack s) { return wall.of(d).stream().mapToLong(x -> ((DrawerType) x.type).count(x, s)).sum(); }
    @Override public boolean holds(Device d, ItemStack s) { return wall.of(d).stream().anyMatch(x -> ((DrawerType) x.type).holds(x, s)); }

    /** Por la prioridad de cada cajón y, a igual, el más cercano. */
    @Override public int insert(Device d, ItemStack s, boolean simulate) {
        int left = s.getAmount();
        for (Device x : wall.of(d).stream().sorted(Comparator.comparing(StorePriority::of)).toList()) {
            if (left == 0) break;
            left -= ((DrawerType) x.type).insert(x, stacks.withAmount(s, left), simulate);
        }
        return s.getAmount() - left;
    }

    @Override public int take(Device d, int slot, int amount) {
        Slot s = slot(d, slot);
        return s == null ? 0 : s.type().take(s.device(), s.slot(), amount);
    }

    @Override public String id() { return def.id(); }
    @Override public int tier() { return def.tier(); }
    @Override public Material carrier() { return Material.WAXED_COPPER_GRATE; }
    @Override public String itemModel() { return look.get().model(); }
    @Override public String model(DeviceState s) { return null; }
    @Override public LimitGroup limitGroup() { return LimitGroup.STORAGE; }
}
