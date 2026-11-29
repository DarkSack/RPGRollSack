package com.sack.rpgroll.traps.registry;

import com.sack.rpgroll.traps.access.TrapTargetRules;
import com.sack.rpgroll.traps.core.TrapDefinition;
import com.sack.rpgroll.traps.engine.TrapEngine;
import com.sack.rpgroll.traps.location.PlacedTrap;

import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

/**
 * Contexto disponible al ejecutar una {@link com.sack.rpgroll.traps.core.TrapAction}.
 * Compartido entre trampas Y torretas — por eso {@code placed}/{@code definition}/
 * {@code engine} son nullable (una torreta no tiene ninguno de los tres) y el
 * objetivo es un {@link LivingEntity} genérico (jugador o mob hostil), no solo
 * {@link Player}: una torreta también puede dañar/aplicar efectos a un mob.
 * {@code engine} lo usan TRIGGER_TRAP (para forzar el disparo de otra
 * trampa de la cadena; sin efecto, con warning en log, si viene null, ej.
 * desde una torreta) y {@link #affects} (filtrar víctimas de trampas con dueño).
 */
public record TrapActionContext(PlacedTrap placed, TrapDefinition definition, LivingEntity target, TrapEngine engine,
        Location anchorOverride, String sourceLabel) {

    public Location anchorLocation() {
        return placed != null ? placed.primaryLocation() : anchorOverride;
    }

    /** Deriva el Player solo si el objetivo lo es — acciones que no tienen sentido contra un mob (MESSAGE, TELEPORT, FIRE, COMMAND_AS_PLAYER) siguen usando esto y no-opean solas contra un mob. */
    public Player triggeringPlayer() {
        return target instanceof Player p ? p : null;
    }

    /**
     * ¿Esta víctima recibe la acción? Con dueño, las mismas reglas que el disparo (aliados, modo, PvP si es
     * dañina). Sin dueño, o desde una torreta (sin motor, tiene su propio criterio de objetivo), siempre.
     */
    public boolean affects(LivingEntity victim, boolean harmful) {

        if (engine == null || placed == null || !placed.isOwned()) {
            return true;
        }

        return TrapTargetRules.affects(true, engine.facts(placed, victim), harmful,
                engine.getPlugin().getConfig().getBoolean("players.mobs-trigger", true));
    }

    /** Identificador legible para logs — el id de la TrapDefinition, o {@code sourceLabel} cuando no hay una (torreta). */
    public String sourceId() {
        return definition != null ? definition.id() : sourceLabel;
    }

}
