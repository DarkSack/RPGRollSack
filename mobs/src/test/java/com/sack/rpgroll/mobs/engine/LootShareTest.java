package com.sack.rpgroll.mobs.engine;

import com.sack.rpgroll.mobs.core.LootScope;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LootShareTest {

    private static final UUID ANA = UUID.randomUUID();
    private static final UUID BETO = UUID.randomUUID();
    private static final UUID KILLER = UUID.randomUUID();
    private final ActiveMobState state = new ActiveMobState(UUID.randomUUID(), "boss", List.of());

    private Set<UUID> receivers(LootScope scope) {
        return LootShare.receivers(scope, state, KILLER, size -> size - 1);
    }

    @Test
    void everyWinnerGetsTheirs() {
        state.addDamageContribution(KILLER, 5);
        state.winners(Set.of(ANA, BETO));
        assertEquals(Set.of(ANA, BETO), receivers(LootScope.PER_PLAYER));
    }

    @Test
    void sharedGoesToOneWinner() {
        state.winners(Set.of(ANA, BETO));
        Set<UUID> one = receivers(LootScope.SHARED);
        assertEquals(1, one.size());
        assertEquals(true, Set.of(ANA, BETO).containsAll(one));
    }

    @Test
    void withoutWinnersNobodyGetsAnything() {
        state.winners(Set.of());
        assertEquals(Set.of(), receivers(LootScope.SHARED));
        assertEquals(Set.of(), receivers(LootScope.PER_PLAYER));
    }

    @Test
    void outsideAnArenaItIsAsBefore() {
        assertEquals(Set.of(KILLER), receivers(LootScope.PER_PLAYER));
        state.addDamageContribution(ANA, 5);
        assertEquals(Set.of(ANA), receivers(LootScope.PER_PLAYER));
        assertEquals(Set.of(KILLER), receivers(LootScope.SHARED));
    }

}
