package com.sack.rpgroll.mobs.overhaul.behavior;

import org.bukkit.entity.Enemy;
import org.bukkit.SoundCategory;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import com.sack.rpgroll.mobs.engine.ScriptedDamage;
import com.sack.rpgroll.mobs.overhaul.spawn.MobContextTags;
import com.sack.rpgroll.mobs.overhaul.variant.VariantApplier;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.Tag;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ThreadLocalRandom;

/** Lo que hace en juego un {@link TraitDefinition}: cada parte presente, con los números de su archivo. */
public final class YamlTrait implements TraitReactions {

    static final NamespacedKey SILENCED = new NamespacedKey("rpgroll-mobs", "variant-silenced");

    /** Hasta dónde corre de cada vez. */
    private static final double FLEE_BLOCKS = 10;

    private final TraitDefinition trait;
    private final MobContextTags contextTags;
    /** Cuándo la hirieron por última vez, en su edad en ticks; solo si su cura espera. */
    private final Map<LivingEntity, Integer> lastHit = new WeakHashMap<>();

    YamlTrait(TraitDefinition trait, MobContextTags contextTags) {
        this.trait = trait;
        this.contextTags = contextTags;
    }

    @Override
    public boolean periodic() {
        return trait.periodic();
    }

    /** Efectos permanentes (infinitos, de ambiente y sin partículas: así los reconoce TraitEngine) y silencio. */
    @Override
    public void onApply(LivingEntity entity, VariantDefinition variant) {

        for (String effect : trait.effects()) {
            PotionEffectType type = effect(effect);
            if (type != null) {
                entity.addPotionEffect(new PotionEffect(type, PotionEffect.INFINITE_DURATION, 0, true, false));
            }
        }
        if (trait.silent()) {
            silence(entity);
        }
    }

    /** Con la marca, para devolverle la voz solo si se la quitamos nosotros. */
    static void silence(LivingEntity entity) {
        if (!entity.isSilent()) {
            entity.setSilent(true);
            entity.getPersistentDataContainer().set(SILENCED, PersistentDataType.BOOLEAN, true);
        }
    }

    @Override
    public void onDamaged(LivingEntity victim, VariantDefinition variant, EntityDamageEvent event) {

        if (trait.immuneTo().contains(event.getCause())) {
            event.setCancelled(true);
            if (event.getCause() == DamageCause.FREEZE) {
                victim.setFreezeTicks(0);
            } else if (trait.immuneTo().contains(DamageCause.FIRE_TICK)) {
                victim.setFireTicks(0);
            }
            return;
        }

        if (trait.regen() != null && trait.regen().afterDamageSeconds() > 0) {
            lastHit.put(victim, victim.getTicksLived());
        }

        if (!(event instanceof EntityDamageByEntityEvent byEntity)
                || !(byEntity.getDamager() instanceof Projectile projectile)) {
            return;
        }

        if (trait.reflectProjectiles() > 0 && projectile.getShooter() instanceof LivingEntity shooter
                && !shooter.equals(victim)) {
            double reflected = event.getDamage() * Math.min(1, trait.reflectProjectiles());
            event.setDamage(event.getDamage() - reflected);
            ScriptedDamage.run(() -> shooter.damage(reflected, victim));
        }

        if (trait.blink() != null) {
            blink(victim, trait.blink());
        }
    }

    @Override
    public void onTick(LivingEntity entity, VariantDefinition variant) {

        if (trait.leap() != null && entity instanceof Mob mob && mob.getTarget() != null && entity.isOnGround()) {
            leapIfBlocked(entity, mob.getTarget(), trait.leap());
        }

        if (trait.fuseSound() != null && entity instanceof Creeper creeper && creeper.getFuseTicks() > 0
                && creeper.getMaxFuseTicks() - creeper.getFuseTicks() <= trait.fuseSound().lastTicks()) {
            entity.getWorld().playSound(entity.getLocation(), trait.fuseSound().sound(), trait.fuseSound().volume(),
                    trait.fuseSound().pitch());
        }

        if (trait.regen() != null && regenDue(entity.getTicksLived()) && rested(entity) && (trait.regen().tag() == null
                || contextTags.tags(entity.getWorld(), entity.getLocation()).contains(trait.regen().tag()))) {
            AttributeInstance max = VariantApplier.instance(entity, "max_health");
            if (max != null && entity.getHealth() < max.getValue()) {
                entity.setHealth(Math.min(max.getValue(), entity.getHealth() + trait.regen().healthPerSecond()));
            }
        }

        if (trait.flee() != null && entity instanceof Mob mob && !mob.isLeashed()) {
            flee(mob, trait.flee());
        }

        if (trait.alarm() != null && entity.getTicksLived() % (trait.alarm().everySeconds() * 20) < 10) {
            double near = trait.alarm().distance();
            if (entity.getNearbyEntities(near, near, near).stream().anyMatch(Enemy.class::isInstance)) {
                entity.getWorld().playSound(entity.getLocation(), trait.alarm().sound(), SoundCategory.NEUTRAL,
                        trait.alarm().volume(), trait.alarm().pitch());
            }
        }

        if (trait.trail() != null && entity.getVelocity().lengthSquared() > 0.001) {
            show(entity, trait.trail().particle(), 0.2, trait.trail().count());
        }
    }

    private boolean rested(LivingEntity entity) {
        Integer hit = lastHit.get(entity);
        return hit == null || entity.getTicksLived() - hit >= trait.regen().afterDamageSeconds() * 20;
    }

    /** Una cura por segundo: el ticker pasa cada 10 ticks y solo una de cada dos pasadas cae en la ventana. */
    static boolean regenDue(int ticksLived) {
        return ticksLived % 20 < 10;
    }

    // ============ Ayudantes ============

    private static void flee(Mob mob, TraitDefinition.Flee flee) {

        Location from = mob.getLocation();
        Vector away = null;
        double nearest = Double.MAX_VALUE;
        for (Player player : mob.getWorld().getPlayers()) {
            if (player.getGameMode() != GameMode.SURVIVAL && player.getGameMode() != GameMode.ADVENTURE) {
                continue;
            }
            Vector apart = from.toVector().subtract(player.getLocation().toVector());
            double scare = player.isSneaking() ? flee.sneakingDistance() : flee.distance();
            if (apart.length() < scare && apart.length() < nearest) {
                nearest = apart.length();
                away = apart;
            }
        }
        if (away == null) {
            return;
        }
        away.setY(0);
        if (away.lengthSquared() < 0.01) {
            away = new Vector(1, 0, 0);
        }
        away.normalize().multiply(FLEE_BLOCKS);

        for (double angle : new double[] {0, Math.PI / 4, -Math.PI / 4}) {
            Location to = from.clone().add(away.clone().rotateAroundY(angle)).add(0, flee.up(), 0);
            if (mob.getPathfinder().moveTo(to, flee.speed())) {
                return;
            }
        }
    }

    private static void show(LivingEntity entity, Particle particle, double height, int count) {
        if (particle != null && particle.getDataType() == Void.class) {
            entity.getWorld().spawnParticle(particle, entity.getLocation().add(0, height, 0), count, 0.3, 0.1, 0.3, 0);
        }
    }

    /** {@code null} si no existe. */
    @SuppressWarnings("deprecation")
    public static PotionEffectType effect(String name) {
        NamespacedKey key = NamespacedKey.fromString(name.trim().toLowerCase(Locale.ROOT));
        return key == null ? null : Registry.EFFECT.get(key);
    }

    /** Etiqueta de bloques escrita con {@code #}; {@code null} si no existe. */
    public static Tag<Material> tag(String name) {
        NamespacedKey key = NamespacedKey.fromString(name.substring(1).toLowerCase(Locale.ROOT));
        return key == null ? null : Bukkit.getTag(Tag.REGISTRY_BLOCKS, key, Material.class);
    }

    /** Bloque con sus estados, como en {@code /setblock}; {@code null} si no existe. */
    public static BlockData block(String name) {
        try {
            return Bukkit.createBlockData(name.trim().toLowerCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static void leapIfBlocked(LivingEntity entity, LivingEntity target, TraitDefinition.Leap leap) {

        Vector toward = target.getLocation().toVector().subtract(entity.getLocation().toVector()).setY(0);
        if (toward.lengthSquared() < leap.minDistance() * leap.minDistance()) {
            return;
        }
        toward.normalize();

        Block front = entity.getLocation().add(toward.clone().multiply(0.9)).getBlock();
        boolean blocked = front.getType().isSolid();
        boolean roomAbove = !front.getRelative(0, 1, 0).getType().isSolid()
                || !front.getRelative(0, 2, 0).getType().isSolid();

        if (blocked && roomAbove) {
            entity.setVelocity(toward.multiply(leap.push()).setY(leap.height()));
        }
    }

    private static void blink(LivingEntity entity, TraitDefinition.Blink blink) {

        ThreadLocalRandom random = ThreadLocalRandom.current();
        Location from = entity.getLocation();
        int farthest = Math.max(blink.minDistance(), blink.maxDistance());

        for (int attempt = 0; attempt < blink.tries(); attempt++) {
            double angle = random.nextDouble(Math.PI * 2);
            int distance = random.nextInt(blink.minDistance(), farthest + 1);
            int x = from.getBlockX() + (int) Math.round(Math.cos(angle) * distance);
            int z = from.getBlockZ() + (int) Math.round(Math.sin(angle) * distance);
            for (int y = from.getBlockY() + 2; y >= from.getBlockY() - 3; y--) {
                Block feet = from.getWorld().getBlockAt(x, y, z);
                if (feet.getRelative(0, -1, 0).getType().isSolid() && feet.isPassable() && !feet.isLiquid()
                        && feet.getRelative(0, 1, 0).isPassable()) {
                    if (blink.particle() != null && blink.particle().getDataType() == Void.class) {
                        from.getWorld().spawnParticle(blink.particle(), from, blink.particleCount(), 0.3, 0.6, 0.3,
                                0.1);
                    }
                    entity.teleport(new Location(from.getWorld(), x + 0.5, y, z + 0.5, from.getYaw(),
                            from.getPitch()));
                    return;
                }
            }
        }
    }

}
