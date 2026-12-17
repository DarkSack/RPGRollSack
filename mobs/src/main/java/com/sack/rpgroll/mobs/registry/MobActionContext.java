package com.sack.rpgroll.mobs.registry;

import com.sack.rpgroll.mobs.core.MobDefinition;

import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

/**
 * Contexto disponible al ejecutar una {@link com.sack.rpgroll.mobs.core.MobAction}.
 * {@code definition} es null para las variantes del overhaul, que no son
 * mobs de {@code mobs/}; {@code displayName} es lo que sustituye a {mob}.
 */
public record MobActionContext(LivingEntity mob, MobDefinition definition, LivingEntity target, String displayName) {

    public MobActionContext(LivingEntity mob, MobDefinition definition, LivingEntity target) {
        this(mob, definition, target, definition == null ? "" : definition.displayName());
    }

    public MobActionContext {
        displayName = displayName == null ? "" : displayName;
    }

    public Player targetPlayer() {
        return target instanceof Player player ? player : null;
    }

}
