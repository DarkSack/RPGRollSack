package com.sack.rpgroll.cooking.nutrition;

import java.util.List;
import java.util.Locale;

/** Lo que aporta una comida. El orden es el de guardado: uno nuevo va al final. */
public enum Nutrient {
    PROTEIN, CARBS, FAT, FRUIT, VEGETABLE,
    /** Solo tiene barra propia sin Extras; con él, es su sed. */
    HYDRATION;

    /** Las cinco que salen de los ingredientes. */
    public static final List<Nutrient> FOOD = List.of(PROTEIN, CARBS, FAT, FRUIT, VEGETABLE);

    /** Como se escribe en los YAML. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
