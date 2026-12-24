package com.sack.rpgroll.dungeons.listener;

import com.sack.rpgroll.dungeons.core.DungeonDefinition;
import com.sack.rpgroll.dungeons.core.DungeonModifierType;
import com.sack.rpgroll.dungeons.engine.DungeonEngine;
import com.sack.rpgroll.dungeons.engine.DungeonSession;

import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.PlayerDeathEvent;

import java.util.Optional;
import java.util.function.Consumer;

/**
 * Puentea el combate vanilla con {@link DungeonEngine}: registra
 * contribución de daño de jugadores contra mobs de la corrida (para loot
 * PER_CONTRIBUTION y el ranking), aplica el multiplicador de daño de la
 * dificultad cuando un mob de la corrida golpea a un jugador, aplica los
 * modificadores DOUBLE_DAMAGE_TAKEN y NO_HEALING, y traduce
 * la muerte de un jugador dentro de una dungeon en {@code onPlayerDeath}.
 */
public class DungeonCombatListener implements Listener {

    private final DungeonEngine engine;
    private final Consumer<Runnable> nextTick;

    /** @param nextTick corre una tarea en el tick siguiente del hilo principal */
    public DungeonCombatListener(DungeonEngine engine, Consumer<Runnable> nextTick) {
        this.engine = engine;
        this.nextTick = nextTick;
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {

        // Quien dispara es quien golpea: antes el arco no contaba ni para el botín ni para la dificultad.
        Object attacker = event.getDamager() instanceof Projectile projectile
                ? projectile.getShooter()
                : event.getDamager();

        // Jugador golpeando a un mob de la corrida → contribución de daño.
        if (attacker instanceof Player player && event.getEntity() instanceof LivingEntity target) {
            engine.findSessionByEntity(target.getUniqueId())
                    .ifPresent(session -> session.addDamageContribution(player.getUniqueId(), event.getFinalDamage()));
        }

        // Mob de la corrida golpeando a un jugador → multiplicador de dificultad.
        if (attacker instanceof LivingEntity damager && event.getEntity() instanceof Player) {
            double multiplier = engine.outgoingDamageMultiplier(damager.getUniqueId());
            if (multiplier != 1.0) {
                event.setDamage(event.getDamage() * multiplier);
            }
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onAnyDamage(EntityDamageEvent event) {

        if (event.getEntity() instanceof Player player && runOf(player)
                .filter(session -> session.difficulty().hasModifier(DungeonModifierType.DOUBLE_DAMAGE_TAKEN))
                .isPresent()) {
            event.setDamage(event.getDamage() * 2);
        }
    }

    /** Después de resistencias y defensa: la vida que el servidor no deja poner. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onToughness(EntityDamageEvent event) {
        if (event.getCause() == EntityDamageEvent.DamageCause.KILL) {
            return;
        }
        double toughness = engine.toughness(event.getEntity().getUniqueId());
        if (toughness > 1) {
            event.setDamage(event.getDamage() / toughness);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onRegainHealth(EntityRegainHealthEvent event) {

        if (!(event.getEntity() instanceof Player player)) {
            return;
        }

        runOf(player).ifPresent(session -> {
            if (session.difficulty().hasModifier(DungeonModifierType.NO_HEALING)) {
                event.setCancelled(true);
            }
        });
    }

    private Optional<DungeonSession> runOf(Player player) {
        return engine.findSessionByPlayer(player.getUniqueId())
                .filter(session -> session.isAlive(player.getUniqueId()));
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {

        Player player = event.getPlayer();

        runOf(player).ifPresent(session -> {

            DungeonDefinition definition = engine.getDungeonManager().get(session.dungeonId()).orElse(null);
            if (definition == null) {
                return;
            }

            event.setKeepInventory(true);
            event.getDrops().clear();
            event.setDroppedExp(0);

            // La muerte se cuenta cuando ya ha pasado. Dentro del evento, si el grupo entero ha caído, el motor
            // hace reaparecer y cura a todos; después al cliente le llegaba la pantalla de muerte con el
            // jugador ya vivo en el servidor, y «Reaparecer» no respondía.
            nextTick.accept(() -> {
                if (engine.findSessionByPlayer(player.getUniqueId()).filter(run -> run == session).isPresent()) {
                    engine.onPlayerDeath(player, session, definition);
                }
            });
        });
    }

}
