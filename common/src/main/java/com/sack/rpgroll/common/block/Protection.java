package com.sack.rpgroll.common.block;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** Consulta permisos sin anunciar una colocación o rotura real. */
public final class Protection {

    private static final ThreadLocal<Boolean> TESTING = new ThreadLocal<>();

    private Protection() {
    }

    public static boolean testing() {
        return Boolean.TRUE.equals(TESTING.get());
    }

    public static boolean canPlace(Player player, List<Block> cells, ItemStack item) {

        Material material = item == null || !item.getType().isBlock() ? Material.BARRIER : item.getType();
        for (Block cell : cells) {
            if (!allowed(new BlockPermissionEvent(player, cell, BlockPermissionEvent.Action.PLACE, material),
                    item)) {
                return false;
            }
        }
        return true;
    }

    public static boolean canBreak(Player player, Block cell) {
        return allowed(new BlockPermissionEvent(player, cell, BlockPermissionEvent.Action.BREAK, cell.getType()), null);
    }

    private static boolean allowed(BlockPermissionEvent query, ItemStack item) {
        boolean nested = testing();
        TESTING.set(true);
        try {
            return ProtectionProviders.allows(query) && query.callEvent() && ProtectionListeners.allows(query, item);
        } finally {
            if (!nested) {
                TESTING.remove();
            }
        }
    }
}
