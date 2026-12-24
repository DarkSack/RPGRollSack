package com.sack.rpgroll.combat.integration;

import com.magmaguy.freeminecraftmodels.customentity.DynamicEntity;

import org.bukkit.Bukkit;
import org.bukkit.entity.LivingEntity;

/** Lo que Combat pregunta a FreeMinecraftModels, si está instalado. */
public final class ModelsBridge {

    private ModelsBridge() {
    }

    /** Si la criatura lleva un modelo encima: FreeMinecraftModels la esconde a todos, pero se ve y se golpea. */
    public static boolean hasModel(LivingEntity entity) {
        return Bukkit.getPluginManager().isPluginEnabled("FreeMinecraftModels") && Bridge.hasModel(entity);
    }

    /** Aparte para que sus clases solo se carguen si el plugin está. */
    private static final class Bridge {
        static boolean hasModel(LivingEntity entity) {
            return DynamicEntity.getDynamicEntity(entity) != null;
        }
    }
}
