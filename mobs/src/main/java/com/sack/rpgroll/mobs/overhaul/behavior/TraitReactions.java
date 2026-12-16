package com.sack.rpgroll.mobs.overhaul.behavior;

import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;

import org.bukkit.entity.LivingEntity;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;

/**
 * Lo que hace un rasgo. Los de {@code traits/*.yml} los pone el plugin; otro plugin puede
 * registrar uno en código con {@code MobsOverhaul.get().registerTrait(id, rasgo)} y citarlo en
 * {@code traits:} como cualquier otro.
 */
public interface TraitReactions {

    TraitReactions NONE = new TraitReactions() {
    };

    /** Al convertirse la criatura en variante. */
    default void onApply(LivingEntity entity, VariantDefinition variant) {
    }

    default void onDamaged(LivingEntity victim, VariantDefinition variant, EntityDamageEvent event) {
    }

    default void onExplode(LivingEntity entity, VariantDefinition variant, EntityExplodeEvent event) {
    }

    /** Pasada cada 10 ticks con un jugador cerca, si {@link #periodic()}. */
    default void onTick(LivingEntity entity, VariantDefinition variant) {
    }

    default boolean periodic() {
        return true;
    }

    /** Animación del modelo que el rasgo mantiene en bucle ahora mismo, o {@code null}. */
    default String animation(LivingEntity entity, VariantDefinition variant) {
        return null;
    }

}
