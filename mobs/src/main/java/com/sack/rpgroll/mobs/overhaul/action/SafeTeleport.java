package com.sack.rpgroll.mobs.overhaul.action;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/** Primer destino seguro: suelo sólido debajo, aire para el cuerpo y nada peligroso (lava, vacío, fuego). */
public final class SafeTeleport {

    private SafeTeleport() {
    }

    public static Optional<int[]> pick(List<int[]> candidates, Predicate<int[]> solidBelow, Predicate<int[]> airAt,
            Predicate<int[]> dangerous) {

        for (int[] cell : candidates) {
            if (solidBelow.test(cell) && airAt.test(cell) && !dangerous.test(cell)) {
                return Optional.of(cell);
            }
        }

        return Optional.empty();
    }

}
