package com.sack.rpgroll.mobs.encounter;

import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Una pelea en marcha. Solo la toca {@link EncounterService}. */
public final class Encounter {

    /** Más arriba o más abajo que esto ya es estar fuera. */
    private static final double HEIGHT = 16;

    final Location center;
    /** {@code null} en las que empieza un administrador. */
    final ItemStack offering;
    final long startedMillis;
    /** Parte de la vida del jefe que le ha quitado cada uno, de 0 a 1. */
    final Map<UUID, Double> contribution = new HashMap<>();
    EncounterDefinition definition;
    LivingEntity boss;
    /** Cuánta más vida tiene de la que el servidor deja poner: el daño se divide entre esto. */
    double toughness = 1;
    long emptySinceMillis;
    long unreachableSinceMillis;
    int passes;

    Encounter(EncounterDefinition definition, Location center, ItemStack offering, long startedMillis) {
        this.definition = definition;
        this.center = center;
        this.offering = offering;
        this.startedMillis = startedMillis;
    }

    public EncounterDefinition definition() {
        return definition;
    }

    public Location center() {
        return center.clone();
    }

    boolean inside(Location at) {
        return center.getWorld().equals(at.getWorld()) && Math.abs(at.getY() - center.getY()) <= HEIGHT
                && distance(at) <= definition.radius();
    }

    double distance(Location at) {
        return Math.hypot(at.getX() - center.getX(), at.getZ() - center.getZ());
    }

}
