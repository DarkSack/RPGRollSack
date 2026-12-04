package com.sack.rpgroll.utilities.recipe;

import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * ¿Una receta cierra una vuelta que devuelve más de lo que gastó? Cada receta son pasos {@code ingrediente → salida}
 * con razón salida / gasto, como si los demás ingredientes fueran gratis: es una cota prudente. No ve el crafteo vanilla.
 * <p>
 * Los fluidos cuentan como un recurso más, con la clave {@code fluid:<id>} y en mB. Cada salida es un paso: el ítem, cada
 * extra (siempre con suerte: su máximo) y cada fluido. El catalizador no se gasta, así que no es un ingrediente.
 */
public final class GainCheck {
    private static final double EPSILON = 1e-9;
    /** Prefijo de los fluidos en las claves; un id de ítem no lleva «:». */
    static final String FLUID = UtilRecipe.FLUID;

    private GainCheck() {
    }

    public static boolean gains(List<UtilRecipe> accepted, UtilRecipe candidate) {
        // Una vez por llamada y no en cada vuelta: con 40 máquinas, rehacerlas era la mitad del tiempo de /rpgu reload
        List<Map<String, Long>> spend = accepted.stream().map(GainCheck::spend).toList();
        List<Map<String, Long>> give = accepted.stream().map(GainCheck::outputs).toList();
        Map<String, Long> candidateSpend = spend(candidate);
        for (Map.Entry<String, Long> out : outputs(candidate).entrySet()) {
            // Lo más que se saca de cada cosa partiendo de una unidad de esta salida de la candidata
            Map<String, Double> best = new HashMap<>(Map.of(out.getKey(), 1.0));
            // Cada vuelta alarga los caminos en un paso; con un ciclo ganador ya aceptado no acabaría solo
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
                        if (got > best.getOrDefault(o.getKey(), 0.0) * (1 + EPSILON)) {
                            best.put(o.getKey(), got);
                            changed = true;
                        }
                    }
                }
                if (!changed) break;
            }
            if (candidateSpend.entrySet().stream().anyMatch(in -> best.containsKey(in.getKey())
                    && best.get(in.getKey()) * out.getValue() / in.getValue() > 1 + EPSILON)) {
                return true;
            }
        }
        return false;
    }

    /** Lo que gasta de cada cosa; en una rejilla la misma clave sale varias veces. */
    static Map<String, Integer> amounts(UtilRecipe r) {
        Map<String, Integer> out = new java.util.LinkedHashMap<>();
        for (Part p : r.inputs()) {
            if (!p.equals(Part.EMPTY)) out.merge(p.key(), p.amount(), Integer::sum);
        }
        return out;
    }

    /** Lo que gasta, ítems y fluidos (sin el catalizador). */
    static Map<String, Long> spend(UtilRecipe r) {
        Map<String, Long> out = new java.util.LinkedHashMap<>();
        amounts(r).forEach((k, n) -> out.put(k, (long) n));
        r.fluidInputs().forEach((f, n) -> out.merge(FLUID + f, n, Long::sum));
        return out;
    }

    /** Lo más que da de cada cosa: la salida, todas las extras con suerte y los fluidos. */
    static Map<String, Long> outputs(UtilRecipe r) {
        Map<String, Long> out = new java.util.LinkedHashMap<>();
        if (!r.output().equals(Part.EMPTY)) out.put(r.output().key(), (long) r.output().amount());
        r.extras().forEach(e -> out.merge(e.key(), (long) e.amount(), Long::sum));
        r.fluidOutputs().forEach((f, n) -> out.merge(FLUID + f, n, Long::sum));
        return out;
    }
}
