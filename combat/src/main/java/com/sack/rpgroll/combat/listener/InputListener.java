package com.sack.rpgroll.combat.listener;

import com.sack.rpgroll.combat.engine.CombatEngine;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;

/** Convierte los clics y el agacharse en ataques. */
public final class InputListener implements Listener {

    private final CombatEngine engine;

    public InputListener(CombatEngine engine) {
        this.engine = engine;
    }

    /** El golpe vanilla de un clic se cambia por nuestro ataque; el que damos nosotros pasa. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onAttack(PrePlayerAttackEntityEvent event) {

        Player player = event.getPlayer();
        if (engine.current() != null && engine.current().attacker() == player) {
            return;
        }
        if (!event.willAttack() || !(event.getAttacked() instanceof LivingEntity)
                || event.getAttacked() instanceof ArmorStand || !engine.controls(player)) {
            return;
        }
        event.setCancelled(true);
        engine.press(player);
    }

    /** Sin {@code ignoreCancelled}: Paper lanza los clics al aire ya cancelados. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(PlayerInteractEvent event) {

        Player player = event.getPlayer();
        boolean click = event.getAction() == Action.LEFT_CLICK_AIR
                || event.getAction() == Action.LEFT_CLICK_BLOCK && engine.settings().attackOnBlockClick()
                // Un arma que sirve para este bloque (un hacha en un tronco) lo pica, no ataca.
                && event.getClickedBlock().getDestroySpeed(player.getInventory().getItemInMainHand()) <= 1;
        if (click && engine.controls(player)) {
            engine.press(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSneak(PlayerToggleSneakEvent event) {
        engine.sneak(event.getPlayer(), event.isSneaking());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        engine.cancel(event.getEntity());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        engine.forget(event.getPlayer());
    }
}
