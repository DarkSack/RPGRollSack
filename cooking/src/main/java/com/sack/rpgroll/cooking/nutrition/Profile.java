package com.sack.rpgroll.cooking.nutrition;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/** Lo que ha comido un jugador. */
public final class Profile {

    /** Comidas que se recuerdan para la racha. */
    public static final int RECENT = 20;
    /** Cansancio que gasta un punto de comida, como en Minecraft. */
    private static final double EXHAUSTION = 4;

    /** Un efecto en marcha. */
    public record Active(String effect, int ticksLeft) {
    }

    public Nutrients bars;
    /** El último, al final. */
    public final List<String> recent = new ArrayList<>();
    public final Set<String> tried = new LinkedHashSet<>();
    /** Null si no hay. */
    public Active food;
    public Active drink;
    /** La vida con la que salió, o −1. */
    public double health = -1;
    /** Sus datos no se entienden: ni cuenta ni se guarda, para no pisarlos. */
    public final boolean locked;

    public Profile(double start) {
        this(start, false);
    }

    Profile(double start, boolean locked) {
        this.bars = Nutrients.all(start);
        this.locked = locked;
    }

    /** @return si es la primera vez que lo prueba */
    public boolean eat(String dish, Nutrients gives) {
        feed(gives);
        recent.add(dish);
        if (recent.size() > RECENT) {
            recent.removeFirst();
        }
        return tried.add(dish);
    }

    /** Lo que alimenta sin ser un plato. */
    public void feed(Nutrients gives) {
        bars = bars.plus(gives).clamped();
    }

    /** @param ownHydration si la hidratación tiene barra propia; con Extras no se toca */
    public void spend(double exhaustion, NutritionRules rules, boolean ownHydration) {
        Nutrients after = bars.plus(Nutrients.all(1), -rules.loss() * exhaustion / EXHAUSTION).clamped();
        bars = ownHydration ? after : after.with(Nutrient.HYDRATION, bars.get(Nutrient.HYDRATION));
    }

    /** Platos distintos entre los últimos. */
    public int streak() {
        return new HashSet<>(recent).size();
    }

    /** Por cuánto se alargan los efectos. */
    public double durationFactor(NutritionRules rules) {
        int streak = streak();
        return 1 + rules.duration() * rules.streak().stream().filter(n -> streak >= n).count();
    }

    /** Medios corazones. @param exists si ese plato sigue en los YAML */
    public int hearts(NutritionRules rules, Predicate<String> exists) {
        long count = tried.stream().filter(exists).count();
        return (int) rules.hearts().stream().filter(n -> count >= n).count();
    }
}
