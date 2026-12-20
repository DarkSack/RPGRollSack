package com.sack.rpgroll.mobs.overhaul.behavior;

import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;
import com.sack.rpgroll.mobs.overhaul.variant.VariantSounds;

import org.bukkit.SoundCategory;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;

import java.util.concurrent.ThreadLocalRandom;

/** Los sonidos propios de una variante ({@code sounds:}). El de ambiente lo pide {@link VariantTicker}. */
public final class OwnSounds implements Listener {

    private final VariantRuntime runtime;

    public OwnSounds(VariantRuntime runtime) {
        this.runtime = runtime;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHurt(EntityDamageEvent event) {
        if (event.getEntity() instanceof LivingEntity entity && event.getFinalDamage() > 0
                && event.getFinalDamage() < entity.getHealth()) {
            play(entity, true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        play(event.getEntity(), false);
    }

    private void play(LivingEntity entity, boolean hurt) {
        runtime.variantOf(entity).map(variant -> variant.rules().sounds())
                .ifPresent(sounds -> play(entity, sounds, hurt ? sounds.hurt() : sounds.death()));
    }

    static void ambient(LivingEntity entity, VariantDefinition variant) {
        play(entity, variant.rules().sounds(), variant.rules().sounds().ambient());
    }

    private static void play(LivingEntity entity, VariantSounds sounds, String sound) {
        if (sound != null) {
            // Como en vanilla: nunca dos veces igual.
            float pitch = sounds.pitch() * (0.9f + ThreadLocalRandom.current().nextFloat() * 0.2f);
            entity.getWorld().playSound(entity.getLocation(), sound,
                    entity instanceof Enemy ? SoundCategory.HOSTILE : SoundCategory.NEUTRAL, sounds.volume(), pitch);
        }
    }
}
