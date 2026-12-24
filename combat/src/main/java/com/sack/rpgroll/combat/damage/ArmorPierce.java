package com.sack.rpgroll.combat.damage;

import org.bukkit.entity.LivingEntity;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageModifier;

import java.util.List;

/**
 * Deja pasar una parte de lo que para la armadura del juego. Tiene que ir después de todos los que cambian el daño: un
 * {@code setDamage} posterior recalcula la armadura entera.
 */
@SuppressWarnings("deprecation") // DamageModifier: no hay otra forma de tocar solo la armadura
public final class ArmorPierce {

    private static final List<DamageModifier> BEFORE_ARMOR = List.of(DamageModifier.BASE,
            DamageModifier.INVULNERABILITY_REDUCTION, DamageModifier.FREEZING, DamageModifier.HARD_HAT,
            DamageModifier.BLOCKING);
    /** Lo que quita una parte de lo que la armadura deja pasar. */
    private static final List<DamageModifier> AFTER_ARMOR = List.of(DamageModifier.RESISTANCE, DamageModifier.MAGIC);

    private ArmorPierce() {
    }

    /** @param penetration parte de la armadura que se ignora, de 0 a 1 */
    public static void apply(EntityDamageEvent event, double penetration) {

        if (penetration <= 0 || !event.isApplicable(DamageModifier.ARMOR)) {
            return;
        }
        double before = BEFORE_ARMOR.stream().filter(event::isApplicable).mapToDouble(event::getDamage).sum();
        double armor = -event.getDamage(DamageModifier.ARMOR);
        double more = DamagePipeline.pierce(before, armor, penetration);
        if (more <= 1) {
            return;
        }
        double stopped = armor * (1 - penetration);
        double left = before - stopped;
        event.setDamage(DamageModifier.ARMOR, -stopped);
        for (DamageModifier modifier : AFTER_ARMOR) {
            if (event.isApplicable(modifier)) {
                double part = event.getDamage(modifier) * more;
                event.setDamage(modifier, part);
                left += part;
            }
        }
        if (event.isApplicable(DamageModifier.ABSORPTION) && event.getEntity() instanceof LivingEntity victim) {
            event.setDamage(DamageModifier.ABSORPTION, -Math.min(victim.getAbsorptionAmount(), Math.max(0, left)));
        }
    }
}
