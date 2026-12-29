package com.sack.rpgroll.utilities.device;

import com.sack.rpgroll.utilities.api.LimitGroup;
import com.sack.rpgroll.utilities.device.PlacementRules.Limit;
import com.sack.rpgroll.utilities.device.PlacementRules.PlaceContext;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PlacementRulesTest {
    private final PlacementRules rules = new PlacementRules(new Limit(2, 3), new Limit(5, 7), new Limit(9, 11), new Limit(20, 128), Set.of("nether"));

    private static PlaceContext ctx(String world, boolean place, boolean type, boolean tier, boolean bypass, int owner,
            int chunk) {
        return new PlaceContext(world, place, type, tier, bypass, owner, chunk, LimitGroup.MACHINE);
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

    @Test void cablesUseTheirOwnLimits() {
        assertEquals(Optional.empty(), rules.deny(new PlaceContext("w", true, true, true, false, 4, 6, LimitGroup.CABLE)));
        assertEquals(Optional.of("place.denied.limit-player"),
                rules.deny(new PlaceContext("w", true, true, true, false, 5, 0, LimitGroup.CABLE)));
        assertEquals(Optional.of("place.denied.limit-chunk"),
                rules.deny(new PlaceContext("w", true, true, true, false, 0, 7, LimitGroup.CABLE)));
    }

    @Test void bundledConfigPutsTheCableLimitsNextToTheDeviceLimits() {
        var y = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(new java.io.InputStreamReader(
                PlacementRulesTest.class.getResourceAsStream("/config.yml"), java.nio.charset.StandardCharsets.UTF_8));
        assertEquals(2000, y.getInt("limits.cables-per-player"));
        assertEquals(256, y.getInt("limits.cables-per-chunk"));
    }

    @Test void theEndsOfAPipeUseTheirOwnLimits() {
        assertEquals(Optional.empty(), rules.deny(new PlaceContext("w", true, true, true, false, 8, 10, LimitGroup.TRANSPORT)));
        assertEquals(Optional.of("place.denied.limit-player"),
                rules.deny(new PlaceContext("w", true, true, true, false, 9, 0, LimitGroup.TRANSPORT)));
        assertEquals(Optional.of("place.denied.limit-chunk"),
                rules.deny(new PlaceContext("w", true, true, true, false, 0, 11, LimitGroup.TRANSPORT)));
    }

    @Test void minusOneIsUnlimited() {
        var open = new PlacementRules(new Limit(-1, -1), new Limit(-1, -1), new Limit(-1, -1), new Limit(-1, -1), Set.of());
        assertEquals(Optional.empty(), open.deny(ctx("w", true, true, true, false, 9999, 9999)));
    }

    @Test void bypassSkipsLimits() {
        assertEquals(Optional.empty(), rules.deny(ctx("w", true, true, true, true, 99, 99)));
    }

    @Test void minusOneIsUnlimitedForTheEndsToo() {
        var open = new PlacementRules(new Limit(0, 0), new Limit(0, 0), new Limit(-1, -1), new Limit(-1, -1), Set.of());
        assertEquals(Optional.empty(), open.deny(new PlaceContext("w", true, true, true, false, 9999, 9999, LimitGroup.TRANSPORT)));
    }

    /** Una pared de cajones no gasta el límite de las máquinas. */
    @Test void storageHasItsOwnLimits() {
        assertEquals(Optional.empty(), rules.deny(new PlaceContext("w", true, true, true, false, 5, 127, LimitGroup.STORAGE)));
        assertEquals(Optional.of("place.denied.limit-chunk"),
                rules.deny(new PlaceContext("w", true, true, true, false, 5, 128, LimitGroup.STORAGE)));
        assertEquals(Optional.of("place.denied.limit-player"),
                rules.deny(new PlaceContext("w", true, true, true, false, 20, 0, LimitGroup.STORAGE)));
    }
}
