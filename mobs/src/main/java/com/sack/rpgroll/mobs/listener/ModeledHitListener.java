package com.sack.rpgroll.mobs.listener;

import com.sack.rpgroll.mobs.integration.ModelsIntegration;

import org.bukkit.Bukkit;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityDamageEvent.DamageModifier;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * FreeMinecraftModels (2.12 a 2.14) da el golpe un tick después del clic, cuando el brazo ya ha gastado la carga: una
 * espada hacía un quinto de su daño a cualquier criatura con modelo. Aquí se le devuelve la carga que tenía al pulsar.
 * No devuelve el crítico ni el barrido.
 */
public final class ModeledHitListener implements Listener {

    private static final int MAX_DELAY_TICKS = 3;

    private record Swing(double charge, int tick) {
    }

    private final Map<UUID, Swing> swings = new HashMap<>();

    @EventHandler(priority = EventPriority.LOWEST)
    public void onSwing(PlayerAnimationEvent event) {
        Player player = event.getPlayer();
        swings.put(player.getUniqueId(), new Swing(player.getAttackCooldown(), Bukkit.getCurrentTick()));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        swings.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {

        if (event.getCause() != DamageCause.ENTITY_ATTACK || !(event.getDamager() instanceof Player player)
                || !(event.getEntity() instanceof LivingEntity victim) || !ModelsIntegration.hasModel(victim)) {
            return;
        }
        Swing swing = swings.remove(player.getUniqueId());
        double now = player.getAttackCooldown();
        if (swing != null && swing.charge() > now && Bukkit.getCurrentTick() - swing.tick() <= MAX_DELAY_TICKS) {
            event.setDamage(damage(event.getOriginalDamage(DamageModifier.BASE), event.getDamage(), player.getAttribute(Attribute.ATTACK_DAMAGE).getValue(), now,
                    swing.charge()));
        }
    }

    /**
     * El mismo golpe con otra carga: el arma va con su cuadrado y los encantamientos en proporción.
     *
     * @param base  el golpe del juego
     * @param dealt el mismo, con lo que ya le haya hecho otro plugin (un crítico): se conserva en proporción
     */
    static double damage(double base, double dealt, double weapon, double charge, double wanted) {
        double enchant = Math.max(0, base - weapon * share(charge)) / Math.max(0.01, charge);
        return (weapon * share(wanted) + enchant * wanted) * (base > 0 ? dealt / base : 1);
    }

    private static double share(double charge) {
        return 0.2 + 0.8 * charge * charge;
    }

}
