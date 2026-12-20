package com.sack.rpgroll.mobs.overhaul.variant;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;

/**
 * Quién puede recibir variante. Nunca: mascotas domadas, criaturas con
 * nombre puesto por un jugador, mobs de {@code mobs/} ni las que ya tienen
 * una. Solo tipos {@link EntitySupport#VARIANTS}.
 */
public final class VariantEligibility {

    /** La que pone RPGRoll-Ranching a los suyos; se lee del PDC, sin depender de él. */
    private static final NamespacedKey RANCHED = new NamespacedKey("rpgrollranching", "tracked");

    private VariantEligibility() {
    }

    /** Si es un animal de RPGRoll-Ranching. */
    public static boolean ranched(Entity entity) {
        return entity.getPersistentDataContainer().has(RANCHED);
    }

    public static boolean eligible(boolean tamed, boolean playerNamed, boolean hasDefinitionId, boolean hasVariant,
            EntitySupport support) {
        return support == EntitySupport.VARIANTS && !tamed && !playerNamed && !hasDefinitionId && !hasVariant;
    }

    /** «Nombrada por jugador» = tiene nombre y no es de RPGRoll (ni mob de {@code mobs/} ni variante). */
    public static boolean playerNamed(boolean hasCustomName, boolean hasDefinitionId, boolean hasVariant) {
        return hasCustomName && !hasDefinitionId && !hasVariant;
    }

}
