package com.sack.rpgroll.mobs.overhaul.behavior;

import com.sack.rpgroll.mobs.overhaul.variant.Originals;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;

import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;

/** Una original no es su base, y la que es de alguien no se va. */
public final class OriginalCare implements Listener {

    private final VariantRuntime runtime;

    public OriginalCare(VariantRuntime runtime) {
        this.runtime = runtime;
    }

    private boolean original(Entity entity) {
        return entity instanceof LivingEntity living
                && runtime.variantOf(living).filter(VariantDefinition::original).isPresent();
    }

    /** Lleva algo que puede ser de un jugador: ya no se va al descargarse el chunk. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (original(event.getEntity())) {
            Originals.keep(event.getEntity());
        }
    }
}
