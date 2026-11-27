package com.sack.rpgroll.structures.api.event;

import com.sack.rpgroll.structures.catalog.StructureDefinition;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.UUID;

/**
 * Un jugador va a abrir la vista previa de una estructura desde una mesa. Cancelable: cancelado, no se abre (y la
 * vista que tuviera antes sigue). Hilo principal.
 */
public class StructurePreviewEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Player player;
    private final StructureDefinition structure;
    private final UUID bench;
    private boolean cancelled;

    public StructurePreviewEvent(Player player, StructureDefinition structure, UUID bench) {
        this.player = player;
        this.structure = structure;
        this.bench = bench;
    }

    public Player getPlayer() {
        return player;
    }

    public StructureDefinition getStructure() {
        return structure;
    }

    /** Id de la mesa. */
    public UUID getBench() {
        return bench;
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
