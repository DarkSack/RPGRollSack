package com.sack.rpgroll.mobs.overhaul.behavior;

import com.destroystokyo.paper.event.entity.EntityZapEvent;
import com.sack.rpgroll.mobs.overhaul.variant.Forbid;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;

import org.bukkit.Material;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.Enderman;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityBreakDoorEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityCombustByBlockEvent;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.EntityTeleportEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.entity.EntityTransformEvent.TransformReason;

import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Function;

/**
 * Aplica {@link Forbid}. Todo por eventos: en la criatura no queda nada cambiado, así que al perder la variante
 * vuelve a ser vanilla sin deshacer nada. Crías y jinetes se descartan antes, al elegir variante ({@link #fits}).
 */
public final class Restrictions implements Listener {

    private final VariantRuntime runtime;
    private final Function<VariantDefinition, Set<Forbid>> forbidden;
    private final BooleanSupplier ownTeleport;

    /** @param ownTeleport el movimiento en curso es de este plugin */
    public Restrictions(VariantRuntime runtime, Function<VariantDefinition, Set<Forbid>> forbidden,
            BooleanSupplier ownTeleport) {
        this.runtime = runtime;
        this.forbidden = forbidden;
        this.ownTeleport = ownTeleport;
    }

    /** Si esta criatura puede llevar una variante con esas prohibiciones. */
    public static boolean fits(LivingEntity entity, Set<Forbid> forbidden) {
        return !(forbidden.contains(Forbid.BABY) && entity instanceof Ageable ageable && !ageable.isAdult())
                && !(forbidden.contains(Forbid.RIDER)
                        && (entity.isInsideVehicle() || !entity.getPassengers().isEmpty()));
    }

    private void cut(Entity entity, Forbid what, Cancellable event) {
        if (entity instanceof LivingEntity living
                && runtime.variantOf(living).map(forbidden).orElse(Set.of()).contains(what)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        cut(event.getEntity(), Forbid.PICK_UP_ITEMS, event);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onChangeBlock(EntityChangeBlockEvent event) {
        if (event.getEntity() instanceof Enderman && event.getTo() == Material.AIR) {
            cut(event.getEntity(), Forbid.PICK_UP_BLOCKS, event);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBreakDoor(EntityBreakDoorEvent event) {
        cut(event.getEntity(), Forbid.BREAK_DOORS, event);
    }

    /** El sol prende sin bloque ni criatura de por medio. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onCombust(EntityCombustEvent event) {
        if (!(event instanceof EntityCombustByBlockEvent) && !(event instanceof EntityCombustByEntityEvent)) {
            cut(event.getEntity(), Forbid.BURN_IN_DAY, event);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onTransform(EntityTransformEvent event) {
        if (event.getTransformReason() != TransformReason.SPLIT) {
            cut(event.getEntity(), Forbid.TRANSFORM, event);
        }
    }

    /** El rayo sobre un cerdo o un aldeano: hereda del anterior, pero con su propia lista de oyentes. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onZap(EntityZapEvent event) {
        cut(event.getEntity(), Forbid.TRANSFORM, event);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onTeleport(EntityTeleportEvent event) {
        if (!ownTeleport.getAsBoolean()) {
            cut(event.getEntity(), Forbid.TELEPORT, event);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onTarget(EntityTargetEvent event) {
        if (event.getTarget() != null && !(event.getTarget() instanceof Player)) {
            cut(event.getEntity(), Forbid.TARGET_NON_PLAYERS, event);
        }
    }
}
