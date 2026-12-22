package com.sack.rpgroll.cooking.registry;

import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Part;
import com.sack.rpgroll.cooking.model.Recipe;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/** Que cada cadena llegue hasta lo crudo, sin vueltas ni preparaciones que no sirvan para nada. */
public final class RecipeValidator {

    private RecipeValidator() {
    }

    /**
     * @param exists lo que se consigue sin cocinar
     * @param dish   lo que se come o se usa fuera de la cocina: no hace falta que otra receta lo gaste
     * @return como mucho un ERROR por receta, y en ese caso la receta no vale
     */
    public static List<Problem> check(Collection<Recipe> recipes, Predicate<ItemRef> exists, Predicate<ItemRef> dish) {
        Map<String, Problem> errors = new HashMap<>();
        Map<String, Recipe> alive = new LinkedHashMap<>();
        Map<ItemRef, Set<ItemRef>> needs = needs(recipes);
        for (Recipe r : recipes) {
            List<ItemRef> loop = loop(r.output(), needs);
            if (loop.isEmpty()) {
                alive.put(r.id(), r);
            } else {
                errors.put(r.id(), Problem.error(r.id(), "cycle",
                        loop.stream().map(ItemRef::toString).collect(Collectors.joining(" → "))));
            }
        }
        dropUnreachable(alive, exists, errors);

        List<Problem> out = new ArrayList<>();
        Set<ItemRef> used = new HashSet<>();
        alive.values().forEach(r -> r.parts().forEach(p -> used.addAll(p.options())));
        for (Recipe r : recipes) {
            if (errors.containsKey(r.id())) {
                out.add(errors.get(r.id()));
            } else if (!used.contains(r.output()) && !dish.test(r.output())) {
                out.add(Problem.warning(r.id(), "orphan"));
            }
        }
        return out;
    }

    /** Quita recetas hasta que a ninguna le falte nada: al caer una caen las que dependían de ella. */
    private static void dropUnreachable(Map<String, Recipe> alive, Predicate<ItemRef> exists, Map<String, Problem> errors) {
        boolean changed = true;
        while (changed) {
            Set<ItemRef> made = made(alive.values());
            Map<String, Problem> fallen = new HashMap<>();
            for (Recipe r : alive.values()) {
                String missing = missing(r, ref -> made.contains(ref) || exists.test(ref));
                if (missing != null) {
                    fallen.put(r.id(), Problem.error(r.id(), "missing", missing));
                }
            }
            alive.keySet().removeAll(fallen.keySet());
            errors.putAll(fallen);
            changed = !fallen.isEmpty();
        }
    }

    static Set<ItemRef> made(Collection<Recipe> recipes) {
        Set<ItemRef> made = new HashSet<>();
        for (Recipe r : recipes) {
            made.add(r.output());
            if (r.byproduct() != null) {
                made.add(r.byproduct());
            }
        }
        return made;
    }

    private static String missing(Recipe r, Predicate<ItemRef> available) {
        for (Part part : r.parts()) {
            if (part.options().stream().noneMatch(available)) {
                return part.options().stream().map(ItemRef::toString).collect(Collectors.joining(", "));
            }
        }
        return r.vessel() == null || available.test(r.vessel()) ? null : r.vessel().toString();
    }

    /** Resultado → todo lo que puede gastar, con cualquiera de sus alternativas y recetas. */
    private static Map<ItemRef, Set<ItemRef>> needs(Collection<Recipe> recipes) {
        Map<ItemRef, Set<ItemRef>> needs = new HashMap<>();
        for (Recipe r : recipes) {
            Set<ItemRef> in = needs.computeIfAbsent(r.output(), k -> new HashSet<>());
            r.parts().forEach(p -> in.addAll(p.options()));
        }
        return needs;
    }

    /** El camino más corto de {@code start} a sí mismo, con los dos extremos; vacío si no lo hay. */
    private static List<ItemRef> loop(ItemRef start, Map<ItemRef, Set<ItemRef>> needs) {
        List<List<ItemRef>> paths = new ArrayList<>(List.of(List.of(start)));
        Set<ItemRef> seen = new HashSet<>();
        for (int i = 0; i < paths.size(); i++) {
            List<ItemRef> path = paths.get(i);
            for (ItemRef next : needs.getOrDefault(path.getLast(), Set.of())) {
                if (next.equals(start) || seen.add(next)) {
                    List<ItemRef> longer = new ArrayList<>(path);
                    longer.add(next);
                    if (next.equals(start)) {
                        return longer;
                    }
                    paths.add(longer);
                }
            }
        }
        return List.of();
    }
}
