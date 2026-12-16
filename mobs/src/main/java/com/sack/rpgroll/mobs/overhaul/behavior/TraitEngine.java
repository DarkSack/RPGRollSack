package com.sack.rpgroll.mobs.overhaul.behavior;

import com.sack.rpgroll.mobs.engine.ScriptedDamage;
import com.sack.rpgroll.mobs.overhaul.spawn.MobContextTags;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.ExplosionPrimeEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Lógica de los rasgos en juego y de dos ajustes de explosión que van en
 * {@code stats}: {@code explosion_radius} (multiplicador ≤ 1: ninguna
 * variante explota más que la vanilla) y {@code block_damage: 0} (no rompe
 * bloques).
 */
public final class TraitEngine implements TraitReactions, Listener {

    private static final Set<DamageCause> FIRE = EnumSet.of(DamageCause.FIRE, DamageCause.FIRE_TICK, DamageCause.LAVA,
            DamageCause.HOT_FLOOR);

    private static final NamespacedKey SILENCED = new NamespacedKey("rpgroll-mobs", "variant-silenced");

    private final VariantRuntime runtime;
    private final MobContextTags contextTags;
    private final Map<String, EnumSet<Trait>> cache = new ConcurrentHashMap<>();

    public TraitEngine(VariantRuntime runtime, MobContextTags contextTags) {
        this.runtime = runtime;
        this.contextTags = contextTags;
    }

    /** Tras un reload: los rasgos se vuelven a leer de las variantes nuevas. */
    public void clearCache() {
        cache.clear();
    }

    public EnumSet<Trait> traitsOf(VariantDefinition variant) {
        return cache.computeIfAbsent(variant.id(), id -> Traits.parse(variant.traits()));
    }

    public boolean periodic(VariantDefinition variant) {
        return Traits.periodic(traitsOf(variant));
    }

    /** Al aplicar la variante: efectos permanentes y silencio. */
    @SuppressWarnings("deprecation")
    public void onApply(LivingEntity entity, VariantDefinition variant) {

        EnumSet<Trait> traits = traitsOf(variant);
        for (String effect : Traits.permanentEffects(traits)) {
            PotionEffectType type = Registry.EFFECT.get(NamespacedKey.minecraft(effect.toLowerCase(Locale.ROOT)));
            if (type != null) {
                entity.addPotionEffect(new PotionEffect(type, PotionEffect.INFINITE_DURATION, 0, true, false));
            }
        }
        if (traits.contains(Trait.SILENT_FUSE) && !entity.isSilent()) {
            entity.setSilent(true);
            entity.getPersistentDataContainer().set(SILENCED, PersistentDataType.BOOLEAN, true);
        }
    }

    /** Al volver a vanilla: fuera los efectos permanentes de los rasgos y el silencio que pusimos nosotros. */
    public void onStrip(LivingEntity entity) {

        clearPermanentEffects(entity);
        if (entity.getPersistentDataContainer().has(SILENCED)) {
            entity.setSilent(false);
            entity.getPersistentDataContainer().remove(SILENCED);
        }
    }

    /** Solo los que pone {@link #onApply}: infinitos, de ambiente y sin partículas. */
    private static void clearPermanentEffects(LivingEntity entity) {
        for (PotionEffect active : List.copyOf(entity.getActivePotionEffects())) {
            if (active.isInfinite() && active.isAmbient() && !active.hasParticles()) {
                entity.removePotionEffect(active.getType());
            }
        }
    }

    // ============ Eventos ============

    @Override
    public void onDamaged(LivingEntity victim, VariantDefinition variant, EntityDamageEvent event) {

        EnumSet<Trait> traits = traitsOf(variant);

        if (traits.contains(Trait.FIRE_IMMUNE) && FIRE.contains(event.getCause())) {
            event.setCancelled(true);
            victim.setFireTicks(0);
            return;
        }
        if (traits.contains(Trait.FREEZE_IMMUNE) && event.getCause() == DamageCause.FREEZE) {
            event.setCancelled(true);
            victim.setFreezeTicks(0);
            return;
        }

        if (!(event instanceof EntityDamageByEntityEvent byEntity)
                || !(byEntity.getDamager() instanceof Projectile projectile)) {
            return;
        }

        if (traits.contains(Trait.PROJECTILE_REFLECT) && projectile.getShooter() instanceof LivingEntity shooter
                && !shooter.equals(victim)) {
            double reflected = event.getDamage() * 0.2;
            event.setDamage(event.getDamage() - reflected);
            ScriptedDamage.run(() -> shooter.damage(reflected, victim));
        }

        if (traits.contains(Trait.ARROW_BLINK)) {
            blink(victim);
        }
    }

    /** {@code block_damage: 0}: sin bloques rotos. En LOW, antes de protecciones y registros, nunca en MONITOR. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onExplodeBlocks(EntityExplodeEvent event) {

        if (!(event.getEntity() instanceof LivingEntity entity)) {
            return;
        }

        runtime.variantOf(entity).ifPresent(variant -> {
            if (variant.breaksNoBlocks()) {
                event.blockList().clear();
            }
        });
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPrime(ExplosionPrimeEvent event) {

        if (!(event.getEntity() instanceof LivingEntity entity)) {
            return;
        }

        runtime.variantOf(entity).ifPresent(variant -> {
            Double radius = variant.stats().get("explosion_radius");
            if (radius != null && radius > 0) {
                event.setRadius(event.getRadius() * (float) Math.min(1.0, radius));
            }
        });
    }

    /**
     * La nube que la vanilla deja al explotar un creeper reparte los efectos
     * que lleva puestos: los de un rasgo son infinitos y el jugador se los
     * quedaría para siempre.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPrimed(ExplosionPrimeEvent event) {
        if (event.getEntity() instanceof LivingEntity entity && runtime.variantOf(entity).isPresent()) {
            clearPermanentEffects(entity);
        }
    }

    @Override
    public void onTick(LivingEntity entity, VariantDefinition variant) {

        EnumSet<Trait> traits = traitsOf(variant);
        LivingEntity target = entity instanceof Mob mob ? mob.getTarget() : null;

        if (traits.contains(Trait.BURROW) && target == null && onSand(entity)) {
            // Enterrado: invisible; al fijar objetivo deja de renovarse y sale en ≤ 2 s.
            entity.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 40, 0, true, false));
            entity.getWorld().spawnParticle(Particle.FALLING_DUST, entity.getLocation(), 3, 0.3, 0.05, 0.3,
                    Material.SAND.createBlockData());
        }

        if (traits.contains(Trait.LEAP_OBSTACLE) && target != null && entity.isOnGround()) {
            leapIfBlocked(entity, target);
        }

        if (traits.contains(Trait.SILENT_FUSE) && entity instanceof Creeper creeper) {
            int left = creeper.getMaxFuseTicks() - creeper.getFuseTicks();
            if (creeper.getFuseTicks() > 0 && left <= 20) {
                entity.getWorld().playSound(entity.getLocation(), Sound.ENTITY_CREEPER_PRIMED, 1.0f, 0.6f);
            }
        }

        if (traits.contains(Trait.REGEN_IN_TAG) && Traits.regenDue(entity.getTicksLived())
                && contextTags.tags(entity.getWorld(), entity.getLocation()).contains("corrupted")) {
            AttributeInstance max = entity.getAttribute(Attribute.MAX_HEALTH);
            if (max != null && entity.getHealth() < max.getValue()) {
                entity.setHealth(Math.min(max.getValue(), entity.getHealth() + 1.0));
            }
        }

        if (traits.contains(Trait.SPORE_TRAIL) && entity.getVelocity().lengthSquared() > 0.001) {
            entity.getWorld().spawnParticle(Particle.SPORE_BLOSSOM_AIR, entity.getLocation().add(0, 0.2, 0), 4,
                    0.3, 0.1, 0.3, 0);
        }
    }

    // ============ Ayudantes ============

    private static boolean onSand(LivingEntity entity) {
        Material below = entity.getLocation().getBlock().getRelative(0, -1, 0).getType();
        return Tag.SAND.isTagged(below) || below == Material.SANDSTONE || below == Material.RED_SANDSTONE;
    }

    private static void leapIfBlocked(LivingEntity entity, LivingEntity target) {

        Vector toward = target.getLocation().toVector().subtract(entity.getLocation().toVector()).setY(0);
        if (toward.lengthSquared() < 4) {
            return;
        }
        toward.normalize();

        Block front = entity.getLocation().add(toward.clone().multiply(0.9)).getBlock();
        boolean blocked = front.getType().isSolid();
        boolean roomAbove = !front.getRelative(0, 1, 0).getType().isSolid()
                || !front.getRelative(0, 2, 0).getType().isSolid();

        if (blocked && roomAbove) {
            entity.setVelocity(toward.multiply(0.3).setY(0.62));
        }
    }

    private static void blink(LivingEntity entity) {

        ThreadLocalRandom random = ThreadLocalRandom.current();
        Location from = entity.getLocation();

        for (int attempt = 0; attempt < 8; attempt++) {
            double angle = random.nextDouble(Math.PI * 2);
            int distance = random.nextInt(4, 9);
            int x = from.getBlockX() + (int) Math.round(Math.cos(angle) * distance);
            int z = from.getBlockZ() + (int) Math.round(Math.sin(angle) * distance);
            for (int y = from.getBlockY() + 2; y >= from.getBlockY() - 3; y--) {
                Block feet = from.getWorld().getBlockAt(x, y, z);
                if (feet.getRelative(0, -1, 0).getType().isSolid() && feet.isPassable() && !feet.isLiquid()
                        && feet.getRelative(0, 1, 0).isPassable()) {
                    from.getWorld().spawnParticle(Particle.PORTAL, from, 20, 0.3, 0.6, 0.3, 0.1);
                    entity.teleport(new Location(from.getWorld(), x + 0.5, y, z + 0.5, from.getYaw(),
                            from.getPitch()));
                    return;
                }
            }
        }
    }

}
