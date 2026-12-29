package com.sack.rpgroll.traders.listener;

import com.sack.rpgroll.cooking.api.CookingAPI;
import com.sack.rpgroll.cooking.event.CropHarvestedEvent;
import com.sack.rpgroll.cooking.event.DishCookedEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.Map;

/** Lo que se cocina y se cosecha en RPGRoll-Cooking. Sin él instalado esta clase no se carga. */
public final class CookingGoalListener implements Listener {

    private final GoalListener.Progress progress;

    public CookingGoalListener(GoalListener.Progress progress) {
        this.progress = progress;
    }

    /** Lo que acaba con quien lo encargó desconectado no cuenta: Quests solo apunta a quien está. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onCooked(DishCookedEvent event) {
        Player player = event.getPlayer();
        if (player != null) {
            CookingAPI.id(event.getResult()).ifPresent(id ->
                    progress.add(player, "COOK_ITEM", Map.of("item", "rpgcooking:" + id), event.getResult().getAmount()));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onHarvested(CropHarvestedEvent event) {
        progress.add(event.getPlayer(), "HARVEST_CROP", Map.of("crop", "rpgcooking:" + event.getCrop()), 1);
    }
}
