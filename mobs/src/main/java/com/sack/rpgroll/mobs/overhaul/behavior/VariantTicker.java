package com.sack.rpgroll.mobs.overhaul.behavior;

import com.sack.rpgroll.mobs.core.MobTrigger;
import com.sack.rpgroll.mobs.integration.ModelsIntegration;
import com.sack.rpgroll.mobs.overhaul.spawn.SpawnCaps;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Una sola tarea (cada 10 ticks) para todas las variantes: procesa por
 * lotes de {@code max-mobs-per-tick}, y solo las que tienen habilidad
 * {@code PERIODIC}, rasgo periódico o partícula de respaldo, con un jugador
 * a ≤ {@code active-radius}. Nada corre lejos de los jugadores.
 */
public final class VariantTicker implements Runnable {

    private static final long PERIODIC_INTERVAL_MILLIS = 3000;

    private final VariantRuntime runtime;
    private final VariantHooks hooks;
    private final SpawnCaps caps;
    private Predicate<VariantDefinition> periodicTraits = variant -> false;
    private TraitReactions traits = TraitReactions.NONE;

    private int cursor;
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

    /** Milisegundos de media por pasada desde el arranque. */
    public double averageMillis() {
        return passes == 0 ? 0 : totalNanos / 1_000_000.0 / passes;
    }

    @Override
    public void run() {

        long start = System.nanoTime();
        List<UUID> loaded = new ArrayList<>(runtime.loaded());
        int budget = Math.min(loaded.size(), caps.settings().maxMobsPerTick());

        if (cursor >= loaded.size()) {
            cursor = 0;
        }

        for (int i = 0; i < budget; i++) {
            tick(loaded.get((cursor + i) % loaded.size()));
        }
        cursor = loaded.isEmpty() ? 0 : (cursor + budget) % loaded.size();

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

        Optional<VariantDefinition> variant = runtime.variantOf(living);
        if (variant.isEmpty()) {
            return;
        }

        VariantDefinition v = variant.get();
        boolean periodicSkills = hooks.hasTrigger(v, MobTrigger.PERIODIC);
        boolean periodicTrait = periodicTraits.test(v);
        boolean particle = v.fallbackParticle() != null
                && (v.model().modelEngineId() == null || !ModelsIntegration.isAvailable());

        if (!periodicSkills && !periodicTrait && !particle) {
            return;
        }

        Player near = nearestActive(living);
        if (near == null) {
            return;
        }

        if (periodicTrait) {
            traits.onTick(living, v);
        }

        long now = System.currentTimeMillis();
        VariantState state = hooks.state(living);
        if (state.periodicDue(PERIODIC_INTERVAL_MILLIS, now)) {
            state.markPeriodic(now);
            if (periodicSkills) {
                hooks.run(MobTrigger.PERIODIC, living, v, near);
            }
            if (particle) {
                spawnFallbackParticle(living, v.fallbackParticle());
            }
        }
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
