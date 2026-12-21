package com.sack.rpgroll.mobs.overhaul.behavior;

import com.sack.rpgroll.mobs.overhaul.variant.VariantEligibility;
import org.bukkit.event.entity.EntityTargetEvent.TargetReason;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.entity.EntityTameEvent;
import org.bukkit.event.entity.EntityMountEvent;
import org.bukkit.event.entity.EntityBreedEvent;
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

    /**
     * Antes que nadie: ni el juego ni Ranching la ordeñan, la doman o la hacen suya. La etiqueta y la correa siguen, para
     * que un plugin de terrenos pueda impedirlas, y las resuelve {@link ModelClicks}.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(PlayerInteractEntityEvent event) {
        if (original(event.getRightClicked()) && !(event.getHand() == EquipmentSlot.HAND
                && ModelClicks.nameOrLeash(event.getPlayer(), (LivingEntity) event.getRightClicked()))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onTame(EntityTameEvent event) {
        if (original(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBreed(EntityBreedEvent event) {
        if (original(event.getMother()) || original(event.getFather())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onMount(EntityMountEvent event) {
        if (original(event.getMount())) {
            event.setCancelled(true);
        }
    }

    /** Lleva algo que puede ser de un jugador: ya no se va al descargarse el chunk. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (original(event.getEntity())) {
            Originals.keep(event.getEntity());
        }
    }

    /** La que caza, caza lo salvaje: lo que lleva nombre o correa, o es de Ranching, es de alguien. Defenderse sí puede. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onTarget(EntityTargetLivingEntityEvent event) {
        LivingEntity prey = event.getTarget();
        if (prey != null && !(prey instanceof Player) && event.getReason() != TargetReason.TARGET_ATTACKED_ENTITY
                && (prey.customName() != null || prey.isLeashed() || VariantEligibility.ranched(prey))
                && original(event.getEntity())) {
            event.setCancelled(true);
        }
    }
}
