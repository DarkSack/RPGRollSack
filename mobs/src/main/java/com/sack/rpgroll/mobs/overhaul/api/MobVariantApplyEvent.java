package com.sack.rpgroll.mobs.overhaul.api;

import org.bukkit.entity.LivingEntity;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/**
 * Se lanza antes de convertir una criatura vanilla en una variante. Si se
 * cancela, la criatura queda vanilla. Para que otros plugins (Dungeons,
 * Disasters…) puedan vetar o registrar variantes sin depender de Mobs.
 */
public class MobVariantApplyEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final LivingEntity entity;
    private final String variantId;
    private boolean cancelled;

    public MobVariantApplyEvent(LivingEntity entity, String variantId) {
        this.entity = entity;
        this.variantId = variantId;
    }

    public LivingEntity getEntity() {
        return entity;
    }

    public String getVariantId() {
        return variantId;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancelled) {
        this.cancelled = cancelled;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

}
