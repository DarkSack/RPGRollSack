package com.sack.rpgroll.mobs.overhaul.elite;

import com.sack.rpgroll.mobs.core.MobTrigger;
import com.sack.rpgroll.mobs.engine.MobEngine;
import com.sack.rpgroll.mobs.engine.ScriptedDamage;
import com.sack.rpgroll.mobs.overhaul.action.OverhaulActions;
import com.sack.rpgroll.mobs.overhaul.behavior.TraitEngine;
import com.sack.rpgroll.mobs.overhaul.behavior.VariantHooks;
import com.sack.rpgroll.mobs.overhaul.difficulty.DifficultyService;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;

import org.bukkit.Particle;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Lo que hacen los modificadores de élite: habilidades al golpear, recibir, morir y cada pocos segundos, resistencias,
 * rasgos y más daño en todo golpe suyo. Usa los motores de las variantes; escondida, no hace nada que la delate.
 */
public final class EliteCombat implements Listener {

    /** Los únicos disparadores que una élite lanza. */
    public static final Set<MobTrigger> TRIGGERS = Set.of(MobTrigger.ATTACK, MobTrigger.DAMAGED, MobTrigger.DEATH,
            MobTrigger.PERIODIC);

    private static final int PARTICLES = 2;

    private final EliteRuntime elites;
    private final VariantHooks hooks;
    private final TraitEngine traits;
    private final DifficultyService difficulty;
    private final Supplier<EliteRules.Limits> limits;

    public EliteCombat(EliteRuntime elites, VariantHooks hooks, TraitEngine traits, DifficultyService difficulty,
            Supplier<EliteRules.Limits> limits) {
        this.elites = elites;
        this.hooks = hooks;
        this.traits = traits;
        this.difficulty = difficulty;
        this.limits = limits;
    }

    private void run(MobTrigger trigger, LivingEntity entity, LivingEntity target) {
        List<EliteDefinition> own = elites.of(entity);
        if (own.isEmpty() || traits.hiding().hidden(entity)) {
            return;
        }
        for (EliteDefinition elite : own) {
            hooks.run(trigger, entity, elite.behavior(), target, elite.behavior().id() + "/");
        }
    }

    // ============ Recibir ============

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamaged(EntityDamageEvent event) {

        if (!(event.getEntity() instanceof LivingEntity victim)) {
            return;
        }
        for (EliteDefinition elite : elites.of(victim)) {
            event.setDamage(VariantHooks.resisted(elite.behavior(), event.getDamage(),
                    MobEngine.mapCauseToElement(event.getCause())));
            traits.onDamaged(victim, elite.behavior(), event);
            if (event.isCancelled()) {
                return;
            }
        }
    }

    // ============ Golpear ============

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {

        LivingEntity attacker = DifficultyService.attacker(event);
        List<EliteDefinition> own = attacker == null ? List.of() : elites.of(attacker);
        double multiplier = own.stream().mapToDouble(EliteDefinition::damage).reduce(1, (a, b) -> a * b);
        if (multiplier == 1) {
            return;
        }
        if (multiplier > 1) {
            // La dificultad ya se aplicó en su propio oyente: entre las dos no pasan del tope.
            double left = limits.get().maxDamageMultiplier() / difficulty.damage(attacker);
            multiplier = Math.max(1, Math.min(multiplier, left));
        }
        event.setDamage(event.getDamage() * multiplier);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void afterHit(EntityDamageByEntityEvent event) {

        if (!(event.getEntity() instanceof LivingEntity victim)) {
            return;
        }
        LivingEntity attacker = VariantHooks.attacker(event.getDamager());
        if (attacker != null && !attacker.isDead() && !blocked(event) && !ScriptedDamage.active()
                && !event.getDamager().getScoreboardTags().contains(ScriptedDamage.PROJECTILE_TAG)) {
            run(MobTrigger.ATTACK, attacker, victim);
        }
        run(MobTrigger.DAMAGED, victim, attacker);
    }

    /** Parado del todo con un escudo; el evento llega igual, sin cancelar. */
    @SuppressWarnings("deprecation")
    private static boolean blocked(EntityDamageByEntityEvent event) {
        return event.getFinalDamage() <= 0 && event.getDamage(EntityDamageEvent.DamageModifier.BLOCKING) < 0;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        run(MobTrigger.DEATH, event.getEntity(), event.getEntity().getKiller());
    }

    // ============ Cada pasada ============

    /** Las que van a por un jugador pasan antes que el resto, como las variantes. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTarget(EntityTargetLivingEntityEvent event) {
        if (event.getTarget() instanceof Player && event.getEntity() instanceof LivingEntity entity
                && !elites.of(entity).isEmpty()) {
            hooks.engage(entity);
        }
    }

    /** {@code variants} y las élites, cada una una vez. */
    public Collection<UUID> with(Collection<UUID> variants) {
        if (elites.loaded().isEmpty()) {
            return variants;
        }
        Set<UUID> all = new HashSet<>(variants);
        all.addAll(elites.loaded());
        return all;
    }

    /** ¿Tiene algo que hacer en cada pasada? De paso, la cuenta en el chunk donde está ahora. */
    public boolean ticks(LivingEntity entity) {
        List<EliteDefinition> own = elites.of(entity);
        if (own.isEmpty()) {
            return false;
        }
        elites.moved(entity);
        return own.stream().anyMatch(elite -> elite.particle() != null || traits.periodic(elite.behavior())
                || hooks.hasTrigger(elite.behavior(), MobTrigger.PERIODIC));
    }

    /** @param skills si toca lanzar las habilidades {@code PERIODIC} */
    public void tick(LivingEntity entity, boolean skills) {

        if (traits.hiding().hidden(entity)) {
            return;
        }
        for (EliteDefinition elite : elites.of(entity)) {
            VariantDefinition behavior = elite.behavior();
            if (traits.periodic(behavior)) {
                traits.onTick(entity, behavior);
            }
            Particle particle = elite.particle() == null ? null : OverhaulActions.particle(elite.particle());
            if (particle != null) {
                entity.getWorld().spawnParticle(particle, entity.getLocation().add(0, entity.getHeight() / 2, 0),
                        PARTICLES, 0.3, entity.getHeight() / 4, 0.3, 0);
            }
        }
        if (skills) {
            run(MobTrigger.PERIODIC, entity, entity instanceof Mob mob ? mob.getTarget() : null);
        }
    }

}
