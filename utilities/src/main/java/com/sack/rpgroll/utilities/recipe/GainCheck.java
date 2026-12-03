package com.sack.rpgroll.utilities.recipe;

import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * ¿Una receta cierra una vuelta que devuelve más de lo que gastó? Cada receta es un paso {@code ingrediente → salida}
 * con razón salida / gasto, como si los demás ingredientes fueran gratis: es una cota prudente. No ve el crafteo vanilla.
 */
public final class GainCheck {
    private static final double EPSILON = 1e-9;

    private GainCheck() {
    }

    public static boolean gains(List<UtilRecipe> accepted, UtilRecipe candidate) {
        // Lo más que se saca de cada cosa partiendo de una unidad de la salida de la candidata
        Map<String, Double> best = new HashMap<>(Map.of(candidate.output().key(), 1.0));
        // Una vez por llamada y no en cada vuelta: con 40 máquinas, rehacerlas era la mitad del tiempo de /rpgu reload
        List<Map<String, Integer>> spend = accepted.stream().map(GainCheck::amounts).toList();
        // Cada vuelta alarga los caminos en un paso; con un ciclo ganador ya aceptado no acabaría solo
        for (int i = 0; i <= accepted.size(); i++) {
            boolean changed = false;
            for (int k = 0; k < accepted.size(); k++) {
                UtilRecipe r = accepted.get(k);
                double reach = 0;
                for (Map.Entry<String, Integer> in : spend.get(k).entrySet()) {
                    Double have = best.get(in.getKey());
                    if (have != null) reach = Math.max(reach, have * r.output().amount() / in.getValue());
                }
                if (reach > best.getOrDefault(r.output().key(), 0.0) * (1 + EPSILON)) {
                    best.put(r.output().key(), reach);
                    changed = true;
                }
            }
            if (!changed) break;
        }
        return amounts(candidate).entrySet().stream().anyMatch(in -> best.containsKey(in.getKey())
                && best.get(in.getKey()) * candidate.output().amount() / in.getValue() > 1 + EPSILON);
    }

    /** Lo que gasta de cada cosa; en una rejilla la misma clave sale varias veces. */
    static Map<String, Integer> amounts(UtilRecipe r) {
        Map<String, Integer> out = new java.util.LinkedHashMap<>();
        for (Part p : r.inputs()) {
            if (!p.equals(Part.EMPTY)) out.merge(p.key(), p.amount(), Integer::sum);
        }
        return out;
    }
}
