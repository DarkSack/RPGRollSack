package com.sack.rpgroll.traps.listener;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.EvokerFangs;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.persistence.PersistentDataType;

/**
 * Lo que queda de una trampa con dueño después de la acción: la experiencia de {@code credit: xp} y los
 * colmillos de solo efecto (el daño lo reparte la acción, filtrando aliados).
 */
public class TrapKillListener implements Listener {

    /** Hasta cuándo (epoch ms) una muerte sin asesino suelta la experiencia de una muerte a manos de un jugador. */
    public static final NamespacedKey XP_CREDIT = new NamespacedKey("rpgroll_traps", "xp_credit");

    /** Colmillos de una trampa con dueño: su mordisco vanilla no distingue aliados, así que no muerden. */
    public static final NamespacedKey OWNED_FANGS = new NamespacedKey("rpgroll_traps", "owned_fangs");

    public static final long XP_CREDIT_MILLIS = 5_000;

    /** Marca a la víctima de un daño {@code credit: xp}; a un jugador no, su muerte no suelta experiencia de mob. */
    public static void markXpCredit(LivingEntity victim) {
        if (!(victim instanceof Player)) {
            victim.getPersistentDataContainer().set(XP_CREDIT, PersistentDataType.LONG,
                    System.currentTimeMillis() + XP_CREDIT_MILLIS);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {

        LivingEntity entity = event.getEntity();
        Long until = entity.getPersistentDataContainer().get(XP_CREDIT, PersistentDataType.LONG);

        if (until == null || entity.getKiller() != null || until < System.currentTimeMillis()) {
            return;
        }

        if (entity instanceof Mob mob) {
            event.setDroppedExp(mob.getPossibleExperienceReward());
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onFangs(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof EvokerFangs fangs
                && fangs.getPersistentDataContainer().has(OWNED_FANGS, PersistentDataType.BYTE)) {
            event.setCancelled(true);
        }
    }
}
