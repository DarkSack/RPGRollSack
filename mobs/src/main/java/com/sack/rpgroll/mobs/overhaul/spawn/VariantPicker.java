package com.sack.rpgroll.mobs.overhaul.spawn;

import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;

import java.util.List;
import java.util.Optional;
import java.util.function.DoubleSupplier;

/**
 * Elige variante entre las que encajan: primera tirada por peso, segunda
 * contra su {@code replacement_chance}. Si la segunda falla, la criatura
 * queda vanilla.
 */
public final class VariantPicker {

    private VariantPicker() {
    }

    public static Optional<VariantDefinition> pick(List<VariantDefinition> matching, DoubleSupplier rng) {

        if (matching.isEmpty()) {
            return Optional.empty();
        }

        double total = matching.stream().mapToDouble(v -> v.spawn().weight()).sum();
        double roll = rng.getAsDouble() * total;

        VariantDefinition chosen = matching.get(matching.size() - 1);
        for (VariantDefinition variant : matching) {
            roll -= variant.spawn().weight();
            if (roll < 0) {
                chosen = variant;
                break;
            }
        }

        return rng.getAsDouble() < chosen.spawn().replacementChance() ? Optional.of(chosen) : Optional.empty();
    }

}
