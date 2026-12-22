package com.sack.rpgroll.mobs.overhaul.action;

import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;

import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Los que llama una habilidad con {@code minions: true}: no dan nada, no se guardan con el mundo y se van a los
 * segundos que diga, o con quien los llamó.
 */
public final class Minions implements Listener {

    private static final NamespacedKey MARK = new NamespacedKey("rpgroll-mobs", "minion");

    private final Plugin plugin;
    private final Map<UUID, Set<Entity>> bySummoner = new HashMap<>();

    public Minions(Plugin plugin) {
        this.plugin = plugin;
    }

    public static boolean is(Entity entity) {
        return entity.getPersistentDataContainer().has(MARK);
    }

    /** Un invocado no llama a otros. */
    public void summon(LivingEntity summoner, EntityType type, int seconds) {

        if (is(summoner)) {
            return;
        }
        Location at = summoner.getLocation();
        Entity minion = at.getWorld().spawnEntity(at, type, SpawnReason.CUSTOM, entity -> {
            entity.getPersistentDataContainer().set(MARK, PersistentDataType.BOOLEAN, true);
            entity.setPersistent(false);
        });
        bySummoner.computeIfAbsent(summoner.getUniqueId(), id -> new HashSet<>()).add(minion);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            forget(minion);
            minion.remove();
        }, seconds * 20L);
    }

    private void forget(Entity minion) {
        bySummoner.values().removeIf(minions -> minions.remove(minion) && minions.isEmpty());
    }

    /** Ni a quien los llamó ni entre ellos: una flecha perdida los pondría a pelear. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onHurt(EntityDamageByEntityEvent event) {

        if (bySummoner.isEmpty()) {
            return;
        }
        Object from = event.getDamager() instanceof Projectile shot ? shot.getShooter() : event.getDamager();
        UUID band = from instanceof Entity attacker ? band(attacker) : null;
        if (band != null && band.equals(band(event.getEntity()))) {
            event.setCancelled(true);
        }
    }

    /** De quién es, él mismo si los ha llamado, o {@code null}. */
    private UUID band(Entity entity) {
        if (bySummoner.containsKey(entity.getUniqueId())) {
            return entity.getUniqueId();
        }
        return bySummoner.entrySet().stream().filter(entry -> entry.getValue().contains(entity)).map(Map.Entry::getKey)
                .findFirst().orElse(null);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDeath(EntityDeathEvent event) {
        if (is(event.getEntity())) {
            event.getDrops().clear();
            event.setDroppedExp(0);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRemove(EntityRemoveFromWorldEvent event) {

        if (bySummoner.isEmpty()) {
            return;
        }
        forget(event.getEntity());
        Set<Entity> orphans = bySummoner.remove(event.getEntity().getUniqueId());
        if (orphans != null) {
            // Al descargarse un chunk el servidor está recorriendo sus criaturas: quitarlas ya lo rompería.
            // Al apagar ya no hay más tareas, pero tampoco se está descargando nada.
            if (plugin.isEnabled()) {
                plugin.getServer().getScheduler().runTask(plugin, () -> orphans.forEach(Entity::remove));
            } else {
                orphans.forEach(Entity::remove);
            }
        }
    }

}
