package com.sack.rpgroll.utilities.api.event;

import com.sack.rpgroll.utilities.api.DeviceType;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/** Un jugador va a colocar un dispositivo. Se dispara en el hilo principal. */
public class DevicePlaceEvent extends Event implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Player player;
    private final DeviceType deviceType;
    private final Block block;
    private boolean cancelled;

    public DevicePlaceEvent(Player player, DeviceType deviceType, Block block) {
        this.player = player;
        this.deviceType = deviceType;
        this.block = block;
    }

    public Player getPlayer() { return player; }
    public DeviceType getDeviceType() { return deviceType; }
    public Block getBlock() { return block; }
    @Override public boolean isCancelled() { return cancelled; }
    @Override public void setCancelled(boolean cancel) { cancelled = cancel; }
    @Override public HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}
