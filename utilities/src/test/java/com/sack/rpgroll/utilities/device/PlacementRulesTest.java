package com.sack.rpgroll.utilities.device;

import com.sack.rpgroll.utilities.device.PlacementRules.PlaceContext;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PlacementRulesTest {
    private final PlacementRules rules = new PlacementRules(2, 3, Set.of("nether"));

    private static PlaceContext ctx(String world, boolean place, boolean type, boolean tier, boolean bypass, int owner,
            int chunk) {
        return new PlaceContext(world, place, type, tier, bypass, owner, chunk);
    }

    @Test void disabledWorldDeniesEvenWithBypass() {
        assertEquals(Optional.of("place.denied.world"), rules.deny(ctx("nether", true, true, true, true, 0, 0)));
    }

    @Test void missingPermissionDenies() {
        assertEquals(Optional.of("place.denied.permission"), rules.deny(ctx("w", false, true, true, false, 0, 0)));
        assertEquals(Optional.of("place.denied.permission"), rules.deny(ctx("w", true, false, true, false, 0, 0)));
        assertEquals(Optional.of("place.denied.tier"), rules.deny(ctx("w", true, true, false, false, 0, 0)));
    }

    @Test void playerLimitDeniesAtLimitNotBelow() {
        assertEquals(Optional.empty(), rules.deny(ctx("w", true, true, true, false, 1, 0)));
        assertEquals(Optional.of("place.denied.limit-player"), rules.deny(ctx("w", true, true, true, false, 2, 0)));
        assertEquals(Optional.of("place.denied.limit-chunk"), rules.deny(ctx("w", true, true, true, false, 0, 3)));
    }

    @Test void minusOneIsUnlimited() {
        var open = new PlacementRules(-1, -1, Set.of());
        assertEquals(Optional.empty(), open.deny(ctx("w", true, true, true, false, 9999, 9999)));
    }

    @Test void bypassSkipsLimits() {
        assertEquals(Optional.empty(), rules.deny(ctx("w", true, true, true, true, 99, 99)));
    }
}
