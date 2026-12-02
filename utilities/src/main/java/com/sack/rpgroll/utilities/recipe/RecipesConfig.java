package com.sack.rpgroll.utilities.recipe;

import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.IntToLongFunction;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * recipes.yml: las recetas de las mesas. Una que incumple una regla se omite y queda en {@link #problems()} con el
 * primer motivo (id, tier, ingredients, output, amount, energy, cycle).
 */
public record RecipesConfig(List<UtilRecipe> recipes, List<Problem> problems) {
    public record Problem(String recipe, String reason) {}

    private static final Pattern ID = Pattern.compile("[a-z0-9_]+");
    // Material.isAir() necesita registros; sin servidor no hay
    private static final Set<Material> AIRS = Set.of(Material.AIR, Material.CAVE_AIR, Material.VOID_AIR);
    private static final long[] DEFAULT_ENERGY = {0, 0, 1000, 10000};

    /**
     * @param ingredient ids de Utilities que valen de ingrediente (materiales y comprimidos)
     * @param output     ids de Utilities que valen de salida (los anteriores, dispositivos, batería y medidor)
     * @param reservedIds ids de la mesa vanilla, que una receta de aquí no puede usar
     * @param capacity   búfer de la mesa de cada nivel
     * @param isItem     {@code Material::isItem}; va aparte porque sin servidor no hay registros que lo respondan
     */
    public static RecipesConfig load(ConfigurationSection y, Predicate<String> ingredient, Predicate<String> output,
                                     Set<String> reservedIds, IntToLongFunction capacity, Predicate<Material> isItem) {
        List<Problem> problems = new ArrayList<>();
        long[] defaults = DEFAULT_ENERGY.clone();
        for (int t = 2; t <= 3; t++) {
            if (!y.contains("energy." + t)) continue; // ausente: el de por defecto, sin aviso
            Long e = whole(y.get("energy." + t));
            if (e != null && e >= 0) {
                defaults[t] = e;
            } else {
                problems.add(new Problem("energy." + t, "energy"));
            }
        }
        List<UtilRecipe> accepted = new ArrayList<>();
        Map<String, List<String>> deps = new HashMap<>(); // salida -> ingredientes de Utilities de lo ya aceptado
        ConfigurationSection section = y.getConfigurationSection("recipes");
        if (section != null) {
            for (String id : section.getKeys(false)) {
                ConfigurationSection r = section.getConfigurationSection(id);
                Object[] built = new Object[1];
                String reason = check(id, r, ingredient, output, reservedIds, capacity, isItem, defaults, deps, built);
                if (reason != null) {
                    problems.add(new Problem(id, reason));
                    continue;
                }
                UtilRecipe recipe = (UtilRecipe) built[0];
                accepted.add(recipe);
                deps.computeIfAbsent(recipe.output().key(), k -> new ArrayList<>()).addAll(utilKeys(recipe));
            }
        }
        return new RecipesConfig(List.copyOf(accepted), List.copyOf(problems));
    }

    /** El primer motivo por el que se omite, o null y la receta en {@code built[0]}. */
    private static String check(String id, ConfigurationSection r, Predicate<String> ingredient,
                                Predicate<String> output, Set<String> reserved, IntToLongFunction capacity,
                                Predicate<Material> isItem, long[] defaults, Map<String, List<String>> deps,
                                Object[] built) {
        if (!ID.matcher(id).matches() || reserved.contains(id)) return "id";
        Long tier = r == null ? null : whole(r.get("tier"));
        if (tier == null || tier < 1 || tier > 3) return "tier";
        int t = tier.intValue();

        ConfigurationSection ing = r.getConfigurationSection("ingredients");
        if (ing == null || ing.getKeys(false).isEmpty() || ing.getKeys(false).size() > 9) return "ingredients";
        List<Part> inputs = new ArrayList<>();
        for (String key : ing.getKeys(false)) {
            Long n = whole(ing.get(key));
            if (n == null || n < 1 || n > 64 || !validKey(key, ingredient, isItem)) return "ingredients";
            inputs.add(new Part(key, n.intValue()));
        }

        Object rawOut = r.get("output");
        String out = rawOut == null ? id : rawOut instanceof String s ? s : null;
        if (out == null || !output.test(out)) return "output";

        Long amount = r.contains("amount") ? whole(r.get("amount")) : Long.valueOf(1);
        if (amount == null || amount < 1 || amount > 64) return "amount";

        Long energy = r.contains("energy") ? whole(r.get("energy")) : Long.valueOf(defaults[t]);
        if (energy == null || energy < 0 || energy > capacity.applyAsLong(t) || (t == 1 && energy != 0)) {
            return "energy";
        }

        UtilRecipe recipe = new UtilRecipe(id, TableType.id(t), t, 0, List.copyOf(inputs), new Part(out, amount.intValue()),
                energy);
        if (closesCycle(recipe, deps)) return "cycle";
        built[0] = recipe;
        return null;
    }

    /** Minúscula = id de Utilities; MAYÚSCULA = un material que sea ítem y no aire ni {@code LEGACY_*}. */
    private static boolean validKey(String key, Predicate<String> ingredient, Predicate<Material> isItem) {
        if (ID.matcher(key).matches()) return ingredient.test(key);
        if (!key.equals(key.toUpperCase(Locale.ROOT))) return false;
        Material m = Material.getMaterial(key);
        return m != null && !AIRS.contains(m) && !m.isLegacy() && isItem.test(m);
    }

    /** Un entero de verdad: ni texto ni decimal. Un long fuera de rango lo rechaza el límite de cada regla. */
    private static Long whole(Object o) {
        return o instanceof Integer || o instanceof Long ? ((Number) o).longValue() : null;
    }

    private static List<String> utilKeys(UtilRecipe r) {
        return r.inputs().stream().map(Part::key).filter(k -> ID.matcher(k).matches()).toList();
    }

    /** DFS de la salida a las entradas por lo ya aceptado: ¿se vuelve a la salida? */
    private static boolean closesCycle(UtilRecipe candidate, Map<String, List<String>> deps) {
        String target = candidate.output().key();
        Set<String> seen = new HashSet<>();
        List<String> stack = new ArrayList<>(utilKeys(candidate));
        while (!stack.isEmpty()) {
            String k = stack.remove(stack.size() - 1);
            if (k.equals(target)) return true;
            if (seen.add(k)) stack.addAll(deps.getOrDefault(k, List.of()));
        }
        return false;
    }
}
