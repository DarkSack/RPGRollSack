package com.sack.rpgroll.utilities.recipe;

import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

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

    /**
     * Las recetas aceptadas como pasos: ingrediente → (salida → la mejor razón salida / gasto). Las copias de una máquina
     * traen las mismas razones y no añaden nada: con muchas copias, el control ya no recorre todas sus recetas.
     */
    private final Map<String, Map<String, Double>> steps = new HashMap<>();

    /** Vacío: se le van dando las recetas aceptadas con {@link #add}. */
    public GainCheck() {
    }

    /** Lo mismo que {@code new GainCheck()}, {@link #add} de cada aceptada y {@link #gains(UtilRecipe)}. */
    public static boolean gains(List<UtilRecipe> accepted, UtilRecipe candidate) {
        GainCheck c = new GainCheck();
        accepted.forEach(c::add);
        return c.gains(candidate);
    }

    /** Una receta aceptada, que las candidatas siguientes pueden usar para cerrar una vuelta. */
    public void add(UtilRecipe r) {
        Map<String, Long> give = outputs(r);
        spend(r).forEach((in, n) -> {
            Map<String, Double> to = steps.computeIfAbsent(in, k -> new HashMap<>());
            give.forEach((out, m) -> to.merge(out, (double) m / n, Math::max));
        });
    }

    /** ¿La candidata cierra con las aceptadas una vuelta que devuelve más de lo que gastó? No la añade. */
    public boolean gains(UtilRecipe candidate) {
        Map<String, Long> spend = spend(candidate);
        for (Map.Entry<String, Long> out : outputs(candidate).entrySet()) {
            if (closes(out.getKey(), out.getValue(), spend)) return true;
        }
        return false;
    }

    /**
     * Lo más que se saca de cada cosa partiendo de una unidad de {@code start} (una salida de la candidata), solo por lo
     * que se alcanza desde ella. Para en cuanto vuelve a un ingrediente de la candidata con ganancia.
     */
    private boolean closes(String start, long made, Map<String, Long> spend) {
        Map<String, Double> best = new HashMap<>(Map.of(start, 1.0));
        Map<String, Integer> improved = new HashMap<>();
        ArrayDeque<String> queue = new ArrayDeque<>(List.of(start));
        Set<String> queued = new HashSet<>(queue);
        while (!queue.isEmpty()) {
            String from = queue.poll();
            queued.remove(from);
            double have = best.get(from);
            Long cost = spend.get(from);
            if (cost != null && have * made / cost > 1 + EPSILON) return true;
            for (Map.Entry<String, Double> step : steps.getOrDefault(from, Map.of()).entrySet()) {
                double got = have * step.getValue();
                if (got > best.getOrDefault(step.getKey(), 0.0) * (1 + EPSILON)
                        // Más mejoras que cosas solo pasa con un ciclo ganador ya aceptado: así no acaba sin fin
                        && improved.merge(step.getKey(), 1, Integer::sum) <= steps.size() + 1) {
                    best.put(step.getKey(), got);
                    if (queued.add(step.getKey())) queue.add(step.getKey());
                }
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
