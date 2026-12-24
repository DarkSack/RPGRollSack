package com.sack.rpgroll.mobs.listener;

import com.sack.rpgroll.mobs.integration.ModelsIntegration;

import org.bukkit.Bukkit;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Trident;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;

import java.util.function.IntSupplier;
import java.util.function.Predicate;

/**
 * FreeMinecraftModels (2.12 a 2.14) aplica el daño de una flecha a una criatura con modelo sin decir de quién es: nadie
 * sabe quién disparó, y un jefe de altar, que solo acepta golpes de los suyos, no recibía ninguno. Aquí ese daño se
 * cambia por el mismo con su flecha y su tirador, así que la armadura cuenta como con cualquier flecha.
 */
public final class ModeledArrowListener implements Listener {

    /** Hace el daño de verdad. */
    interface Striker {
        void strike(LivingEntity victim, double damage, Projectile projectile);
    }

    private record Hit(Entity victim, Projectile projectile, int tick) {
    }

    private final IntSupplier tick;
    private final Predicate<LivingEntity> ours;
    private final Striker striker;
    private Hit pending;

    public ModeledArrowListener() {
        this(Bukkit::getCurrentTick, ModelsIntegration::isOurs, ModeledArrowListener::strike);
    }

    ModeledArrowListener(IntSupplier tick, Predicate<LivingEntity> ours, Striker striker) {
        this.tick = tick;
        this.ours = ours;
        this.striker = striker;
    }

    /** Lo avisa {@link ModelsIntegration#onArrow} justo antes del daño, dentro del mismo tick. */
    public void hit(Entity victim, Projectile projectile) {
        pending = new Hit(victim, projectile, tick.getAsInt());
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {

        Hit hit = pending;
        if (hit == null || event.getCause() != DamageCause.CUSTOM || event instanceof EntityDamageByEntityEvent
                || !event.getEntity().equals(hit.victim()) || hit.tick() != tick.getAsInt()
                || !(event.getEntity() instanceof LivingEntity victim) || !ours.test(victim)) {
            return;
        }
        pending = null;
        event.setCancelled(true);
        striker.strike(victim, event.getDamage(), hit.projectile());
    }

    private static void strike(LivingEntity victim, double damage, Projectile projectile) {

        DamageType type = projectile instanceof Trident ? DamageType.TRIDENT
                : projectile instanceof AbstractArrow ? DamageType.ARROW : DamageType.THROWN;
        DamageSource.Builder source = DamageSource.builder(type).withDirectEntity(projectile);
        if (projectile.getShooter() instanceof Entity shooter) {
            source.withCausingEntity(shooter);
        }
        victim.damage(damage, source.build());
    }

}
