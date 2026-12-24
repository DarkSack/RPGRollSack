package com.sack.rpgroll.enchantments.effect;

import com.destroystokyo.paper.event.player.PlayerLaunchProjectileEvent;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Explosive;
import org.bukkit.entity.LargeFireball;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.SmallFireball;
import org.bukkit.entity.Snowball;
import org.bukkit.entity.SpectralArrow;
import org.bukkit.entity.WindCharge;
import org.bukkit.entity.WitherSkull;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.Comparator;
import java.util.Locale;

/** Efectos de arcos, ballestas y tridentes. */
class ProjectileEffects {

    private static final int HOMING_TICKS = 60;

    private final Plugin plugin;
    private final CombatEffects combat;

    ProjectileEffects(Plugin plugin, CombatEffects combat) {
        this.plugin = plugin;
        this.combat = combat;
    }

    private static Projectile fired(EffectContext context) {

        Entity entity = context.event() instanceof EntityShootBowEvent bow ? bow.getProjectile()
                : context.event() instanceof PlayerLaunchProjectileEvent launch ? launch.getProjectile() : null;

        return entity instanceof Projectile projectile ? projectile : null;
    }

    void modify(EffectContext context, double speed, double damage, int pierce, boolean gravity, boolean fire,
            boolean glowing) {

        Projectile projectile = fired(context);

        if (projectile == null) {
            return;
        }

        if (speed != 1) {
            projectile.setVelocity(projectile.getVelocity().multiply(Math.max(0.1, Math.min(4, speed))));
        }

        if (!gravity) {
            projectile.setGravity(false);
            // Sin peso no cae nunca: se retira sola para no volar hasta el borde del mundo.
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (projectile.isValid() && !(projectile instanceof AbstractArrow arrow && arrow.isInBlock())) {
                    projectile.setGravity(true);
                }
            }, 60L);
        }

        if (fire) {
            projectile.setFireTicks(200);
        }

        if (glowing) {
            projectile.setGlowing(true);
        }

        if (projectile instanceof AbstractArrow arrow) {
            arrow.setDamage(arrow.getDamage() * Math.max(0, damage));
            if (pierce > 0) {
                arrow.setPierceLevel(Math.min(127, arrow.getPierceLevel() + pierce));
            }
        }
    }

    void volley(EffectContext context, int count, double spread, double damage) {

        if (!(fired(context) instanceof AbstractArrow original) || !(context.event() instanceof EntityShootBowEvent)) {
            return;
        }

        for (int i = 0; i < Math.min(12, count); i++) {

            // Alternando a un lado y a otro: -10°, 10°, -20°, 20°...
            double angle = Math.toRadians(spread * (i / 2 + 1) * (i % 2 == 0 ? -1 : 1));
            Vector velocity = original.getVelocity().rotateAroundY(angle);

            context.player().launchProjectile(Arrow.class, velocity, arrow -> {
                arrow.setDamage(original.getDamage() * damage);
                arrow.setCritical(original.isCritical());
                arrow.setPierceLevel(original.getPierceLevel());
                arrow.setFireTicks(original.getFireTicks());
                arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
                // Con el arma puesta, sus encantamientos también cuentan en las flechas de más.
                if (original.getWeapon() != null) {
                    arrow.setWeapon(original.getWeapon());
                }
                original.getPersistentDataContainer().copyTo(arrow.getPersistentDataContainer(), true);
            });
        }
    }

    void homing(EffectContext context, double strength, double radius) {

        Projectile projectile = fired(context);

        if (projectile == null) {
            return;
        }

        double turn = Math.max(0, Math.min(1, strength));
        double reach = Math.min(24, radius);
        Player player = context.player();

        new BukkitRunnable() {
            int ticks = 0;
            LivingEntity prey;

            @Override
            public void run() {

                if (++ticks > HOMING_TICKS || !projectile.isValid()
                        || projectile instanceof AbstractArrow arrow && arrow.isInBlock()) {
                    cancel();
                    return;
                }

                Location at = projectile.getLocation();

                if (prey == null || !prey.isValid()) {
                    // Buscar cada tick costaría de más con muchas flechas en el aire. El primero sí: una flecha a
                    // plena carga vuela 3 bloques por tick y, si espera, pasa de largo.
                    if (ticks % 3 != 1) {
                        return;
                    }
                    Vector ahead = projectile.getVelocity();
                    prey = at.getNearbyLivingEntities(reach).stream()
                            .filter(e -> e instanceof Enemy && combat.isFairTarget(player, e)
                                    && e.getLocation().toVector().subtract(at.toVector()).dot(ahead) > 0
                                    && e.hasLineOfSight(projectile))
                            .min(Comparator.comparingDouble(e -> e.getLocation().distanceSquared(at)))
                            .orElse(null);
                }

                if (prey == null || !prey.getWorld().equals(projectile.getWorld())) {
                    return;
                }

                Vector velocity = projectile.getVelocity();
                double speed = velocity.length();
                Vector to = prey.getLocation().add(0, prey.getHeight() / 2, 0).toVector().subtract(at.toVector());

                if (speed > 0.05 && to.lengthSquared() > 0.01) {
                    // Cuanto menos tarde en llegar, más gira: así corrige también a plena velocidad.
                    double now = Math.min(1, turn * (1 + 4 * speed / to.length()));
                    Vector heading = velocity.normalize().multiply(1 - now).add(to.normalize().multiply(now));
                    if (heading.lengthSquared() > 1.0E-4) {
                        projectile.setVelocity(heading.normalize().multiply(speed));
                    }
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    void shoot(EffectContext context, String rawType, int count, double spread, double speed, double damage) {

        Class<? extends Projectile> type = switch (rawType.trim().toUpperCase(Locale.ROOT)) {
            case "ARROW" -> Arrow.class;
            case "SPECTRAL_ARROW" -> SpectralArrow.class;
            case "SNOWBALL" -> Snowball.class;
            case "SMALL_FIREBALL" -> SmallFireball.class;
            case "FIREBALL" -> LargeFireball.class;
            case "WITHER_SKULL" -> WitherSkull.class;
            case "WIND_CHARGE" -> WindCharge.class;
            default -> null;
        };

        if (type == null) {
            plugin.getLogger().warning("✘ Proyectil inválido en efecto SHOOT: " + rawType);
            return;
        }

        int total = Math.max(1, Math.min(12, count));
        Player player = context.player();

        for (int i = 0; i < total; i++) {

            double angle = Math.toRadians(spread * (i - (total - 1) / 2.0));
            Vector velocity = player.getEyeLocation().getDirection().rotateAroundY(angle).multiply(speed);
            Projectile projectile = player.launchProjectile(type, velocity);

            if (projectile instanceof AbstractArrow arrow) {
                arrow.setDamage(damage);
                arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
            }
            if (projectile instanceof Explosive explosive) {
                explosive.setYield(projectile instanceof WindCharge ? explosive.getYield() : 0);
                explosive.setIsIncendiary(false);
            }
        }
    }

}
