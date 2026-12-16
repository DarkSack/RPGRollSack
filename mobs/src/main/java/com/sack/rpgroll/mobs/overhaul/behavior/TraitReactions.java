package com.sack.rpgroll.mobs.overhaul.behavior;

import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;

import org.bukkit.entity.LivingEntity;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;

/** Reacciones de los rasgos a eventos (las implementa {@code Traits} en la Task 11). */
public interface TraitReactions {

    TraitReactions NONE = new TraitReactions() {
    };

    default void onDamaged(LivingEntity victim, VariantDefinition variant, EntityDamageEvent event) {
    }

    default void onExplode(LivingEntity entity, VariantDefinition variant, EntityExplodeEvent event) {
    }

    /** Pasada periódica del ticker (cada 10 ticks) para variantes con rasgos periódicos. */
    default void onTick(LivingEntity entity, VariantDefinition variant) {
    }

}
