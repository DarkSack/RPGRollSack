package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.common.block.MachineBreakEvent;
import com.sack.rpgroll.common.block.Protection;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.Chest;
import org.bukkit.block.Container;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

/**
 * Las horquillas: levantan un cofre con lo de dentro y lo posan en otro sitio. Mientras tanto es un ítem de la bodega que nadie
 * puede sacar; así viaja, se guarda y se cuadra tras un corte como cualquier otra cosa picada.
 */
final class Boxes {
    private static final NamespacedKey LIFTED = new NamespacedKey("rpgroll_vehicles", "lifted");
    private static final long COST = 500;
    /** Un cofre lleno de libros puede pesar más de lo que cabe en una fila. */
    private static final int HEAVIEST = 1_000_000;

    private final VehicleService service;
    private final Arms arms;

    Boxes(VehicleService service, Arms arms) {
        this.service = service;
        this.arms = arms;
    }

    /** Si ese ítem es un cofre levantado: no se saca, no se vuelca y no va al muelle. */
    static boolean lifted(ItemStack s) {
        return !s.isEmpty() && s.hasItemMeta() && s.getPersistentDataContainer().has(LIFTED, PersistentDataType.BYTE);
    }

    /** Levanta el cofre al que apunta. */
    void lift(World w, Vehicle v, Player p, int now) {
        Block b = v.aim;
        Material type = b.getType();
        service.settle(b.getChunk());
        Container box = arms.box(b);
        if (box == null || b.getType() != type) {
            Arms.end(v, now, "no_box");
            return;
        }
        if (v.energy < COST) {
            Arms.end(v, now, "no_energy");
            return;
        }
        Inventory inside = inside(box);
        if (!Arms.opens(p, box) || java.util.Arrays.stream(inside.getContents()).anyMatch(s -> s != null && lifted(s))) {
            Arms.end(v, now, "locked");
            return;
        }
        if (!new MachineBreakEvent(b, p, new ItemStack(Material.IRON_AXE), -1).callEvent() || !(b.getState(false) instanceof Container still)) {
            Arms.end(v, now, "protected");
            return;
        }
        // Quien lo tuviera abierto podría seguir sacando de un cofre que ya no está
        inside = inside(still);
        for (HumanEntity h : List.copyOf(still.getInventory().getViewers())) h.closeInventory();
        ItemStack item = new ItemStack(type);
        item.editMeta(BlockStateMeta.class, m -> {
            m.setBlockState(b.getState());
            m.setMaxStackSize(1);
            m.getPersistentDataContainer().set(LIFTED, PersistentDataType.BYTE, (byte) 1);
        });
        byte[] bytes = item.serializeAsBytes();
        if (bytes.length > HEAVIEST || v.cargo().insert(item, true) == 0) {
            Arms.end(v, now, bytes.length > HEAVIEST ? "too_heavy" : "full");
            return;
        }
        inside.clear();
        b.setType(b.getBlockData() instanceof Waterlogged l && l.isWaterlogged() ? Material.WATER : Material.AIR, true);
        v.cargo().insert(item, false);
        v.energy -= COST;
        service.lifted(v, b, type.name(), bytes);
        v.carrying = type;
        v.body.dress();
        w.playSound(b.getLocation(), Sound.BLOCK_PISTON_EXTEND, .8f, .7f);
        Arms.end(v, now, null);
    }

    /** Un cofre doble se levanta por mitades. */
    private static Inventory inside(Container box) {
        return box instanceof Chest c ? c.getBlockInventory() : box.getInventory();
    }

    /** Posa el que lleva junto a la cara a la que apunta. */
    void put(World w, Vehicle v, Player p, int now) {
        Block b = v.aim.isReplaceable() ? v.aim : v.aim.getRelative(v.aimFace);
        int at = held(v);
        if (at < 0) {
            Arms.end(v, now, null);
            return;
        }
        ItemStack item = v.cargo().get(at).clone();
        BlockData data = data(item.getType(), v.yaw);
        service.settle(b.getChunk());
        if (!b.isEmpty() && !b.isReplaceable() || !b.canPlace(data)) {
            Arms.end(v, now, "no_place");
            return;
        }
        if (!Protection.canPlace(p, List.of(b), null)) {
            Arms.end(v, now, "protected");
            return;
        }
        v.cargo().extract(at, 1, false);
        place(b, item, data);
        service.put(v, b, item.serializeAsBytes());
        v.carrying = null;
        v.body.dress();
        w.playSound(b.getLocation(), Sound.BLOCK_WOOD_PLACE, 1, .7f);
        Arms.end(v, now, null);
    }

    static int held(Vehicle v) {
        for (int i = 0; i < v.cargo().size(); i++) if (lifted(v.cargo().get(i))) return i;
        return -1;
    }

    /** Vuelve a poner uno que el mundo no llegó a guardar; si ahí ya hay otra cosa, queda en el suelo. */
    static void restore(Block b, ItemStack item) {
        if (b.isEmpty() || b.isReplaceable()) place(b, item, data(item.getType(), 0));
        else b.getWorld().dropItem(b.getLocation().add(.5, 1, .5), item);
    }

    /** De cara a la máquina. */
    private static BlockData data(Material type, float yaw) {
        BlockData data = type.createBlockData();
        BlockFace face = new BlockFace[] {BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST}[Math.floorMod(Math.round(yaw / 90), 4)];
        if (data instanceof Directional d && d.getFaces().contains(face) && !type.name().endsWith("SHULKER_BOX") && type != Material.HOPPER) d.setFacing(face);
        return data;
    }

    private static void place(Block b, ItemStack item, BlockData data) {
        b.setBlockData(data, true);
        BlockState inside = ((BlockStateMeta) item.getItemMeta()).getBlockState().copy(b.getLocation());
        inside.setBlockData(b.getBlockData());
        inside.update(true, false);
    }
}
