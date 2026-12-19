package com.sack.rpgroll.mobs.overhaul.variant;

import java.util.List;
import java.util.Set;

/**
 * Cómo aparece una variante: probabilidad de sustituir (0-1), motivos de
 * aparición admitidos, peso frente a otras variantes del mismo tipo y
 * reglas de aparición extra ({@code spawn-rules/}) que la usan. {@code herd}: se
 * sortea por zona, así una manada sale entera o no sale ({@code roll: herd}).
 */
public record VariantSpawn(double replacementChance, Set<String> reasons, double weight, List<String> extraRules,
        boolean herd) {

    public static final Set<String> DEFAULT_REASONS = Set.of("NATURAL", "CHUNK_GEN", "PATROL", "RAID",
            "REINFORCEMENTS");

    public VariantSpawn {
        replacementChance = Math.max(0, Math.min(1, replacementChance));
        reasons = reasons == null || reasons.isEmpty() ? DEFAULT_REASONS : Set.copyOf(reasons);
        weight = weight <= 0 ? 1.0 : weight;
        extraRules = extraRules == null ? List.of() : List.copyOf(extraRules);
    }

    public VariantSpawn(double replacementChance, Set<String> reasons, double weight, List<String> extraRules) {
        this(replacementChance, reasons, weight, extraRules, false);
    }

}
