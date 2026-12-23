package com.sack.rpgroll.mobs.listener;

import com.sack.rpgroll.mobs.core.AIBehaviorDef;
import com.sack.rpgroll.mobs.core.MobDefinition;
import com.sack.rpgroll.mobs.core.MobManager;
import com.sack.rpgroll.mobs.engine.ActiveMobState;
import com.sack.rpgroll.mobs.engine.MobEngine;
import com.sack.rpgroll.mobs.engine.ScriptedDamage;
import com.sack.rpgroll.mobs.instance.MobInstanceService;
import com.sack.rpgroll.mobs.integration.ModelsIntegration;

import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EvokerFangs;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Optional;

/**
 * Puentea el combate vanilla con {@link MobEngine}: aplica esquive,
 * resistencias/debilidades y defensa sobre el daño entrante de mobs
 * gestionados, registra contribución de daño para loot PER_PLAYER, y
 * dispara el chequeo de fase/trigger DAMAGED una vez que Bukkit ya
 * restó la vida (por eso se agenda para el próximo tick).
 */
public class MobCombatListener implements Listener {

    private final MobEngine engine;
    private final MobInstanceService instanceService;
    private final MobManager mobManager;
    private final JavaPlugin plugin;

    public MobCombatListener(MobEngine engine, MobInstanceService instanceService, MobManager mobManager,
            JavaPlugin plugin) {
        this.engine = engine;
        this.instanceService = instanceService;
        this.mobManager = mobManager;
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {

        if (!(event.getEntity() instanceof LivingEntity victim)) {
            return;
        }

        MobDefinition definition = resolveDefinition(victim);
        if (definition == null) {
            return;
        }

        if (event.getCause() != EntityDamageEvent.DamageCause.KILL
                && event.getCause() != EntityDamageEvent.DamageCause.VOID
                && engine.getState(victim.getUniqueId()).filter(ActiveMobState::invulnerable).isPresent()) {
            event.setCancelled(true);
            return;
        }

        if (engine.rollDodge(definition)) {
            event.setCancelled(true);
            return;
        }

        LivingEntity attacker = resolveAttacker(event);

        double adjusted = engine.applyResistancesAndWeaknesses(definition, event.getDamage(), event.getCause(),
                attacker);
        event.setDamage(adjusted);

        if (attacker instanceof Player player) {
            engine.recordDamageContribution(victim.getUniqueId(), player, adjusted);
        }

        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!victim.isDead()) {
                engine.handlePostDamage(victim, definition, attacker);
            }
        });
    }

    /**
     * El golpe vanilla de un mob propio lleva el {@code damage} de su
     * definición, con su puntería, su crítico, su fase y su tamaño. En LOWEST,
     * para que armaduras, guardias y mazmorras partan de la cifra buena.
     */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onNativeAttack(EntityDamageByEntityEvent event) {

        if (ScriptedDamage.active() || event.getDamager() instanceof Player || !isOwnAttack(event)) {
            return;
        }

        LivingEntity attacker = resolveAttacker(event);
        MobDefinition definition = attacker == null ? null : resolveDefinition(attacker);
        if (definition == null) {
            return;
        }

        ActiveMobState state = engine.getState(attacker.getUniqueId()).orElse(null);
        if (state != null && state.attacking() && !(event.getDamager() instanceof Projectile)) {
            event.setCancelled(true);
            return;
        }

        long cooldown = definition.ai().meleeCooldownMillis();
        if (state != null && cooldown != AIBehaviorDef.DEFAULT_MELEE_COOLDOWN
                && !(event.getDamager() instanceof Projectile)) {
            long now = System.currentTimeMillis();
            if (!MeleePolicy.ready(state.lastMeleeMillis(), now, cooldown)) {
                event.setCancelled(true);
                return;
            }
            state.markMelee(now);
        }

        if (definition.stat("damage") <= 0) {
            double phase = state == null ? 1.0 : state.statMultiplier("damage");
            if (phase != 1.0) {
                event.setDamage(event.getDamage() * phase);
            }
            return;
        }

        double damage = engine.rollAttackDamage(definition, state) * instanceService.sizeDamageFactor(attacker);
        if (damage <= 0) {
            event.setCancelled(true);
            return;
        }

        event.setDamage(event.getEntity() instanceof Player player
                ? scaledByDifficulty(damage, player.getWorld().getDifficulty()) : damage);
    }

    /** Cuerpo a cuerpo, disparo, poción lanzada o colmillos; explosiones, espinas y efectos se quedan como están. */
    private static boolean isOwnAttack(EntityDamageByEntityEvent event) {

        Entity damager = event.getDamager();
        if (damager.getScoreboardTags().contains(ScriptedDamage.PROJECTILE_TAG)) {
            return false;
        }

        return switch (event.getCause()) {
            case ENTITY_ATTACK, ENTITY_SWEEP_ATTACK, PROJECTILE -> true;
            case MAGIC -> damager instanceof Projectile || damager instanceof EvokerFangs;
            default -> false;
        };
    }

    /** La misma escala que aplica el juego a un jugador golpeado por una criatura. */
    private static double scaledByDifficulty(double damage, Difficulty difficulty) {
        return switch (difficulty) {
            case EASY -> Math.min(damage / 2 + 1, damage);
            case HARD -> damage * 1.5;
            default -> damage;
        };
    }

    /** Un mob con modelo 3D que golpea (o dispara) hace su animación de ataque. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMobAttack(EntityDamageByEntityEvent event) {

        LivingEntity attacker = resolveAttacker(event);
        if (attacker == null || attacker instanceof Player) {
            return;
        }

        MobDefinition definition = resolveDefinition(attacker);
        if (definition != null && definition.model().modelEngineId() != null) {
            ModelsIntegration.playAttack(attacker);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {

        LivingEntity entity = event.getEntity();

        MobDefinition definition = resolveDefinition(entity);
        if (definition == null) {
            return;
        }

        engine.onMobDeath(entity, definition, entity.getKiller());

        event.getDrops().clear();
        event.setDroppedExp(0);
    }

    /** El premio que ganó estando muerto, cuando ya tiene su inventario de vuelta. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(org.bukkit.event.player.PlayerRespawnEvent event) {
        java.util.UUID player = event.getPlayer().getUniqueId();
        Bukkit.getScheduler().runTask(plugin, () -> engine.deliver(player));
    }

    private MobDefinition resolveDefinition(LivingEntity entity) {

        Optional<String> definitionId = instanceService.getDefinitionId(entity);
        return definitionId.isEmpty() ? null : mobManager.get(definitionId.get()).orElse(null);
    }

    private LivingEntity resolveAttacker(EntityDamageEvent event) {

        if (!(event instanceof EntityDamageByEntityEvent byEntity)) {
            return null;
        }

        Entity damager = byEntity.getDamager();

        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof LivingEntity shooter) {
            return shooter;
        }

        if (damager instanceof EvokerFangs fangs) {
            return fangs.getOwner();
        }

        return damager instanceof LivingEntity livingDamager ? livingDamager : null;
    }

}
