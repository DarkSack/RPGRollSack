package com.sack.rpgroll.common.block;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/**
 * Un {@link ItemContainer} apareció (colocado o cargado), se descarga o deja de existir. Los dos últimos se lanzan antes de
 * que pase, con sus objetos aún dentro. Uno que cambia de bloques se descarga y vuelve a aparecer. Lo lanza su plugin.
 */
public final class ItemContainerEvent extends Event {

    public enum Change { APPEARED, UNLOADED, REMOVED }

    private static final HandlerList HANDLERS = new HandlerList();

    private final ItemContainer container;
    private final Change change;

    public ItemContainerEvent(ItemContainer container, Change change) {
        this.container = container;
        this.change = change;
    }

    public ItemContainer container() {
        return container;
    }

    public Change change() {
        return change;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
