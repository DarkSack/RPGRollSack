package com.sack.rpgroll.combat.api;

import com.sack.rpgroll.combat.defense.Defender;

import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;

/** Un jugador va a esquivar. Cancelarlo lo evita: no gasta stamina ni empieza la recarga. */
public final class CombatDodgeEvent extends PlayerEvent implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Defender.Side side;
    private boolean cancelled;

    public CombatDodgeEvent(Player player, Defender.Side side) {
        super(player);
        this.side = side;
    }

    public Defender.Side getSide() {
        return side;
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
