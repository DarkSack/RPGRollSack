package com.sack.rpgroll.combat.listener;

import com.sack.rpgroll.combat.engine.CombatEngine;
import com.sack.rpgroll.combat.integration.MagicBridge;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.Event;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EquipmentSlot;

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

    /**
     * Sin {@code ignoreCancelled}: Paper lanza los clics al aire ya cancelados. {@code isInteractable} está obsoleto
     * por ser una lista fija, pero es justo lo que hace falta: no lanzar el chakram al abrir una puerta.
     */
    @SuppressWarnings("deprecation")
    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(PlayerInteractEvent event) {

        Player player = event.getPlayer();
        boolean click = event.getAction() == Action.LEFT_CLICK_AIR
                || event.getAction() == Action.LEFT_CLICK_BLOCK && engine.settings().attackOnBlockClick()
                // Un arma que sirve para este bloque (un hacha en un tronco) lo pica, no ataca.
                && event.getClickedBlock().getDestroySpeed(player.getInventory().getItemInMainHand()) <= 1;
        if (click && engine.controls(player) && !MagicBridge.castsOnLeftClick(player, event.getItem())) {
            engine.press(player);
            return;
        }
        // Clic derecho al aire o a un bloque que no se usa: lanza el arma, si se lanza.
        boolean right = event.getAction() == Action.RIGHT_CLICK_AIR || event.getAction() == Action.RIGHT_CLICK_BLOCK
                && (!event.getClickedBlock().getType().isInteractable() || player.isSneaking());
        if (right && event.getHand() == EquipmentSlot.HAND && engine.throwHeld(player)) {
            event.setUseItemInHand(Event.Result.DENY);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent event) {
        engine.shoot(event);
    }

    /** En LOWEST y antes que la guardia, que tiene que ver el daño que llega de verdad. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onArrowInPvp(EntityDamageByEntityEvent event) {
        engine.arrowInPvp(event);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onArrow(EntityDamageByEntityEvent event) {
        engine.arrowHit(event);
    }

    /** El último antes de los que solo miran: con el daño que hayan dejado los demás módulos. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPierce(EntityDamageByEntityEvent event) {
        engine.pierce(event);
    }

    /** F: la técnica del arma. Agachado + F cambia de mano como siempre (para las armas dobles). */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent event) {
        if (!event.getPlayer().isSneaking() && engine.technique(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        engine.mastery().load(event.getPlayer());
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
        engine.mastery().unload(event.getPlayer());
    }
}
