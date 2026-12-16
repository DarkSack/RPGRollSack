package com.sack.rpgroll.mobs.overhaul.spawn;

import com.sack.rpgroll.mobs.instance.MobInstanceService;
import com.sack.rpgroll.mobs.overhaul.variant.EntitySupport;
import com.sack.rpgroll.mobs.overhaul.variant.VanillaEntityCatalog;
import com.sack.rpgroll.mobs.overhaul.variant.VariantApplier;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantEligibility;
import com.sack.rpgroll.mobs.overhaul.variant.VariantManager;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.entity.EntityTransformEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Convierte criaturas vanilla en variantes al aparecer (en sitio, sin
 * cancelar ni recrear), cuelga apariciones extra de los spawns naturales y
 * decide qué variante pasa en las conversiones vanilla. Corre en
 * {@code HIGH}: después de {@code NaturalSpawnListener} (que adopta las de
 * {@code mobs/}) y antes de rarezas y tamaño.
 */
public final class SpawnRuleEngine implements Listener {

    private static final int EXTRA_SPAWN_TRIES = 8;

    private final VariantManager variants;
    private final Supplier<VanillaEntityCatalog> catalog;
    private final VariantApplier applier;
    private final VariantRuntime runtime;
    private final SpawnCaps caps;
    private final ExtraSpawnManager extraSpawns;
    private final SpawnContextFactory contexts;
    private final MobInstanceService instances;
    private final BooleanSupplier replaceVanilla;

    private long applied;

    public SpawnRuleEngine(VariantManager variants, Supplier<VanillaEntityCatalog> catalog, VariantApplier applier,
            VariantRuntime runtime, SpawnCaps caps, ExtraSpawnManager extraSpawns, SpawnContextFactory contexts,
            MobInstanceService instances, BooleanSupplier replaceVanilla) {
        this.variants = variants;
        this.catalog = catalog;
        this.applier = applier;
        this.runtime = runtime;
        this.caps = caps;
        this.extraSpawns = extraSpawns;
        this.contexts = contexts;
        this.instances = instances;
        this.replaceVanilla = replaceVanilla;
    }

    public long applied() {
        return applied;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent event) {

        if (!replaceVanilla.getAsBoolean()) {
            return;
        }

        tryApply(event.getEntity(), event.getSpawnReason().name());
    }

    /** Con la aparición ya firme: la cuenta y cuelga de ella las extra (otro plugin pudo cancelarla en HIGHEST). */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSpawned(CreatureSpawnEvent event) {

        if (!replaceVanilla.getAsBoolean()) {
            return;
        }

        if (applier.variantId(event.getEntity()).isPresent()) {
            applied++;
        }

        if (event.getSpawnReason() == SpawnReason.NATURAL) {
            Location at = event.getLocation();
            for (ExtraSpawnRule rule : extraSpawns.onNaturalSpawn(at.getWorld().getName(),
                    at.getWorld().getEnvironment().name(), SpawnContextFactory.biomeKey(at.getBlock().getBiome()),
                    ThreadLocalRandom.current()::nextDouble)) {
                spawnExtra(rule, at);
            }
        }
    }

    /** Elige y aplica variante si toca. Devuelve la variante puesta, si alguna. */
    public Optional<VariantDefinition> tryApply(LivingEntity entity, String reason) {

        if (!eligible(entity)) {
            return Optional.empty();
        }

        List<VariantDefinition> candidates = new ArrayList<>();
        for (VariantDefinition variant : variants.forType(entity.getType().name())) {
            if (variant.spawn().reasons().contains(reason)) {
                candidates.add(variant);
            }
        }
        if (candidates.isEmpty()) {
            return Optional.empty();
        }

        SpawnContext context = contexts.of(entity.getType().name(), reason, entity.getLocation());
        candidates.removeIf(variant -> !ConditionMatcher.matches(variant.conditions(), context));

        Optional<VariantDefinition> chosen = VariantPicker.pick(candidates, ThreadLocalRandom.current()::nextDouble);
        if (chosen.isEmpty()) {
            return Optional.empty();
        }

        Location at = entity.getLocation();
        if (!caps.allows(VariantRuntime.chunkKey(at), at.getWorld().getName(), chosen.get().family(),
                nearbyPlayers(at))) {
            return Optional.empty();
        }

        if (!applier.apply(entity, chosen.get())) {
            return Optional.empty();
        }

        if (entity.isValid()) {
            runtime.track(entity);
        }
        return chosen;
    }

    private boolean eligible(LivingEntity entity) {

        boolean hasDefinition = instances.isRpgMob(entity);
        boolean hasVariant = applier.variantId(entity).isPresent();
        boolean tamed = entity instanceof Tameable tameable && tameable.isTamed();
        boolean playerNamed = VariantEligibility.playerNamed(entity.customName() != null, hasDefinition, hasVariant);
        EntitySupport support = catalog.get().support(entity.getType().name());

        return VariantEligibility.eligible(tamed, playerNamed, hasDefinition, hasVariant, support);
    }

    /**
     * Crea la entidad base cerca con motivo {@code CUSTOM} (los plugins de
     * protección pueden cancelarla, p. ej. regiones con mob-spawning
     * denegado) y le pone la variante.
     */
    public Optional<LivingEntity> spawnExtra(ExtraSpawnRule rule, Location near) {

        Optional<VariantDefinition> variant = variants.get(rule.variant());
        if (variant.isEmpty()) {
            return Optional.empty();
        }

        EntityType type;
        try {
            type = EntityType.valueOf(variant.get().entityType());
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }

        Optional<Location> spot = findSpot(near, rule.radius());
        if (spot.isEmpty()) {
            return Optional.empty();
        }

        Location at = spot.get();
        if (!caps.allows(VariantRuntime.chunkKey(at), at.getWorld().getName(), variant.get().family(),
                nearbyPlayers(at))) {
            return Optional.empty();
        }

        return spawnVariant(variant.get(), type, at);
    }

    /** Crea la variante en el sitio exacto (comando, API). Respeta la cancelación del spawn. */
    public Optional<LivingEntity> spawnVariant(VariantDefinition variant, EntityType type, Location at) {

        Entity spawned = at.getWorld().spawnEntity(at, type, SpawnReason.CUSTOM);
        if (!(spawned instanceof LivingEntity living) || !living.isValid()) {
            return Optional.empty();
        }

        if (!applier.apply(living, variant)) {
            return Optional.of(living);
        }
        applied++;
        runtime.track(living);
        return Optional.of(living);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTransform(EntityTransformEvent event) {

        if (!(event.getEntity() instanceof LivingEntity from)) {
            return;
        }

        Optional<VariantDefinition> source = runtime.variantOf(from);
        if (source.isEmpty()) {
            return;
        }

        for (Entity result : event.getTransformedEntities()) {

            if (!(result instanceof LivingEntity living) || living.getUniqueId().equals(from.getUniqueId())) {
                continue;
            }

            Optional<VariantDefinition> target = TransformRule.resultVariant(source.get().id(),
                    source.get().family(), living.getType().name(), variants.byType(),
                    source.get().inheritOnTransform()).flatMap(variants::get);

            // Paper puede copiar el PDC al convertir: sin equivalente, la criatura queda vanilla.
            applier.strip(living);
            target.ifPresent(variant -> applier.apply(living, variant));
        }
    }

    private static Optional<Location> findSpot(Location near, int radius) {

        World world = near.getWorld();
        ThreadLocalRandom random = ThreadLocalRandom.current();

        for (int attempt = 0; attempt < EXTRA_SPAWN_TRIES; attempt++) {

            int x = near.getBlockX() + random.nextInt(-radius, radius + 1);
            int z = near.getBlockZ() + random.nextInt(-radius, radius + 1);

            if (!world.isChunkLoaded(x >> 4, z >> 4)) {
                continue;
            }

            for (int dy = -6; dy <= 6; dy++) {
                int y = near.getBlockY() + dy;
                if (y <= world.getMinHeight() || y + 2 >= world.getMaxHeight()) {
                    continue;
                }
                Block below = world.getBlockAt(x, y - 1, z);
                Block feet = world.getBlockAt(x, y, z);
                Block head = world.getBlockAt(x, y + 1, z);
                if (below.getType().isSolid() && below.getType() != Material.BEDROCK
                        && feet.isPassable() && !feet.isLiquid() && head.isPassable() && !head.isLiquid()) {
                    return Optional.of(new Location(world, x + 0.5, y, z + 0.5));
                }
            }
        }

        return Optional.empty();
    }

    private List<UUID> nearbyPlayers(Location at) {

        List<UUID> result = new ArrayList<>();
        double radius = caps.settings().activeRadius();
        double max = radius * radius;
        for (Player player : at.getWorld().getPlayers()) {
            if (player.getLocation().distanceSquared(at) <= max) {
                result.add(player.getUniqueId());
            }
        }
        return result;
    }

}
