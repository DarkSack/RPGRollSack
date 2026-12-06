package com.sack.rpgroll.combat.api;

import com.sack.rpgroll.combat.defense.GuardCheck;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;

/**
 * Un jugador en guardia va a parar un golpe, hacerle un parry o perder la guardia. Cancelarlo deja el golpe como
 * si Combat no existiera: con un escudo, vanilla lo para igual.
 */
public final class CombatGuardEvent extends PlayerEvent implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Entity damager;
    private final GuardCheck.Outcome outcome;
    private final double blocked;
    private final double cost;
    private boolean cancelled;

    public CombatGuardEvent(Player defender, Entity damager, GuardCheck.Outcome outcome, double blocked,
                            double cost) {
        super(defender);
        this.damager = damager;
        this.outcome = outcome;
        this.blocked = blocked;
        this.cost = cost;
    }

    /** Quien golpea, o el proyectil. */
    public Entity getDamager() {
        return damager;
    }

    /** {@code BLOCK}, {@code PARRY} o {@code BREAK}. */
    public GuardCheck.Outcome getOutcome() {
        return outcome;
    }

    /** Daño que no entra. */
    public double getBlocked() {
        return blocked;
    }

    /** Stamina que cuesta. */
    public double getCost() {
        return cost;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        cancelled = cancel;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
