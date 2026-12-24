package com.sack.rpgroll.utilities.recipe;

import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Las pociones del juego, cada una con todo su camino en una sola receta: {@code ticks} son los pasos que daría en un
 * soporte. El juego no enseña sus mezclas a los plugins, así que la tabla va aquí.
 */
public final class Brewing {
    private static final String STATION = "brewing";
    private static final long WATER = 1000; // un cubo llena tres botellas
    private static final int BOTTLES = 3;
    private static final String WART = "NETHER_WART";
    private static final String EYE = "FERMENTED_SPIDER_EYE";
    private static final String LONG = "long_";
    private static final String STRONG = "strong_";

    /** Las que no son para nada, o que no se hacen en un soporte. */
    private static final Set<String> SKIPPED = Set.of("water", "mundane", "thick", "awkward", "luck");
    private static final Map<String, List<String>> CHAINS = Map.ofEntries(
            Map.entry("swiftness", List.of(WART, "SUGAR")),
            Map.entry("slowness", List.of(WART, "SUGAR", EYE)),
            Map.entry("leaping", List.of(WART, "RABBIT_FOOT")),
            Map.entry("strength", List.of(WART, "BLAZE_POWDER")),
            Map.entry("healing", List.of(WART, "GLISTERING_MELON_SLICE")),
            Map.entry("harming", List.of(WART, "GLISTERING_MELON_SLICE", EYE)),
            Map.entry("poison", List.of(WART, "SPIDER_EYE")),
            Map.entry("regeneration", List.of(WART, "GHAST_TEAR")),
            Map.entry("fire_resistance", List.of(WART, "MAGMA_CREAM")),
            Map.entry("water_breathing", List.of(WART, "PUFFERFISH")),
            Map.entry("night_vision", List.of(WART, "GOLDEN_CARROT")),
            Map.entry("invisibility", List.of(WART, "GOLDEN_CARROT", EYE)),
            Map.entry("turtle_master", List.of(WART, "TURTLE_HELMET")),
            Map.entry("slow_falling", List.of(WART, "PHANTOM_MEMBRANE")),
            Map.entry("weakness", List.of(EYE)),
            Map.entry("wind_charged", List.of(WART, "BREEZE_ROD")),
            Map.entry("weaving", List.of(WART, "COBWEB")),
            Map.entry("oozing", List.of(WART, "SLIME_BLOCK")),
            Map.entry("infested", List.of(WART, "STONE")));

    private Brewing() {
    }

    /**
     * @param potionTypes los de esta versión del juego, en minúsculas
     * @param unknown     recibe los que la tabla no conoce, que no se hacen
     */
    public static List<UtilRecipe> read(Collection<String> potionTypes, Consumer<String> unknown) {
        List<UtilRecipe> out = new ArrayList<>();
        for (String type : potionTypes) {
            if (SKIPPED.contains(type)) continue;
            String base = type.startsWith(LONG) ? type.substring(LONG.length())
                    : type.startsWith(STRONG) ? type.substring(STRONG.length()) : type;
            if (!CHAINS.containsKey(base)) {
                unknown.accept(type);
                continue;
            }
            List<String> chain = new ArrayList<>(CHAINS.get(base));
            if (type.startsWith(LONG)) chain.add("REDSTONE");
            if (type.startsWith(STRONG)) chain.add("GLOWSTONE_DUST");
            out.add(brew("POTION", type, chain));
            chain.add("GUNPOWDER");
            out.add(brew("SPLASH_POTION", type, chain));
            out.add(new UtilRecipe("lingering_" + type, STATION, 0, 0, List.of(new Part("SPLASH_POTION/" + type, BOTTLES),
                    new Part("DRAGON_BREATH", 1)), new Part("LINGERING_POTION/" + type, BOTTLES), 0, 1));
        }
        return List.copyOf(out);
    }

    private static UtilRecipe brew(String bottle, String type, List<String> chain) {
        List<Part> in = new ArrayList<>(List.of(new Part("GLASS_BOTTLE", BOTTLES)));
        chain.forEach(k -> in.add(new Part(k, 1)));
        return new UtilRecipe((bottle.equals("POTION") ? "potion_" : "splash_") + type, STATION, 0, 0, in,
                new Part(bottle + "/" + type, BOTTLES), 0, chain.size(), Map.of("water", WATER), Map.of(), Map.of(), List.of());
    }
}
