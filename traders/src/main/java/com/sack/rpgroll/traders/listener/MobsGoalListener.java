package com.sack.rpgroll.traders.listener;

import com.sack.rpgroll.mobs.api.MobDeathEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

import java.util.Map;

/** Las criaturas de RPGRoll-Mobs. Solo se registra con Mobs instalado. */
public final class MobsGoalListener implements Listener {

    private final GoalListener.Progress progress;

    public MobsGoalListener(GoalListener.Progress progress) {
        this.progress = progress;
    }

    @EventHandler
    public void onDeath(MobDeathEvent event) {
        if (event.getKiller() != null) {
            progress.add(event.getKiller(), "KILL_RPG_MOB", Map.of("mob", event.getDefinition().id()), 1);
        }
    }
}
