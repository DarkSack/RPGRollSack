package com.sack.rpgroll.cooking.model;

/** Qué es un ítem de Cooking. */
public enum ItemKind {
    /** Se cosecha o se encuentra: no tiene receta. */
    RAW,
    /** Preparación intermedia. */
    PREP, FOOD, DRINK, VESSEL, UTENSIL, STATION, BOOK;

    public boolean edible() {
        return this == FOOD || this == DRINK;
    }

    /** Se consigue sin una receta de estación: cosechando o en la mesa de crafteo. */
    public boolean obtainable() {
        return this != PREP && !edible();
    }
}
