package com.sack.rpgroll.mobs.overhaul.spawn;

import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;

import java.util.List;
import java.util.Optional;
import java.util.function.DoubleSupplier;

/**
 * Elige variante entre las que encajan: cada una tira su
 * {@code replacement_chance} y el peso solo desempata entre las que pasan, para
 * que una variante rara sin bioma no quite apariciones a las demás. Si ninguna
 * pasa, la criatura queda vanilla.
 */
public final class VariantPicker {

    private VariantPicker() {
    }

    public static Optional<VariantDefinition> pick(List<VariantDefinition> matching, DoubleSupplier rng) {

        List<VariantDefinition> passed = matching.stream()
                .filter(variant -> rng.getAsDouble() < variant.spawn().replacementChance())
                .toList();

        if (passed.isEmpty()) {
            return Optional.empty();
        }

        double roll = rng.getAsDouble() * passed.stream().mapToDouble(v -> v.spawn().weight()).sum();

        for (VariantDefinition variant : passed) {
            roll -= variant.spawn().weight();
            if (roll < 0) {
                return Optional.of(variant);
            }
        }
        return Optional.of(passed.get(passed.size() - 1));
    }

}
