package com.sack.rpgroll.mobs.encounter;

import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.vehicle.VehicleEnterEvent;

/** Las reglas de la arena: al jefe solo lo hieren los que pelean con él, y solo pelea con ellos. */
public final class EncounterListener implements Listener {

    private final EncounterService service;

    public EncounterListener(EncounterService service) {
        this.service = service;
    }

    private static Player attacker(EntityDamageEvent event) {
        if (!(event instanceof EntityDamageByEntityEvent byEntity)) {
            return null;
        }
        Object source = switch (byEntity.getDamager()) {
            case Projectile projectile -> projectile.getShooter();
            case TNTPrimed tnt -> tnt.getSource();
            default -> byEntity.getDamager();
        };
        return source instanceof Player player ? player : null;
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {

        Encounter fight = service.of(event.getEntity()).orElse(null);
        if (fight == null) {
            return;
        }
        boolean counts;
        if (event instanceof EntityDamageByEntityEvent) {
            Player player = attacker(event);
            counts = player != null && service.participants(fight).contains(player);
            if (player != null) {
                service.warnOutside(fight, player);
            }
        } else {
            counts = switch (event.getCause()) {
                case FIRE_TICK, POISON, WITHER, MAGIC, KILL, VOID -> true;
                default -> false;
            };
        }
        if (!counts) {
            event.setCancelled(true);
        }
    }

    /** Después de resistencias y defensa: la vida que el servidor no deja poner. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onToughness(EntityDamageEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.KILL) {
            service.of(event.getEntity()).filter(fight -> fight.toughness > 1)
                    .ifPresent(fight -> event.setDamage(event.getDamage() / fight.toughness));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHurt(EntityDamageEvent event) {
        Player player = attacker(event);
        if (player != null) {
            service.of(event.getEntity()).ifPresent(fight -> service.hurt(fight, player, event.getFinalDamage()));
        }
    }

    /** Antes de que se reparta el botín. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        service.of(event.getEntity()).ifPresent(service::won);
    }

    @EventHandler(ignoreCancelled = true)
    public void onTarget(EntityTargetEvent event) {
        if (event.getTarget() != null && event.getEntity() instanceof LivingEntity mob) {
            var group = service.playersOf(mob);
            if (group != null && !group.contains(event.getTarget())) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBoat(VehicleEnterEvent event) {
        if (service.of(event.getEntered()).isPresent()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPortal(EntityPortalEvent event) {
        if (service.of(event.getEntity()).isPresent()) {
            event.setCancelled(true);
        }
    }

}
