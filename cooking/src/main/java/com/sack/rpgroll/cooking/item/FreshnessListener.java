package com.sack.rpgroll.cooking.item;

import com.sack.rpgroll.common.lang.LangManager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.inventory.ItemStack;

import java.util.OptionalInt;
import java.util.function.Function;

/** Lo pasado no se come, ni de la mano ni de la mesa. Al coger algo con fecha, dice cuánto le queda. */
public final class FreshnessListener implements Listener {

    private final Function<ItemStack, OptionalInt> left;
    private final LangManager lang;

    public FreshnessListener(Function<ItemStack, OptionalInt> left, LangManager lang) {
        this.left = left;
        this.lang = lang;
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent e) {
        OptionalInt days = left.apply(e.getItem());
        if (days.isPresent() && days.getAsInt() <= 0) {
            e.setCancelled(true);
            lang.send(e.getPlayer(), "fresh.spoiled");
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHeld(PlayerItemHeldEvent e) {
        left.apply(e.getPlayer().getInventory().getItem(e.getNewSlot())).ifPresent(days -> e.getPlayer().sendActionBar(
                days <= 0 ? lang.component("fresh.spoiled") : lang.component("fresh.left", "days", days)));
    }
}
