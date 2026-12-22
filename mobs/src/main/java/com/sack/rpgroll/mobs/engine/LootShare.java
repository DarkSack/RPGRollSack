package com.sack.rpgroll.mobs.engine;

import com.sack.rpgroll.mobs.core.LootScope;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntUnaryOperator;

/** Quién recibe una entrada del botín. */
final class LootShare {

    private LootShare() {
    }

    /** @param random un número de 0 al dado, sin incluirlo */
    static Set<UUID> receivers(LootScope scope, ActiveMobState state, UUID killer, IntUnaryOperator random) {

        Set<UUID> winners = state.winners();
        if (winners != null) {
            return scope == LootScope.PER_PLAYER || winners.isEmpty() ? winners
                    : Set.of(List.copyOf(winners).get(random.applyAsInt(winners.size())));
        }
        if (scope == LootScope.PER_PLAYER && !state.damageContribution().isEmpty()) {
            return Set.copyOf(state.damageContribution().keySet());
        }
        return killer == null ? Set.of() : Set.of(killer);
    }

}
