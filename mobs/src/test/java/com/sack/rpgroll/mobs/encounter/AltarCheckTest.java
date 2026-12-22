package com.sack.rpgroll.mobs.encounter;

import com.sack.rpgroll.mobs.encounter.AltarCheck.Reason;
import com.sack.rpgroll.mobs.encounter.AltarCheck.Site;

import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AltarCheckTest {

    private static final EncounterDefinition ALTAR = EncounterParserTest.parse(EncounterParserTest.MINIMAL
            + "biomes: [FOREST]\ntime: DAY\nmin-y: 0\nmax-y: 100\nregions: [arena]\n");
    private static final Site FINE = new Site("forest", 64, true, Set.of("arena", "otra"), 0.5, 40, 2, false, 0);

    private static Reason reason(EncounterDefinition altar, Site site) {
        return AltarCheck.reason(altar, site, 3).orElse(null);
    }

    @Test
    void everythingFineOpens() {
        assertEquals(Optional.empty(), AltarCheck.reason(ALTAR, FINE, 3));
        assertEquals(Optional.empty(), AltarCheck.reason(EncounterParserTest.parse(EncounterParserTest.MINIMAL),
                new Site("desert", -40, false, Set.of(), 1, Double.MAX_VALUE, 0, false, 0), 3));
    }

    @Test
    void eachReason() {
        assertEquals(Reason.COOLDOWN, reason(ALTAR, new Site("forest", 64, true, Set.of("arena"), 1, 99, 0, false, 1)));
        assertEquals(Reason.BIOME, reason(ALTAR, new Site("desert", 64, true, Set.of("arena"), 1, 99, 0, false, 0)));
        assertEquals(Reason.HEIGHT, reason(ALTAR, new Site("forest", -1, true, Set.of("arena"), 1, 99, 0, false, 0)));
        assertEquals(Reason.HEIGHT, reason(ALTAR, new Site("forest", 101, true, Set.of("arena"), 1, 99, 0, false, 0)));
        assertEquals(Reason.TIME, reason(ALTAR, new Site("forest", 64, false, Set.of("arena"), 1, 99, 0, false, 0)));
        assertEquals(Reason.REGION, reason(ALTAR, new Site("forest", 64, true, Set.of("otra"), 1, 99, 0, false, 0)));
        assertEquals(Reason.PROTECTED, reason(ALTAR, new Site("forest", 64, true, Set.of("arena"), 1, 99, 0, true, 0)));
        assertEquals(Reason.NO_ROOM, reason(ALTAR, new Site("forest", 64, true, Set.of("arena"), 0.49, 99, 0, false, 0)));
        assertEquals(Reason.TOO_CLOSE, reason(ALTAR, new Site("forest", 64, true, Set.of("arena"), 1, 39, 1, false, 0)));
        assertEquals(Reason.TOO_MANY, reason(ALTAR, new Site("forest", 64, true, Set.of("arena"), 1, 99, 3, false, 0)));
    }

    @Test
    void allowProtectedOpensIt() {
        EncounterDefinition open = EncounterParserTest.parse(EncounterParserTest.MINIMAL + "allow-protected: true\n");
        assertEquals(null, reason(open, new Site("forest", 64, true, Set.of(), 1, 99, 0, true, 0)));
    }

    @Test
    void cooldownIsSaidFirst() {
        assertEquals(Reason.COOLDOWN, reason(ALTAR, new Site("desert", -9, false, Set.of(), 0, 0, 9, true, 1)));
    }

}
