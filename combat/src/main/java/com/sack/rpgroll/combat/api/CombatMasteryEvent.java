package com.sack.rpgroll.combat.api;

import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;

/**
 * Un jugador va a ganar experiencia de maestría en una familia. Se puede cancelar o cambiar la cantidad; el nivel se
 * calcula después.
 */
public final class CombatMasteryEvent extends PlayerEvent implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final String family;
    private final int level;
    private double amount;
    private boolean cancelled;

    public CombatMasteryEvent(Player player, String family, int level, double amount) {
        super(player);
        this.family = family;
        this.level = level;
        this.amount = amount;
    }

    public String family() {
        return family;
    }

    /** El nivel antes de ganar la experiencia. */
    public int level() {
        return level;
    }

    public double amount() {
        return amount;
    }

    public void amount(double amount) {
        this.amount = Math.max(0, amount);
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
