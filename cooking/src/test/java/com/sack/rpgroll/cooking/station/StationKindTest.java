package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.cooking.model.StationKind;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StationKindTest {

    @Test
    void smokerBurnsAndBarrelWaits() {
        StationKind smoker = StationKind.byId("smoker").orElseThrow();
        assertEquals(StationKind.Group.OVEN, smoker.group());
        assertTrue(smoker.burnsFuel());
        StationKind barrel = StationKind.byId("barrel").orElseThrow();
        assertEquals(StationKind.Group.TIME, barrel.group());
        assertFalse(barrel.burnsFuel());
    }
}
