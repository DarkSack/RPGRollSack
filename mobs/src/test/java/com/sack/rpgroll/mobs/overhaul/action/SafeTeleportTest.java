package com.sack.rpgroll.mobs.overhaul.action;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SafeTeleportTest {

    @Test
    void rejectsLavaAndVoid() {
        List<int[]> candidates = List.of(new int[]{0, 64, 0}, new int[]{5, 64, 0});
        // (0) sin suelo (vacío); (5) peligroso (lava).
        Optional<int[]> picked = SafeTeleport.pick(candidates, c -> c[0] != 0, c -> true, c -> c[0] == 5);
        assertTrue(picked.isEmpty());
    }

    @Test
    void besideTheVoidItLandsOnTheIsland() {
        // El borde de una isla del End: suelo hasta x = 0, vacío a partir de ahí. Quien aparece rodea a alguien en (0, 0).
        List<int[]> around = List.of(new int[]{4, 60, 0}, new int[]{3, 60, 3}, new int[]{0, 60, 4}, new int[]{-4, 60, 0});
        Optional<int[]> picked = SafeTeleport.pick(around, c -> c[0] <= 0, c -> true, c -> false);
        assertArrayEquals(new int[]{0, 60, 4}, picked.orElseThrow());
        assertTrue(SafeTeleport.pick(around.subList(0, 2), c -> c[0] <= 0, c -> true, c -> false).isEmpty());
    }

    @Test
    void picksFirstSafe() {
        List<int[]> candidates = List.of(new int[]{0, 64, 0}, new int[]{5, 64, 0}, new int[]{9, 64, 0});
        Optional<int[]> picked = SafeTeleport.pick(candidates, c -> true, c -> c[0] != 0, c -> false);
        assertArrayEquals(new int[]{5, 64, 0}, picked.orElseThrow());
    }

    @Test
    void noneSafeEmpty() {
        assertTrue(SafeTeleport.pick(List.of(new int[]{0, 64, 0}), c -> false, c -> true, c -> false).isEmpty());
    }
}
