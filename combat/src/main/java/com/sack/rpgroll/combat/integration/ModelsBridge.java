package com.sack.rpgroll.combat.integration;

import com.magmaguy.freeminecraftmodels.customentity.DynamicEntity;
import com.magmaguy.freeminecraftmodels.customentity.core.OBBHitDetection;

import org.bukkit.Bukkit;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

/** Lo que Combat pregunta a FreeMinecraftModels, si está instalado. */
public final class ModelsBridge {

    private ModelsBridge() {
    }

    /** Si la criatura lleva un modelo encima: FreeMinecraftModels la esconde a todos, pero se ve y se golpea. */
    public static boolean hasModel(LivingEntity entity) {
        return Bukkit.getPluginManager().isPluginEnabled("FreeMinecraftModels") && Bridge.hasModel(entity);
    }

    /**
     * El golpe vanilla a un objetivo que ya ha elegido Combat. A una criatura con modelo, FreeMinecraftModels vuelve a
     * buscarla con la mirada y anula el golpe si no la encuentra, como en un salto: se le dice que este ya vale.
     */
    public static void attack(Player player, LivingEntity target) {
        if (hasModel(target)) {
            Bridge.attack(player, target);
        } else {
            player.attack(target);
        }
    }

    /** Aparte para que sus clases solo se carguen si el plugin está. */
    private static final class Bridge {
        static boolean hasModel(LivingEntity entity) {
            return DynamicEntity.getDynamicEntity(entity) != null;
        }

        static void attack(Player player, LivingEntity target) {
            OBBHitDetection.applyDamage = true;
            try {
                player.attack(target);
            } finally {
                // Lo gasta el primer daño; si no llega a haberlo, no puede quedar para el golpe de otro.
                OBBHitDetection.applyDamage = false;
            }
        }
    }
}
