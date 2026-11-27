package com.sack.rpgroll.structures.api.event;

import com.sack.rpgroll.structures.project.Project;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/**
 * Una obra se va a cancelar (desde su menú o al romper su mesa), antes de escribir nada ni devolver nada.
 * Cancelable: cancelada, la obra sigue en su estado y no se devuelve nada. Hilo principal.
 */
public class StructureBuildCancelEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Player player;
    private final Project project;
    private final int refundPercent;
    private boolean cancelled;

    public StructureBuildCancelEvent(Player player, Project project, int refundPercent) {
        this.player = player;
        this.project = project;
        this.refundPercent = refundPercent;
    }

    /** Quien cancela (lo devuelto va siempre al dueño de la obra). */
    public Player getPlayer() {
        return player;
    }

    public Project getProject() {
        return project;
    }

    /** Porcentaje de lo no gastado que se devuelve. */
    public int getRefundPercent() {
        return refundPercent;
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
