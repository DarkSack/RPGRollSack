package com.sack.rpgroll.mobs.overhaul.spawn;

import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Qué variante lleva la criatura que sale de una conversión vanilla
 * (zombi→ahogado, slime que se divide…). Misma variante si el destino es
 * del mismo tipo; si no, una de la misma familia con el mismo prefijo de
 * región ({@code swamp_}); si no hay, vanilla.
 */
public final class TransformRule {

    private TransformRule() {
    }

    public static Optional<String> resultVariant(String fromVariantId, String fromFamily, String toEntityType,
            Map<String, List<VariantDefinition>> byType, boolean inherit) {

        if (!inherit) {
            return Optional.empty();
        }

        List<VariantDefinition> candidates = byType.getOrDefault(toEntityType, List.of());

        for (VariantDefinition candidate : candidates) {
            if (candidate.id().equals(fromVariantId)) {
                return Optional.of(candidate.id());
            }
        }

        int cut = fromVariantId.indexOf('_');
        if (cut <= 0) {
            return Optional.empty();
        }
        String prefix = fromVariantId.substring(0, cut + 1);

        return candidates.stream()
                .filter(candidate -> candidate.family().equals(fromFamily))
                .filter(candidate -> candidate.id().startsWith(prefix))
                .map(VariantDefinition::id)
                .findFirst();
    }

}
