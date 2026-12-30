package com.sack.rpgroll.utilities.order;

import com.sack.rpgroll.utilities.order.Way.Kind;
import com.sack.rpgroll.utilities.order.Way.Need;
import com.sack.rpgroll.utilities.recipe.MachineRecipes;
import com.sack.rpgroll.utilities.recipe.RecipeRegistry;
import com.sack.rpgroll.utilities.recipe.UtilRecipe;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Todas las maneras de hacer cosas que conoce el servidor, por lo que dan. No cambia: al recargar se hace otra. */
public final class Ways {
    public static final Ways NONE = new Ways(List.of());

    private final Map<String, Way> byId = new LinkedHashMap<>();
    private final Map<String, List<Way>> making = new HashMap<>();

    /** Con el mismo id vale la primera. */
    public Ways(Collection<Way> all) {
        for (Way w : all) {
            if (w.gives().isEmpty() || byId.putIfAbsent(w.id(), w) != null) continue;
            w.gives().keySet().forEach(k -> making.computeIfAbsent(k, x -> new ArrayList<>()).add(w));
        }
    }

    public static Ways of(RecipeRegistry tables, MachineRecipes machines, List<Way> vanilla) {
        List<Way> all = new ArrayList<>();
        for (UtilRecipe r : tables.all()) if (r.ticks() == 0) all.add(of(r));
        for (UtilRecipe r : machines.all()) all.add(of(r));
        all.addAll(vanilla);
        return new Ways(all);
    }

    private static Way of(UtilRecipe r) {
        Map<String, Integer> in = new LinkedHashMap<>();
        for (Part p : r.inputs()) if (!p.equals(Part.EMPTY)) in.merge(p.key(), p.amount(), Integer::sum);
        List<Need> needs = new ArrayList<>();
        in.forEach((k, n) -> needs.add(new Need(List.of(k), n)));
        Set<String> fluids = new HashSet<>(r.fluidInputs().keySet());
        fluids.addAll(r.catalyst().keySet());
        return new Way(r.id(), r.ticks() > 0 ? Kind.MACHINE : r.tier() > 0 ? Kind.TABLE : Kind.CRAFT, r.station(), r.tier(), needs,
                r.output().equals(Part.EMPTY) ? Map.of() : Map.of(r.output().key(), r.output().amount()), List.of(), r.ticks(), r.energy(), fluids);
    }

    public List<Way> making(String key) { return Collections.unmodifiableList(making.getOrDefault(key, List.of())); }

    public Optional<Way> byId(String id) { return Optional.ofNullable(byId.get(id)); }

    public Collection<Way> all() { return Collections.unmodifiableCollection(byId.values()); }

    /** Todo lo que alguna da. */
    public Set<String> keys() { return Collections.unmodifiableSet(making.keySet()); }
}
