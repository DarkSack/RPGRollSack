package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.common.block.Protection;
import com.sack.rpgroll.utilities.chest.BukkitChestWorld;
import com.sack.rpgroll.utilities.device.BlockPos;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

class BukkitWorldAccess implements WorldAccess {
    private final Predicate<BlockPos> signal;

    /** @param signal si a esa pieza le llega una señal por un cable de señales */
    BukkitWorldAccess(Predicate<BlockPos> signal) {
        this.signal = signal;
    }

    /** La redstone del juego; junto a un chunk sin cargar no se mira, para no cargarlo. */
    static boolean vanilla(BlockPos p) {
        World w = Bukkit.getWorld(p.world());
        if (w == null) return false;
        for (int x = p.x() - 2 >> 4; x <= p.x() + 2 >> 4; x++) {
            for (int z = p.z() - 2 >> 4; z <= p.z() + 2 >> 4; z++) if (!w.isChunkLoaded(x, z)) return false;
        }
        return w.getBlockAt(p.x(), p.y(), p.z()).isBlockIndirectlyPowered();
    }

    static Block block(BlockPos p) {
        return Bukkit.getWorld(p.world()).getBlockAt(p.x(), p.y(), p.z());
    }

    @Override public long now() {
        return Bukkit.getCurrentTick();
    }

    @Override public boolean loaded(BlockPos p) {
        World w = Bukkit.getWorld(p.world());
        return w != null && w.isChunkLoaded(p.x() >> 4, p.z() >> 4);
    }

    @Override public boolean online(UUID owner) {
        return Bukkit.getPlayer(owner) != null;
    }

    @Override public boolean powered(BlockPos p) {
        return block(p).isBlockIndirectlyPowered() || signal.test(p); // también la directa
    }

    @Override public boolean mayUse(UUID owner, BlockPos p) {
        Player player = Bukkit.getPlayer(owner);
        return player != null && BukkitChestWorld.mayUse(player, block(p));
    }

    @Override public boolean mayBreak(UUID owner, BlockPos p) {
        Player player = Bukkit.getPlayer(owner);
        return player != null && Protection.canBreak(player, block(p));
    }

    @Override public boolean mayPlace(UUID owner, BlockPos p, ItemStack item) {
        Player player = Bukkit.getPlayer(owner);
        return player != null && Protection.canPlace(player, List.of(block(p)), item);
    }
}
