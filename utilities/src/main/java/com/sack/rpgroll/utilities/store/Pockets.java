package com.sack.rpgroll.utilities.store;

import com.sack.rpgroll.utilities.device.Stacks;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

/** El inventario de un jugador, sin la armadura ni la otra mano. Solo hilo principal. */
public final class Pockets {
    private Pockets() {}

    /** Cuánto cabe de eso. */
    public static int room(Player p, ItemStack what, Stacks stacks) {
        int max = stacks.maxStack(what);
        int out = 0;
        for (ItemStack s : p.getInventory().getStorageContents()) {
            if (stacks.empty(s)) out += max;
            else if (stacks.similar(s, what)) out += Math.max(0, max - s.getAmount());
        }
        return out;
    }

    /** Lo da, primero en las pilas empezadas; quien llama ya miró {@link #room}. */
    public static void give(Player p, ItemStack what, int amount, Stacks stacks) {
        PlayerInventory inv = p.getInventory();
        int max = stacks.maxStack(what);
        ItemStack[] has = inv.getStorageContents();
        int left = amount;
        for (boolean empty : new boolean[]{false, true}) {
            for (int i = 0; i < has.length && left > 0; i++) {
                if (stacks.empty(has[i]) != empty || !empty && !stacks.similar(has[i], what)) continue;
                int there = empty ? 0 : has[i].getAmount();
                int in = Math.min(left, max - there);
                if (in <= 0) continue;
                inv.setItem(i, stacks.withAmount(what, there + in));
                left -= in;
            }
        }
    }
}
