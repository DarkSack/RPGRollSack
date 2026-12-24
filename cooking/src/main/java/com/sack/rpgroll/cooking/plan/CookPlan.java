package com.sack.rpgroll.cooking.plan;

import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Part;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.registry.ContentRegistry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Qué hay que cocinar, y en qué orden, para llegar a un plato con lo que ya se tiene. Un intermedio que usan varias recetas
 * se cuenta una vez y lo que sobra de una tanda se aprovecha. El agua y la leche no cuentan: se echan en la estación.
 *
 * @param steps   en orden de cocina
 * @param missing lo que falta y no se cocina
 */
public record CookPlan(List<Step> steps, List<Missing> missing) {

    /** @param ready si ya se puede hacer al menos una tanda con lo que se tiene */
    public record Step(Recipe recipe, int batches, boolean ready) {
    }

    public record Missing(Part part, int amount) {
    }

    public static CookPlan of(ContentRegistry content, ItemRef target, int amount, Map<ItemRef, Integer> have) {
        Map<ItemRef, Integer> stock = new HashMap<>(have);
        Map<ItemRef, Integer> toMake = new HashMap<>();
        Map<List<ItemRef>, Integer> missing = new LinkedHashMap<>();
        if (maker(content, target).isEmpty()) {
            missing.put(List.of(target), amount);
        }
        toMake.put(target, amount);

        List<Recipe> order = new ArrayList<>();
        sort(content, target, new LinkedHashSet<>(), order);
        List<Step> steps = new ArrayList<>();
        for (Recipe r : order.reversed()) { // del plato hacia lo crudo: al llegar a una receta ya se sabe todo lo que piden
            int batches = Math.max(batchesFor(toMake.get(r.output()), r.amount()),
                    r.byproduct() == null ? 0 : batchesFor(toMake.get(r.byproduct()), r.byproductAmount()));
            if (batches == 0) {
                continue;
            }
            for (Part part : costs(r)) {
                int left = take(stock, part, part.amount() * batches);
                if (left > 0) {
                    Optional<ItemRef> made = part.options().stream().filter(o -> maker(content, o).isPresent()).findFirst();
                    if (made.isPresent()) {
                        toMake.merge(made.get(), left, Integer::sum);
                    } else {
                        missing.merge(part.options(), left, Integer::sum);
                    }
                }
            }
            steps.add(new Step(r, batches, batches(r, have, 1) > 0));
        }
        Collections.reverse(steps);
        return new CookPlan(List.copyOf(steps), missing.entrySet().stream()
                .map(e -> new Missing(new Part(e.getKey(), 1), e.getValue())).toList());
    }

    /** El primer paso que ya se puede hacer. */
    public Optional<Step> next() {
        return steps.stream().filter(Step::ready).findFirst();
    }

    /** Cuántas tandas salen con lo que se tiene, sin pasar de {@code max}. */
    public static int batches(Recipe r, Map<ItemRef, Integer> have, int max) {
        return selections(r, have, max).size();
    }

    /** Lo mismo, con lo que gastaría cada tanda. */
    public static List<Map<ItemRef, Integer>> selections(Recipe r, Map<ItemRef, Integer> have, int max) {
        Map<ItemRef, Integer> stock = new HashMap<>(have);
        // Primero lo que solo vale de una forma: así una alternativa no le quita su único ingrediente.
        List<Part> parts = costs(r).stream().sorted(Comparator.comparingInt((Part p) -> p.options().size())).toList();
        List<Map<ItemRef, Integer>> out = new ArrayList<>();
        while (out.size() < max) {
            Map<ItemRef, Integer> before = new HashMap<>(stock);
            for (Part part : parts) {
                if (take(stock, part, part.amount()) > 0) {
                    return out;
                }
            }
            before.replaceAll((ref, n) -> n - stock.get(ref));
            before.values().removeIf(n -> n == 0);
            out.add(before);
        }
        return out;
    }

    /** Lo que gasta una tanda del inventario: los ingredientes y un recipiente por unidad. */
    public static List<Part> costs(Recipe r) {
        if (r.vessel() == null) {
            return r.parts();
        }
        List<Part> out = new ArrayList<>(r.parts());
        out.add(new Part(List.of(r.vessel()), r.amount()));
        return out;
    }

    /**
     * Si con eso se paga una tanda justa, repartiéndolo como haga falta. Es la condición de Hall: a ningún grupo de
     * ingredientes le puede faltar entre todo lo que vale para alguno de ellos.
     */
    public static boolean pays(Recipe r, Map<ItemRef, Integer> given) {
        List<Part> parts = costs(r);
        if (parts.stream().mapToInt(Part::amount).sum() != given.values().stream().mapToInt(Integer::intValue).sum()) {
            return false;
        }
        for (int group = 1; group < 1 << parts.size(); group++) {
            Set<ItemRef> accepted = new HashSet<>();
            int needed = 0;
            for (int i = 0; i < parts.size(); i++) {
                if ((group >> i & 1) == 1) {
                    accepted.addAll(parts.get(i).options());
                    needed += parts.get(i).amount();
                }
            }
            if (accepted.stream().mapToInt(ref -> given.getOrDefault(ref, 0)).sum() < needed) {
                return false;
            }
        }
        return true;
    }

    /** Saca de {@code stock}, empezando por la opción de la que más hay; devuelve lo que no se pudo. */
    private static int take(Map<ItemRef, Integer> stock, Part part, int amount) {
        List<ItemRef> options = part.options().stream()
                .sorted(Comparator.comparingInt((ItemRef o) -> -stock.getOrDefault(o, 0))).toList();
        int left = amount;
        for (ItemRef option : options) {
            int n = Math.min(left, stock.getOrDefault(option, 0));
            if (n > 0) {
                stock.merge(option, -n, Integer::sum);
                left -= n;
            }
        }
        return left;
    }

    private static int batchesFor(Integer wanted, int each) {
        return wanted == null ? 0 : Math.ceilDiv(wanted, each);
    }

    public static Optional<Recipe> maker(ContentRegistry content, ItemRef ref) {
        return content.producing(ref).stream().findFirst();
    }

    /** Primero lo que necesita y después la receta. No hay ciclos: el validador los quita al cargar. */
    private static void sort(ContentRegistry content, ItemRef item, Set<String> seen, List<Recipe> order) {
        Recipe r = maker(content, item).orElse(null);
        if (r != null && seen.add(r.id())) {
            for (Part part : r.parts()) {
                part.options().forEach(o -> sort(content, o, seen, order));
            }
            order.add(r);
        }
    }
}
