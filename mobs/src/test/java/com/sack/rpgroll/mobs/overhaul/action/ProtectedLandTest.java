package com.sack.rpgroll.mobs.overhaul.action;

import org.bukkit.block.Block;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class ProtectedLandTest {

    private final Block claimed = mock(Block.class);
    private final Block wild = mock(Block.class);
    private final List<String> warnings = new ArrayList<>();

    private ProtectedLand land(ProtectedLand.Lookup griefPrevention, ProtectedLand.Lookup worldGuard) {
        return new ProtectedLand(Map.of("GriefPrevention", griefPrevention, "WorldGuard", worldGuard), warnings::add);
    }

    @Test
    void eitherPluginProtectsTheBlock() {
        assertTrue(land(claimed::equals, block -> false).covers(claimed));
        assertTrue(land(block -> false, claimed::equals).covers(claimed));
        assertFalse(land(claimed::equals, claimed::equals).covers(wild));
    }

    @Test
    void onlyTheListedPluginsAreAsked() {
        ProtectedLand land = land(claimed::equals, block -> false);
        land.respect(List.of("worldguard"));
        assertFalse(land.covers(claimed));
        land.respect(List.of());
        assertFalse(land.covers(claimed));
        land.respect(List.of("griefprevention"));
        assertTrue(land.covers(claimed));
        assertEquals(List.of(), warnings);
    }

    @Test
    void anUnknownNameIsReported() {
        land(block -> false, block -> false).respect(List.of("GriefPrevention", "Grief"));
        assertEquals(1, warnings.size());
        assertTrue(warnings.getFirst().contains("Grief"));
    }

    /** Si no se puede preguntar, no se toca nada; y se avisa una sola vez, no por cada bloque. */
    @Test
    void aBrokenLookupProtectsEverythingAndWarnsOnce() {
        ProtectedLand land = land(block -> {
            throw new NoSuchMethodException("getClaimAt");
        }, block -> false);
        assertTrue(land.covers(wild));
        assertTrue(land.covers(wild));
        assertEquals(1, warnings.size());
    }

}
