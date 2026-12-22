package com.sack.rpgroll.mobs.overhaul.behavior;

import java.util.concurrent.ThreadLocalRandom;
import com.sack.rpgroll.mobs.core.MobTrigger;
import com.sack.rpgroll.mobs.integration.ModelsIntegration;
import com.sack.rpgroll.mobs.overhaul.elite.EliteCombat;
import com.sack.rpgroll.mobs.overhaul.spawn.SpawnCaps;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Una sola tarea (cada 10 ticks) para todas las variantes y élites: procesa por
 * lotes de {@code max-mobs-per-tick}, y solo las que tienen habilidad
 * {@code PERIODIC}, rasgo periódico o partícula de respaldo, con un jugador
 * a ≤ {@code active-radius}. Nada corre lejos de los jugadores.
 */
public final class VariantTicker implements Runnable {

    private final VariantRuntime runtime;
    private final VariantHooks hooks;
    private final SpawnCaps caps;
    private Predicate<VariantDefinition> periodicTraits = variant -> false;
    private TraitReactions traits = TraitReactions.NONE;

    /** Con ellas también pasan por aquí las criaturas vanilla con modificadores. */
    private EliteCombat elites;

    private final TickOrder order = new TickOrder();
    private long passes;
    private long totalNanos;

    public VariantTicker(VariantRuntime runtime, VariantHooks hooks, SpawnCaps caps) {
        this.runtime = runtime;
        this.hooks = hooks;
        this.caps = caps;
    }

    public void traits(TraitReactions traits, Predicate<VariantDefinition> periodicTraits) {
        this.traits = traits;
        this.periodicTraits = periodicTraits;
    }

    public void elites(EliteCombat elites) {
        this.elites = elites;
    }

    /** Milisegundos de media por pasada desde el arranque. */
    public double averageMillis() {
        return passes == 0 ? 0 : totalNanos / 1_000_000.0 / passes;
    }

    @Override
    public void run() {

        long start = System.nanoTime();
        order.next(elites == null ? runtime.loaded() : elites.with(runtime.loaded()), hooks.engaged(), caps.settings().maxMobsPerTick()).forEach(this::tick);

        passes++;
        totalNanos += System.nanoTime() - start;
    }

    private void tick(UUID id) {

        Entity entity = Bukkit.getEntity(id);
        if (!(entity instanceof LivingEntity living) || living.isDead()) {
            return;
        }

        Location at = living.getLocation();
        caps.moveChunk(id, VariantRuntime.chunkKey(at));

        boolean elite = elites != null && elites.ticks(living);
        Optional<VariantDefinition> variant = runtime.variantOf(living);
        if (variant.isEmpty() || runtime.releaseRanched(living)) {
            if (elite && nearestActive(living) != null) {
                elites.tick(living, periodicDue(hooks.state(living), System.currentTimeMillis()));
            }
            return;
        }

        VariantDefinition v = variant.get();
        boolean periodicSkills = hooks.hasTrigger(v, MobTrigger.PERIODIC);
        boolean periodicTrait = periodicTraits.test(v);
        boolean modeled = v.model().modelEngineId() != null && ModelsIntegration.hasModel(living);
        boolean wantsModel = v.model().modelEngineId() != null && !modeled && ModelsIntegration.isAvailable();
        boolean ambient = v.rules().sounds() != null && v.rules().sounds().ambient() != null;
        boolean particle = v.fallbackParticle() != null && !modeled;

        if (!periodicSkills && !periodicTrait && !particle && !wantsModel && !ambient && !elite) {
            return;
        }

        Player near = nearestActive(living);
        if (near == null) {
            return;
        }

        if (wantsModel) {
            runtime.attachModel(living, v);
        }

        if (periodicTrait) {
            traits.onTick(living, v);
        }

        long now = System.currentTimeMillis();
        VariantState state = hooks.state(living);
        if (ambient && state.ambientDue((long) (v.rules().sounds().every() * 1000), now,
                ThreadLocalRandom.current().nextDouble())) {
            OwnSounds.ambient(living, v);
        }
        boolean due = periodicDue(state, now);
        if (elite) {
            elites.tick(living, due);
        }
        if (due) {
            if (periodicSkills) {
                hooks.run(MobTrigger.PERIODIC, living, v, near);
            }
            if (particle) {
                spawnFallbackParticle(living, v.fallbackParticle());
            }
        }
    }

    /** Si toca, desde ahora vuelve a contar. */
    private boolean periodicDue(VariantState state, long now) {
        boolean due = state.periodicDue((long) (caps.settings().periodicEverySeconds() * 1000), now);
        if (due) {
            state.markPeriodic(now);
        }
        return due;
    }

    private Player nearestActive(LivingEntity entity) {

        double radius = caps.settings().activeRadius();
        double best = radius * radius;
        Player found = null;
        for (Player player : entity.getWorld().getPlayers()) {
            double d = player.getLocation().distanceSquared(entity.getLocation());
            if (d <= best) {
                best = d;
                found = player;
            }
        }
        return found;
    }

    private static void spawnFallbackParticle(LivingEntity entity, String raw) {
        try {
            Particle particle = Particle.valueOf(raw.trim().toUpperCase(Locale.ROOT));
            if (particle.getDataType() == Void.class) {
                entity.getWorld().spawnParticle(particle, entity.getLocation().add(0, entity.getHeight() / 2, 0),
                        6, 0.4, entity.getHeight() / 3, 0.4, 0.01);
            }
        } catch (IllegalArgumentException ignored) {
            // Partícula desconocida: el validador la marca.
        }
    }

}
