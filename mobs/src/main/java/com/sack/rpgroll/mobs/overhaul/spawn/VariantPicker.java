package com.sack.rpgroll.mobs.overhaul.spawn;

import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;

import java.util.List;
import java.util.Optional;
import java.util.function.DoubleSupplier;
import java.util.function.ToDoubleFunction;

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
        return pick(matching, variant -> rng.getAsDouble(), rng);
    }

    /**
     * @param chance la tirada (0-1) de cada variante
     * @param tie    la que desempata por peso
     */
    public static Optional<VariantDefinition> pick(List<VariantDefinition> matching,
            ToDoubleFunction<VariantDefinition> chance, DoubleSupplier tie) {

        List<VariantDefinition> passed = matching.stream()
                .filter(variant -> chance.applyAsDouble(variant) < variant.spawn().replacementChance())
                .toList();

        if (passed.isEmpty()) {
            return Optional.empty();
        }

        double roll = tie.getAsDouble() * passed.stream().mapToDouble(v -> v.spawn().weight()).sum();

        for (VariantDefinition variant : passed) {
            roll -= variant.spawn().weight();
            if (roll < 0) {
                return Optional.of(variant);
            }
        }
        return Optional.of(passed.get(passed.size() - 1));
    }

}
