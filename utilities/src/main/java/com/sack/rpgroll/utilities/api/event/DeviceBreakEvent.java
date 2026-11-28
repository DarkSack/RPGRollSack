package com.sack.rpgroll.utilities.api.event;

import com.sack.rpgroll.utilities.api.DeviceView;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/** Un dispositivo va a romperse. Se dispara en el hilo principal. */
public class DeviceBreakEvent extends Event implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Player actor;
    private final DeviceView device;
    private boolean cancelled;

    /** @param actor quien lo rompe; null en una explosión */
    public DeviceBreakEvent(Player actor, DeviceView device) {
        this.actor = actor;
        this.device = device;
    }

    public Player getActor() { return actor; }
    public DeviceView getDevice() { return device; }
    @Override public boolean isCancelled() { return cancelled; }
    @Override public void setCancelled(boolean cancel) { cancelled = cancel; }
    @Override public HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}
