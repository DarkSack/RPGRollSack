package com.sack.rpgroll.utilities.recipe;

import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class GainCheckTest {
    private static UtilRecipe r(int in, String from, int out, String to) {
        return new UtilRecipe(from + "_" + to, "m", 1, 0, List.of(new Part(from, in)), new Part(to, out), 0, 10);
    }

    // --- Incremental: el mismo veredicto que el control entero, receta a receta como en RecipesConfig ---

    /** El control de la 4B-2 tal cual, recorriendo todas las aceptadas en cada vuelta: la referencia. */
    private static boolean wholeCheck(List<UtilRecipe> accepted, UtilRecipe candidate) {
        List<Map<String, Long>> spend = accepted.stream().map(GainCheck::spend).toList();
        List<Map<String, Long>> give = accepted.stream().map(GainCheck::outputs).toList();
        Map<String, Long> candidateSpend = GainCheck.spend(candidate);
        for (Map.Entry<String, Long> out : GainCheck.outputs(candidate).entrySet()) {
            Map<String, Double> best = new java.util.HashMap<>(Map.of(out.getKey(), 1.0));
            for (int i = 0; i <= accepted.size(); i++) {
                boolean changed = false;
                for (int k = 0; k < accepted.size(); k++) {
                    double reach = 0;
                    for (Map.Entry<String, Long> in : spend.get(k).entrySet()) {
                        Double have = best.get(in.getKey());
                        if (have != null) reach = Math.max(reach, have / in.getValue());
                    }
                    if (reach == 0) continue;
                    for (Map.Entry<String, Long> o : give.get(k).entrySet()) {
                        double got = reach * o.getValue();
                        if (got > best.getOrDefault(o.getKey(), 0.0) * (1 + 1e-9)) {
                            best.put(o.getKey(), got);
                            changed = true;
                        }
                    }
                }
                if (!changed) break;
            }
            if (candidateSpend.entrySet().stream().anyMatch(in -> best.containsKey(in.getKey())
                    && best.get(in.getKey()) * out.getValue() / in.getValue() > 1 + 1e-9)) {
                return true;
            }
        }
        return false;
    }

    private static UtilRecipe random(java.util.Random rnd, int n, String[] keys) {
        List<Part> in = new ArrayList<>();
        Map<String, Long> fluidIn = new java.util.HashMap<>();
        for (int i = 0, c = 1 + rnd.nextInt(3); i < c; i++) {
            String k = keys[rnd.nextInt(keys.length)];
            if (rnd.nextInt(4) == 0) fluidIn.merge("f" + k, 250L * (1 + rnd.nextInt(4)), Long::sum);
            else in.add(new Part(k, 1 + rnd.nextInt(4)));
        }
        Part out = new Part(keys[rnd.nextInt(keys.length)], 1 + rnd.nextInt(4));
        List<UtilRecipe.Extra> extras = rnd.nextInt(3) == 0
                ? List.of(new UtilRecipe.Extra(keys[rnd.nextInt(keys.length)], 1 + rnd.nextInt(2), 0.1)) : List.of();
        Map<String, Long> fluidOut = rnd.nextInt(4) == 0 ? Map.of("f" + keys[rnd.nextInt(keys.length)], 500L) : Map.of();
        return new UtilRecipe("r" + n, "m", 1, 0, in, out, 0, 10, fluidIn, fluidOut, Map.of(), extras);
    }

    @Test void incrementalMatchesTheWholeCheck() {
        String[] keys = {"A", "B", "C", "D", "E", "F", "G", "H"};
        int gains = 0;
        for (long seed = 0; seed < 300; seed++) {
            java.util.Random rnd = new java.util.Random(seed);
            // fijas como la compresión: 9 por 1 en los dos sentidos, sin ganancia
            List<UtilRecipe> accepted = new ArrayList<>(List.of(r(9, "A", 1, "B"), r(1, "B", 9, "A")));
            GainCheck check = new GainCheck();
            accepted.forEach(check::add);
            for (int n = 0; n < 60; n++) {
                // a veces, una copia de una máquina: la misma receta con otro id
                UtilRecipe c = n > 0 && rnd.nextInt(5) == 0
                        ? accepted.get(rnd.nextInt(accepted.size())) : random(rnd, n, keys);
                boolean want = wholeCheck(accepted, c);
                assertEquals(want, check.gains(c), "semilla " + seed + ", receta " + n + ": " + c);
                if (want) {
                    gains++;
                } else {
                    accepted.add(c);
                    check.add(c);
                }
            }
        }
        assertTrue(gains > 100, "el azar tiene que dar ganancias para que la prueba diga algo: " + gains);
    }

    /** La llamada de siempre sigue: una lista de aceptadas y una candidata. */
    @Test void staticCallStillWorks() {
        assertTrue(GainCheck.gains(List.of(r(1, "A", 2, "B")), r(1, "B", 1, "A")));
    }

    @Test void twoStepLoops() {
        assertTrue(GainCheck.gains(List.of(r(1, "A", 2, "B")), r(1, "B", 1, "A")));
        assertFalse(GainCheck.gains(List.of(r(1, "A", 1, "B")), r(1, "B", 1, "A")));
        assertFalse(GainCheck.gains(List.of(r(1, "A", 2, "B")), r(2, "B", 1, "A")));
        assertFalse(GainCheck.gains(List.of(r(1, "A", 2, "B")), r(1, "B", 1, "C")));
    }

    @Test void longerLoopsMultiplyTheirRatios() {
        List<UtilRecipe> chain = List.of(r(1, "A", 3, "B"), r(2, "B", 1, "C"));
        assertTrue(GainCheck.gains(chain, r(1, "C", 1, "A"))); // 3 × 1/2 × 1 = 1,5
        assertFalse(GainCheck.gains(chain, r(2, "C", 1, "A")));
    }

    @Test void aRecipeThatFeedsItself() {
        assertTrue(GainCheck.gains(List.of(), r(1, "A", 2, "A")));
        assertFalse(GainCheck.gains(List.of(), r(2, "A", 2, "A")));
    }

    /** La rejilla de compresión son 9 entradas de 1: cuentan juntas. */
    @Test void compressionIsNotAGain() {
        UtilRecipe nine = new UtilRecipe("c", "t", 0, 3, Collections.nCopies(9, new Part("DIRT", 1)), new Part("x1", 1), 0);
        assertFalse(GainCheck.gains(List.of(nine), r(1, "x1", 9, "DIRT")));
        assertTrue(GainCheck.gains(List.of(r(1, "x1", 9, "DIRT")), r(8, "DIRT", 1, "x1")));
    }

    /** Los demás ingredientes cuentan como gratis: es una cota prudente. */
    @Test void otherIngredientsCountAsFree() {
        UtilRecipe two = new UtilRecipe("t", "m", 1, 0, List.of(new Part("A", 1), new Part("COAL", 64)), new Part("B", 2), 0, 10);
        assertTrue(GainCheck.gains(List.of(two), r(1, "B", 1, "A")));
    }

    /** Muchas razones de 1/3 y 3: el redondeo no se toma por ganancia ni deja un bucle sin fin. */
    @Test void roundingIsNotAGain() {
        List<UtilRecipe> chain = new ArrayList<>();
        for (int i = 0; i < 60; i++) chain.add(r(i % 2 == 0 ? 3 : 1, "N" + i, i % 2 == 0 ? 1 : 3, "N" + (i + 1)));
        assertFalse(GainCheck.gains(chain, r(1, "N60", 1, "N0")));
    }

    // --- Fase 4B-2: fluidos, catalizador y salidas extra ---

    private static UtilRecipe fluid(String id, List<Part> in, Map<String, Long> fluidIn, Part out, Map<String, Long> fluidOut,
                                    Map<String, Long> catalyst, List<UtilRecipe.Extra> extras) {
        return new UtilRecipe(id, "m", 1, 0, in, out, 0, 10, fluidIn, fluidOut, catalyst, extras);
    }

    @Test void gainCountsFluids() {
        UtilRecipe melt = fluid("melt", List.of(new Part("ICE", 1)), Map.of(), Part.EMPTY, Map.of("water", 1000L), Map.of(), List.of());
        assertTrue(GainCheck.gains(List.of(melt),
                fluid("freeze", List.of(), Map.of("water", 1000L), new Part("ICE", 2), Map.of(), Map.of(), List.of())));
        assertFalse(GainCheck.gains(List.of(melt),
                fluid("freeze", List.of(), Map.of("water", 1000L), new Part("ICE", 1), Map.of(), Map.of(), List.of())));
        // al revés: la candidata da el fluido
        UtilRecipe freeze = fluid("freeze", List.of(), Map.of("water", 1000L), new Part("ICE", 1), Map.of(), Map.of(), List.of());
        assertTrue(GainCheck.gains(List.of(freeze),
                fluid("melt", List.of(new Part("ICE", 1)), Map.of(), Part.EMPTY, Map.of("water", 1500L), Map.of(), List.of())));
    }

    @Test void gainCountsExtrasAtMaximum() {
        UtilRecipe ab = r(1, "A", 1, "B");
        assertTrue(GainCheck.gains(List.of(ab), fluid("ba", List.of(new Part("B", 1)), Map.of(), new Part("A", 1), Map.of(),
                Map.of(), List.of(new UtilRecipe.Extra("A", 1, 0.01)))));
        assertFalse(GainCheck.gains(List.of(ab), fluid("ba", List.of(new Part("B", 1)), Map.of(), new Part("C", 1), Map.of(),
                Map.of(), List.of(new UtilRecipe.Extra("C", 1, 0.01)))));
        // una extra de otro ítem también es un paso: B -> C (extra A)
        assertTrue(GainCheck.gains(List.of(r(1, "A", 2, "B")), fluid("bc", List.of(new Part("B", 1)), Map.of(),
                new Part("C", 1), Map.of(), Map.of(), List.of(new UtilRecipe.Extra("A", 1, 0.5)))));
    }

    @Test void catalystDoesNotCountAsInput() {
        UtilRecipe stone = fluid("stone", List.of(), Map.of(), new Part("STONE", 1), Map.of(), Map.of("water", 1000L, "lava", 1000L), List.of());
        UtilRecipe melt = fluid("melt", List.of(new Part("STONE", 1)), Map.of(), Part.EMPTY, Map.of("lava", 1000L), Map.of(), List.of());
        assertFalse(GainCheck.gains(List.of(melt), stone));
        assertFalse(GainCheck.gains(List.of(stone), melt));
    }
}
