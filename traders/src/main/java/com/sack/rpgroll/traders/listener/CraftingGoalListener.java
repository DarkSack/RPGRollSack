package com.sack.rpgroll.traders.listener;

import com.sack.rpgroll.crafting.api.event.CraftCompleteEvent;
import com.sack.rpgroll.traders.item.ItemMatcher;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

import java.util.Map;

/** Las estaciones de RPGRoll-Crafting: cuentan como fabricar y como cocinar. Solo se registra con Crafting instalado. */
public final class CraftingGoalListener implements Listener {

    private final GoalListener.Progress progress;

    public CraftingGoalListener(GoalListener.Progress progress) {
        this.progress = progress;
    }

    @EventHandler
    public void onCraft(CraftCompleteEvent event) {
        ItemMatcher.ref(event.result()).ifPresent(item -> {
            Map<String, String> params = Map.of("item", item.toString());
            progress.add(event.player(), "CRAFT_ITEM", params, event.result().getAmount());
            progress.add(event.player(), "COOK_ITEM", params, event.result().getAmount());
        });
    }
}
