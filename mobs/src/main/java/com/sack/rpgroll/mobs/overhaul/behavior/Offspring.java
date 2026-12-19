package com.sack.rpgroll.mobs.overhaul.behavior;

import com.sack.rpgroll.mobs.overhaul.variant.VariantApplier;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;

import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityBreedEvent;

import java.util.function.BiPredicate;
import java.util.function.BooleanSupplier;

/**
 * La cría hereda la variante de uno de sus padres, al azar ({@code inherit: false} lo apaga). No mira los topes:
 * frenan apariciones, no la granja de un jugador. Tortugas y ranas no pasan por aquí: nacen de un huevo.
 */
public final class Offspring implements Listener {

    private final VariantRuntime runtime;
    private final VariantApplier applier;
    private final BiPredicate<LivingEntity, VariantDefinition> fits;
    private final BooleanSupplier fromMother;

    /** @param fits qué criaturas admite cada variante ({@code forbid: [BABY]}) */
    public Offspring(VariantRuntime runtime, VariantApplier applier, BiPredicate<LivingEntity, VariantDefinition> fits,
            BooleanSupplier fromMother) {
        this.runtime = runtime;
        this.applier = applier;
        this.fits = fits;
        this.fromMother = fromMother;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreed(EntityBreedEvent event) {

        LivingEntity child = event.getEntity();
        runtime.variantOf(fromMother.getAsBoolean() ? event.getMother() : event.getFather())
                .filter(variant -> variant.rules().inherit() && variant.entityType().equals(child.getType().name())
                        && fits.test(child, variant))
                .ifPresent(variant -> applier.apply(child, variant));
    }
}
