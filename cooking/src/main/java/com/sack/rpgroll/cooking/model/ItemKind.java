package com.sack.rpgroll.cooking.model;

/** Qué es un ítem de Cooking. */
public enum ItemKind {
    /** Se cosecha o se encuentra: no tiene receta. */
    RAW,
    /** Preparación intermedia. */
    PREP, FOOD, DRINK, VESSEL, UTENSIL, STATION, BOOK, SEED,
    /** Compost y abonos: se hacen como un plato y se gastan en un cultivo. */
    FERTILIZER;

    public boolean edible() {
        return this == FOOD || this == DRINK;
    }

    /** Se consigue sin una receta de estación: cosechando o en la mesa de crafteo. */
    public boolean obtainable() {
        return this != PREP && this != FERTILIZER && !edible();
    }
}
