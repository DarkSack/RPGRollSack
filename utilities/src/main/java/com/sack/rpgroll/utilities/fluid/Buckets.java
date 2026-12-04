package com.sack.rpgroll.utilities.fluid;

import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.FluidRole;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** Cubos y depósitos: las ranuras de cubo de un dispositivo y el clic con un cubo en el menú. Solo hilo principal. */
public final class Buckets {
    /** Lo que lleva un cubo, en mB. */
    public static final long BUCKET = 1000;

    private Buckets() {
    }

    /**
     * Lo que queda tras un clic.
     *
     * @param cursor lo que lleva ahora el cursor
     * @param extra  un cubo lleno que no cabe en el cursor (tenía varios vacíos), para el inventario del jugador; o null
     */
    public record Click(ItemStack cursor, ItemStack extra) { }

    /** El fluido de un cubo lleno sin modificar, o null. */
    public static FluidDef fluidOf(ItemStack item, FluidsConfig fluids, RecipeItems items) {
        String key = items.keyOf(item);
        return key == null ? null : fluids.byBucket(Material.getMaterial(key));
    }

    /** Un cubo vacío del juego, sin modificar. */
    public static boolean isEmptyBucket(ItemStack item, RecipeItems items) {
        return Material.BUCKET.name().equals(items.keyOf(item));
    }

    /** Si la ranura de cubo de ese dispositivo lo admite: uno vacío si algún depósito da, o uno lleno de lo que admita otro. */
    public static boolean accepts(DeviceView d, ItemStack item, FluidsConfig fluids, RecipeItems items) {
        FluidTanks tanks = (FluidTanks) d.fluids();
        boolean empty = isEmptyBucket(item, items);
        FluidDef full = empty ? null : fluidOf(item, fluids, items);
        if (!empty && full == null) return false;
        for (int i = 0; i < tanks.size(); i++) {
            if (tanks.capacity(i) > 0 && (empty ? tanks.role(i) != FluidRole.INPUT
                    : tanks.role(i) != FluidRole.OUTPUT && d.type().acceptsFluid(d, i, full.id()))) return true;
        }
        return false;
    }

    /**
     * Un cubo de la ranura {@code in}, como mucho: el lleno se vacía en un depósito de entrada y el vacío se llena de uno
     * de salida. El cubo que queda va a {@code out}; si no cabe, no pasa nada.
     */
    public static void transfer(DeviceView d, int in, int out, FluidsConfig fluids, RecipeItems items) {
        DeviceInventory inv = (DeviceInventory) d.items(); // la base crea todos los dispositivos
        ItemStack item = inv.get(in);
        if (item.getAmount() <= 0) return;
        FluidTanks tanks = (FluidTanks) d.fluids();
        FluidDef full = fluidOf(item, fluids, items);
        if (full != null) {
            if (tanks.fill(full.id(), BUCKET, true) < BUCKET || !leave(inv, out, Material.BUCKET, items)) return;
            tanks.fill(full.id(), BUCKET, false);
            inv.extract(in, 1, false);
            d.markDirty();
        } else if (isEmptyBucket(item, items)) {
            for (int i = 0; i < tanks.size(); i++) {
                FluidDef def = tanks.role(i) == FluidRole.INPUT ? null : bottled(tanks, i, fluids);
                if (def == null || !leave(inv, out, def.bucket(), items)) continue;
                tanks.drain(i, BUCKET, false);
                inv.extract(in, 1, false);
                d.markDirty();
                return;
            }
        }
    }

    /** Un clic con {@code cursor} en ese depósito; null si no pasa nada. */
    public static Click click(DeviceView d, int tank, ItemStack cursor, FluidsConfig fluids, RecipeItems items) {
        FluidTanks tanks = (FluidTanks) d.fluids();
        FluidDef full = fluidOf(cursor, fluids, items);
        if (full != null) {
            if (cursor.getAmount() != 1 || tanks.fillTank(tank, full.id(), BUCKET, true) < BUCKET) return null;
            tanks.fillTank(tank, full.id(), BUCKET, false);
            d.markDirty();
            return new Click(one(Material.BUCKET, items), null);
        }
        if (!isEmptyBucket(cursor, items)) return null;
        FluidDef def = bottled(tanks, tank, fluids);
        if (def == null) return null;
        tanks.drain(tank, BUCKET, false);
        d.markDirty();
        ItemStack filled = one(def.bucket(), items);
        int left = cursor.getAmount() - 1;
        return left == 0 ? new Click(filled, null) : new Click(items.icon(new Part(Material.BUCKET.name(), left)), filled);
    }

    /** El fluido de ese depósito si de él sale un cubo: se ve, tiene un cubo de líquido y el fluido tiene cubo. */
    private static FluidDef bottled(FluidTanks tanks, int tank, FluidsConfig fluids) {
        FluidDef def = fluids.get(tanks.fluid(tank));
        return def != null && def.bucket() != null && tanks.drain(tank, BUCKET, true) == BUCKET ? def : null;
    }

    private static boolean leave(DeviceInventory inv, int slot, Material bucket, RecipeItems items) {
        return inv.insertAll(List.of(one(bucket, items)), slot, slot + 1, false);
    }

    private static ItemStack one(Material m, RecipeItems items) {
        return items.icon(new Part(m.name(), 1));
    }
}
