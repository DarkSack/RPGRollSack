package com.sack.rpgroll.utilities.recipe;

import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Las recetas de cada máquina (las suyas y las importadas), listas para consultarse en cada tick. */
public final class MachineRecipes {
    private final Map<String, List<UtilRecipe>> byMachine = new HashMap<>();
    private final Map<String, List<UtilRecipe>> free = new HashMap<>();
    private final Map<String, Set<String>> fluids = new HashMap<>();
    private final Map<String, Set<String>> ingredients = new HashMap<>();
    private final Map<String, UtilRecipe> byId = new LinkedHashMap<>();
    private final Map<String, Map<Set<String>, List<UtilRecipe>>> variants = new HashMap<>();

    /** Las de mesa ({@code ticks} 0) se ignoran. */
    public MachineRecipes(List<UtilRecipe> all) {
        for (UtilRecipe r : all) {
            if (r.ticks() <= 0) continue;
            (r.free() ? free : byMachine).computeIfAbsent(r.station(), k -> new ArrayList<>()).add(r);
            Set<String> f = fluids.computeIfAbsent(r.station(), k -> new HashSet<>());
            f.addAll(r.fluidInputs().keySet());
            f.addAll(r.catalyst().keySet());
            Set<String> keys = ingredients.computeIfAbsent(r.station(), k -> new HashSet<>());
            for (Part p : r.inputs()) keys.add(p.key());
            byId.put(r.id(), r);
            variants.computeIfAbsent(r.station(), k -> new HashMap<>())
                    .computeIfAbsent(RecipesConfig.keys(r), k -> new ArrayList<>()).add(r);
        }
        // Estable: entre iguales manda el orden de carga
        byMachine.values().forEach(l -> l.sort(Comparator.comparingInt(r -> -r.inputs().size())));
    }

    /** Todas, en el orden de carga. */
    public Collection<UtilRecipe> all() { return Collections.unmodifiableCollection(byId.values()); }

    /** Las que piden ítems; primero las que piden más ingredientes: con A y A + B, si hay B se hace la segunda. */
    public List<UtilRecipe> of(String machine) {
        return Collections.unmodifiableList(byMachine.getOrDefault(machine, List.of()));
    }

    /** Las que no piden ítems (solo fluidos o catalizador), en el orden de carga. */
    public List<UtilRecipe> free(String machine) {
        return Collections.unmodifiableList(free.getOrDefault(machine, List.of()));
    }

    /** Los fluidos que pide alguna receta de la máquina, para gastar o como catalizador. */
    public Set<String> fluids(String machine) {
        return Collections.unmodifiableSet(fluids.getOrDefault(machine, Set.of()));
    }

    /** Todas las claves que gasta alguna receta de la máquina. */
    public Set<String> ingredients(String machine) {
        return Collections.unmodifiableSet(ingredients.getOrDefault(machine, Set.of()));
    }

    /** Las de su máquina que gastan las mismas cosas, con ella incluida y en el orden de carga: hay que elegir entre ellas. */
    public List<UtilRecipe> variants(UtilRecipe r) {
        return Collections.unmodifiableList(variants.getOrDefault(r.station(), Map.of()).getOrDefault(RecipesConfig.keys(r), List.of()));
    }

    /** Si la máquina recicla esa pieza ({@code recycle:} de su archivo). */
    public boolean recycled(String machine, String key) {
        return byId.containsKey(RecipesConfig.recycleId(machine, key));
    }

    public Optional<UtilRecipe> byId(String id) {
        return Optional.ofNullable(byId.get(id));
    }
}
