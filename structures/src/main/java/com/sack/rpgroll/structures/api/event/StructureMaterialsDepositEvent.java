package com.sack.rpgroll.structures.api.event;

import com.sack.rpgroll.structures.project.Project;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.Map;

/**
 * Un jugador va a depositar materiales en una obra, antes de quitarle nada del inventario. Cancelable: cancelado,
 * no se quita nada ni se apunta nada. Hilo principal.
 */
public class StructureMaterialsDepositEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Player player;
    private final Project project;
    private final Map<String, Integer> amounts;
    private boolean cancelled;

    public StructureMaterialsDepositEvent(Player player, Project project, Map<String, Integer> amounts) {
        this.player = player;
        this.project = project;
        this.amounts = amounts;
    }

    public Player getPlayer() {
        return player;
    }

    public Project getProject() {
        return project;
    }

    /** Material (clave de la obra) → cantidad que se va a quitar; solo lectura. */
    public Map<String, Integer> getAmounts() {
        return amounts;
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
