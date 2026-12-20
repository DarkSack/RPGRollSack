package com.sack.rpgroll.traders.arbitrage;

import java.util.List;
import java.util.OptionalInt;

/**
 * Una vuelta que deja más de lo que cuesta.
 *
 * @param node  con qué se empieza y se acaba
 * @param gain  1.12 = 12 % más en cada vuelta
 * @param steps en el orden en que se hacen; el último es el que deja la ganancia
 */
public record Cycle(String node, double gain, List<Step> steps) {

    /** @param times cuántas veces se hace por cada vez que se hace el último paso (puede tener decimales) */
    public record Step(Edge edge, double times) {
    }

    public Cycle {
        steps = List.copyOf(steps);
    }

    /** Cuántas veces se puede hacer el último paso antes de que se agote algún intercambio; vacío = sin límite. */
    public OptionalInt laps() {
        return steps.stream().filter(s -> s.edge().maxUses() > 0)
                .mapToInt(s -> (int) Math.floor(s.edge().maxUses() / s.times() + 1e-9)).min();
    }
}
