package com.sack.rpgroll.mobs.registry;

import com.sack.rpgroll.mobs.core.MobDefinition;

import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * Contexto disponible al ejecutar una {@link com.sack.rpgroll.mobs.core.MobAction}.
 * {@code definition} es null para las variantes del overhaul, que no son
 * mobs de {@code mobs/}; {@code displayName} es lo que sustituye a {mob};
 * {@code marks} son los puntos que marcó el ataque, vacío fuera de uno.
 */
public record MobActionContext(LivingEntity mob, MobDefinition definition, LivingEntity target, String displayName,
        List<Location> marks) {

    public MobActionContext(LivingEntity mob, MobDefinition definition, LivingEntity target) {
        this(mob, definition, target, List.of());
    }

    public MobActionContext(LivingEntity mob, MobDefinition definition, LivingEntity target, List<Location> marks) {
        this(mob, definition, target, definition == null ? "" : definition.displayName(), marks);
    }

    public MobActionContext(LivingEntity mob, MobDefinition definition, LivingEntity target, String displayName) {
        this(mob, definition, target, displayName, List.of());
    }

    public MobActionContext {
        displayName = displayName == null ? "" : displayName;
        marks = List.copyOf(marks);
    }

    public Player targetPlayer() {
        return target instanceof Player player ? player : null;
    }

}
