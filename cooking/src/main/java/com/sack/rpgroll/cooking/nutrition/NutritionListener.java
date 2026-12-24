package com.sack.rpgroll.cooking.nutrition;

import com.destroystokyo.paper.event.player.PlayerPostRespawnEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityExhaustionEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/** Lo que le pasa a un jugador y cuenta para su nutrición. */
public final class NutritionListener implements Listener {

    private final NutritionService service;

    public NutritionListener(NutritionService service) {
        this.service = service;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent e) {
        service.join(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        service.quit(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent e) {
        service.eat(e.getPlayer(), e.getItem());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onExhaustion(EntityExhaustionEvent e) {
        if (e.getEntity() instanceof Player player) {
            double factor = service.exhaustion(player);
            if (factor != 1) {
                e.setExhaustion((float) (e.getExhaustion() * factor));
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTired(EntityExhaustionEvent e) {
        if (e.getEntity() instanceof Player player) {
            service.spend(player, e.getExhaustion());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHeal(EntityRegainHealthEvent e) {
        if (e.getRegainReason() == EntityRegainHealthEvent.RegainReason.SATIATED && e.getEntity() instanceof Player player) {
            e.setAmount(e.getAmount() * service.regeneration(player));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent e) {
        service.died(e.getPlayer());
    }

    @EventHandler
    public void onRespawn(PlayerPostRespawnEvent e) {
        service.respawned(e.getPlayer());
    }
}
