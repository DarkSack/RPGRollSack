package com.sack.rpgroll.mobs.overhaul.spawn;

import java.util.function.BooleanSupplier;
import com.sack.rpgroll.mobs.overhaul.variant.Originals;
import com.sack.rpgroll.mobs.integration.ModelsIntegration;
import com.sack.rpgroll.mobs.instance.MobInstanceService;
import com.sack.rpgroll.mobs.overhaul.variant.EntitySupport;
import com.sack.rpgroll.mobs.overhaul.variant.VanillaEntityCatalog;
import com.sack.rpgroll.mobs.overhaul.variant.VariantApplier;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantEligibility;
import com.sack.rpgroll.mobs.overhaul.variant.VariantManager;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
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
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Convierte criaturas vanilla en variantes al aparecer (en sitio, sin
 * cancelar ni recrear), cuelga apariciones extra de los spawns naturales y
 * decide qué variante pasa en las conversiones vanilla. Corre en
 * {@code HIGH}: después de {@code NaturalSpawnListener} (que adopta las de
 * {@code mobs/}) y antes de rarezas y tamaño.
 */
public final class SpawnRuleEngine implements Listener {

    /** A cuánto nacen de la primera las demás de su grupo. */
    private static final int GROUP_RADIUS = 4;

    private final VariantManager variants;
    private final Supplier<VanillaEntityCatalog> catalog;
    private final VariantApplier applier;
    private final VariantRuntime runtime;
    private final SpawnCaps caps;
    private final ExtraSpawnManager extraSpawns;
    private final SpawnContextFactory contexts;
    private final MobInstanceService instances;
    private final Predicate<String> replaces;

    private BiPredicate<LivingEntity, VariantDefinition> fits = (entity, variant) -> true;
    private BooleanSupplier originals = () -> true;
    private long applied;

    /** @param replaces si una criatura de ese tipo puede salir como variante */
    public SpawnRuleEngine(VariantManager variants, Supplier<VanillaEntityCatalog> catalog, VariantApplier applier,
            VariantRuntime runtime, SpawnCaps caps, ExtraSpawnManager extraSpawns, SpawnContextFactory contexts,
            MobInstanceService instances, Predicate<String> replaces) {
        this.variants = variants;
        this.catalog = catalog;
        this.applier = applier;
        this.runtime = runtime;
        this.caps = caps;
        this.extraSpawns = extraSpawns;
        this.contexts = contexts;
        this.instances = instances;
        this.replaces = replaces;
    }

    /** Qué criaturas admite cada variante ({@code forbid: [BABY, RIDER]}). */
    public void filter(BiPredicate<LivingEntity, VariantDefinition> fits) {
        this.fits = fits;
    }

    /** {@code overhaul.originals}: si sus reglas valen. */
    public void originals(BooleanSupplier originals) {
        this.originals = originals;
    }

    public long applied() {
        return applied;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent event) {

        if (replaces(event.getEntity())) {
            tryApply(event.getEntity(), event.getSpawnReason().name());
        }
    }

    /** Con la aparición ya firme: la cuenta y cuelga de ella las extra (otro plugin pudo cancelarla en HIGHEST). */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSpawned(CreatureSpawnEvent event) {

        if (replaces(event.getEntity()) && applier.variantId(event.getEntity()).isPresent()) {
            applied++;
        }

        if (event.getSpawnReason() == SpawnReason.NATURAL) {
            Location at = event.getLocation();
            for (ExtraSpawnRule rule : extraSpawns.onNaturalSpawn(at.getWorld().getName(),
                    at.getWorld().getEnvironment().name(), SpawnContextFactory.biomeKey(at.getBlock().getBiome()),
                    ThreadLocalRandom.current()::nextDouble)) {
                // Cuenta lo que trae la regla, no el animal del que cuelga.
                if (variants.get(rule.variant()).filter(v -> v.original() ? originals.getAsBoolean() : replaces.test(v.entityType())).isPresent()) {
                    spawnExtra(rule, at);
                }
            }
        }
    }

    private boolean replaces(LivingEntity entity) {
        return replaces.test(entity.getType().name());
    }

    /** Una criatura que nació con el terreno: ver {@link GeneratedMobs}. */
    public void onGenerated(LivingEntity entity) {
        if (replaces(entity) && tryApply(entity, SpawnReason.CHUNK_GEN.name()).isPresent()) {
            applied++;
        }
    }

    /** Elige y aplica variante si toca. Devuelve la variante puesta, si alguna. */
    public Optional<VariantDefinition> tryApply(LivingEntity entity, String reason) {

        if (!eligible(entity)) {
            return Optional.empty();
        }

        List<VariantDefinition> candidates = new ArrayList<>();
        for (VariantDefinition variant : variants.forType(entity.getType().name())) {
            if (variant.spawn().reasons().contains(reason) && fits.test(entity, variant)) {
                candidates.add(variant);
            }
        }
        if (candidates.isEmpty()) {
            return Optional.empty();
        }

        SpawnContext context = contexts.of(entity.getType().name(), reason, entity.getLocation());
        candidates.removeIf(variant -> !ConditionMatcher.matches(variant.conditions(), context));

        Location at = entity.getLocation();
        Optional<VariantDefinition> chosen = VariantPicker.pick(candidates, v -> roll(v.spawn().herd(), at, v.id()),
                () -> roll(candidates.stream().allMatch(v -> v.spawn().herd()), at, entity.getType().name()));
        if (chosen.isEmpty()) {
            return Optional.empty();
        }

        if (!caps.allows(chosen.get().group(), VariantRuntime.chunkKey(at), at.getWorld().getName(),
                chosen.get().family(), VariantRuntime.nearestPlayer(at))) {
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

    private static double roll(boolean herd, Location at, String salt) {
        return herd ? HerdRoll.value(at.getWorld().getSeed(), at.getBlockX() >> 4, at.getBlockZ() >> 4, salt)
                : ThreadLocalRandom.current().nextDouble();
    }

    private boolean eligible(LivingEntity entity) {

        if (com.sack.rpgroll.mobs.parts.PartsService.isPart(entity)) {
            return false;
        }
        boolean hasDefinition = instances.isRpgMob(entity);
        boolean hasVariant = applier.variantId(entity).isPresent();
        VanillaEntityCatalog types = catalog.get();
        boolean tamed = types.protects("TAMED") && entity instanceof Tameable tameable && tameable.isTamed();
        boolean playerNamed = types.protects("NAMED")
                && VariantEligibility.playerNamed(entity.customName() != null, hasDefinition, hasVariant);
        EntitySupport support = types.support(entity.getType().name());

        return VariantEligibility.eligible(tamed, playerNamed, hasDefinition, hasVariant, support)
                && !(types.protectRanching() && VariantEligibility.ranched(entity));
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

        Optional<LivingEntity> first = Optional.empty();
        Location around = near;
        int count = ThreadLocalRandom.current().nextInt(rule.groupMin(), rule.groupMax() + 1);
        for (int i = 0; i < count; i++) {
            Optional<Location> spot = findSpot(rule, variant.get(), around, i == 0 ? rule.radius() : GROUP_RADIUS);
            if (spot.isEmpty()) {
                break;
            }
            Location at = spot.get();
            if (!caps.allows(variant.get().group(), VariantRuntime.chunkKey(at), at.getWorld().getName(),
                    variant.get().family(), VariantRuntime.nearestPlayer(at))) {
                break;
            }
            Optional<LivingEntity> member = spawnVariant(variant.get(), type, at);
            if (member.isEmpty()) {
                break;
            }
            if (i == 0) {
                first = member;
                around = at;
            }
        }
        return first;
    }

    /** Crea la variante en el sitio exacto (comando, API). Respeta la cancelación del spawn. */
    public Optional<LivingEntity> spawnVariant(VariantDefinition variant, EntityType type, Location at) {

        if (variant.original()) {
            return spawnOriginal(variant, type, at);
        }

        Entity spawned = at.getWorld().spawnEntity(at, type, SpawnReason.CUSTOM);
        if (!(spawned instanceof LivingEntity living) || !living.isValid()) {
            return Optional.empty();
        }

        if (!fits.test(living, variant)) {
            // Aquí la variante se pide por su nombre: se adapta la criatura que salió al azar.
            if (living instanceof Ageable ageable) {
                ageable.setAdult();
            }
            living.leaveVehicle();
            living.eject();
        }
        if (!applier.apply(living, variant)) {
            return Optional.of(living);
        }
        applied++;
        runtime.track(living);
        return Optional.of(living);
    }

    /** O sale entera y con su modelo, o no queda nada: su base a medias sería una vaca donde tenía que haber un ciervo. */
    private Optional<LivingEntity> spawnOriginal(VariantDefinition variant, EntityType type, Location at) {

        if (!ModelsIntegration.canShow(variant.model().modelEngineId())) {
            return Optional.empty();
        }

        Entity spawned = at.getWorld().spawnEntity(at, type, SpawnReason.CUSTOM, entity -> {
            if (entity instanceof LivingEntity living) {
                Originals.born(living, applier.variantKey(), variant.id());
            }
        });
        if (!(spawned instanceof LivingEntity living) || !living.isValid()) {
            return Optional.empty();
        }
        if (!applier.apply(living, variant)) {
            living.remove();
            return Optional.empty();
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

    private Optional<Location> findSpot(ExtraSpawnRule rule, VariantDefinition variant, Location near, int radius) {

        World world = near.getWorld();
        ThreadLocalRandom random = ThreadLocalRandom.current();

        for (int attempt = 0; attempt < caps.settings().extraSpawnTries(); attempt++) {

            int x = near.getBlockX() + random.nextInt(-radius, radius + 1);
            int z = near.getBlockZ() + random.nextInt(-radius, radius + 1);

            if (!world.isChunkLoaded(x >> 4, z >> 4)) {
                continue;
            }

            Optional<Location> spot = rule.place() == null ? beside(world, x, near.getBlockY(), z)
                    : rule.place().find(world, x, z, near.getBlockY()).filter(at -> suits(rule, variant, at));
            if (spot.isPresent() && farFromPlayers(spot.get(), rule.minPlayerDistance())) {
                return spot;
            }
        }

        return Optional.empty();
    }

    /** Sin {@code place}: el primer suelo libre a la altura del spawn del que cuelga. */
    private static Optional<Location> beside(World world, int x, int nearY, int z) {
        for (int y = nearY - 6; y <= nearY + 6; y++) {
            if (SpawnPlace.stands(world, x, y, z)) {
                return Optional.of(new Location(world, x + 0.5, y, z + 0.5));
            }
        }
        return Optional.empty();
    }

    /** El bioma de la regla y las condiciones de la variante, donde va a nacer. */
    private boolean suits(ExtraSpawnRule rule, VariantDefinition variant, Location at) {
        World world = at.getWorld();
        return rule.matches(world.getName(), world.getEnvironment().name(),
                SpawnContextFactory.biomeKey(at.getBlock().getBiome()))
                && ConditionMatcher.matches(variant.conditions(),
                        contexts.of(variant.entityType(), SpawnReason.CUSTOM.name(), at));
    }

    private static boolean farFromPlayers(Location at, int distance) {
        return distance <= 0 || at.getWorld().getPlayers().stream().noneMatch(
                player -> player.getLocation().distanceSquared(at) < (double) distance * distance);
    }

}
