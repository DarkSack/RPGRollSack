package com.sack.rpgroll.mobs.overhaul.variant;

/**
 * Quién puede recibir variante. Nunca: mascotas domadas, criaturas con
 * nombre puesto por un jugador, mobs de {@code mobs/} ni las que ya tienen
 * una. Solo tipos {@link EntitySupport#VARIANTS}.
 */
public final class VariantEligibility {

    private VariantEligibility() {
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
