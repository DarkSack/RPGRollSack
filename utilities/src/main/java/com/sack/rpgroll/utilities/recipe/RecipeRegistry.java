package com.sack.rpgroll.utilities.recipe;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Las recetas en el orden del archivo, con las consultas de las mesas y del visor. */
public final class RecipeRegistry {
    private final List<UtilRecipe> recipes;

    public RecipeRegistry(List<UtilRecipe> recipes) {
        this.recipes = List.copyOf(recipes);
    }

    public List<UtilRecipe> all() {
        return recipes;
    }

    public Optional<UtilRecipe> byId(String id) {
        return recipes.stream().filter(r -> r.id().equals(id)).findFirst();
    }

    /** Una mesa también hace las recetas de los niveles inferiores; las de máquina ({@code ticks}), nunca. */
    public List<UtilRecipe> forTable(int tier) {
        return recipes.stream().filter(r -> r.ticks() == 0 && r.tier() >= 1 && r.tier() <= tier).toList();
    }

    /** @param key la de un ítem o {@link UtilRecipe#FLUID} y el id de un fluido, como en {@link #using} */
    public List<UtilRecipe> making(String key) {
        return recipes.stream().filter(r -> r.shownOutputs().stream().anyMatch(p -> p.key().equals(key))).toList();
    }

    public List<UtilRecipe> using(String key) {
        return recipes.stream().filter(r -> r.shownInputs().stream().anyMatch(p -> !p.equals(UtilRecipe.Part.EMPTY)
                && p.key().equals(key))).toList();
    }

    /** Sin tildes ni mayúsculas; todas las palabras tienen que estar en el nombre o en el id. */
    public static boolean matches(String query, String plainName, String id) {
        String haystack = fold(plainName) + " " + fold(id);
        for (String word : fold(query).split("\\s+")) {
            if (!word.isEmpty() && !haystack.contains(word)) return false;
        }
        return true;
    }

    private static String fold(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }
}
