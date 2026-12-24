package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.common.block.Protection;
import com.sack.rpgroll.utilities.device.BlockPos;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.UUID;

class BukkitWorldAccess implements WorldAccess {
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
        return block(p).isBlockIndirectlyPowered(); // también la directa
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
