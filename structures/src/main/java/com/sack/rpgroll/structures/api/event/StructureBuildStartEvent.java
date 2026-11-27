package com.sack.rpgroll.structures.api.event;

import com.sack.rpgroll.structures.project.Project;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/**
 * Una obra va a pasar a BUILDING: al arrancarla (READY) o al reanudarla (PAUSED). Ya pasó permisos, protección y
 * límites. Cancelable: cancelada, la obra sigue en su estado. Hilo principal.
 */
public class StructureBuildStartEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Player player;
    private final Project project;
    private boolean cancelled;

    public StructureBuildStartEvent(Player player, Project project) {
        this.player = player;
        this.project = project;
    }

    /** Quien la arranca; null al reanudarla (a mano o al volver a colocar la mesa). */
    public Player getPlayer() {
        return player;
    }

    public Project getProject() {
        return project;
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
