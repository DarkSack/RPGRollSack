package com.sack.rpgroll.traps.listener;

import com.sack.rpgroll.traps.engine.TrapEngine;
import com.sack.rpgroll.traps.location.PlacedTrap;
import com.sack.rpgroll.traps.location.PlacedTrapManager;
import com.sack.rpgroll.traps.registry.TrapActionContext;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.EvokerFangs;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PotionSplashEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.UUID;

/**
 * Lo que queda de una trampa con dueño después de la acción: la experiencia de {@code credit: xp}, los
 * colmillos de solo efecto (el daño lo reparte la acción, filtrando aliados) y la salpicadura de sus pociones
 * arrojadizas, que no toca a quien la trampa no debe tocar.
 */
public class TrapKillListener implements Listener {

    /** Hasta cuándo (epoch ms) una muerte sin asesino suelta la experiencia de una muerte a manos de un jugador. */
    public static final NamespacedKey XP_CREDIT = new NamespacedKey("rpgroll_traps", "xp_credit");

    /** Colmillos de una trampa con dueño: su mordisco vanilla no distingue aliados, así que no muerden. */
    public static final NamespacedKey OWNED_FANGS = new NamespacedKey("rpgroll_traps", "owned_fangs");

    public static final long XP_CREDIT_MILLIS = 5_000;

    /** Poción arrojada por una trampa con dueño: placementId y dueño, para filtrar la salpicadura. */
    public static final NamespacedKey OWNED_POTION_PLACEMENT = new NamespacedKey("rpgroll_traps", "owned_potion");
    public static final NamespacedKey OWNED_POTION_OWNER = new NamespacedKey("rpgroll_traps", "owned_potion_owner");

    private final PlacedTrapManager placedTrapManager;
    private final TrapEngine engine;

    public TrapKillListener(PlacedTrapManager placedTrapManager, TrapEngine engine) {
        this.placedTrapManager = placedTrapManager;
        this.engine = engine;
    }

    /** Sin dueño (o desde una torreta) la poción queda sin marca y salpica como siempre. */
    public static void markOwnedPotion(ThrownPotion potion, PlacedTrap placed) {
        if (placed != null && placed.isOwned()) {
            PersistentDataContainer pdc = potion.getPersistentDataContainer();
            pdc.set(OWNED_POTION_PLACEMENT, PersistentDataType.STRING, placed.placementId());
            pdc.set(OWNED_POTION_OWNER, PersistentDataType.STRING, placed.owner().toString());
        }
    }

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

    @EventHandler(ignoreCancelled = true)
    public void onSplash(PotionSplashEvent event) {

        PersistentDataContainer pdc = event.getEntity().getPersistentDataContainer();
        String placementId = pdc.get(OWNED_POTION_PLACEMENT, PersistentDataType.STRING);
        String owner = pdc.get(OWNED_POTION_OWNER, PersistentDataType.STRING);

        if (placementId == null || owner == null) {
            return;
        }

        // La trampa pudo gastarse con la poción en el aire: para las reglas basta con el dueño.
        PlacedTrap placed;
        try {
            placed = placedTrapManager.get(placementId).orElse(new PlacedTrap(placementId, "?", "?", 0, 0, 0,
                    null, null, null, null, 0, 0, UUID.fromString(owner), null));
        } catch (IllegalArgumentException e) {
            return;
        }

        for (LivingEntity victim : List.copyOf(event.getAffectedEntities())) {
            if (!new TrapActionContext(placed, null, victim, engine, null, null).affects(victim, true)) {
                event.setIntensity(victim, 0);
            }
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
