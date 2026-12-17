package com.sack.rpgroll.dungeons.listener;

import com.sack.rpgroll.dungeons.engine.DungeonEngine;
import com.sack.rpgroll.mobs.api.MobDeathEvent;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.entity.EntityTransformEvent.TransformReason;

/** Traduce la muerte de un mob de RPGRoll-Mobs en progreso de oleada/jefe si pertenece a una corrida activa. */
public class DungeonMobDeathListener implements Listener {

    private final DungeonEngine engine;

    public DungeonMobDeathListener(DungeonEngine engine) {
        this.engine = engine;
    }

    @EventHandler
    public void onMobDeath(MobDeathEvent event) {
        engine.onMobDeath(event.getEntity().getUniqueId());
    }

    /**
     * Un zombi que se ahoga pasaría a ser otra criatura: su muerte no contaría y la sala no acabaría nunca. Los
     * trozos de un slime no hace falta matarlos, así que sí se divide.
     */
    @EventHandler(ignoreCancelled = true)
    public void onTransform(EntityTransformEvent event) {
        if (event.getTransformReason() != TransformReason.SPLIT
                && engine.findSessionByEntity(event.getEntity().getUniqueId()).isPresent()) {
            event.setCancelled(true);
        }
    }

}
