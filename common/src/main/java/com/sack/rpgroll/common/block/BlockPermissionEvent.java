package com.sack.rpgroll.common.block;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.block.BlockEvent;

/**
 * Consulta de permisos iniciada por {@link Protection}. Los plugins de protección pueden vetarla
 * sin modificar el mundo, el inventario ni el progreso del jugador.
 */
public final class BlockPermissionEvent extends BlockEvent implements Cancellable {

    public enum Action { PLACE, BREAK }

    private static final HandlerList HANDLERS = new HandlerList();
    private final Player player;
    private final Action action;
    private final Material material;
    private boolean cancelled;

    BlockPermissionEvent(Player player, Block block, Action action, Material material) {
        super(block);
        this.player = player;
        this.action = action;
        this.material = material;
    }

    public Player getPlayer() { return player; }
    public Action action() { return action; }
    public Material material() { return material; }
    @Override public boolean isCancelled() { return cancelled; }
    @Override public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
    @Override public HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}
