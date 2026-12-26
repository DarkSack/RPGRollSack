package com.sack.rpgroll.utilities.chest;

import com.google.gson.Gson;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkKey;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Barrel;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.block.Container;
import org.bukkit.block.DoubleChest;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.loot.Lootable;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Los cofres de verdad: normales, trampa y de cobre, y los barriles. Se leen vivos, sin copiar el bloque: lo que se escribe
 * queda en él, la marca también.
 */
public final class BukkitChestWorld implements ChestWorld {
    private static final NamespacedKey MARK = new NamespacedKey("rpgroll_utilities", "chest");
    private static final NamespacedKey MARKED = new NamespacedKey("rpgroll_utilities", "chests");
    private static final Gson GSON = new Gson();

    private static Block block(BlockPos p) {
        return Bukkit.getWorld(p.world()).getBlockAt(p.x(), p.y(), p.z());
    }

    /** Null si ahí no hay un cofre ni un barril. */
    static Container container(Block b) {
        return switch (b.getState(false)) {
            case Chest c -> c;
            case Barrel c -> c;
            default -> null;
        };
    }

    /** Si es un cofre o un barril de los que usan las tuberías. */
    public static boolean isChest(Block b) {
        return container(b) != null;
    }

    private static Inventory inventory(BlockPos half) {
        Container c = container(block(half));
        return c instanceof Chest chest ? chest.getBlockInventory() : c.getInventory();
    }

    @Override public boolean loaded(ChunkKey k) {
        World w = Bukkit.getWorld(k.world());
        return w != null && w.isChunkLoaded(k.cx(), k.cz());
    }

    @Override public boolean autosaves(String world) {
        World w = Bukkit.getWorld(world);
        return w != null && w.isAutoSave();
    }

    @Override public Kind kind(BlockPos p) {
        if (!loaded(p.chunk())) return Kind.NONE;
        Container c = container(block(p));
        if (c == null) return Kind.NONE;
        if (c.isLocked()) return Kind.LOCKED;
        return c instanceof Lootable l && l.hasLootTable() ? Kind.LOOT : Kind.CHEST;
    }

    @Override public List<BlockPos> halves(BlockPos p) {
        if (container(block(p)) instanceof Chest c && c.getInventory().getHolder(false) instanceof DoubleChest d
                && d.getLeftSide(false) instanceof Chest left && d.getRightSide(false) instanceof Chest right) {
            return List.of(BlockPos.of(left.getBlock()), BlockPos.of(right.getBlock()));
        }
        return List.of(p);
    }

    @Override public ItemStack[] read(BlockPos half) {
        return inventory(half).getContents();
    }

    @Override public void write(BlockPos half, int slot, ItemStack s) {
        inventory(half).setItem(slot, s);
    }

    @Override public String mark(BlockPos half) {
        Container c = container(block(half));
        return c == null ? null : c.getPersistentDataContainer().get(MARK, PersistentDataType.STRING);
    }

    @Override public void mark(BlockPos half, String s) {
        Container c = container(block(half));
        if (c == null) return;
        c.getPersistentDataContainer().set(MARK, PersistentDataType.STRING, s);
        Inventory i = inventory(half);
        i.setItem(0, i.getItem(0)); // avisa al juego de que el bloque cambió: sin esto podría no guardarlo
    }

    @Override public Set<BlockPos> marked(ChunkKey k) {
        String json = data(k).get(MARKED, PersistentDataType.STRING);
        Set<BlockPos> out = new HashSet<>();
        if (json == null) return out;
        for (int[] p : GSON.fromJson(json, int[][].class)) out.add(new BlockPos(k.world(), p[0], p[1], p[2]));
        return out;
    }

    @Override public void marked(ChunkKey k, Set<BlockPos> all) {
        if (all.isEmpty()) {
            data(k).remove(MARKED);
        } else {
            data(k).set(MARKED, PersistentDataType.STRING,
                    GSON.toJson(all.stream().map(p -> new int[]{p.x(), p.y(), p.z()}).toArray(int[][]::new)));
        }
    }

    private static PersistentDataContainer data(ChunkKey k) {
        Chunk c = Bukkit.getWorld(k.world()).getChunkAt(k.cx(), k.cz());
        return c.getPersistentDataContainer();
    }

    @Override public void drop(BlockPos at, ItemStack s) {
        World w = Bukkit.getWorld(at.world());
        w.dropItemNaturally(new Location(w, at.x() + 0.5, at.y() + 1, at.z() + 0.5), s);
    }
}
