package com.sack.rpgroll.utilities.debug;

import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.chest.ChestStore;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Diagnóstico: lleva y trae lo de un cofre al norte a otro al sur (o al mismo, si no hay), 16 por pasada y pasando por su
 * inventario, para cortar el servidor en marcha y contar. Solo con {@code debug.test-devices: true}.
 */
public final class DebugChestType implements DeviceType {
    public static final String ID = "debug_chest";
    private static final int RATE = 16;

    private final Supplier<ChestStore> chests;
    private final Consumer<Device> moved;

    public DebugChestType(Supplier<ChestStore> chests, Consumer<Device> moved) {
        this.chests = chests;
        this.moved = moved;
    }

    @Override public String id() { return ID; }
    @Override public int tier() { return 0; }
    @Override public Material carrier() { return Material.LODESTONE; }
    @Override public int tickInterval() { return 10; }
    @Override public int inventorySize() { return 9; }

    @Override public void tick(DeviceView view, long elapsed) {
        Device d = (Device) view;
        if (d.location().getBlock().isBlockIndirectlyPowered()) return; // con señal se para, para poder contar
        ChestStore store = chests.get();
        BlockPos north = d.pos.neighbours().get(0);
        BlockPos south = d.pos.neighbours().get(1);
        if (store.ready(south) == ChestStore.Ready.NO_CHEST) south = north;
        if (store.ready(north) != ChestStore.Ready.YES || store.ready(south) != ChestStore.Ready.YES) return;
        boolean back = "back".equals(d.data("way"));
        int in = pull(d, store, back ? south : north);
        int out = push(d, store, back ? north : south);
        if (in == 0 && out == 0) d.data("way", back ? null : "back");
        moved.accept(d);
    }

    private static int pull(Device d, ChestStore store, BlockPos from) {
        if (d.data("full") != null) return 0;
        List<ItemStack> has = store.contents(from);
        int n = 0;
        for (int i = 0; i < has.size() && n < RATE; i++) {
            ItemStack s = has.get(i);
            if (s == null || s.isEmpty()) continue;
            ItemStack some = s.asQuantity(Math.min(RATE - n, s.getAmount()));
            int in = d.inventory.insert(some, false);
            if (in > 0) n += store.take(from, i, in);
        }
        if (n == 0) d.data("full", "1"); // lleno o sin nada más: ahora se vacía
        return n;
    }

    private static int push(Device d, ChestStore store, BlockPos to) {
        if (d.data("full") == null) return 0;
        int n = 0;
        for (int i = 0; i < d.inventory.size() && n < RATE; i++) {
            ItemStack s = d.inventory.extract(i, RATE - n, true);
            int in = s.isEmpty() ? 0 : store.insert(to, s, false);
            if (in > 0) d.inventory.extract(i, in, false);
            n += in;
        }
        if (n == 0) d.data("full", null);
        return n;
    }
}
