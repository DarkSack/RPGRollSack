package com.sack.rpgroll.structures.api.event;

import com.sack.rpgroll.structures.storage.WorkbenchRecord;
import com.sack.rpgroll.structures.workbench.WorkbenchTier;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/**
 * Una mesa va a subir de nivel; ya pasó permisos y el jugador puede pagarlo, pero aún no se le cobró nada.
 * Cancelable: cancelada, la mesa sigue en su nivel y no se cobra. Hilo principal.
 */
public class WorkbenchUpgradeEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Player player;
    private final WorkbenchRecord bench;
    private final WorkbenchTier from;
    private final WorkbenchTier to;
    private boolean cancelled;

    public WorkbenchUpgradeEvent(Player player, WorkbenchRecord bench, WorkbenchTier from, WorkbenchTier to) {
        this.player = player;
        this.bench = bench;
        this.from = from;
        this.to = to;
    }

    public Player getPlayer() {
        return player;
    }

    public WorkbenchRecord getBench() {
        return bench;
    }

    public WorkbenchTier getFrom() {
        return from;
    }

    public WorkbenchTier getTo() {
        return to;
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
